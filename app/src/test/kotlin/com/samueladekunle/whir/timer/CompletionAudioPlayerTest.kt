package com.samueladekunle.whir.timer

import android.app.NotificationManager
import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CompletionAudioPlayerTest {
    @Test
    fun chimePlaysOnlyWhenEnabledNormalRingerNoDndNoCall() {
        assertTrue(
            shouldPlayCompletionChime(
                enabled = true,
                audioMode = AudioManager.MODE_NORMAL,
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
            )
        )
        assertFalse(
            shouldPlayCompletionChime(
                enabled = false,
                audioMode = AudioManager.MODE_NORMAL,
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
            )
        )
        assertFalse(
            shouldPlayCompletionChime(
                enabled = true,
                audioMode = AudioManager.MODE_NORMAL,
                ringerMode = AudioManager.RINGER_MODE_VIBRATE,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
            )
        )
        assertFalse(
            shouldPlayCompletionChime(
                enabled = true,
                audioMode = AudioManager.MODE_NORMAL,
                ringerMode = AudioManager.RINGER_MODE_SILENT,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
            )
        )
        assertFalse(
            shouldPlayCompletionChime(
                enabled = true,
                audioMode = AudioManager.MODE_NORMAL,
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_PRIORITY,
            )
        )
        assertFalse(
            shouldPlayCompletionChime(
                enabled = true,
                audioMode = AudioManager.MODE_IN_COMMUNICATION,
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
            )
        )
        assertFalse(
            shouldPlayCompletionChime(
                enabled = true,
                audioMode = AudioManager.MODE_IN_CALL,
                ringerMode = AudioManager.RINGER_MODE_NORMAL,
                interruptionFilter = NotificationManager.INTERRUPTION_FILTER_ALL,
            )
        )
    }
}
