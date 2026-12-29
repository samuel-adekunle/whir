package com.samueladekunle.whir.timer

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.samueladekunle.whir.MainActivity
import com.samueladekunle.whir.R
import com.samueladekunle.whir.data.SessionStatus
import com.samueladekunle.whir.data.WhirSession

class TimerNotificationManager(context: Context) {
    private val appContext = context.applicationContext
    private val manager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager

    fun ensureChannels() {
        val nm = manager ?: return
        val ongoing =
            NotificationChannel(
                    CHANNEL_ONGOING,
                    appContext.getString(R.string.notif_channel_ongoing_name),
                    NotificationManager.IMPORTANCE_LOW,
                )
                .apply {
                    description = appContext.getString(R.string.notif_channel_ongoing_desc)
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                }
        val complete =
            NotificationChannel(
                    CHANNEL_COMPLETE,
                    appContext.getString(R.string.notif_channel_complete_name),
                    NotificationManager.IMPORTANCE_HIGH,
                )
                .apply {
                    description = appContext.getString(R.string.notif_channel_complete_desc)
                    // Whir owns both completion outputs (USAGE_ALARM haptic + USAGE_NOTIFICATION
                    // chime).
                    setSound(null, null)
                    enableVibration(false)
                    setShowBadge(true)
                    lockscreenVisibility = Notification.VISIBILITY_PRIVATE
                }
        nm.createNotificationChannel(ongoing)
        nm.createNotificationChannel(complete)
    }

