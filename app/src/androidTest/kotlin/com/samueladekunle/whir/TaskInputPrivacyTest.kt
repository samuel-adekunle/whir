package com.samueladekunle.whir

import android.app.NotificationManager
import android.content.Context
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.samueladekunle.whir.timer.TimerNotificationManager
import com.samueladekunle.whir.ui.TaskInputField
import com.samueladekunle.whir.ui.theme.WhirTheme
import kotlinx.coroutines.awaitCancellation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskInputPrivacyTest {
    @get:Rule val composeRule = createComposeRule()

    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun taskInputSetsNoPersonalizedLearningFlag() {
        val textState = mutableStateOf("")
        var capturedImeOptions = 0
        var capturedConnection = false

        composeRule.setContent {
            WhirTheme(dynamicColor = false) {
                // Outer interceptor acts as nextHandler for TaskInputField's inner interceptor.
                InterceptPlatformTextInput(
                    interceptor = { request, _ ->
                        val attrs = EditorInfo()
                        request.createInputConnection(attrs)
                        capturedImeOptions = attrs.imeOptions
                        capturedConnection = true
                        awaitCancellation()
                    }
                ) {
                    TaskInputField(
                        taskText = textState.value,
                        onTaskTextChange = { textState.value = it },
                        onClearTask = { textState.value = "" },
                        onDone = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText("Optional task").performClick()
        composeRule.waitUntil(timeoutMillis = 5_000L) { capturedConnection }

        assertTrue("Expected TaskInputField to start a text input session", capturedConnection)
        assertTrue(
            "Expected IME_FLAG_NO_PERSONALIZED_LEARNING in imeOptions=0x${capturedImeOptions.toString(16)}",
            (capturedImeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) != 0,
        )
    }

    @Test
    fun notificationChannelsHaveSilentCompletionContract() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        TimerNotificationManager(context).ensureChannels()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val ongoing = nm.getNotificationChannel(TimerNotificationManager.CHANNEL_ONGOING)
        assertNotNull(ongoing)
        assertEquals(NotificationManager.IMPORTANCE_LOW, ongoing.importance)
        assertNull(ongoing.sound)

        val complete = nm.getNotificationChannel(TimerNotificationManager.CHANNEL_COMPLETE)
        assertNotNull(complete)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, complete.importance)
        // Whir owns completion vibration (USAGE_ALARM) and optional chime (USAGE_NOTIFICATION).
        assertNull(complete.sound)
        assertEquals(false, complete.shouldVibrate())
    }
}
