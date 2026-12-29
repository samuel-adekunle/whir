package com.samueladekunle.whir.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.samueladekunle.whir.physics.FidgetProfile
import com.samueladekunle.whir.physics.FocusDialMath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    val settings: Flow<WhirSettings> =
        dataStore.data.map { prefs ->
            WhirSettings(
                schemaVersion = prefs[SettingsKeys.SCHEMA_VERSION] ?: SETTINGS_SCHEMA_VERSION,
                lastDurationMin =
                    (prefs[SettingsKeys.LAST_DURATION_MIN] ?: FocusDialMath.DEFAULT_MINUTES)
                        .coerceIn(FocusDialMath.MIN_MINUTES, FocusDialMath.MAX_MINUTES),
                hapticStrength =
                    safeEnum(prefs[SettingsKeys.HAPTIC_STRENGTH], HapticStrength.MEDIUM),
                dialMicroClicksEnabled = prefs[SettingsKeys.DIAL_MICRO_CLICKS] ?: false,
                completionChimeEnabled = prefs[SettingsKeys.COMPLETION_CHIME] ?: false,
                keepScreenOn = prefs[SettingsKeys.KEEP_SCREEN_ON] ?: false,
                stillMode = safeEnum(prefs[SettingsKeys.STILL_MODE], StillMode.AUTO),
                themeMode = safeEnum(prefs[SettingsKeys.THEME_MODE], ThemeMode.SYSTEM),
                pureBlackAmoled = prefs[SettingsKeys.PURE_BLACK_AMOLED] ?: false,
                fidgetProfile =
                    safeEnum(prefs[SettingsKeys.FIDGET_PROFILE], FidgetProfile.CLICK_DIAL),
                lastMode = safeEnum(prefs[SettingsKeys.LAST_MODE], WhirMode.FOCUS),
                notificationPrompted = prefs[SettingsKeys.NOTIFICATION_PROMPTED] ?: false,
            )
        }

    suspend fun setLastDurationMin(minutes: Int) {
        val clamped = minutes.coerceIn(FocusDialMath.MIN_MINUTES, FocusDialMath.MAX_MINUTES)
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.LAST_DURATION_MIN] = clamped
        }
    }

    suspend fun setHapticStrength(strength: HapticStrength) {
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.HAPTIC_STRENGTH] = strength.name
        }
    }

    suspend fun setDialMicroClicks(enabled: Boolean) {
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.DIAL_MICRO_CLICKS] = enabled
        }
    }

    suspend fun setCompletionChime(enabled: Boolean) {
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.COMPLETION_CHIME] = enabled
        }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.KEEP_SCREEN_ON] = enabled
        }
    }

    suspend fun setStillMode(mode: StillMode) {
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.STILL_MODE] = mode.name
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.THEME_MODE] = mode.name
        }
    }

    suspend fun setPureBlackAmoled(enabled: Boolean) {
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.PURE_BLACK_AMOLED] = enabled
        }
    }

    suspend fun setFidgetProfile(profile: FidgetProfile) {
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.FIDGET_PROFILE] = profile.name
        }
    }

    suspend fun setLastMode(mode: WhirMode) {
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.LAST_MODE] = mode.name
        }
    }

    suspend fun setNotificationPrompted(prompted: Boolean) {
        dataStore.edit {
            it[SettingsKeys.SCHEMA_VERSION] = SETTINGS_SCHEMA_VERSION
            it[SettingsKeys.NOTIFICATION_PROMPTED] = prompted
        }
    }
}
