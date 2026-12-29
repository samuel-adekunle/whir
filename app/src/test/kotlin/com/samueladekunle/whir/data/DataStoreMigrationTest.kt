package com.samueladekunle.whir.data

import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.preferencesOf
import com.samueladekunle.whir.physics.FidgetProfile
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DataStoreMigrationTest {
    @get:Rule val tempFolder = TemporaryFolder()

    @Test
    fun settingsMigrationClampsDurationAndSanitizesEnums() {
        val raw =
            preferencesOf(
                SettingsKeys.LAST_DURATION_MIN to 999,
                SettingsKeys.HAPTIC_STRENGTH to "MEGA_BUZZ",
                SettingsKeys.STILL_MODE to "MAYBE",
                SettingsKeys.THEME_MODE to "NEON",
                SettingsKeys.FIDGET_PROFILE to "WOBBLE",
                SettingsKeys.LAST_MODE to "UNKNOWN",
            )
        assertTrue(needsSettingsMigration(raw))
        val migrated = migrateSettingsPreferences(raw)
        assertEquals(SETTINGS_SCHEMA_VERSION, migrated[SettingsKeys.SCHEMA_VERSION])
        assertEquals(60, migrated[SettingsKeys.LAST_DURATION_MIN])
        assertEquals(HapticStrength.MEDIUM.name, migrated[SettingsKeys.HAPTIC_STRENGTH])
        assertEquals(StillMode.AUTO.name, migrated[SettingsKeys.STILL_MODE])
        assertEquals(ThemeMode.SYSTEM.name, migrated[SettingsKeys.THEME_MODE])
        assertEquals(FidgetProfile.CLICK_DIAL.name, migrated[SettingsKeys.FIDGET_PROFILE])
        assertEquals(WhirMode.FOCUS.name, migrated[SettingsKeys.LAST_MODE])
        assertFalse(needsSettingsMigration(migrated))
    }

    @Test
    fun sessionMigrationTruncatesLongTaskAndSanitizesStatus() {
        val longTask = "a".repeat(120)
        val raw =
            preferencesOf(
                SessionKeys.STATUS to "EXPLODED",
                SessionKeys.TASK_TEXT to longTask,
            )
        assertTrue(needsSessionMigration(raw))
        val migrated = migrateSessionPreferences(raw)
        assertEquals(SESSION_SCHEMA_VERSION, migrated[SessionKeys.SCHEMA_VERSION])
        assertEquals(SessionStatus.IDLE.name, migrated[SessionKeys.STATUS])
        assertEquals(MAX_TASK_LENGTH, migrated[SessionKeys.TASK_TEXT]?.length)
        assertFalse(needsSessionMigration(migrated))
    }

    @Test
    fun repositoriesPersistToSeparateFiles() = runTest {
        val scope = TestScope(UnconfinedTestDispatcher(testScheduler))
        val settingsFile = tempFolder.newFile("settings.preferences_pb")
        val sessionFile = tempFolder.newFile("session.preferences_pb")
        val settingsStore = createSettingsDataStore({ settingsFile }, scope)
        val sessionStore = createSessionDataStore({ sessionFile }, scope)

        // Seed pre-v1 state into both stores directly.
        settingsStore.edit { it[SettingsKeys.LAST_DURATION_MIN] = 25 }
        sessionStore.edit { it[SessionKeys.TASK_TEXT] = "Write report" }

        val settingsRepo = SettingsRepository(settingsStore)
        val sessionRepo = SessionRepository(sessionStore)

        val settings = settingsRepo.settings.first()
        val session = sessionRepo.session.first()

        assertEquals(25, settings.lastDurationMin)
        assertEquals(HapticStrength.MEDIUM, settings.hapticStrength)
        assertEquals("Write report", session.taskText)

        settingsRepo.setFidgetProfile(FidgetProfile.FREEWHEEL)
        sessionRepo.clearTaskText()

        assertEquals(FidgetProfile.FREEWHEEL, settingsRepo.settings.first().fidgetProfile)
        assertEquals("", sessionRepo.session.first().taskText)
        assertTrue(settingsFile.exists())
        assertTrue(sessionFile.exists())
    }
}
