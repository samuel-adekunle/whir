package com.samueladekunle.whir.timer

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import com.samueladekunle.whir.R

internal fun shouldPlayCompletionChime(
    enabled: Boolean,
    audioMode: Int,
    ringerMode: Int,
    interruptionFilter: Int,
): Boolean {
    if (!enabled) return false
    if (ringerMode != AudioManager.RINGER_MODE_NORMAL) return false
    if (interruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return false
    return when (audioMode) {
        AudioManager.MODE_IN_CALL,
        AudioManager.MODE_IN_COMMUNICATION,
        AudioManager.MODE_RINGTONE,
        AudioManager.MODE_CALL_SCREENING,
        AudioManager.MODE_COMMUNICATION_REDIRECT,
        AudioManager.MODE_CALL_REDIRECT -> false
        else -> true
    }
}

class CompletionAudioPlayer(context: Context) {
    private val appContext = context.applicationContext

    /**
     * Plays the soft completion chime on USAGE_NOTIFICATION when allowed by DND, ringer mode, and
     * active call state. Returns true if playback started.
     */
    fun playIfAllowed(enabled: Boolean): Boolean {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val notifManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val mode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val filter =
            notifManager?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        if (!shouldPlayCompletionChime(enabled, mode, ringer, filter)) {
            return false
        }

        return try {
            val afd = appContext.resources.openRawResourceFd(R.raw.completion_chime) ?: return false
            val player = MediaPlayer()
            val attrs =
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            player.setAudioAttributes(attrs)
            afd.use {
                player.setDataSource(it.fileDescriptor, it.startOffset, it.length)
            }
            player.setOnCompletionListener { mp ->
                try {
                    mp.release()
                } catch (_: Throwable) {}
            }
            player.setOnErrorListener { mp, _, _ ->
                try {
                    mp.release()
                } catch (_: Throwable) {}
                true
            }
            player.prepare()
            player.start()
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun isRingerOrDndMuted(): Boolean {
        val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val notifManager =
            appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val filter =
            notifManager?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_ALL
        return ringer != AudioManager.RINGER_MODE_NORMAL ||
            filter != NotificationManager.INTERRUPTION_FILTER_ALL
    }
}
