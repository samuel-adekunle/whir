package com.samueladekunle.whir.physics

import kotlin.math.roundToInt

data class FocusDialResult(
    val minutes: Int,
    val rawAngleDeg: Double,
    val events: List<RotorEvent>,
)

object FocusDialMath {
    const val MIN_MINUTES: Int = 1
    const val MAX_MINUTES: Int = 60
    const val DEFAULT_MINUTES: Int = 10
    const val DEG_PER_MINUTE: Double = 6.0

    val MAGNETIC_STOPS: Set<Int> = setOf(5, 10, 15, 25, 45)

    fun minutesToAngleDeg(minutes: Int): Double =
        minutes.coerceIn(MIN_MINUTES, MAX_MINUTES) * DEG_PER_MINUTE

    fun angleDegToMinutes(angleDeg: Double): Int =
        (angleDeg / DEG_PER_MINUTE).roundToInt().coerceIn(MIN_MINUTES, MAX_MINUTES)

    fun isMagneticStop(minutes: Int): Boolean = minutes in MAGNETIC_STOPS

    fun applyAngleDelta(
        currentAngleDeg: Double,
        previousMinutes: Int,
        deltaDeg: Double,
        velocityNorm: Float = 0.55f,
    ): FocusDialResult {
        val minAngle = MIN_MINUTES * DEG_PER_MINUTE
        val maxAngle = MAX_MINUTES * DEG_PER_MINUTE
        val unclamped = currentAngleDeg + deltaDeg
        val clamped = unclamped.coerceIn(minAngle, maxAngle)
        val nextMinutes = angleDegToMinutes(clamped)
        val events = mutableListOf<RotorEvent>()

        if (unclamped < minAngle && currentAngleDeg > minAngle) {
            events.add(RotorEvent.WallHit(atMin = true))
        } else if (unclamped > maxAngle && currentAngleDeg < maxAngle) {
            events.add(RotorEvent.WallHit(atMin = false))
        } else if (unclamped < minAngle && deltaDeg < -0.5) {
            events.add(RotorEvent.WallHit(atMin = true))
        } else if (unclamped > maxAngle && deltaDeg > 0.5) {
            events.add(RotorEvent.WallHit(atMin = false))
        } else if (nextMinutes != previousMinutes) {
            events.add(
                RotorEvent.DetentCrossed(
                    index = nextMinutes.toLong(),
                    isMajor = isMagneticStop(nextMinutes),
                    velocityNorm = velocityNorm.coerceIn(0.2f, 1.0f),
                )
            )
        }

        return FocusDialResult(minutes = nextMinutes, rawAngleDeg = clamped, events = events)
    }

    fun snapToMinute(minutes: Int): Double = minutesToAngleDeg(minutes)

    fun applyMinuteDelta(currentMinutes: Int, deltaMinutes: Int): FocusDialResult {
        val raw = currentMinutes + deltaMinutes
        val clamped = raw.coerceIn(MIN_MINUTES, MAX_MINUTES)
        val events = mutableListOf<RotorEvent>()
        if (raw < MIN_MINUTES) {
            events.add(RotorEvent.WallHit(atMin = true))
        } else if (raw > MAX_MINUTES) {
            events.add(RotorEvent.WallHit(atMin = false))
        } else if (clamped != currentMinutes) {
            events.add(
                RotorEvent.DetentCrossed(
                    index = clamped.toLong(),
                    isMajor = isMagneticStop(clamped),
                    velocityNorm = if (isMagneticStop(clamped)) 0.75f else 0.45f,
                )
            )
        }
        return FocusDialResult(
            minutes = clamped,
            rawAngleDeg = minutesToAngleDeg(clamped),
            events = events,
        )
    }
}
