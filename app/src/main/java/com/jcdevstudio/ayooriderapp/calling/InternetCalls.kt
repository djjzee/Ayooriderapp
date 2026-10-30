package com.jcdevstudio.ayooriderapp.calling

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.jcdevstudio.ayooriderapp.BuildConfig
import com.jcdevstudio.ayooriderapp.data.session.RiderSessionManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import org.webrtc.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class CallHttpException(val status:Int,message:String):java.io.IOException(message)

object CallApi {
    private val finishedCalls=java.util.concurrent.ConcurrentHashMap<String,Long>()
    fun dismissCall(id:String) {
        val now=android.os.SystemClock.elapsedRealtime()
        finishedCalls.entries.removeAll { now-it.value>300000 }
        finishedCalls[id]=now
    }
    fun wasFinished(id:String):Boolean = finishedCalls[id]?.let { android.os.SystemClock.elapsedRealtime()-it<300000 } ?: false
    private var notificationContext:Context?=null
    private val invitationErrors=CoroutineExceptionHandler { _,error -> CallDiagnostics.record(notificationContext,"incoming_invitation",error) }
    private val invitationScope=CoroutineScope(SupervisorJob()+Dispatchers.Main+invitationErrors)
    private fun cancelNotification(c:Context,id:Int) {
        try { c.getSystemService(NotificationManager::class.java).cancel(id) }
        catch(error:Exception){CallDiagnostics.record(c,"incoming_notification_cancel",error)}
    }
    private val invitations=mutableMapOf<String,Job>()
    fun stopInvitation(c:Context,id:String) {
        invitations.remove(id)?.cancel()
        cancelNotification(c,id.hashCode())
    }
    private fun monitorInvitation(c:Context,id:String) {
        invitationScope.launch {
            invitations.remove(id)?.cancel()
            invitations[id]=invitationScope.launch {
                try {
                    // Notification sound also has an OS timeout if the process is reclaimed.
                    withTimeout(45000) {
                        while(isActive) {
                            delay(1500)
                            if(CallEngine.id==id)return@withTimeout
                            try {
                                val call=request(c,JSONObject().put("action","status").put("call_id",id)).getJSONObject("call")
                                if(call.optString("state")!="ringing" || call.optBoolean("outgoing"))return@withTimeout
                            } catch(e:CallHttpException) { if(e.status in listOf(401,403,404,409))return@withTimeout }
                            catch(e:CancellationException){throw e}
                            catch(_:Exception){ /* Retry within the original ringing window. */ }
                        }
                    }
                } finally {
                    if(invitations[id]===kotlinx.coroutines.currentCoroutineContext()[Job]) {
                        invitations.remove(id)
                        cancelNotification(c,id.hashCode())
                    }
                }
            }
        }
    }
    fun token(c: Context): String? = RiderSessionManager(c).token
    suspend fun request(c: Context, body: JSONObject,timeoutMs:Int?=null): JSONObject = withContext(Dispatchers.IO) {
        val token = token(c) ?: throw CallHttpException(401,"Please log in again.")
        val h = URL(BuildConfig.API_BASE_URL + "calls/index.php").openConnection() as HttpURLConnection
        try {
            h.requestMethod = "POST"; h.doOutput = true; h.connectTimeout = timeoutMs ?: 10000; h.readTimeout = timeoutMs ?: if(body.optString("action")=="create")40000 else 12000
            h.setRequestProperty("Authorization", "Bearer $token"); h.setRequestProperty("Content-Type", "application/json")
            h.outputStream.use { it.write(body.toString().toByteArray()) }
            val ok = h.responseCode in 200..299
            val j = (if (ok) h.inputStream else h.errorStream).bufferedReader().use { JSONObject(it.readText()) }
            if (!ok || !j.optBoolean("success")) throw CallHttpException(h.responseCode,j.optString("message", "Call request failed."))
            j
        } finally { h.disconnect() }
    }
    fun launch(c: Context, service: String, booking: String) {
        c.startActivity(Intent(c, InternetCallActivity::class.java).putExtra("service", service).putExtra("booking", booking))
    }
    fun intent(c: Context, id: String, decline: Boolean = false) = Intent(c, InternetCallActivity::class.java)
        .putExtra("call_id", id).putExtra("decline", decline).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
    fun notify(c:Context,id:String) {
        val app=c.applicationContext;notificationContext=app
        // Keep FCM delivery bounded; never block the main/UI thread if this entry is reused there.
        try {
            if(Looper.myLooper()==Looper.getMainLooper()) {
                invitationScope.launch { verifyIncoming(app,id) }
            } else runBlocking { withTimeoutOrNull(8000) { verifyIncoming(app,id) } }
        }catch(error:Exception){CallDiagnostics.record(app,"incoming_fcm_delivery",error)}
    }
    private suspend fun verifyIncoming(c:Context,id:String) {
        try {
            val result=request(c,JSONObject().put("action","status").put("call_id",id),5000)
            val call=result.optJSONObject("call") ?: return
            if(call.optString("state")!="ringing" || call.optBoolean("outgoing") || wasFinished(id))return
            withContext(Dispatchers.Main) {
                if(CallEngine.id==id || wasFinished(id))return@withContext
                if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(c,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return@withContext
                postIncoming(c,id,call.optString("peer_name").trim().ifBlank { "AYOO caller" })
            }
        }catch(error:CancellationException){throw error}
        catch(error:Exception){CallDiagnostics.record(c,"incoming_verification",error)}
    }
    private fun postIncoming(c:Context,id:String,name:String) {
        try {
            val nm=c.getSystemService(NotificationManager::class.java)
            val ringtone=android.net.Uri.parse("android.resource://${c.packageName}/${com.jcdevstudio.ayooriderapp.R.raw.ayoo_booking}")
            val attributes=android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_NOTIFICATION_RINGTONE).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build()
            if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(NotificationChannel("ayoo_calls_ringing_v2","AYOO Internet Calls",NotificationManager.IMPORTANCE_HIGH).apply { setSound(ringtone,attributes) })
            fun pending(decline:Boolean)=PendingIntent.getActivity(c,(id+decline).hashCode(),intent(c,id,decline),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            fun builder()=NotificationCompat.Builder(c,"ayoo_calls_ringing_v2")
                .setSmallIcon(com.jcdevstudio.ayooriderapp.R.drawable.ic_call_notification).setSound(ringtone).setOnlyAlertOnce(true)
                .setContentTitle("Incoming AYOO Internet Call").setContentText(name)
                .setCategory(NotificationCompat.CATEGORY_CALL).setPriority(NotificationCompat.PRIORITY_MAX)
                .setContentIntent(pending(false)).setTimeoutAfter(45000).setAutoCancel(true)
            fun post(notification:Notification){notification.flags=notification.flags or Notification.FLAG_INSISTENT;nm.notify(id.hashCode(),notification)}
            val delivered=IncomingCallDelivery.post(
                styled={post(builder().setStyle(NotificationCompat.CallStyle.forIncomingCall(Person.Builder().setName(name).setImportant(true).build(),pending(true),pending(false))).build())},
                basic={post(builder().addAction(com.jcdevstudio.ayooriderapp.R.drawable.ic_call_end,"Decline",pending(true)).addAction(com.jcdevstudio.ayooriderapp.R.drawable.ic_call_answer,"Open call",pending(false)).build())},
                report={stage,error -> CallDiagnostics.record(c,stage,error)}
            )
            if(delivered)monitorInvitation(c,id)
        }catch(error:Exception){CallDiagnostics.record(c,"incoming_notification_setup",error)}
    }
    private fun qaNotice(c:Context,booking:String){
        val nm=c.getSystemService(NotificationManager::class.java)
        if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(NotificationChannel("ayoo_call_qa_v1","Private call QA",NotificationManager.IMPORTANCE_LOW))
        val intent=Intent(c,InternetCallActivity::class.java).putExtra("service","qa").putExtra("booking",booking)
        val pending=PendingIntent.getActivity(c,6202,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n=NotificationCompat.Builder(c,"ayoo_call_qa_v1").setSmallIcon(com.jcdevstudio.ayooriderapp.R.drawable.ic_call_notification).setContentTitle("AYOO Private Call QA").setContentText("Tap to call your QA Customer. No order or payment.").setContentIntent(pending).setOnlyAlertOnce(true).setTimeoutAfter(2*60*60*1000L).build()
        if(Build.VERSION.SDK_INT<33 || ContextCompat.checkSelfPermission(c,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)nm.notify(6202,n)
    }
    fun watch(activity: ComponentActivity) {
        activity.lifecycleScope.launch {
            activity.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (isActive) {
                    if (token(activity) != null && !InternetCallActivity.visible && !CallEngine.active) {
                        try {
                            val result=request(activity,JSONObject().put("action","inbox"))
                            kotlinx.coroutines.currentCoroutineContext().ensureActive()
                            if(activity.isFinishing || activity.isDestroyed || !activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))return@repeatOnLifecycle
                            result.optJSONObject("call")?.let { call ->
                                if(call.optString("state")=="ringing" && !wasFinished(call.getString("id")))activity.startActivity(intent(activity,call.getString("id")))
                            }
                            result.optString("qa_booking").takeIf { it!="null"&&it.isNotBlank() }?.let { qaNotice(activity,it) } ?: cancelNotification(activity,6202)
                        }catch(error:CancellationException){throw error}
                        catch(error:Exception){CallDiagnostics.record(activity,"incoming_foreground_screen",error)}
                    }
                    delay(5000)
                }
            }
        }
    }
}

class InternetCallService:Service() {
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(!CallEngine.active){stopSelf();return START_NOT_STICKY}
        try {
            val nm=getSystemService(NotificationManager::class.java);if(Build.VERSION.SDK_INT>=26)nm.createNotificationChannel(NotificationChannel("ayoo_active_call","Active AYOO Call",NotificationManager.IMPORTANCE_LOW))
            val pending=PendingIntent.getActivity(this,0,CallApi.intent(this,CallEngine.id!!),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val n=NotificationCompat.Builder(this,"ayoo_active_call").setSmallIcon(com.jcdevstudio.ayooriderapp.R.drawable.ic_call_notification).setContentTitle("AYOO Internet Call").setContentText("Tap to return to your call").setContentIntent(pending).setOngoing(true).setCategory(NotificationCompat.CATEGORY_CALL).build()
            if(Build.VERSION.SDK_INT>=29)startForeground(6201,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)else startForeground(6201,n)
            CallEngine.startMedia(this)
        } catch(error:Exception) {
            CallDiagnostics.record(this,"microphone_foreground_service",error)
            CallEngine.end("end","Call could not start. Reopen AYOO and allow microphone access.")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent:Intent?){ /* The foreground call continues until Hang up or system shutdown. */ }
    override fun onDestroy(){if(CallEngine.active)CallEngine.end();super.onDestroy()}
}

class InternetCallActivity:ComponentActivity() {
    companion object { var visible=false }
    private val permission=registerForActivityResult(ActivityResultContracts.RequestPermission()){granted->if(granted)CallEngine.prepareAudio(this)else CallEngine.end(if(CallEngine.view.value.canAnswer)"decline" else "end","Microphone permission is required.")}
    private fun audio(){if(ContextCompat.checkSelfPermission(this,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED)CallEngine.prepareAudio(this)else permission.launch(Manifest.permission.RECORD_AUDIO)}
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);if(Build.VERSION.SDK_INT>=27)setShowWhenLocked(true);CallEngine.open(this,intent)
        setContent{val state by CallEngine.view.collectAsState();val dark=when(getSharedPreferences("ayoo_rider_preferences",MODE_PRIVATE).getString("theme_mode","dark")){"light"->false;"system"->androidx.compose.foundation.isSystemInDarkTheme();else->true};SideEffect{val controller=androidx.core.view.WindowCompat.getInsetsController(window,window.decorView);controller.isAppearanceLightStatusBars=!dark;controller.isAppearanceLightNavigationBars=!dark};LaunchedEffect(state.finished){if(state.finished){if(isTaskRoot)startActivity(Intent(this@InternetCallActivity,com.jcdevstudio.ayooriderapp.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP));finish()}};InternetCallScreen(dark=when(getSharedPreferences("ayoo_rider_preferences",MODE_PRIVATE).getString("theme_mode","dark")){"light"->false;"system"->androidx.compose.foundation.isSystemInDarkTheme();else->true},onAnswer={audio()},onMinimize={finish()});LaunchedEffect(state.active,state.incoming){if(state.active&&!state.incoming)audio()}}
    }
    override fun onNewIntent(next:Intent){
        super.onNewIntent(next);setIntent(next)
        if(next.getBooleanExtra("decline",false)&&CallEngine.id==next.getStringExtra("call_id"))CallEngine.end("decline")
        else if(!CallEngine.active&&!CallEngine.view.value.starting)CallEngine.open(this,next)
    }
    override fun onResume(){super.onResume();visible=true}
    override fun onPause(){visible=false;super.onPause()}
}

@Composable fun InternetCallButton(service:String,booking:String,label:String,enabled:Boolean=true){val context=androidx.compose.ui.platform.LocalContext.current;OutlinedButton(onClick={CallApi.launch(context,service,booking)},enabled=enabled){Text(label)}}
