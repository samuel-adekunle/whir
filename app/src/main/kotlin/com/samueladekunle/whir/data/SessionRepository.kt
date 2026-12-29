package com.samueladekunle.whir.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SessionRepository(private val dataStore: DataStore<Preferences>) {
    val session: Flow<WhirSession> =
        dataStore.data.map { prefs ->
            WhirSession(
                schemaVersion = prefs[SessionKeys.SCHEMA_VERSION] ?: SESSION_SCHEMA_VERSION,
                sessionId = prefs[SessionKeys.SESSION_ID] ?: 0L,
                status = safeEnum(prefs[SessionKeys.STATUS], SessionStatus.IDLE),
                totalMs = prefs[SessionKeys.TOTAL_MS] ?: 0L,
                remainingMs = prefs[SessionKeys.REMAINING_MS] ?: 0L,
                endElapsedRealtime = prefs[SessionKeys.END_ELAPSED_REALTIME] ?: 0L,
                endWallClockMs = prefs[SessionKeys.END_WALL_CLOCK_MS] ?: 0L,
                bootCount = prefs[SessionKeys.BOOT_COUNT] ?: 0,
                taskText = prefs[SessionKeys.TASK_TEXT].orEmpty().take(MAX_TASK_LENGTH),
            )
        }

    suspend fun setTaskText(text: String) {
        val cleaned = text.replace('\n', ' ').replace('\r', ' ').take(MAX_TASK_LENGTH)
        dataStore.edit {
            it[SessionKeys.SCHEMA_VERSION] = SESSION_SCHEMA_VERSION
            it[SessionKeys.TASK_TEXT] = cleaned
        }
    }

    suspend fun clearTaskText() {
        dataStore.edit {
            it[SessionKeys.SCHEMA_VERSION] = SESSION_SCHEMA_VERSION
            it[SessionKeys.TASK_TEXT] = ""
        }
    }
}
