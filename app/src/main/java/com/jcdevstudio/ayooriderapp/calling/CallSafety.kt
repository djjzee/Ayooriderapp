package com.jcdevstudio.ayooriderapp.calling

import android.content.Context
import android.os.Build
import android.util.Log
import kotlinx.coroutines.*
import java.io.File
import org.webrtc.PeerConnectionFactory
import org.webrtc.audio.JavaAudioDeviceModule

/** No tokens, names, phone numbers, SDP or audio are written to diagnostics. */
internal object CallDiagnostics {
    private val writer=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    fun record(context:Context?,stage:String,error:Throwable) {
        val frames=error.stackTrace.take(6).joinToString("\n") { "  ${it.className}.${it.methodName}:${it.lineNumber}" }
        val row="${System.currentTimeMillis()} SDK=${Build.VERSION.SDK_INT} $stage ${error.javaClass.simpleName}\n$frames\n"
        Log.w("AyooCall",row)
        val app=context?.applicationContext ?: return
        writer.launch { runCatching {
            val file=File(app.filesDir,"ayoo-call-diagnostics.log")
            if(file.length()>32*1024)file.writeText("")
            file.appendText(row)
        } }
    }
}

internal object CallNativeRuntime {
    private var initialized=false
    @Synchronized fun factory(context:Context,onAudioFailure:(String)->Unit):PeerConnectionFactory {
        val app=context.applicationContext
        if(!initialized) {
            PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(app).createInitializationOptions())
            initialized=true
        }
        val audio=JavaAudioDeviceModule.builder(app)
            .setUseStereoInput(false).setUseStereoOutput(false)
            .setAudioRecordErrorCallback(object:JavaAudioDeviceModule.AudioRecordErrorCallback {
                override fun onWebRtcAudioRecordInitError(message:String){onAudioFailure("microphone_init")}
                override fun onWebRtcAudioRecordStartError(code:JavaAudioDeviceModule.AudioRecordStartErrorCode,message:String){onAudioFailure("microphone_start")}
                override fun onWebRtcAudioRecordError(message:String){onAudioFailure("microphone_runtime")}
            })
            .setAudioTrackErrorCallback(object:JavaAudioDeviceModule.AudioTrackErrorCallback {
                override fun onWebRtcAudioTrackInitError(message:String){onAudioFailure("playback_init")}
                override fun onWebRtcAudioTrackStartError(code:JavaAudioDeviceModule.AudioTrackStartErrorCode,message:String){onAudioFailure("playback_start")}
                override fun onWebRtcAudioTrackError(message:String){onAudioFailure("playback_runtime")}
            }).createAudioDeviceModule()
        return try { PeerConnectionFactory.builder().setAudioDeviceModule(audio).createPeerConnectionFactory() }
        finally { audio.release() }
    }
}
