package com.samueladekunle.whir.haptics

import com.samueladekunle.whir.data.HapticStrength

enum class HapticCue {
    LIGHT_TICK,
    MAJOR_TICK,
    RATCHET_SNAP,
    CLICK_CAP,
    BEARING_TICK,
    FREEWHEEL_IMPULSE,
    WALL_HIT,
    COMPLETION_SETTLE,
}

enum class PrimitiveKind {
    LOW_TICK,
    TICK,
    CLICK,
    THUD,
    QUICK_FALL,
}

enum class PredefinedKind {
    EFFECT_TICK,
    EFFECT_CLICK,
    EFFECT_HEAVY_CLICK,
}

data class EnvelopePoint(
    val intensity: Float,
    val sharpness: Float,
    val durationMs: Long,
)

sealed interface PlannedHaptic {
    data object None : PlannedHaptic

    data class Primitive(val kind: PrimitiveKind, val scale: Float) : PlannedHaptic

    data class Predefined(val kind: PredefinedKind) : PlannedHaptic

    data class Envelope(val initialSharpness: Float, val points: List<EnvelopePoint>) :
        PlannedHaptic
}

object HapticEffectPlanner {
    // Hard floor matches Pixel 11 Pro VibratorEnvelopeEffectInfo minControlPointDurationMillis=20.
    private const val PWLE_HARD_MIN_CP_MS = 20L
    private const val FAST_RATCHET_FALLBACK_VELOCITY = 0.72f

    fun plan(
        cue: HapticCue,
        caps: HapticCapabilities,
        strength: HapticStrength,
        velocityNorm: Float = 0.7f,
    ): PlannedHaptic {
        if (!caps.hasVibrator || strength == HapticStrength.OFF) return PlannedHaptic.None
        val vel = velocityNorm.coerceIn(0.2f, 1.0f)
        val scaled = (strength.scale * (0.45f + 0.55f * vel)).coerceIn(0.15f, 1.0f)

        if (caps.tier == HapticTier.PREDEFINED_TIER_B) {
            return predefinedFallback(cue)
        }

        if (caps.tier == HapticTier.PWLE_API36) {
            val env = planEnvelope(cue, caps, strength.scale, vel, scaled)
            if (env != null) return env
        }

        return planPrimitiveOrFallback(cue, caps, scaled)
    }

    private fun planEnvelope(
        cue: HapticCue,
        caps: HapticCapabilities,
        baseScale: Float,
        velocityNorm: Float,
        scaled: Float,
    ): PlannedHaptic.Envelope? {
        val raw =
            when (cue) {
                HapticCue.RATCHET_SNAP -> {
                    // Rapid ratchet spins stay crisper on PRIMITIVE_CLICK than 40 ms envelopes.
                    if (velocityNorm >= FAST_RATCHET_FALLBACK_VELOCITY) return null
                    val cp = maxOf(PWLE_HARD_MIN_CP_MS, caps.minControlPointMs)
                    0.88f to
                        listOf(
                            EnvelopePoint(intensity = scaled, sharpness = 0.90f, durationMs = cp),
                            EnvelopePoint(intensity = 0f, sharpness = 0.25f, durationMs = cp),
                        )
                }
                HapticCue.FREEWHEEL_IMPULSE -> {
                    val cp = maxOf(PWLE_HARD_MIN_CP_MS, caps.minControlPointMs)
                    0.35f to
                        listOf(
                            EnvelopePoint(
                                intensity = (baseScale * 0.55f).coerceIn(0.15f, 0.8f),
                                sharpness = 0.65f,
                                durationMs = cp,
                            ),
                            EnvelopePoint(intensity = 0f, sharpness = 0.2f, durationMs = cp + 15L),
                        )
                }
                HapticCue.COMPLETION_SETTLE -> {
                    val cp = maxOf(PWLE_HARD_MIN_CP_MS, caps.minControlPointMs)
                    0.5f to
                        listOf(
                            EnvelopePoint(
                                intensity = baseScale,
                                sharpness = 0.7f,
                                durationMs = 55L,
                            ),
                            EnvelopePoint(
                                intensity = (baseScale * 0.35f).coerceIn(0.1f, 0.6f),
                                sharpness = 0.45f,
                                durationMs = maxOf(cp, 90L),
                            ),
                            EnvelopePoint(
                                intensity = 0f,
                                sharpness = 0.2f,
                                durationMs = maxOf(cp, 140L),
                            ),
                        )
                }
                else -> return null
            }

        val sanitized = sanitizeEnvelope(raw.first, raw.second, caps) ?: return null
        return sanitized
    }

