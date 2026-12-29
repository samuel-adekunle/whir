package com.samueladekunle.whir.timer

import android.content.res.Resources
import com.samueladekunle.whir.R
import com.samueladekunle.whir.data.SessionStatus
import com.samueladekunle.whir.data.WhirSession
import com.samueladekunle.whir.physics.FocusDialMath

enum class ReconcileAction {
    NONE,
    RESCHEDULE_ALARM_AND_NOTIFICATION,
    TRIGGER_COMPLETION,
    SETTLED_SILENTLY_COMPLETED,
}

data class ReconcileResult(
    val session: WhirSession,
    val action: ReconcileAction,
)

object TimerStateMachine {
    private const val MS_PER_MINUTE = 60_000L
    private const val PLUS_FIVE_MINUTES = 5

    fun start(
        session: WhirSession,
        durationMin: Int,
        nowElapsedMs: Long,
        nowWallMs: Long,
        bootCount: Int,
    ): WhirSession {
        val clampedMin = durationMin.coerceIn(FocusDialMath.MIN_MINUTES, FocusDialMath.MAX_MINUTES)
        val totalMs = clampedMin * MS_PER_MINUTE
        return session.copy(
            sessionId = session.sessionId + 1L,
            status = SessionStatus.RUNNING,
            totalMs = totalMs,
            remainingMs = totalMs,
            endElapsedRealtime = nowElapsedMs + totalMs,
            endWallClockMs = nowWallMs + totalMs,
            bootCount = bootCount,
        )
    }

    fun pause(session: WhirSession, nowElapsedMs: Long): WhirSession {
        if (session.status != SessionStatus.RUNNING) return session
        val rem = remainingMsAt(session, nowElapsedMs)
        return if (rem <= 0L) {
            session.copy(
                status = SessionStatus.COMPLETED,
                remainingMs = 0L,
                endElapsedRealtime = 0L,
                endWallClockMs = 0L,
            )
        } else {
            session.copy(
                status = SessionStatus.PAUSED,
                remainingMs = rem,
                endElapsedRealtime = 0L,
                endWallClockMs = 0L,
            )
        }
    }

    fun resume(
        session: WhirSession,
        nowElapsedMs: Long,
        nowWallMs: Long,
        bootCount: Int,
    ): WhirSession {
        if (session.status != SessionStatus.PAUSED || session.remainingMs <= 0L) return session
        val rem =
            session.remainingMs.coerceAtMost(session.totalMs.coerceAtLeast(session.remainingMs))
        // Incrementing sessionId invalidates any stale alarm from before the pause.
        return session.copy(
            sessionId = session.sessionId + 1L,
            status = SessionStatus.RUNNING,
            remainingMs = rem,
            endElapsedRealtime = nowElapsedMs + rem,
            endWallClockMs = nowWallMs + rem,
            bootCount = bootCount,
        )
    }

    fun cancel(session: WhirSession): WhirSession =
        session.copy(
            sessionId = session.sessionId + 1L,
            status = SessionStatus.IDLE,
            totalMs = 0L,
            remainingMs = 0L,
            endElapsedRealtime = 0L,
            endWallClockMs = 0L,
        )

    fun plusFiveMin(
        session: WhirSession,
        nowElapsedMs: Long,
        nowWallMs: Long,
        bootCount: Int,
    ): WhirSession = start(session, PLUS_FIVE_MINUTES, nowElapsedMs, nowWallMs, bootCount)

    fun done(session: WhirSession): WhirSession =
        if (session.status == SessionStatus.COMPLETED || session.status == SessionStatus.PAUSED) {
            cancel(session)
        } else {
            session
        }

    fun completeIfMatches(
        session: WhirSession,
        expectedSessionId: Long,
    ): Pair<WhirSession, Boolean> {
        if (session.status != SessionStatus.RUNNING || session.sessionId != expectedSessionId) {
            return session to false
        }
        val completed =
            session.copy(
                status = SessionStatus.COMPLETED,
                remainingMs = 0L,
                endElapsedRealtime = 0L,
                endWallClockMs = 0L,
            )
        return completed to true
    }

    fun reconcile(
        session: WhirSession,
        nowElapsedMs: Long,
        nowWallMs: Long,
        currentBootCount: Int,
    ): ReconcileResult {
        if (session.status != SessionStatus.RUNNING) {
            return ReconcileResult(session, ReconcileAction.NONE)
        }

        if (currentBootCount != session.bootCount) {
            val clampedRem = (session.endWallClockMs - nowWallMs).coerceIn(0L, session.totalMs)
            return if (clampedRem <= 0L) {
                ReconcileResult(
                    session =
                        session.copy(
                            status = SessionStatus.COMPLETED,
                            remainingMs = 0L,
                            endElapsedRealtime = 0L,
                            endWallClockMs = 0L,
                            bootCount = currentBootCount,
                        ),
                    action = ReconcileAction.SETTLED_SILENTLY_COMPLETED,
                )
            } else {
                ReconcileResult(
                    session =
                        session.copy(
                            remainingMs = clampedRem,
                            endElapsedRealtime = nowElapsedMs + clampedRem,
                            endWallClockMs = nowWallMs + clampedRem,
                            bootCount = currentBootCount,
                        ),
                    action = ReconcileAction.RESCHEDULE_ALARM_AND_NOTIFICATION,
                )
            }
        }

        val rem = (session.endElapsedRealtime - nowElapsedMs).coerceIn(0L, session.totalMs)
        return if (rem <= 0L) {
            ReconcileResult(session, ReconcileAction.TRIGGER_COMPLETION)
        } else {
            // Re-anchor wall-clock end for the chronometer notification across TIME_SET / NTP
            // jumps.
            ReconcileResult(
                session =
                    session.copy(
                        remainingMs = rem,
                        endWallClockMs = nowWallMs + rem,
                    ),
                action = ReconcileAction.RESCHEDULE_ALARM_AND_NOTIFICATION,
            )
        }
    }

    fun remainingMsAt(session: WhirSession, nowElapsedMs: Long): Long =
        when (session.status) {
            SessionStatus.RUNNING ->
                (session.endElapsedRealtime - nowElapsedMs).coerceIn(0L, session.totalMs)
            SessionStatus.PAUSED -> session.remainingMs.coerceIn(0L, session.totalMs)
            SessionStatus.COMPLETED -> 0L
            SessionStatus.IDLE -> 0L
        }

    fun formatMmSs(remainingMs: Long): String {
        val clamped = remainingMs.coerceAtLeast(0L)
        // Ceiling-to-second while > 0 so 10:00 starts at 10:00 and 00:01 holds the final second.
        val totalSeconds = if (clamped == 0L) 0L else (clamped + 999L) / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%02d:%02d".format(minutes, seconds)
    }

    fun formatSpokenDuration(resources: Resources, remainingMs: Long): String {
        val clamped = remainingMs.coerceAtLeast(0L)
        val totalSeconds = if (clamped == 0L) 0L else (clamped + 999L) / 1000L
        val minutes = (totalSeconds / 60L).toInt()
        val seconds = (totalSeconds % 60L).toInt()
        return when {
            minutes > 0 && seconds > 0 ->
                resources.getString(
                    R.string.duration_minutes_seconds,
                    resources.getQuantityString(R.plurals.duration_minutes, minutes, minutes),
                    resources.getQuantityString(R.plurals.duration_seconds, seconds, seconds),
                )
            minutes > 0 -> resources.getQuantityString(R.plurals.duration_minutes, minutes, minutes)
            else -> resources.getQuantityString(R.plurals.duration_seconds, seconds, seconds)
        }
    }
}
