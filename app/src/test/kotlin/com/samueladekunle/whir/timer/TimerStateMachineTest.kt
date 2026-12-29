package com.samueladekunle.whir.timer

import com.samueladekunle.whir.data.SessionStatus
import com.samueladekunle.whir.data.WhirSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimerStateMachineTest {
    @Test
    fun fullLifecyclePreservesTaskTextAndIncrementsSessionId() {
        val base = WhirSession(taskText = "Draft RFC")
        val started =
            TimerStateMachine.start(
                session = base,
                durationMin = 10,
                nowElapsedMs = 1_000L,
                nowWallMs = 100_000L,
                bootCount = 7,
            )
        assertEquals(SessionStatus.RUNNING, started.status)
        assertEquals(1L, started.sessionId)
        assertEquals(600_000L, started.totalMs)
        assertEquals(601_000L, started.endElapsedRealtime)
        assertEquals(700_000L, started.endWallClockMs)
        assertEquals("Draft RFC", started.taskText)

        val paused = TimerStateMachine.pause(started, nowElapsedMs = 151_000L)
        assertEquals(SessionStatus.PAUSED, paused.status)
        assertEquals(450_000L, paused.remainingMs)
        assertEquals(0L, paused.endElapsedRealtime)

        val resumed =
            TimerStateMachine.resume(
                session = paused,
                nowElapsedMs = 200_000L,
                nowWallMs = 299_000L,
                bootCount = 7,
            )
        assertEquals(SessionStatus.RUNNING, resumed.status)
        assertEquals(2L, resumed.sessionId)
        assertEquals(650_000L, resumed.endElapsedRealtime)

        val (staleDone, staleChanged) =
            TimerStateMachine.completeIfMatches(resumed, expectedSessionId = 1L)
        assertFalse(staleChanged)
        assertEquals(SessionStatus.RUNNING, staleDone.status)

        val (completed, didComplete) =
            TimerStateMachine.completeIfMatches(resumed, expectedSessionId = 2L)
        assertTrue(didComplete)
        assertEquals(SessionStatus.COMPLETED, completed.status)

        val (_, secondComplete) =
            TimerStateMachine.completeIfMatches(completed, expectedSessionId = 2L)
        assertFalse(secondComplete)

        val plus5 =
            TimerStateMachine.plusFiveMin(
                session = completed,
                nowElapsedMs = 900_000L,
                nowWallMs = 999_000L,
                bootCount = 7,
            )
        assertEquals(SessionStatus.RUNNING, plus5.status)
        assertEquals(300_000L, plus5.totalMs)
        assertEquals(3L, plus5.sessionId)
        assertEquals("Draft RFC", plus5.taskText)

        val cancelled = TimerStateMachine.cancel(plus5)
        assertEquals(SessionStatus.IDLE, cancelled.status)
        assertEquals("Draft RFC", cancelled.taskText)
    }

    @Test
    fun rebootClampsRemainingToTotalAndSettlesExpiredSilently() {
        val running =
            TimerStateMachine.start(
                session = WhirSession(taskText = "Focus"),
                durationMin = 10,
                nowElapsedMs = 1_000L,
                nowWallMs = 1_000_000L,
                bootCount = 3,
            )

        // Wall clock jumped backwards across reboot: remaining clamps to totalMs (600_000L).
        val backwardsClock =
            TimerStateMachine.reconcile(
                session = running,
                nowElapsedMs = 5_000L,
                nowWallMs = 100_000L,
                currentBootCount = 4,
            )
        assertEquals(ReconcileAction.RESCHEDULE_ALARM_AND_NOTIFICATION, backwardsClock.action)
        assertEquals(600_000L, backwardsClock.session.remainingMs)
        assertEquals(605_000L, backwardsClock.session.endElapsedRealtime)
        assertEquals(4, backwardsClock.session.bootCount)

        // Reboot occurred after wall-clock expiry: settles silently to COMPLETED.
        val expired =
            TimerStateMachine.reconcile(
                session = running,
                nowElapsedMs = 5_000L,
                nowWallMs = 2_000_000L,
                currentBootCount = 4,
            )
        assertEquals(ReconcileAction.SETTLED_SILENTLY_COMPLETED, expired.action)
        assertEquals(SessionStatus.COMPLETED, expired.session.status)
    }

    @Test
    fun sameBootTimeSetTrustsElapsedRealtimeAndReanchorsWallClock() {
        val running =
            TimerStateMachine.start(
                session = WhirSession(),
                durationMin = 10,
                nowElapsedMs = 1_000L,
                nowWallMs = 100_000L,
                bootCount = 5,
            )
        val result =
            TimerStateMachine.reconcile(
                session = running,
                nowElapsedMs = 201_000L, // 400s remaining
                nowWallMs = 9_999_000L, // NTP/timezone jumped forward
                currentBootCount = 5,
            )
        assertEquals(ReconcileAction.RESCHEDULE_ALARM_AND_NOTIFICATION, result.action)
        assertEquals(400_000L, result.session.remainingMs)
        assertEquals(10_399_000L, result.session.endWallClockMs)
        assertEquals(601_000L, result.session.endElapsedRealtime)
    }

    @Test
    fun formatMmSsUsesCeilingWhilePositive() {
        assertEquals("10:00", TimerStateMachine.formatMmSs(600_000L))
        assertEquals("10:00", TimerStateMachine.formatMmSs(599_001L))
        assertEquals("09:59", TimerStateMachine.formatMmSs(599_000L))
        assertEquals("00:01", TimerStateMachine.formatMmSs(1L))
        assertEquals("00:00", TimerStateMachine.formatMmSs(0L))
    }
}
