package com.jcdevstudio.ayooriderapp.core.notification

import android.content.Context
import android.media.MediaPlayer
import com.jcdevstudio.ayooriderapp.R

/**
 * Mandatory AYOO incoming-booking cue.
 *
 * This intentionally has no preference, mute switch, or custom-audio selector.
 * Android's device-level volume and accessibility controls remain authoritative.
 */
object AyooBookingSound {
    private var activePlayer: MediaPlayer? = null

    @Synchronized
    fun play(context: Context) {
        releaseCurrent()

        val player = MediaPlayer.create(context.applicationContext, R.raw.ayoo_booking)?.apply {
            setOnCompletionListener { completed ->
                synchronized(this@AyooBookingSound) {
                    if (activePlayer === completed) activePlayer = null
                    completed.release()
                }
            }
            setOnErrorListener { failed, _, _ ->
                synchronized(this@AyooBookingSound) {
                    if (activePlayer === failed) activePlayer = null
                    failed.release()
                }
                true
            }
        } ?: throw IllegalStateException("AYOO booking sound could not be loaded.")

        activePlayer = player
        player.start()
    }

    @Synchronized
    private fun releaseCurrent() {
        activePlayer?.runCatching {
            stop()
            release()
        }
        activePlayer = null
    }
}
