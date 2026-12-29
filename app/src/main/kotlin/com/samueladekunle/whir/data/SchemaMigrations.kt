package com.samueladekunle.whir.data

import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.samueladekunle.whir.physics.FidgetProfile
import com.samueladekunle.whir.physics.FocusDialMath

object SettingsKeys {
    val SCHEMA_VERSION = intPreferencesKey("schema_version")
    val LAST_DURATION_MIN = intPreferencesKey("last_duration_min")
    val HAPTIC_STRENGTH = stringPreferencesKey("haptic_strength")
    val DIAL_MICRO_CLICKS = booleanPreferencesKey("dial_micro_clicks_enabled")
    val COMPLETION_CHIME = booleanPreferencesKey("completion_chime_enabled")
    val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    val STILL_MODE = stringPreferencesKey("still_mode")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val PURE_BLACK_AMOLED = booleanPreferencesKey("pure_black_amoled")
    val FIDGET_PROFILE = stringPreferencesKey("fidget_profile")
    val LAST_MODE = stringPreferencesKey("last_mode")
    val NOTIFICATION_PROMPTED = booleanPreferencesKey("notification_prompted")
}

object SessionKeys {
    val SCHEMA_VERSION = intPreferencesKey("schema_version")
    val SESSION_ID = longPreferencesKey("session_id")
    val STATUS = stringPreferencesKey("status")
    val TOTAL_MS = longPreferencesKey("total_ms")
    val REMAINING_MS = longPreferencesKey("remaining_ms")
    val END_ELAPSED_REALTIME = longPreferencesKey("end_elapsed_realtime")
    val END_WALL_CLOCK_MS = longPreferencesKey("end_wall_clock_ms")
    val BOOT_COUNT = intPreferencesKey("boot_count")
    val TASK_TEXT = stringPreferencesKey("task_text")
}

internal inline fun <reified E : Enum<E>> safeEnum(raw: String?, default: E): E =
    if (raw == null) default else enumValues<E>().firstOrNull { it.name == raw } ?: default

fun needsSettingsMigration(prefs: Preferences): Boolean {
    val version = prefs[SettingsKeys.SCHEMA_VERSION] ?: 0
    if (version < SETTINGS_SCHEMA_VERSION) return true
    val dur = prefs[SettingsKeys.LAST_DURATION_MIN]
    if (dur != null && dur !in FocusDialMath.MIN_MINUTES..FocusDialMath.MAX_MINUTES) return true
    return hasInvalidEnum<HapticStrength>(prefs[SettingsKeys.HAPTIC_STRENGTH]) ||
        hasInvalidEnum<StillMode>(prefs[SettingsKeys.STILL_MODE]) ||
        hasInvalidEnum<ThemeMode>(prefs[SettingsKeys.THEME_MODE]) ||
        hasInvalidEnum<FidgetProfile>(prefs[SettingsKeys.FIDGET_PROFILE]) ||
        hasInvalidEnum<WhirMode>(prefs[SettingsKeys.LAST_MODE])
}

fun migrateSettingsPreferences(prefs: Preferences): Preferences {
    val mutable = prefs.toMutablePreferences()
    mutable[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
    val duration = mutable[SettingsKeys.LAST_DURATION_MIN] ?: FocusDialMath.DEFAULT_MINUTES
    mutable[SettingsKeys.LAST_DURATION_MIN] =
        duration.coerceIn(FocusDialMath.MIN_MINUTES, FocusDialMath.MAX_MINUTES)
    mutable[SettingsKeys.HAPTIC_STRENGTH] =
        safeEnum(mutable[SettingsKeys.HAPTIC_STRENGTH], HapticStrength.MEDIUM).name
    mutable[SettingsKeys.STILL_MODE] =
        safeEnum(mutable[SettingsKeys.STILL_MODE], StillMode.AUTO).name
    mutable[SettingsKeys.THEME_MODE] =
        safeEnum(mutable[SettingsKeys.THEME_MODE], ThemeMode.SYSTEM).name
    mutable[SettingsKeys.FIDGET_PROFILE] =
        safeEnum(mutable[SettingsKeys.FIDGET_PROFILE], FidgetProfile.CLICK_DIAL).name
    mutable[SettingsKeys.LAST_MODE] = safeEnum(mutable[SettingsKeys.LAST_MODE], WhirMode.FOCUS).name
    return mutable.toPreferences()
}

fun needsSessionMigration(prefs: Preferences): Boolean {
    val version = prefs[SessionKeys.SCHEMA_VERSION] ?: 0
    if (version < SESSION_SCHEMA_VERSION) return true
    val task = prefs[SessionKeys.TASK_TEXT]
    if (task != null && task.length > MAX_TASK_LENGTH) return true
    return hasInvalidEnum<SessionStatus>(prefs[SessionKeys.STATUS])
}

fun migrateSessionPreferences(prefs: Preferences): Preferences {
    val mutable = prefs.toMutablePreferences()
    mutable[SessionKeys.SCHEMA_VERSION] = SESSION_SCHEMA_VERSION
    mutable[SessionKeys.STATUS] = safeEnum(mutable[SessionKeys.STATUS], SessionStatus.IDLE).name
    val task = mutable[SessionKeys.TASK_TEXT].orEmpty()
    mutable[SessionKeys.TASK_TEXT] = task.take(MAX_TASK_LENGTH)
    return mutable.toPreferences()
}

private inline fun <reified E : Enum<E>> hasInvalidEnum(raw: String?): Boolean =
    raw != null && enumValues<E>().none { it.name == raw }

class SettingsSchemaMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        needsSettingsMigration(currentData)

    override suspend fun migrate(currentData: Preferences): Preferences =
        migrateSettingsPreferences(currentData)

    override suspend fun cleanUp() = Unit
}

class SessionSchemaMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences): Boolean =
        needsSessionMigration(currentData)

    override suspend fun migrate(currentData: Preferences): Preferences =
        migrateSessionPreferences(currentData)

    override suspend fun cleanUp() = Unit
}