    internal fun sanitizeEnvelope(
        initialSharpness: Float,
        points: List<EnvelopePoint>,
        caps: HapticCapabilities,
    ): PlannedHaptic.Envelope? {
        if (points.isEmpty() || caps.maxEnvelopeSize < 2) return null
        val minCp = maxOf(PWLE_HARD_MIN_CP_MS, caps.minControlPointMs)
        val maxCp = caps.maxControlPointMs
        if (maxCp < minCp) return null

        val maxCount = minOf(points.size, caps.maxEnvelopeSize)
        val clamped = ArrayList<EnvelopePoint>(maxCount)
        var totalMs = 0L
        for (i in 0 until maxCount) {
            val pt = points[i]
            val dur = pt.durationMs.coerceIn(minCp, maxCp)
            if (caps.maxEnvelopeDurationMs > 0 && totalMs + dur > caps.maxEnvelopeDurationMs) {
                break
            }
            val isLastInput = i == maxCount - 1
            clamped.add(
                EnvelopePoint(
                    intensity = if (isLastInput) 0f else pt.intensity.coerceIn(0f, 1f),
                    sharpness = pt.sharpness.coerceIn(0f, 1f),
                    durationMs = dur,
                )
            )
            totalMs += dur
        }
        if (clamped.size < 2) return null
        if (clamped.last().intensity != 0f) {
            clamped[clamped.lastIndex] = clamped.last().copy(intensity = 0f)
        }
        return PlannedHaptic.Envelope(
            initialSharpness = initialSharpness.coerceIn(0f, 1f),
            points = clamped,
        )
    }

    private fun planPrimitiveOrFallback(
        cue: HapticCue,
        caps: HapticCapabilities,
        scaled: Float,
    ): PlannedHaptic {
        return when (cue) {
            HapticCue.LIGHT_TICK,
            HapticCue.BEARING_TICK ->
                when {
                    caps.supportsLowTick ->
                        PlannedHaptic.Primitive(
                            PrimitiveKind.LOW_TICK,
                            (scaled * 0.78f).coerceIn(0.2f, 1.0f),
                        )
                    caps.supportsTick ->
                        PlannedHaptic.Primitive(
                            PrimitiveKind.TICK,
                            (scaled * 0.65f).coerceIn(0.2f, 1.0f),
                        )
                    else -> PlannedHaptic.Predefined(PredefinedKind.EFFECT_TICK)
                }
            HapticCue.MAJOR_TICK ->
                when {
                    caps.supportsTick -> PlannedHaptic.Primitive(PrimitiveKind.TICK, scaled)
                    caps.supportsClick ->
                        PlannedHaptic.Primitive(
                            PrimitiveKind.CLICK,
                            (scaled * 0.8f).coerceIn(0.2f, 1.0f),
                        )
                    else -> PlannedHaptic.Predefined(PredefinedKind.EFFECT_TICK)
                }
            HapticCue.RATCHET_SNAP,
            HapticCue.CLICK_CAP ->
                when {
                    caps.supportsClick -> PlannedHaptic.Primitive(PrimitiveKind.CLICK, scaled)
                    caps.supportsTick -> PlannedHaptic.Primitive(PrimitiveKind.TICK, scaled)
                    else -> PlannedHaptic.Predefined(PredefinedKind.EFFECT_CLICK)
                }
            HapticCue.FREEWHEEL_IMPULSE ->
                when {
                    caps.supportsLowTick -> PlannedHaptic.Primitive(PrimitiveKind.LOW_TICK, scaled)
                    else -> PlannedHaptic.Predefined(PredefinedKind.EFFECT_TICK)
                }
            HapticCue.WALL_HIT ->
                when {
                    caps.supportsThud -> PlannedHaptic.Primitive(PrimitiveKind.THUD, scaled)
                    caps.supportsQuickFall ->
                        PlannedHaptic.Primitive(PrimitiveKind.QUICK_FALL, scaled)
                    caps.supportsClick -> PlannedHaptic.Primitive(PrimitiveKind.CLICK, scaled)
                    else -> PlannedHaptic.Predefined(PredefinedKind.EFFECT_HEAVY_CLICK)
                }
            HapticCue.COMPLETION_SETTLE ->
                when {
                    caps.supportsClick -> PlannedHaptic.Primitive(PrimitiveKind.CLICK, scaled)
                    caps.supportsTick -> PlannedHaptic.Primitive(PrimitiveKind.TICK, scaled)
                    else -> PlannedHaptic.Predefined(PredefinedKind.EFFECT_CLICK)
                }
        }
    }

    private fun predefinedFallback(cue: HapticCue): PlannedHaptic =
        when (cue) {
            HapticCue.WALL_HIT -> PlannedHaptic.Predefined(PredefinedKind.EFFECT_HEAVY_CLICK)
            HapticCue.CLICK_CAP,
            HapticCue.RATCHET_SNAP,
            HapticCue.COMPLETION_SETTLE -> PlannedHaptic.Predefined(PredefinedKind.EFFECT_CLICK)
            else -> PlannedHaptic.Predefined(PredefinedKind.EFFECT_TICK)
        }
}
