package com.samueladekunle.whir.timer

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

class TimerAlarmScheduler(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return manager.canScheduleExactAlarms()
    }

    fun scheduleExpiry(sessionId: Long, endElapsedRealtime: Long) {
        val manager = alarmManager ?: return
        val pi = expiryPendingIntent(sessionId, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        try {
            if (canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    endElapsedRealtime,
                    pi,
                )
            } else {
                // API 31-32 fallback if user revoked SCHEDULE_EXACT_ALARM.
                manager.setAndAllowWhileIdle(
                    AlarmManager.ELAPSED_REALTIME_WAKEUP,
                    endElapsedRealtime,
                    pi,
                )
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                endElapsedRealtime,
                pi,
            )
        }
    }

    fun cancelExpiry() {
        val manager = alarmManager ?: return
        val existing = expiryPendingIntent(0L, PendingIntent.FLAG_NO_CREATE) ?: return
        manager.cancel(existing)
        existing.cancel()
    }

    private fun expiryPendingIntent(sessionId: Long, flag: Int): PendingIntent? {
        val intent =
            Intent(appContext, CompletionService::class.java).apply {
                action = ACTION_TIMER_EXPIRED
                putExtra(EXTRA_SESSION_ID, sessionId)
            }
        return PendingIntent.getForegroundService(
            appContext,
            REQUEST_CODE_EXPIRY,
            intent,
            flag or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val ACTION_TIMER_EXPIRED = "com.samueladekunle.whir.action.TIMER_EXPIRED"
        const val EXTRA_SESSION_ID = "session_id"
        private const val REQUEST_CODE_EXPIRY = 1001
    }
}
