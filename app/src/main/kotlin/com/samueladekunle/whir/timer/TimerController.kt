package com.samueladekunle.whir.timer

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import com.samueladekunle.whir.data.SessionRepository
import com.samueladekunle.whir.data.SessionStatus
import com.samueladekunle.whir.data.SettingsRepository
import com.samueladekunle.whir.data.WhirSession
import com.samueladekunle.whir.haptics.HapticCue
import com.samueladekunle.whir.haptics.HapticsEngine
import kotlinx.coroutines.flow.first

data class CompletionOutcome(
    val transitioned: Boolean,
    val session: WhirSession,
    val chimeStarted: Boolean,
)

class TimerController(
    context: Context,
    private val settingsRepository: SettingsRepository,
    private val sessionRepository: SessionRepository,
    private val hapticsEngine: HapticsEngine,
    val alarmScheduler: TimerAlarmScheduler,
    val notificationManager: TimerNotificationManager,
    val audioPlayer: CompletionAudioPlayer,
) {
    private val appContext = context.applicationContext

    suspend fun start(durationMin: Int) {
        notificationManager.ensureChannels()
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val boot = currentBootCount()
        val next = sessionRepository.transition { current ->
            val started = TimerStateMachine.start(current, durationMin, nowElapsed, nowWall, boot)
            started to started
        }
        settingsRepository.setLastDurationMin(durationMin)
        alarmScheduler.scheduleExpiry(next.sessionId, next.endElapsedRealtime)
        notificationManager.syncForSession(next)
    }

    suspend fun pause() {
        val nowElapsed = SystemClock.elapsedRealtime()
        val next = sessionRepository.transition { current ->
            val paused = TimerStateMachine.pause(current, nowElapsed)
            paused to paused
        }
        alarmScheduler.cancelExpiry()
        if (next.status == SessionStatus.COMPLETED) {
            triggerFeedback(next)
        } else {
            notificationManager.syncForSession(next)
        }
    }

    suspend fun resume() {
        notificationManager.ensureChannels()
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val boot = currentBootCount()
        val next = sessionRepository.transition { current ->
            val resumed = TimerStateMachine.resume(current, nowElapsed, nowWall, boot)
            resumed to resumed
        }
        if (next.status == SessionStatus.RUNNING) {
            alarmScheduler.scheduleExpiry(next.sessionId, next.endElapsedRealtime)
            notificationManager.syncForSession(next)
        }
    }

    suspend fun cancel() {
        val next = sessionRepository.transition { current ->
            val cancelled = TimerStateMachine.cancel(current)
            cancelled to cancelled
        }
        alarmScheduler.cancelExpiry()
        notificationManager.syncForSession(next)
    }

    suspend fun plusFiveMin() {
        notificationManager.ensureChannels()
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val boot = currentBootCount()
        val next = sessionRepository.transition { current ->
            val started = TimerStateMachine.plusFiveMin(current, nowElapsed, nowWall, boot)
            started to started
        }
        alarmScheduler.scheduleExpiry(next.sessionId, next.endElapsedRealtime)
        notificationManager.syncForSession(next)
    }

    suspend fun done() {
        val next = sessionRepository.transition { current ->
            val finished = TimerStateMachine.done(current)
            finished to finished
        }
        alarmScheduler.cancelExpiry()
        notificationManager.syncForSession(next)
    }

    /**
     * Atomically transitions RUNNING -> COMPLETED only if [expectedSessionId] matches. Ensures
     * foreground tick and background alarm can never double-fire completion outputs.
     */
    suspend fun handleExpiry(
        expectedSessionId: Long,
        postNotification: Boolean,
    ): CompletionOutcome {
        val (next, transitioned) =
            sessionRepository.transition { current ->
                val pair = TimerStateMachine.completeIfMatches(current, expectedSessionId)
                pair.first to pair
            }
        if (!transitioned) {
            return CompletionOutcome(
                transitioned = false,
                session = next,
                chimeStarted = false,
            )
        }
        alarmScheduler.cancelExpiry()
        notificationManager.cancelOngoing()
        if (postNotification) {
            notificationManager.showCompletion(next)
        }
        val chimeStarted = triggerFeedback(next)
        return CompletionOutcome(transitioned = true, session = next, chimeStarted = chimeStarted)
    }

    suspend fun onNotificationDismissed() {
        // User swiped the ongoing notification; keep alarm running silently until expiry.
        val current = sessionRepository.session.first()
        if (current.status != SessionStatus.RUNNING) {
            notificationManager.cancelOngoing()
        }
    }

    suspend fun refreshNotification() {
        notificationManager.ensureChannels()
        val current = sessionRepository.session.first()
        notificationManager.syncForSession(current)
    }

    suspend fun reconcileSystemState(reason: String) {
        notificationManager.ensureChannels()
        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()
        val boot = currentBootCount()
        val result = sessionRepository.transition { current ->
            val reconciled = TimerStateMachine.reconcile(current, nowElapsed, nowWall, boot)
            reconciled.session to reconciled
        }
        when (result.action) {
            ReconcileAction.NONE -> {
                if (reason == REASON_PACKAGE_REPLACED || reason == REASON_BOOT) {
                    if (result.session.status == SessionStatus.PAUSED) {
                        notificationManager.syncForSession(result.session)
                    }
                }
            }
            ReconcileAction.RESCHEDULE_ALARM_AND_NOTIFICATION -> {
                alarmScheduler.scheduleExpiry(
                    result.session.sessionId,
                    result.session.endElapsedRealtime,
                )
                notificationManager.syncForSession(result.session)
            }
            ReconcileAction.TRIGGER_COMPLETION -> {
                handleExpiry(result.session.sessionId, postNotification = true)
            }
            ReconcileAction.SETTLED_SILENTLY_COMPLETED -> {
                // Timers expiring across reboot/power-off settle silently on first unlock.
                alarmScheduler.cancelExpiry()
                notificationManager.cancelOngoing()
            }
        }
    }

    private suspend fun triggerFeedback(
        @Suppress("UNUSED_PARAMETER") session: WhirSession
    ): Boolean {
        val settings = settingsRepository.settings.first()
        hapticsEngine.play(
            cue = HapticCue.COMPLETION_SETTLE,
            strength = settings.hapticStrength,
            velocityNorm = 1.0f,
            bypassRateLimit = true,
        )
        return audioPlayer.playIfAllowed(settings.completionChimeEnabled)
    }

    fun currentBootCount(): Int =
        try {
            Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, 0)
        } catch (_: Throwable) {
            0
        }

    companion object {
        const val REASON_APP_RESUME = "app_resume"
        const val REASON_BOOT = "boot_completed"
        const val REASON_PACKAGE_REPLACED = "package_replaced"
        const val REASON_TIME_SET = "time_set"
        const val REASON_EXACT_ALARM_CHANGED = "exact_alarm_changed"
    }
}
