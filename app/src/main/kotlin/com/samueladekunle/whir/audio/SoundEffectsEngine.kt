package com.samueladekunle.whir.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.samueladekunle.whir.R

class SoundEffectsEngine(context: Context) {
    private val appContext = context.applicationContext
    private var pool: SoundPool? = null
    private var clickId: Int = 0
    private var ratchetId: Int = 0
    private var chimeId: Int = 0

    init {
        try {
            val attrs =
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            val created = SoundPool.Builder().setMaxStreams(4).setAudioAttributes(attrs).build()
            clickId = created.load(appContext, R.raw.dial_click, 1)
            ratchetId = created.load(appContext, R.raw.dial_ratchet, 1)
            chimeId = created.load(appContext, R.raw.completion_chime, 1)
            pool = created
        } catch (_: Throwable) {
            pool = null
        }
    }

    fun playClick(enabled: Boolean, velocityNorm: Float) {
        if (!enabled) return
        play(
            clickId,
            volume = (0.25f + 0.55f * velocityNorm).coerceIn(0.15f, 0.85f),
            rate = 0.96f + 0.14f * velocityNorm,
        )
    }

    fun playRatchet(enabled: Boolean, velocityNorm: Float) {
        if (!enabled) return
        play(
            ratchetId,
            volume = (0.35f + 0.55f * velocityNorm).coerceIn(0.25f, 0.92f),
            rate = 0.92f + 0.12f * velocityNorm,
        )
    }

    fun playClickCap(enabled: Boolean) {
        if (!enabled) return
        play(ratchetId, volume = 0.8f, rate = 1.08f)
    }

    fun playChimePreview(enabled: Boolean) {
        if (!enabled) return
        play(chimeId, volume = 0.85f, rate = 1.0f)
    }

    fun release() {
        try {
            pool?.release()
        } catch (_: Throwable) {
            // Audio HAL may already be torn down during process exit.
        }
        pool = null
    }

    private fun play(soundId: Int, volume: Float, rate: Float) {
        val current = pool ?: return
        if (soundId == 0) return
        try {
            current.play(soundId, volume, volume, 1, 0, rate)
        } catch (_: Throwable) {
            // Foreground audio clicks are optional; never crash UI input on audio errors.
        }
    }
}
