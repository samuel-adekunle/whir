package com.samueladekunle.whir.physics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusDialMathTest {
    @Test
    fun sixDegreesPerMinuteConversion() {
        assertEquals(60.0, FocusDialMath.minutesToAngleDeg(10), 0.0)
        assertEquals(10, FocusDialMath.angleDegToMinutes(60.0))
        assertEquals(25, FocusDialMath.angleDegToMinutes(150.0))
        assertEquals(1, FocusDialMath.angleDegToMinutes(-30.0))
        assertEquals(60, FocusDialMath.angleDegToMinutes(400.0))
    }

    @Test
    fun clockwiseAddsAndCounterClockwiseSubtractsWithWallHits() {
        val up =
            FocusDialMath.applyAngleDelta(
                currentAngleDeg = 60.0,
                previousMinutes = 10,
                deltaDeg = 12.0,
            )
        assertEquals(12, up.minutes)
        assertEquals(72.0, up.rawAngleDeg, 0.0)
        assertEquals(1, up.events.size)
        assertTrue(up.events[0] is RotorEvent.DetentCrossed)

        val hitMin =
            FocusDialMath.applyAngleDelta(
                currentAngleDeg = 8.0,
                previousMinutes = 1,
                deltaDeg = -10.0,
            )
        assertEquals(1, hitMin.minutes)
        assertEquals(6.0, hitMin.rawAngleDeg, 0.0)
        assertEquals(listOf(RotorEvent.WallHit(atMin = true)), hitMin.events)

        val hitMax =
            FocusDialMath.applyAngleDelta(
                currentAngleDeg = 358.0,
                previousMinutes = 60,
                deltaDeg = 10.0,
            )
        assertEquals(60, hitMax.minutes)
        assertEquals(360.0, hitMax.rawAngleDeg, 0.0)
        assertEquals(listOf(RotorEvent.WallHit(atMin = false)), hitMax.events)
    }

    @Test
    fun magneticStopsMatchSpec() {
        for (m in listOf(5, 10, 15, 25, 45)) {
            assertTrue("Expected $m to be magnetic", FocusDialMath.isMagneticStop(m))
        }
        for (m in listOf(1, 7, 12, 20, 30, 60)) {
            assertFalse("Did not expect $m to be magnetic", FocusDialMath.isMagneticStop(m))
        }
    }

    @Test
    fun steppersSaturateAtBounds() {
        val min = FocusDialMath.applyMinuteDelta(3, -5)
        assertEquals(1, min.minutes)
        assertEquals(listOf(RotorEvent.WallHit(atMin = true)), min.events)

        val max = FocusDialMath.applyMinuteDelta(58, 5)
        assertEquals(60, max.minutes)
        assertEquals(listOf(RotorEvent.WallHit(atMin = false)), max.events)

        val snap = FocusDialMath.applyMinuteDelta(20, 5)
        assertEquals(25, snap.minutes)
        val event = snap.events.single() as RotorEvent.DetentCrossed
        assertTrue(event.isMajor)
    }
}
