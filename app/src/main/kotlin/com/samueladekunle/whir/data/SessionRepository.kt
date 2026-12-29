package com.samueladekunle.whir.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SessionRepository(private val dataStore: DataStore<Preferences>) {
    val session: Flow<WhirSession> = dataStore.data.map { prefs -> prefs.toWhirSession() }

    suspend fun <R> transition(transform: (WhirSession) -> Pair<WhirSession, R>): R {
        var result: R? = null
        dataStore.edit { mutable ->
            val current = mutable.toWhirSession()
            val (next, out) = transform(current)
            mutable[SessionKeys.SCHEMA_VERSION] = SESSION_SCHEMA_VERSION
            mutable[SessionKeys.SESSION_ID] = next.sessionId
            mutable[SessionKeys.STATUS] = next.status.name
            mutable[SessionKeys.TOTAL_MS] = next.totalMs
            mutable[SessionKeys.REMAINING_MS] = next.remainingMs
            mutable[SessionKeys.END_ELAPSED_REALTIME] = next.endElapsedRealtime
            mutable[SessionKeys.END_WALL_CLOCK_MS] = next.endWallClockMs
            mutable[SessionKeys.BOOT_COUNT] = next.bootCount
            mutable[SessionKeys.TASK_TEXT] = next.taskText.take(MAX_TASK_LENGTH)
            result = out
        }
        @Suppress("UNCHECKED_CAST")
        return result as R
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

    private fun Preferences.toWhirSession(): WhirSession =
        WhirSession(
            schemaVersion = this[SessionKeys.SCHEMA_VERSION] ?: SESSION_SCHEMA_VERSION,
            sessionId = this[SessionKeys.SESSION_ID] ?: 0L,
            status = safeEnum(this[SessionKeys.STATUS], SessionStatus.IDLE),
            totalMs = this[SessionKeys.TOTAL_MS] ?: 0L,
            remainingMs = this[SessionKeys.REMAINING_MS] ?: 0L,
            endElapsedRealtime = this[SessionKeys.END_ELAPSED_REALTIME] ?: 0L,
            endWallClockMs = this[SessionKeys.END_WALL_CLOCK_MS] ?: 0L,
            bootCount = this[SessionKeys.BOOT_COUNT] ?: 0,
            taskText = this[SessionKeys.TASK_TEXT].orEmpty().take(MAX_TASK_LENGTH),
        )
}
