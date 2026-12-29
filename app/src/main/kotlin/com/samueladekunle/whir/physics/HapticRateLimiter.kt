package com.samueladekunle.whir.physics

class HapticRateLimiter(
    private val tierAMinIntervalMs: Long = DEFAULT_TIER_A_MS,
    private val tierBMinIntervalMs: Long = DEFAULT_TIER_B_MS,
    private val wallMinIntervalMs: Long = DEFAULT_WALL_MS,
) {
    private var lastTickMs: Long = Long.MIN_VALUE
    private var lastWallMs: Long = Long.MIN_VALUE

    fun allowTick(nowMs: Long, isLowTierErm: Boolean): Boolean {
        val floor = if (isLowTierErm) tierBMinIntervalMs else tierAMinIntervalMs
        if (lastTickMs != Long.MIN_VALUE && nowMs - lastTickMs < floor) {
            return false
        }
        lastTickMs = nowMs
        return true
    }

    fun allowWall(nowMs: Long): Boolean {
        if (lastWallMs != Long.MIN_VALUE && nowMs - lastWallMs < wallMinIntervalMs) {
            return false
        }
        lastWallMs = nowMs
        return true
    }

    fun reset() {
        lastTickMs = Long.MIN_VALUE
        lastWallMs = Long.MIN_VALUE
    }

    companion object {
        const val DEFAULT_TIER_A_MS: Long = 35L
        const val DEFAULT_TIER_B_MS: Long = 70L
        const val DEFAULT_WALL_MS: Long = 160L
    }
}