    fun canPostNotifications(): Boolean {
        val nm = manager ?: return false
        if (!nm.areNotificationsEnabled()) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun canPostPromotedNotifications(): Boolean {
        val nm = manager ?: return false
        return Build.VERSION.SDK_INT >= 36 && nm.canPostPromotedNotifications()
    }

    fun buildRunningNotification(session: WhirSession): Notification {
        val contentIntent = mainActivityIntent()
        val pauseAction =
            Notification.Action.Builder(
                    null,
                    appContext.getString(R.string.focus_pause),
                    actionPendingIntent(TimerActionReceiver.ACTION_PAUSE, 2001),
                )
                .build()
        val cancelAction =
            Notification.Action.Builder(
                    null,
                    appContext.getString(R.string.focus_cancel),
                    actionPendingIntent(TimerActionReceiver.ACTION_CANCEL, 2002),
                )
                .build()
        val deleteIntent = actionPendingIntent(TimerActionReceiver.ACTION_DISMISSED, 2006)

        val publicVersion =
            Notification.Builder(appContext, CHANNEL_ONGOING)
                .setSmallIcon(R.drawable.ic_notif_whir)
                .setContentTitle(appContext.getString(R.string.notif_public_running))
                .setOngoing(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(session.endWallClockMs)
                .setShowWhen(true)
                .setCategory(Notification.CATEGORY_STOPWATCH)
                .build()

        val title = session.taskText.ifBlank { appContext.getString(R.string.notif_title_running) }
        val builder =
            Notification.Builder(appContext, CHANNEL_ONGOING)
                .setSmallIcon(R.drawable.ic_notif_whir)
                .setContentTitle(title)
                .setContentIntent(contentIntent)
                .setDeleteIntent(deleteIntent)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(session.endWallClockMs)
                .setShowWhen(true)
                .setCategory(Notification.CATEGORY_STOPWATCH)
                .setVisibility(Notification.VISIBILITY_PRIVATE)
                .setPublicVersion(publicVersion)
                .addAction(pauseAction)
                .addAction(cancelAction)

        if (
            Build.VERSION.SDK_INT >= 36 &&
                Build.VERSION.SDK_INT_FULL >= Build.VERSION_CODES_FULL.BAKLAVA_1 &&
                canPostPromotedNotifications()
        ) {
            builder.setRequestPromotedOngoing(true)
        }
        return builder.build()
    }

    fun buildPausedNotification(session: WhirSession): Notification {
        val remainingText = TimerStateMachine.formatMmSs(session.remainingMs)
        val resumeAction =
            Notification.Action.Builder(
                    null,
                    appContext.getString(R.string.focus_resume),
                    actionPendingIntent(TimerActionReceiver.ACTION_RESUME, 2003),
                )
                .build()
        val cancelAction =
            Notification.Action.Builder(
                    null,
                    appContext.getString(R.string.focus_cancel),
                    actionPendingIntent(TimerActionReceiver.ACTION_CANCEL, 2002),
                )
                .build()

        val publicVersion =
            Notification.Builder(appContext, CHANNEL_ONGOING)
                .setSmallIcon(R.drawable.ic_notif_whir)
                .setContentTitle(appContext.getString(R.string.notif_public_paused, remainingText))
                .setOngoing(true)
                .setUsesChronometer(false)
                .setShowWhen(false)
                .build()

        val title = session.taskText.ifBlank { appContext.getString(R.string.notif_title_paused) }
        return Notification.Builder(appContext, CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_notif_whir)
            .setContentTitle(title)
            .setContentText(appContext.getString(R.string.notif_body_paused, remainingText))
            .setContentIntent(mainActivityIntent())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(false)
            .setShowWhen(false)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .addAction(resumeAction)
            .addAction(cancelAction)
            .build()
    }

    fun buildCompletionNotification(session: WhirSession?): Notification {
        val plusFiveAction =
            Notification.Action.Builder(
                    null,
                    appContext.getString(R.string.focus_plus_five),
                    actionPendingIntent(TimerActionReceiver.ACTION_PLUS_FIVE, 2004),
                )
                .build()
        val doneAction =
            Notification.Action.Builder(
                    null,
                    appContext.getString(R.string.focus_done),
                    actionPendingIntent(TimerActionReceiver.ACTION_DONE, 2005),
                )
                .build()

        val publicVersion =
            Notification.Builder(appContext, CHANNEL_COMPLETE)
                .setSmallIcon(R.drawable.ic_notif_whir)
                .setContentTitle(appContext.getString(R.string.notif_public_complete))
                .setCategory(Notification.CATEGORY_ALARM)
                .setAutoCancel(true)
                .build()

        val title =
            session?.taskText?.takeIf { it.isNotBlank() }
                ?: appContext.getString(R.string.notif_title_complete)
        return Notification.Builder(appContext, CHANNEL_COMPLETE)
            .setSmallIcon(R.drawable.ic_notif_whir)
            .setContentTitle(title)
            .setContentText(appContext.getString(R.string.notif_body_complete))
            .setContentIntent(mainActivityIntent())
            .setCategory(Notification.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .addAction(plusFiveAction)
            .addAction(doneAction)
            .build()
    }

    fun syncForSession(session: WhirSession) {
        when (session.status) {
            SessionStatus.RUNNING -> {
                cancelCompletion()
                notifySafe(ONGOING_NOTIFICATION_ID, buildRunningNotification(session))
            }
            SessionStatus.PAUSED -> {
                cancelCompletion()
                notifySafe(ONGOING_NOTIFICATION_ID, buildPausedNotification(session))
            }
            SessionStatus.COMPLETED -> {
                cancelOngoing()
                notifySafe(COMPLETION_NOTIFICATION_ID, buildCompletionNotification(session))
            }
            SessionStatus.IDLE -> {
                cancelOngoing()
                cancelCompletion()
            }
        }
    }

    fun showCompletion(session: WhirSession) {
        cancelOngoing()
        notifySafe(COMPLETION_NOTIFICATION_ID, buildCompletionNotification(session))
    }

    fun cancelOngoing() {
        try {
            manager?.cancel(ONGOING_NOTIFICATION_ID)
        } catch (_: SecurityException) {}
    }

    fun cancelCompletion() {
        try {
            manager?.cancel(COMPLETION_NOTIFICATION_ID)
        } catch (_: SecurityException) {}
    }

    fun cancelAll() {
        cancelOngoing()
        cancelCompletion()
    }

    private fun notifySafe(id: Int, notification: Notification) {
        if (!canPostNotifications()) return
        try {
            manager?.notify(id, notification)
        } catch (_: SecurityException) {
            // Permission may have been revoked between check and notify.
        }
    }

    private fun mainActivityIntent(): PendingIntent {
        val intent =
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        return PendingIntent.getActivity(
            appContext,
            REQUEST_CODE_OPEN,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent =
            Intent(appContext, TimerActionReceiver::class.java).apply { this.action = action }
        return PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        const val CHANNEL_ONGOING = "whir_timer_ongoing"
        const val CHANNEL_COMPLETE = "whir_timer_complete"
        const val ONGOING_NOTIFICATION_ID = 1001
        const val COMPLETION_NOTIFICATION_ID = 1002
        private const val REQUEST_CODE_OPEN = 2000
    }
}
