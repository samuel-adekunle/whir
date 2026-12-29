package com.samueladekunle.whir.physics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HapticRateLimiterTest {
    @Test
    fun tierAEnforcesThirtyFiveMsFloor() {
        val limiter = HapticRateLimiter()
        assertTrue(limiter.allowTick(nowMs = 100L, isLowTierErm = false))
        assertFalse(limiter.allowTick(nowMs = 134L, isLowTierErm = false))
        assertTrue(limiter.allowTick(nowMs = 135L, isLowTierErm = false))
    }

    @Test
    fun tierBEnforcesSeventyMsFloor() {
        val limiter = HapticRateLimiter()
        assertTrue(limiter.allowTick(nowMs = 200L, isLowTierErm = true))
        assertFalse(limiter.allowTick(nowMs = 269L, isLowTierErm = true))
        assertTrue(limiter.allowTick(nowMs = 270L, isLowTierErm = true))
    }

    @Test
    fun wallCooldownIsIndependent() {
        val limiter = HapticRateLimiter()
        assertTrue(limiter.allowTick(nowMs = 500L, isLowTierErm = false))
        assertTrue(limiter.allowWall(nowMs = 500L))
        assertFalse(limiter.allowWall(nowMs = 659L))
        assertTrue(limiter.allowWall(nowMs = 660L))
    }
}
