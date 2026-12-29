package com.samueladekunle.whir.timer

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.samueladekunle.whir.WhirApplication
import com.samueladekunle.whir.data.SessionStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class CompletionService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as WhirApplication).container
        val notifManager = container.notificationManager
        notifManager.ensureChannels()

        val fgsType =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE
            } else {
                0
            }

        // Enter foreground immediately before any async DataStore read so Android never times out
        // start.
        ServiceCompat.startForeground(
            this,
            TimerNotificationManager.COMPLETION_NOTIFICATION_ID,
            notifManager.buildCompletionNotification(null),
            fgsType,
        )
        notifManager.cancelOngoing()

        val expectedSessionId =
            intent?.getLongExtra(TimerAlarmScheduler.EXTRA_SESSION_ID, -1L) ?: -1L
        serviceScope.launch {
            val outcome =
                container.timerController.handleExpiry(
                    expectedSessionId = expectedSessionId,
                    postNotification = true,
                )
            when {
                outcome.transitioned -> {
                    // Keep service briefly alive so completion haptic + chime finish before
                    // detaching.
                    delay(if (outcome.chimeStarted) 750L else 350L)
                    ServiceCompat.stopForeground(
                        this@CompletionService,
                        ServiceCompat.STOP_FOREGROUND_DETACH,
                    )
                    // Re-post outside FGS lifecycle so Android 12+ deferral cannot drop id=1002.
                    notifManager.showCompletion(outcome.session)
                }
                outcome.session.status == SessionStatus.COMPLETED &&
                    outcome.session.sessionId == expectedSessionId -> {
                    // Foreground ticker already transitioned this exact session; preserve id=1002.
                    ServiceCompat.stopForeground(
                        this@CompletionService,
                        ServiceCompat.STOP_FOREGROUND_DETACH,
                    )
                    notifManager.showCompletion(outcome.session)
                }
                else -> {
                    ServiceCompat.stopForeground(
                        this@CompletionService,
                        ServiceCompat.STOP_FOREGROUND_REMOVE,
                    )
                }
            }
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        stopSelf(startId)
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_DETACH)
        stopSelf(startId)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
