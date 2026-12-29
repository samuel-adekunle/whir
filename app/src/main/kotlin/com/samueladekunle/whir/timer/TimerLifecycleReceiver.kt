package com.samueladekunle.whir.timer

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.samueladekunle.whir.WhirApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TimerLifecycleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reason =
            when (intent.action) {
                Intent.ACTION_BOOT_COMPLETED -> TimerController.REASON_BOOT
                Intent.ACTION_MY_PACKAGE_REPLACED -> TimerController.REASON_PACKAGE_REPLACED
                Intent.ACTION_TIME_CHANGED -> TimerController.REASON_TIME_SET
                AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED ->
                    TimerController.REASON_EXACT_ALARM_CHANGED
                else -> return
            }
        val controller = (context.applicationContext as WhirApplication).container.timerController
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                controller.reconcileSystemState(reason)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
