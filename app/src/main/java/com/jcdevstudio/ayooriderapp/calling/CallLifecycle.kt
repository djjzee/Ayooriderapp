package com.jcdevstudio.ayooriderapp.calling

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import com.jcdevstudio.ayooriderapp.R

/** A one-shot return request; the main app consumes it without creating another Activity. */
data class CallReturnTarget(val service: String, val bookingId: Long, val reference: String?, val token: String?)
object CallReturnNavigation {
    val pending = MutableStateFlow<CallReturnTarget?>(null)
    fun consume(target: CallReturnTarget) { pending.compareAndSet(target, null) }
}

/** Reuses the supplied AYOO recording; Android volume and silent/DND settings still apply. */
internal object CallRingtone {
    private var player: MediaPlayer? = null
    fun start(context: Context, incoming: Boolean) {
        if (!incoming) { stop(); return }
        if (player != null) return
        runCatching {
            val next = MediaPlayer()
            player = next
            next.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(if(incoming) AudioAttributes.USAGE_NOTIFICATION_RINGTONE else AudioAttributes.USAGE_VOICE_COMMUNICATION_SIGNALLING)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            context.resources.openRawResourceFd(R.raw.ayoo_booking).use { file ->
                next.setDataSource(file.fileDescriptor, file.startOffset, file.length)
            }
            next.isLooping = true
            next.setOnErrorListener { failed, _, _ -> if(player === failed) stop(); true }
            next.setOnPreparedListener { ready ->
                if(player===ready)runCatching { ready.start() }.onFailure { stop() }
            }
            next.prepareAsync()
        }.onFailure { CallDiagnostics.record(context,"incoming_ringtone",it);stop() }
    }
    fun stop() {
        val old = player ?: return
        player = null
        runCatching { old.stop() }
        runCatching { old.release() }
    }
}
