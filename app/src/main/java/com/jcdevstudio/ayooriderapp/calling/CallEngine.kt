package com.jcdevstudio.ayooriderapp.calling

import android.content.Context
import android.content.Intent
import android.app.NotificationManager
import android.media.AudioManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import org.webrtc.*
import java.util.UUID

data class CallView(val name:String="",val role:String="",val status:String="Ready",val incoming:Boolean=false,val canAnswer:Boolean=false,val active:Boolean=false,val seconds:Long=0,val muted:Boolean=false,val speaker:Boolean=false,val notice:String="",val service:String="",val bookingId:Long=0,val bitrate:Int=CallAudioPolicy.NORMAL_BPS,val audioPaused:Boolean=false,val starting:Boolean=false,val finished:Boolean=false)

object CallEngine {
    val view=MutableStateFlow(CallView())
    // Always enqueue native observer work; never dispose on an observer's native stack.
    private val failures=CoroutineExceptionHandler { _,error ->
        CallDiagnostics.record(context,"call_coroutine",error)
        end("end","Call interrupted. Please reopen the call and try again.")
    }
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main+failures)
    private var context:Context?=null
    private var call:JSONObject?=null
    private var iceConfig:JSONObject?=null
    private var factory:PeerConnectionFactory?=null
    private var source:AudioSource?=null
    private var track:AudioTrack?=null
    private var pc:PeerConnection?=null
    private var ringingDeadline:Job?=null
    private var returnReference:String?=null
    private var sessionToken:String?=null
    private var polling:Job?=null
    private var signalJob:Job?=null
    private var statsJob:Job?=null
    private val signals=mutableListOf<JSONObject>()
    private val pendingIce=mutableListOf<IceCandidate>()
    private var cursor=0L
    private var offered=false
    private var opening=false
    private var generation=0L
    private var mediaJob:Job?=null
    private var cleaning=false
    private var serviceRequested=false
    private var answerPending=false
    private var mediaStarting=false
    private var audioChanged=false
    private var oldMode=AudioManager.MODE_NORMAL
    private var oldSpeaker=false
    private var focusRequest:android.media.AudioFocusRequest?=null
    private var lastRestart=0L
    private var restartRequested=false
    private var restartCount=0
    private var healthyReports=0
    private val focusListener=AudioManager.OnAudioFocusChangeListener { value -> scope.launch {
        val paused=value==AudioManager.AUDIOFOCUS_LOSS || value==AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
        track?.setEnabled(!paused&&!view.value.muted)
        view.value=view.value.copy(audioPaused=paused)
    } }
    val active get()=call!=null
    val id get()=call?.optString("id")

    fun open(c:Context,intent:Intent) {
        if(active||opening)return
        returnReference=intent.getStringExtra("booking");sessionToken=CallApi.token(c)
        opening=true;val attempt=++generation;context=c.applicationContext;cursor=0;offered=false;lastRestart=0;restartCount=0;restartRequested=false
        pendingIce.clear();signals.clear();mediaStarting=false;audioChanged=false
        view.value=CallView(status="Loading…",starting=true,incoming=intent.getStringExtra("call_id")!=null)
        scope.launch {
            try {
                val incoming=intent.getStringExtra("call_id")
                if(incoming!=null&&CallApi.wasFinished(incoming)){cleanup("Call ended");return@launch}
                val body=if(incoming!=null)JSONObject().put("action","status").put("call_id",incoming)
                    else JSONObject().put("action","create").put("service",intent.getStringExtra("service")?:"order").put("booking",intent.getStringExtra("booking")?:"")
                val j=CallApi.request(c,body)
                if(attempt!=generation){val stale=j.getJSONObject("call");if(stale.optString("state") in listOf("ringing","accepted")){val action=if(stale.optString("state")=="accepted")"end" else if(incoming!=null)"decline" else "cancel";runCatching{CallApi.request(c,JSONObject().put("action",action).put("call_id",stale.getString("id")))}};return@launch}
                call=j.getJSONObject("call");iceConfig=j;opening=false
                CallApi.stopInvitation(c,call!!.getString("id"))
                update(call!!)
                if(intent.getBooleanExtra("decline",false)){end("decline");return@launch}
                if(!active)return@launch
                polling=scope.launch{while(isActive&&active){poll();delay(if(pc?.connectionState()==PeerConnection.PeerConnectionState.CONNECTED)5000 else 1500)}}
                signalJob=scope.launch{while(isActive&&active){flushSignals();delay(500)}}
            }catch(e:CancellationException){throw e}catch(e:Exception){if(attempt==generation)cleanup(e.message?:"Call unavailable")}
        }
    }
    private fun update(row:JSONObject) {
        val live=row.optString("state") in listOf("ringing","accepted")
        val ringing=row.optString("state")=="ringing"
        if(ringing) {
            if(!row.optBoolean("outgoing")&&!answerPending)context?.let { CallRingtone.start(it, true) } else CallRingtone.stop()
            if(ringingDeadline==null) {
                val expiry=runCatching { java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",java.util.Locale.US).apply{timeZone=java.util.TimeZone.getTimeZone("UTC")}.parse(row.getString("created_at"))!!.time+45000 }.getOrDefault(System.currentTimeMillis()+45000)
                val current=id
                ringingDeadline=scope.launch {
                    delay((expiry-System.currentTimeMillis()).coerceIn(1,45000))
                    if(id==current&&call?.optString("state")=="ringing") {
                        CallRingtone.stop()
                        // A slow accept response must not tear down a call already accepted on the server.
                        if(answerPending)delay(15000)
                        if(id==current&&call?.optString("state")=="ringing")end("end","Call was not answered. Please try again.")
                    }
                }
            }
        } else { answerPending=false;CallRingtone.stop();ringingDeadline?.cancel();ringingDeadline=null }
        val answered=row.optString("answered_at").takeIf{it!="null"&&it.isNotBlank()}
        val seconds=answered?.let{runCatching{(System.currentTimeMillis()-java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss",java.util.Locale.US).apply{timeZone=java.util.TimeZone.getTimeZone("UTC")}.parse(it)!!.time)/1000}.getOrDefault(0)}?:0
        val state=pc?.connectionState()
        val status=when{state==PeerConnection.PeerConnectionState.CONNECTED->"Connected";state==PeerConnection.PeerConnectionState.DISCONNECTED||state==PeerConnection.PeerConnectionState.FAILED->"Reconnecting…";row.optString("state")=="accepted"->"Connecting…";row.optString("state")=="ringing"->if(row.optBoolean("outgoing"))"Calling…" else "Incoming call";else->row.optString("state").replace('_',' ')}
        view.value=view.value.copy(starting=false,service=row.optString("service"),bookingId=row.optLong("booking_id"),name=row.optString("peer_name"),role=row.optString("peer_role"),status=status,incoming=!row.optBoolean("outgoing"),canAnswer=!row.optBoolean("outgoing")&&row.optString("state")=="ringing",active=live,seconds=seconds.coerceAtLeast(0),notice=if(iceConfig?.optBoolean("direct_testing_only")==true)"Direct connection · relay not configured" else "")
        if(!live)cleanup(row.optString("state").replace('_',' '))
    }
    fun prepareAudio(c:Context) {
        if(view.value.canAnswer){answerPending=true;CallRingtone.stop()}
        if(!active||pc!=null||mediaStarting||serviceRequested)return
        serviceRequested=true
        try{ContextCompat.startForegroundService(c,Intent(c,InternetCallService::class.java))}
        catch(e:Exception){CallDiagnostics.record(context,"microphone_service_request",e);end("end","Reopen the call screen to enable microphone audio.")}
    }
    fun startMedia(c:Context) {
        if(!active||pc!=null||mediaStarting)return
        mediaStarting=true
        val current=id ?: return
        mediaJob=scope.launch {
            try {
                if(view.value.canAnswer){val j=CallApi.request(c,JSONObject().put("action","accept").put("call_id",current));if(id!=current)return@launch;call=j.getJSONObject("call");update(call!!)}
                if(!active||id!=current)return@launch
                factory=CallNativeRuntime.factory(c) { stage -> scope.launch {
                    if(id==current){CallDiagnostics.record(context,stage,IllegalStateException("Audio unavailable"));end("end","Microphone or speaker is unavailable. Please try the call again.")}
                } }
                val servers=mutableListOf<PeerConnection.IceServer>();val list=iceConfig!!.getJSONArray("ice_servers")
                for(i in 0 until list.length()){val s=list.getJSONObject(i);val urls=s.getJSONArray("urls");servers+=PeerConnection.IceServer.builder((0 until urls.length()).map{urls.getString(it)}).setUsername(s.optString("username")).setPassword(s.optString("credential")).createIceServer()}
                val config=PeerConnection.RTCConfiguration(servers).apply{sdpSemantics=PeerConnection.SdpSemantics.UNIFIED_PLAN}
                pc=factory!!.createPeerConnection(config,object:PeerConnection.Observer{
                    override fun onSignalingChange(s:PeerConnection.SignalingState){}
                    override fun onIceConnectionChange(s:PeerConnection.IceConnectionState){}
                    override fun onIceConnectionReceivingChange(v:Boolean){}
                    override fun onIceGatheringChange(s:PeerConnection.IceGatheringState){}
                    override fun onIceCandidate(candidate:IceCandidate){scope.launch{if(id==current)queueSignal("ice",JSONObject().put("candidate",candidate.sdp).put("sdpMid",candidate.sdpMid).put("sdpMLineIndex",candidate.sdpMLineIndex))}}
                    override fun onIceCandidatesRemoved(candidates:Array<out IceCandidate>){}
                    override fun onAddStream(stream:MediaStream){}
                    override fun onRemoveStream(stream:MediaStream){}
                    override fun onDataChannel(channel:DataChannel){scope.launch {
                        runCatching { channel.close() }.onFailure { CallDiagnostics.record(context,"data_channel_close",it) }
                        runCatching { channel.dispose() }.onFailure { CallDiagnostics.record(context,"data_channel_release",it) }
                    }}
                    override fun onRenegotiationNeeded(){}
                    override fun onConnectionChange(state:PeerConnection.PeerConnectionState){scope.launch{if(id==current){if(state in listOf(PeerConnection.PeerConnectionState.DISCONNECTED,PeerConnection.PeerConnectionState.FAILED)){restartRequested=true;view.value=view.value.copy(status="Reconnecting…")}else if(state==PeerConnection.PeerConnectionState.CONNECTED){restartRequested=false;view.value=view.value.copy(status="Connected")}}}}
                })?:error("Unable to initialize WebRTC")
                val audio=c.getSystemService(AudioManager::class.java);audioChanged=true;oldMode=audio.mode;oldSpeaker=audio.isSpeakerphoneOn;audio.mode=AudioManager.MODE_IN_COMMUNICATION
                if(Build.VERSION.SDK_INT>=26){focusRequest=android.media.AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build()).setOnAudioFocusChangeListener(focusListener).build();audio.requestAudioFocus(focusRequest!!)}else audio.requestAudioFocus(focusListener,AudioManager.STREAM_VOICE_CALL,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                val constraints=MediaConstraints().apply{optional.add(MediaConstraints.KeyValuePair("googEchoCancellation","true"));optional.add(MediaConstraints.KeyValuePair("googNoiseSuppression","true"));optional.add(MediaConstraints.KeyValuePair("googAutoGainControl","true"))}
                source=factory!!.createAudioSource(constraints);track=factory!!.createAudioTrack("ayoo_voice",source)
                track?.setEnabled(!view.value.muted&&!view.value.audioPaused)
                pc!!.addTrack(track,listOf("ayoo_audio"))
                val opus=factory!!.getRtpSenderCapabilities(MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO).codecs.filter{it.name.equals("opus",true)}
                if(opus.isNotEmpty())pc!!.transceivers.forEach{it.setCodecPreferences(opus)}
                setBitrate(CallAudioPolicy.NORMAL_BPS)
                statsJob=scope.launch{while(isActive&&id==current){delay(5000);sampleNetwork(current)}}
            }catch(e:CancellationException){throw e}catch(e:Exception){if(id==current){CallDiagnostics.record(context,"media_start",e);end("end","Microphone audio is unavailable. Please try again.")}}
        }
    }
    private fun setBitrate(bps:Int){
        val peer=pc ?: return
        try {
            peer.senders.filter { it.track()?.kind()=="audio" }.forEach { sender ->
                val parameters=sender.parameters
                parameters.encodings.forEach { it.maxBitrateBps=bps;it.minBitrateBps=null }
                sender.setParameters(parameters)
            }
            view.value=view.value.copy(bitrate=bps)
        }catch(error:Exception){CallDiagnostics.record(context,"bitrate_adjustment",error)}
    }
    private fun sampleNetwork(current:String?){
        val peer=pc ?: return
        if(current==null||id!=current)return
        try { peer.getStats { report -> scope.launch {
            if(id!=current||pc!==peer)return@launch
            try {
                val rows=report.statsMap.values.filter { it.type=="remote-inbound-rtp"&&(it.members["kind"]=="audio"||it.members["mediaType"]=="audio") }
                val loss=rows.mapNotNull { (it.members["fractionLost"] as? Number)?.toDouble() }.maxOrNull() ?: 0.0
                val rtt=rows.mapNotNull { (it.members["roundTripTime"] as? Number)?.toDouble() }.maxOrNull() ?: 0.0
                val target=CallAudioPolicy.bitrateFor(loss,rtt)
                if(target==CallAudioPolicy.WEAK_BPS){healthyReports=0;setBitrate(target)}else if(++healthyReports>=3)setBitrate(target)
            }catch(error:Exception){CallDiagnostics.record(context,"network_statistics",error)}
        } } }catch(error:Exception){CallDiagnostics.record(context,"statistics_request",error)}
    }
    private suspend fun description(offer:Boolean,restart:Boolean=false,expected:String?=id):SessionDescription=suspendCancellableCoroutine{cont->
        val peer=pc
        if(expected==null || id!=expected || peer==null){cont.cancel();return@suspendCancellableCoroutine}
        val observer=object:SdpObserver{override fun onCreateSuccess(s:SessionDescription){if(cont.isActive)cont.resumeWith(Result.success(SessionDescription(s.type,CallAudioPolicy.speechSdp(s.description))))};override fun onCreateFailure(s:String){if(cont.isActive)cont.resumeWith(Result.failure(IllegalStateException(s)))};override fun onSetSuccess(){};override fun onSetFailure(s:String){}}
        val constraints=MediaConstraints().apply{if(restart)mandatory.add(MediaConstraints.KeyValuePair("IceRestart","true"))}
        if(offer)peer.createOffer(observer,constraints)else peer.createAnswer(observer,constraints)
    }
    private suspend fun setSdp(s:SessionDescription,local:Boolean,expected:String?=id):Unit=suspendCancellableCoroutine{cont->
        val peer=pc
        if(expected==null || id!=expected || peer==null){cont.cancel();return@suspendCancellableCoroutine}
        val observer=object:SdpObserver{override fun onCreateSuccess(s:SessionDescription){};override fun onCreateFailure(s:String){};override fun onSetSuccess(){if(cont.isActive)cont.resumeWith(Result.success(Unit))};override fun onSetFailure(s:String){if(cont.isActive)cont.resumeWith(Result.failure(IllegalStateException(s)))}};if(local)peer.setLocalDescription(observer,s)else peer.setRemoteDescription(observer,s)}
    private fun queueSignal(kind:String,payload:JSONObject){if(!active||signals.size>=250)return;signals.add(JSONObject().put("action","signal").put("call_id",id).put("kind",kind).put("payload",payload).put("nonce",UUID.randomUUID().toString()))}
    private suspend fun flushSignals(){while(active&&signals.isNotEmpty()){val current=id;val body=signals.first();try{CallApi.request(context!!,body);if(id!=current)return;if(signals.firstOrNull()===body)signals.removeAt(0)}catch(e:CancellationException){throw e}catch(e:Exception){if(id!=current)return;if(e is CallHttpException&&e.status in listOf(401,403,404,409)){cleanup(e.message?:"Call ended");return};delay(2000);return}}}
    private suspend fun poll(){val current=id
        try{
            val j=CallApi.request(context!!,JSONObject().put("action","status").put("call_id",current).put("after",cursor));if(id!=current)return
            call=j.getJSONObject("call");update(call!!);if(!active)return
            val row=call!!
            if(row.optString("state")=="accepted"&&row.optBoolean("outgoing")&&pc!=null){
                val restart=restartRequested&&restartCount<2&&System.currentTimeMillis()-lastRestart>15000&&pc!!.signalingState()==PeerConnection.SignalingState.STABLE
                if(!offered||restart){val offer=description(true,restart,current);setSdp(offer,true,current);queueSignal("offer",JSONObject().put("sdp",offer.description));offered=true;if(restart){lastRestart=System.currentTimeMillis();restartCount++;restartRequested=false}}
            }
            if(pc==null)return
            val items=row.getJSONArray("signals")
            for(i in 0 until items.length()){if(id!=current)return;val s=items.getJSONObject(i);val p=s.getJSONObject("payload")
                when(s.getString("kind")){
                    "offer"->{setSdp(SessionDescription(SessionDescription.Type.OFFER,p.getString("sdp")),false,current);val answer=description(false,expected=current);setSdp(answer,true,current);setBitrate(view.value.bitrate);queueSignal("answer",JSONObject().put("sdp",answer.description))}
                    "answer"->{setSdp(SessionDescription(SessionDescription.Type.ANSWER,p.getString("sdp")),false,current);setBitrate(view.value.bitrate)}
                    "ice"->pendingIce.add(IceCandidate(p.optString("sdpMid"),p.optInt("sdpMLineIndex"),p.getString("candidate")))
                }
                if(pc?.remoteDescription!=null){pendingIce.forEach{pc?.addIceCandidate(it)};pendingIce.clear()};cursor=s.getLong("id")
            }
        }catch(e:CancellationException){throw e}catch(e:Exception){if(id!=current)return;if(e is CallHttpException&&e.status in listOf(401,403,404,409))cleanup(e.message?:"Call ended")else{if(pc?.connectionState()!=PeerConnection.PeerConnectionState.CONNECTED)view.value=view.value.copy(status="Reconnecting…");delay(2000)}}
    }

    fun mute(){
        val next=!view.value.muted
        try {if(track?.setEnabled(!next&&!view.value.audioPaused)==true)view.value=view.value.copy(muted=next)}
        catch(error:Exception){CallDiagnostics.record(context,"mute_control",error);view.value=view.value.copy(notice="Microphone control is temporarily unavailable.")}
    }
    @Suppress("DEPRECATION") fun speaker(){
        val audio=context?.getSystemService(AudioManager::class.java) ?: return
        try {
            val next=!view.value.speaker
            val changed=if(Build.VERSION.SDK_INT>=31){
                val device=audio.availableCommunicationDevices.firstOrNull { it.type==if(next)android.media.AudioDeviceInfo.TYPE_BUILTIN_SPEAKER else android.media.AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                device!=null&&audio.setCommunicationDevice(device)
            }else{audio.isSpeakerphoneOn=next;true}
            if(changed)view.value=view.value.copy(speaker=next)
            else view.value=view.value.copy(notice="That audio output is unavailable on this phone.")
        }catch(error:Exception){CallDiagnostics.record(context,"speaker_control",error);view.value=view.value.copy(notice="Speaker control is temporarily unavailable. Your call stays open.")}
    }
    fun end(action:String="end",message:String="Call ended"){if(message!="Call ended")context?.let { android.widget.Toast.makeText(it,message,android.widget.Toast.LENGTH_LONG).show() };val current=id;val c=context;cleanup(message);if(current!=null&&c!=null)scope.launch{repeat(3){try{CallApi.request(c,JSONObject().put("action",action).put("call_id",current));return@launch}catch(e:Exception){delay(1000)}}}}
    @Suppress("DEPRECATION") private fun cleanup(message:String){
        if(cleaning)return
        cleaning=true
        val target=call?.let { CallReturnTarget(it.optString("service"),it.optLong("booking_id"),returnReference,sessionToken) }
        val current=id;val c=context
        val oldPeer=pc;val oldTrack=track;val oldSource=source;val oldFactory=factory
        val restoreAudio=audioChanged;val request=focusRequest;val mode=oldMode;val speaker=oldSpeaker
        // Invalidate and detach before close/dispose, which can trigger more native callbacks.
        generation++;opening=false;call=null;pc=null;track=null;source=null;factory=null
        audioChanged=false;mediaStarting=false;serviceRequested=false;answerPending=false;focusRequest=null
        ringingDeadline?.cancel();ringingDeadline=null;polling?.cancel();polling=null
        signalJob?.cancel();signalJob=null;statsJob?.cancel();statsJob=null;mediaJob?.cancel();mediaJob=null
        signals.clear();pendingIce.clear()
        view.value=view.value.copy(status=message,starting=false,active=false,canAnswer=false,finished=true)
        if(target!=null)CallReturnNavigation.pending.value=target
        try {
            CallCleanupSequence.run(listOf(
                "ringtone_stop" to {CallRingtone.stop()},
                "invitation_cancel" to {if(current!=null){CallApi.dismissCall(current);if(c!=null)CallApi.stopInvitation(c,current)}},
                "track_stop" to {oldTrack?.setEnabled(false);Unit},
                "peer_release" to {oldPeer?.dispose();Unit},
                "track_release" to {oldTrack?.dispose();Unit},
                "source_release" to {oldSource?.dispose();Unit},
                "factory_release" to {oldFactory?.dispose();Unit},
                "service_stop" to {c?.stopService(Intent(c,InternetCallService::class.java));Unit},
                "audio_device_restore" to {if(c!=null&&restoreAudio){val audio=c.getSystemService(AudioManager::class.java);if(Build.VERSION.SDK_INT>=31)audio.clearCommunicationDevice();audio.isSpeakerphoneOn=speaker};Unit},
                "audio_mode_restore" to {if(c!=null&&restoreAudio)c.getSystemService(AudioManager::class.java).mode=mode;Unit},
                "audio_focus_release" to {if(c!=null&&restoreAudio){val audio=c.getSystemService(AudioManager::class.java);if(Build.VERSION.SDK_INT>=26)request?.let {audio.abandonAudioFocusRequest(it)}else audio.abandonAudioFocus(focusListener)};Unit}
            )) {stage,error -> CallDiagnostics.record(c,stage,error)}
        } finally {cleaning=false}
    }
}
