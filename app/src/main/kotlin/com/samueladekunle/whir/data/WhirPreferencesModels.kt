package com.samueladekunle.whir.data

import com.samueladekunle.whir.physics.FidgetProfile
import com.samueladekunle.whir.physics.FocusDialMath

enum class WhirMode {
    FOCUS,
    FIDGET,
}

enum class HapticStrength(val scale: Float) {
    OFF(0f),
    SOFT(0.45f),
    MEDIUM(0.72f),
    CRISP(1.0f),
}

enum class StillMode {
    AUTO,
    ON,
    OFF,
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class SessionStatus {
    IDLE,
    RUNNING,
    PAUSED,
    COMPLETED,
}

data class WhirSettings(
    val schemaVersion: Int = SETTINGS_SCHEMA_VERSION,
    val lastDurationMin: Int = FocusDialMath.DEFAULT_MINUTES,
    val hapticStrength: HapticStrength = HapticStrength.MEDIUM,
    val dialMicroClicksEnabled: Boolean = false,
    val completionChimeEnabled: Boolean = false,
    val keepScreenOn: Boolean = false,
    val stillMode: StillMode = StillMode.AUTO,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val pureBlackAmoled: Boolean = false,
    val fidgetProfile: FidgetProfile = FidgetProfile.CLICK_DIAL,
    val lastMode: WhirMode = WhirMode.FOCUS,
    val notificationPrompted: Boolean = false,
)

data class WhirSession(
    val schemaVersion: Int = SESSION_SCHEMA_VERSION,
    val sessionId: Long = 0L,
    val status: SessionStatus = SessionStatus.IDLE,
    val totalMs: Long = 0L,
    val remainingMs: Long = 0L,
    val endElapsedRealtime: Long = 0L,
    val endWallClockMs: Long = 0L,
    val bootCount: Int = 0,
    val taskText: String = "",
)

const val MAX_TASK_LENGTH: Int = 80
const val SETTINGS_SCHEMA_VERSION: Int = 1
const val SESSION_SCHEMA_VERSION: Int = 1
