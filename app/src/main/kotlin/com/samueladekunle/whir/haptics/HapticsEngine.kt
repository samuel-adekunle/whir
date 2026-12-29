package com.samueladekunle.whir.haptics

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.provider.Settings
import com.samueladekunle.whir.data.HapticStrength
import com.samueladekunle.whir.physics.HapticRateLimiter

data class HapticSystemStatus(
    val osTouchHapticsDisabled: Boolean = false,
    val batterySaverActive: Boolean = false,
    val allCompletionOutputsMuted: Boolean = false,
)

class HapticsEngine(context: Context) {
    private val appContext = context.applicationContext
    private val vibrator = runCatching {
        (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)
            ?.defaultVibrator
    }
        .getOrNull()
    val capabilities: HapticCapabilities = HapticCapabilities.query(appContext)
    private val rateLimiter = HapticRateLimiter()

    fun systemStatus(strength: HapticStrength, chimeEnabled: Boolean): HapticSystemStatus {
        val touchDisabled = runCatching {
            @Suppress("DEPRECATION")
            Settings.System.getInt(
                appContext.contentResolver,
                Settings.System.HAPTIC_FEEDBACK_ENABLED,
                1,
            ) == 0
        }
            .getOrDefault(false)
        val batterySaver = runCatching {
            (appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager)
                ?.isPowerSaveMode == true
        }
            .getOrDefault(false)
        return HapticSystemStatus(
            osTouchHapticsDisabled = touchDisabled,
            batterySaverActive = batterySaver,
            allCompletionOutputsMuted = strength == HapticStrength.OFF && !chimeEnabled,
        )
    }

    fun play(
        cue: HapticCue,
        strength: HapticStrength,
        velocityNorm: Float = 0.7f,
        bypassRateLimit: Boolean = false,
    ) {
        val currentVibrator = vibrator ?: return
        if (!capabilities.hasVibrator || strength == HapticStrength.OFF) return

        val nowMs = SystemClock.elapsedRealtime()
        if (!bypassRateLimit) {
            val allowed =
                when (cue) {
                    HapticCue.WALL_HIT -> rateLimiter.allowWall(nowMs)
                    HapticCue.CLICK_CAP,
                    HapticCue.COMPLETION_SETTLE,
                    HapticCue.FREEWHEEL_IMPULSE -> true
                    else -> rateLimiter.allowTick(nowMs, isLowTierErm = capabilities.isLowTierErm)
                }
            if (!allowed) return
        }

        val isAlarmUsage = cue == HapticCue.COMPLETION_SETTLE
        val planned = HapticEffectPlanner.plan(cue, capabilities, strength, velocityNorm)
        val effect = toVibrationEffect(planned)
        if (effect != null) {
            val dispatched = runCatching {
                dispatch(currentVibrator, effect, isAlarmUsage)
            }
                .isSuccess
            if (dispatched) return
        }

        // Fall back to Tier A primitive if a PWLE envelope is rejected by the vendor HAL.
        if (planned is PlannedHaptic.Envelope) {
            val fallbackCaps = capabilities.copy(supportsEnvelopeEffects = false)
            val fallbackEffect =
                toVibrationEffect(
                    HapticEffectPlanner.plan(cue, fallbackCaps, strength, velocityNorm)
                )
            if (fallbackEffect != null) {
                try {
                    dispatch(currentVibrator, fallbackEffect, isAlarmUsage)
                } catch (_: Throwable) {
                    // Best-effort tactile feedback; ignore vendor HAL rejections.
                }
            }
        }
    }

    private fun toVibrationEffect(planned: PlannedHaptic): VibrationEffect? =
        when (planned) {
            PlannedHaptic.None -> null
            is PlannedHaptic.Primitive -> {
                val id =
                    when (planned.kind) {
                        PrimitiveKind.LOW_TICK -> VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                        PrimitiveKind.TICK -> VibrationEffect.Composition.PRIMITIVE_TICK
                        PrimitiveKind.CLICK -> VibrationEffect.Composition.PRIMITIVE_CLICK
                        PrimitiveKind.THUD -> VibrationEffect.Composition.PRIMITIVE_THUD
                        PrimitiveKind.QUICK_FALL -> VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
                    }
                VibrationEffect.startComposition().addPrimitive(id, planned.scale).compose()
            }
            is PlannedHaptic.Predefined -> {
                val id =
                    when (planned.kind) {
                        PredefinedKind.EFFECT_TICK -> VibrationEffect.EFFECT_TICK
                        PredefinedKind.EFFECT_CLICK -> VibrationEffect.EFFECT_CLICK
                        PredefinedKind.EFFECT_HEAVY_CLICK -> VibrationEffect.EFFECT_HEAVY_CLICK
                    }
                VibrationEffect.createPredefined(id)
            }
            is PlannedHaptic.Envelope -> {
                if (Build.VERSION.SDK_INT < 36) return null
                runCatching {
                    val builder =
                        VibrationEffect.BasicEnvelopeBuilder()
                            .setInitialSharpness(planned.initialSharpness)
                    for (pt in planned.points) {
                        builder.addControlPoint(pt.intensity, pt.sharpness, pt.durationMs)
                    }
                    builder.build()
                }
                    .getOrNull()
            }
        }

    private fun dispatch(
        vibrator: android.os.Vibrator,
        effect: VibrationEffect,
        isAlarmUsage: Boolean,
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val usage =
                if (isAlarmUsage) VibrationAttributes.USAGE_ALARM
                else VibrationAttributes.USAGE_TOUCH
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(usage))
        } else {
            val audioUsage =
                if (isAlarmUsage) AudioAttributes.USAGE_ALARM
                else AudioAttributes.USAGE_ASSISTANCE_SONIFICATION
            @Suppress("DEPRECATION")
            vibrator.vibrate(
                effect,
                AudioAttributes.Builder().setUsage(audioUsage).build(),
            )
        }
    }
}
