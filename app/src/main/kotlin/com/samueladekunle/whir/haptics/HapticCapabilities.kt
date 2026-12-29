package com.samueladekunle.whir.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

enum class HapticTier {
    PWLE_API36,
    PRIMITIVES_TIER_A,
    PREDEFINED_TIER_B,
    UNAVAILABLE,
}

data class HapticCapabilities(
    val hasVibrator: Boolean = false,
    val hasAmplitudeControl: Boolean = false,
    val supportsLowTick: Boolean = false,
    val supportsTick: Boolean = false,
    val supportsClick: Boolean = false,
    val supportsThud: Boolean = false,
    val supportsQuickFall: Boolean = false,
    val supportsEnvelopeEffects: Boolean = false,
    val minControlPointMs: Long = 20L,
    val maxControlPointMs: Long = 1000L,
    val maxEnvelopeSize: Int = 0,
    val maxEnvelopeDurationMs: Long = 0L,
) {
    val tier: HapticTier
        get() =
            when {
                !hasVibrator -> HapticTier.UNAVAILABLE
                supportsEnvelopeEffects &&
                    maxEnvelopeSize >= 2 &&
                    maxControlPointMs >= minControlPointMs -> HapticTier.PWLE_API36
                hasAmplitudeControl && (supportsLowTick || supportsTick || supportsClick) ->
                    HapticTier.PRIMITIVES_TIER_A
                else -> HapticTier.PREDEFINED_TIER_B
            }

    val isLowTierErm: Boolean
        get() = tier == HapticTier.PREDEFINED_TIER_B

    companion object {
        fun query(context: Context): HapticCapabilities = runCatching {
            val manager =
                context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            val vibrator = manager?.defaultVibrator ?: return HapticCapabilities()
            fromVibrator(vibrator)
        }
            .getOrDefault(HapticCapabilities())

        private fun fromVibrator(vibrator: Vibrator): HapticCapabilities {
            if (!vibrator.hasVibrator()) return HapticCapabilities(hasVibrator = false)
            val supported =
                try {
                    vibrator.arePrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                        VibrationEffect.Composition.PRIMITIVE_TICK,
                        VibrationEffect.Composition.PRIMITIVE_CLICK,
                        VibrationEffect.Composition.PRIMITIVE_THUD,
                        VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
                    )
                } catch (_: Throwable) {
                    BooleanArray(5)
                }

            var envSupported = false
            var minCpMs = 20L
            var maxCpMs = 1000L
            var maxSize = 0
            var maxDurMs = 0L
            if (Build.VERSION.SDK_INT >= 36) {
                try {
                    if (vibrator.areEnvelopeEffectsSupported()) {
                        val info = vibrator.envelopeEffectInfo
                        val rawMaxSize = info.maxSize
                        val rawMinCp = info.minControlPointDurationMillis.coerceAtLeast(20L)
                        val rawMaxCp = info.maxControlPointDurationMillis
                        val rawMaxDur = info.maxDurationMillis
                        if (rawMaxSize >= 2 && rawMaxCp >= rawMinCp && rawMaxDur >= rawMinCp * 2) {
                            envSupported = true
                            minCpMs = rawMinCp
                            maxCpMs = rawMaxCp
                            maxSize = rawMaxSize
                            maxDurMs = rawMaxDur
                        }
                    }
                } catch (_: Throwable) {
                    envSupported = false
                }
            }

            return HapticCapabilities(
                hasVibrator = true,
                hasAmplitudeControl = vibrator.hasAmplitudeControl(),
                supportsLowTick = supported.getOrElse(0) { false },
                supportsTick = supported.getOrElse(1) { false },
                supportsClick = supported.getOrElse(2) { false },
                supportsThud = supported.getOrElse(3) { false },
                supportsQuickFall = supported.getOrElse(4) { false },
                supportsEnvelopeEffects = envSupported,
                minControlPointMs = minCpMs,
                maxControlPointMs = maxCpMs,
                maxEnvelopeSize = maxSize,
                maxEnvelopeDurationMs = maxDurMs,
            )
        }
    }
}
