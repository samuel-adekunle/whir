package com.samueladekunle.whir.physics

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.round

data class RotorState(
    val angleDeg: Double = 0.0,
    val omegaDegPerSec: Double = 0.0,
    val isDragging: Boolean = false,
    val activeDetentIndex: Long = 0L,
) {
    val normalizedAngleDeg: Float
        get() = (((angleDeg % 360.0) + 360.0) % 360.0).toFloat()
}

sealed interface RotorEvent {
    data class DetentCrossed(val index: Long, val isMajor: Boolean, val velocityNorm: Float) :
        RotorEvent

    data class BearingTick(val velocityNorm: Float) : RotorEvent

    data class WallHit(val atMin: Boolean) : RotorEvent
}

object RotorPhysicsEngine {
    const val MAX_DT_SECONDS: Double = 0.033
    const val MAX_OMEGA_DEG_PER_SEC: Double = 2400.0
    private const val VELOCITY_NORM_REF: Double = 720.0

    fun isSleeping(state: RotorState, profile: FidgetProfile): Boolean {
        if (state.isDragging) return false
        if (abs(state.omegaDegPerSec) >= profile.stopOmegaDegPerSec) return false
        if (profile.detentCount <= 0) return true
        val nearest = round(state.angleDeg / profile.stepDeg) * profile.stepDeg
        return abs(nearest - state.angleDeg) <= profile.snapEpsilonDeg
    }

    fun brake(state: RotorState): RotorState = state.copy(omegaDegPerSec = 0.0)

    fun startDrag(state: RotorState): RotorState =
        state.copy(omegaDegPerSec = 0.0, isDragging = true)

    fun releaseDrag(state: RotorState, flingOmegaDegPerSec: Double): RotorState =
        state.copy(
            omegaDegPerSec =
                flingOmegaDegPerSec.coerceIn(-MAX_OMEGA_DEG_PER_SEC, MAX_OMEGA_DEG_PER_SEC),
            isDragging = false,
        )

    fun applyDragDelta(
        state: RotorState,
        profile: FidgetProfile,
        deltaDeg: Double,
        instantOmegaDegPerSec: Double,
    ): Pair<RotorState, List<RotorEvent>> {
        if (deltaDeg == 0.0) return state to emptyList()
        val nextAngle = state.angleDeg + deltaDeg
        val velNorm = velocityNorm(instantOmegaDegPerSec)
        val (nextIndex, events) =
            detectCrossings(
                profile = profile,
                currentIndex = state.activeDetentIndex,
                newAngleDeg = nextAngle,
                omegaDegPerSec = instantOmegaDegPerSec,
                velocityNorm = velNorm,
            )
        return state.copy(
            angleDeg = nextAngle,
            omegaDegPerSec = 0.0,
            isDragging = true,
            activeDetentIndex = nextIndex,
        ) to events
    }

    fun step(
        state: RotorState,
        profile: FidgetProfile,
        dtSeconds: Double,
    ): Pair<RotorState, List<RotorEvent>> {
        if (dtSeconds <= 0.0 || state.isDragging) return state to emptyList()
        val dt = dtSeconds.coerceAtMost(MAX_DT_SECONDS)
        if (isSleeping(state, profile)) {
            return state.copy(omegaDegPerSec = 0.0) to emptyList()
        }

        var omega = state.omegaDegPerSec * exp(-profile.dampingPerSec * dt)
        if (profile.detentCount > 0 && profile.detentSpring > 0.0) {
            val nearest = round(state.angleDeg / profile.stepDeg) * profile.stepDeg
            val error = nearest - state.angleDeg
            // Spring pulls the dial cleanly into the detent notch once angular speed falls.
            omega += error * profile.detentSpring * dt
            if (abs(omega) < 120.0) {
                omega *= exp(-profile.dampingPerSec * 1.4 * dt)
            }
        }
        omega = omega.coerceIn(-MAX_OMEGA_DEG_PER_SEC, MAX_OMEGA_DEG_PER_SEC)

        var nextAngle = state.angleDeg + omega * dt
        val eventsVelNorm = velocityNorm(omega)
        val (nextIndex, events) =
            detectCrossings(
                profile = profile,
                currentIndex = state.activeDetentIndex,
                newAngleDeg = nextAngle,
                omegaDegPerSec = omega,
                velocityNorm = eventsVelNorm,
            )

        if (profile.detentCount > 0) {
            val nearest = round(nextAngle / profile.stepDeg) * profile.stepDeg
            val error = nearest - nextAngle
            if (abs(omega) < profile.stopOmegaDegPerSec && abs(error) <= profile.snapEpsilonDeg) {
                nextAngle = nearest
                omega = 0.0
            }
        } else if (abs(omega) < profile.stopOmegaDegPerSec) {
            omega = 0.0
        }

        return state.copy(
            angleDeg = nextAngle,
            omegaDegPerSec = omega,
            activeDetentIndex = nextIndex,
        ) to events
    }

    fun initialIndex(angleDeg: Double, profile: FidgetProfile): Long =
        round(angleDeg / profile.stepDeg).toLong()

    private fun detectCrossings(
        profile: FidgetProfile,
        currentIndex: Long,
        newAngleDeg: Double,
        omegaDegPerSec: Double,
        velocityNorm: Float,
    ): Pair<Long, List<RotorEvent>> {
        val step = profile.stepDeg
        val hysteresis = if (profile.detentCount > 0) profile.hysteresisDeg else 0.0
        var index = currentIndex
        val events = ArrayList<RotorEvent>(2)

        // Advance only once past half-step + hysteresis so resting jitter never double-fires.
        while (newAngleDeg >= (index + 0.5) * step + hysteresis) {
            index++
            emitTick(profile, index, omegaDegPerSec, velocityNorm, events)
        }
        while (newAngleDeg <= (index - 0.5) * step - hysteresis) {
            index--
            emitTick(profile, index, omegaDegPerSec, velocityNorm, events)
        }
        return index to events
    }

    private fun emitTick(
        profile: FidgetProfile,
        index: Long,
        omegaDegPerSec: Double,
        velocityNorm: Float,
        out: MutableList<RotorEvent>,
    ) {
        if (profile.detentCount > 0) {
            val mod = ((index % profile.detentCount) + profile.detentCount) % profile.detentCount
            val isMajor = profile.majorEvery > 0 && (mod % profile.majorEvery == 0L)
            out.add(
                RotorEvent.DetentCrossed(
                    index = index,
                    isMajor = isMajor,
                    velocityNorm = velocityNorm,
                )
            )
        } else if (abs(omegaDegPerSec) >= profile.bearingMinOmegaDegPerSec) {
            out.add(RotorEvent.BearingTick(velocityNorm = velocityNorm))
        }
    }

    private fun velocityNorm(omegaDegPerSec: Double): Float =
        (abs(omegaDegPerSec) / VELOCITY_NORM_REF).toFloat().coerceIn(0.2f, 1.0f)
}
