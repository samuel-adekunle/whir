package com.samueladekunle.whir.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.samueladekunle.whir.WhirApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TimerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val controller = (context.applicationContext as WhirApplication).container.timerController
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_PAUSE -> controller.pause()
                    ACTION_RESUME -> controller.resume()
                    ACTION_CANCEL -> controller.cancel()
                    ACTION_PLUS_FIVE -> controller.plusFiveMin()
                    ACTION_DONE -> controller.done()
                    ACTION_DISMISSED -> controller.onNotificationDismissed()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_PAUSE = "com.samueladekunle.whir.action.PAUSE"
        const val ACTION_RESUME = "com.samueladekunle.whir.action.RESUME"
        const val ACTION_CANCEL = "com.samueladekunle.whir.action.CANCEL"
        const val ACTION_PLUS_FIVE = "com.samueladekunle.whir.action.PLUS_FIVE"
        const val ACTION_DONE = "com.samueladekunle.whir.action.DONE"
        const val ACTION_DISMISSED = "com.samueladekunle.whir.action.NOTIF_DISMISSED"
    }
}
