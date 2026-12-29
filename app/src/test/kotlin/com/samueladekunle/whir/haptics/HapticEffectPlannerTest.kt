package com.samueladekunle.whir.haptics

import com.samueladekunle.whir.data.HapticStrength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticEffectPlannerTest {
    private val pixel11Caps =
        HapticCapabilities(
            hasVibrator = true,
            hasAmplitudeControl = true,
            supportsLowTick = true,
            supportsTick = true,
            supportsClick = true,
            supportsThud = true,
            supportsQuickFall = true,
            supportsEnvelopeEffects = true,
            minControlPointMs = 20L,
            maxControlPointMs = 16_383L,
            maxEnvelopeSize = 128,
            maxEnvelopeDurationMs = 10_000L,
        )

    private val tierACaps =
        pixel11Caps.copy(
            supportsEnvelopeEffects = false,
            supportsLowTick = false,
            supportsThud = false,
        )

    private val ermCaps =
        HapticCapabilities(
            hasVibrator = true,
            hasAmplitudeControl = false,
        )

    @Test
    fun offStrengthReturnsNone() {
        assertEquals(
            PlannedHaptic.None,
            HapticEffectPlanner.plan(HapticCue.CLICK_CAP, pixel11Caps, HapticStrength.OFF),
        )
    }

    @Test
    fun pwleRatchetEnforcesMinDurationAndZeroEndIntensity() {
        val planned =
            HapticEffectPlanner.plan(
                cue = HapticCue.RATCHET_SNAP,
                caps = pixel11Caps,
                strength = HapticStrength.MEDIUM,
                velocityNorm = 0.4f,
            )
        assertTrue(planned is PlannedHaptic.Envelope)
        val env = planned as PlannedHaptic.Envelope
        assertTrue(env.points.size >= 2)
        assertTrue(env.points.all { it.durationMs >= 20L })
        assertEquals(0f, env.points.last().intensity, 0f)
    }

    @Test
    fun fastRatchetFallsBackToCrispClickPrimitive() {
        val planned =
            HapticEffectPlanner.plan(
                cue = HapticCue.RATCHET_SNAP,
                caps = pixel11Caps,
                strength = HapticStrength.CRISP,
                velocityNorm = 0.9f,
            )
        assertTrue(planned is PlannedHaptic.Primitive)
        assertEquals(PrimitiveKind.CLICK, (planned as PlannedHaptic.Primitive).kind)
    }

    @Test
    fun completionSettleAlwaysEndsAtZeroAndRespectsDeviceMaxDuration() {
        val tinyCaps =
            pixel11Caps.copy(
                minControlPointMs = 25L,
                maxEnvelopeDurationMs = 160L,
            )
        val planned =
            HapticEffectPlanner.plan(
                cue = HapticCue.COMPLETION_SETTLE,
                caps = tinyCaps,
                strength = HapticStrength.SOFT,
            )
        val env = planned as PlannedHaptic.Envelope
        assertTrue(env.points.all { it.durationMs >= 25L })
        assertTrue(env.points.sumOf { it.durationMs } <= 160L)
        assertEquals(0f, env.points.last().intensity, 0f)
    }

    @Test
    fun tierAPerPrimitiveFallbackChainsWork() {
        val light = HapticEffectPlanner.plan(HapticCue.LIGHT_TICK, tierACaps, HapticStrength.MEDIUM)
        assertEquals(PrimitiveKind.TICK, (light as PlannedHaptic.Primitive).kind)

        val wall = HapticEffectPlanner.plan(HapticCue.WALL_HIT, tierACaps, HapticStrength.MEDIUM)
        assertEquals(PrimitiveKind.QUICK_FALL, (wall as PlannedHaptic.Primitive).kind)
    }

    @Test
    fun ermTierBUsesPredefinedEffects() {
        assertTrue(ermCaps.isLowTierErm)
        val tick = HapticEffectPlanner.plan(HapticCue.LIGHT_TICK, ermCaps, HapticStrength.MEDIUM)
        assertEquals(PredefinedKind.EFFECT_TICK, (tick as PlannedHaptic.Predefined).kind)

        val wall = HapticEffectPlanner.plan(HapticCue.WALL_HIT, ermCaps, HapticStrength.MEDIUM)
        assertEquals(PredefinedKind.EFFECT_HEAVY_CLICK, (wall as PlannedHaptic.Predefined).kind)
    }
}
