package com.samueladekunle.whir.physics

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RotorPhysicsTest {
    @Test
    fun dtIsClampedToMaxFrameStep() {
        val start = RotorState(angleDeg = 0.0, omegaDegPerSec = 500.0)
        val (clampedState, clampedEvents) =
            RotorPhysicsEngine.step(start, FidgetProfile.FREEWHEEL, 0.033)
        val (hugeDtState, hugeDtEvents) =
            RotorPhysicsEngine.step(start, FidgetProfile.FREEWHEEL, 2.5)

        assertEquals(clampedState, hugeDtState)
        assertEquals(clampedEvents, hugeDtEvents)
    }

    @Test
    fun nonPositiveDtIsNoOp() {
        val start = RotorState(angleDeg = 12.0, omegaDegPerSec = 300.0)
        val (zeroState, zeroEvents) = RotorPhysicsEngine.step(start, FidgetProfile.CLICK_DIAL, 0.0)
        val (negState, negEvents) = RotorPhysicsEngine.step(start, FidgetProfile.CLICK_DIAL, -0.016)
        assertEquals(start, zeroState)
        assertTrue(zeroEvents.isEmpty())
        assertEquals(start, negState)
        assertTrue(negEvents.isEmpty())
    }

    @Test
    fun clickDialDecaysAndReachesSleep() {
        var state = RotorPhysicsEngine.releaseDrag(RotorState(angleDeg = 0.0), 420.0)
        var ticks = 0
        repeat(600) {
            val (next, events) =
                RotorPhysicsEngine.step(state, FidgetProfile.CLICK_DIAL, 1.0 / 120.0)
            state = next
            ticks += events.count { it is RotorEvent.DetentCrossed }
            if (RotorPhysicsEngine.isSleeping(state, FidgetProfile.CLICK_DIAL)) return@repeat
        }
        assertTrue(
            "Click dial should settle to sleep, omega=${state.omegaDegPerSec}",
            RotorPhysicsEngine.isSleeping(state, FidgetProfile.CLICK_DIAL),
        )
        assertTrue("Expected at least one detent crossed", ticks > 0)
        // Snapped to a 6-degree notch.
        val rem = abs(state.angleDeg % FidgetProfile.CLICK_DIAL.stepDeg)
        assertTrue(rem < 0.01 || abs(rem - FidgetProfile.CLICK_DIAL.stepDeg) < 0.01)
    }

    @Test
    fun heavyRatchetSnapsToThirtyDegreeNotch() {
        var state = RotorPhysicsEngine.releaseDrag(RotorState(angleDeg = 11.0), 220.0)
        repeat(600) {
            val (next, _) = RotorPhysicsEngine.step(state, FidgetProfile.HEAVY_RATCHET, 1.0 / 120.0)
            state = next
            if (RotorPhysicsEngine.isSleeping(state, FidgetProfile.HEAVY_RATCHET)) return@repeat
        }
        assertTrue(RotorPhysicsEngine.isSleeping(state, FidgetProfile.HEAVY_RATCHET))
        val rem = abs(state.angleDeg % 30.0)
        assertTrue(
            "Expected notch multiple of 30, got ${state.angleDeg}",
            rem < 0.01 || abs(rem - 30.0) < 0.01,
        )
    }

    @Test
    fun freewheelCoastsLongerAndEmitsBearingTicksThatTaperOff() {
        var state = RotorPhysicsEngine.releaseDrag(RotorState(), 600.0)
        var highSpeedTicks = 0
        var lowSpeedTicks = 0
        for (i in 0 until 1200) {
            val (next, events) = RotorPhysicsEngine.step(state, FidgetProfile.FREEWHEEL, 1.0 / 60.0)
            val bearingCount = events.count { it is RotorEvent.BearingTick }
            if (abs(state.omegaDegPerSec) >= FidgetProfile.FREEWHEEL.bearingMinOmegaDegPerSec) {
                highSpeedTicks += bearingCount
            } else {
                lowSpeedTicks += bearingCount
            }
            state = next
        }
        assertTrue("Expected bearing ticks while spinning fast", highSpeedTicks > 5)
        assertEquals("No bearing ticks below threshold", 0, lowSpeedTicks)
        assertTrue(RotorPhysicsEngine.isSleeping(state, FidgetProfile.FREEWHEEL))
    }

    @Test
    fun hysteresisPreventsBoundaryJitterDoubleFire() {
        var state = RotorState(angleDeg = 0.0, isDragging = true, activeDetentIndex = 0L)
        // Half step is 3.0 deg; hysteresis is 1.5 deg => crosses forward at 4.5 deg.
        val (s1, e1) = RotorPhysicsEngine.applyDragDelta(state, FidgetProfile.CLICK_DIAL, 4.0, 40.0)
        assertEquals(0L, s1.activeDetentIndex)
        assertTrue(e1.isEmpty())

        val (s2, e2) = RotorPhysicsEngine.applyDragDelta(s1, FidgetProfile.CLICK_DIAL, 1.0, 40.0)
        assertEquals(1L, s2.activeDetentIndex)
        assertEquals(1, e2.size)

        // Small backward tremor across 4.5->3.0 must NOT snap back to index 0 (needs <= 1.5 deg).
        val (s3, e3) = RotorPhysicsEngine.applyDragDelta(s2, FidgetProfile.CLICK_DIAL, -2.0, -30.0)
        assertEquals(1L, s3.activeDetentIndex)
        assertTrue(e3.isEmpty())

        // Larger backward move past 1.5 deg fires reversal cleanly.
        val (s4, e4) = RotorPhysicsEngine.applyDragDelta(s3, FidgetProfile.CLICK_DIAL, -2.0, -30.0)
        assertEquals(0L, s4.activeDetentIndex)
        assertEquals(1, e4.size)
    }

    @Test
    fun brakeZeroesVelocityImmediately() {
        val spinning = RotorState(angleDeg = 45.0, omegaDegPerSec = 900.0)
        val braked = RotorPhysicsEngine.brake(spinning)
        assertEquals(0.0, braked.omegaDegPerSec, 0.0)
        assertEquals(45.0, braked.angleDeg, 0.0)
        assertFalse(RotorPhysicsEngine.isSleeping(spinning, FidgetProfile.FREEWHEEL))
        assertTrue(RotorPhysicsEngine.isSleeping(braked, FidgetProfile.FREEWHEEL))
    }
}
