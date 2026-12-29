package com.samueladekunle.whir.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.samueladekunle.whir.data.HapticStrength
import com.samueladekunle.whir.data.SessionStatus
import com.samueladekunle.whir.data.ThemeMode
import com.samueladekunle.whir.data.WhirMode
import com.samueladekunle.whir.data.WhirSession
import com.samueladekunle.whir.data.WhirSettings
import com.samueladekunle.whir.haptics.HapticSystemStatus
import com.samueladekunle.whir.physics.FidgetProfile
import com.samueladekunle.whir.ui.theme.WhirTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WhirGoldenTest {
    @get:Rule val composeRule = createComposeRule()

    @Composable
    private fun SampleWhir(
        settings: WhirSettings,
        session: WhirSession = WhirSession(),
        displayRemainingMs: Long = 0L,
        focusAngle: Float = 60f,
        runningRotorAngle: Float = 25f,
        fidgetAngle: Float = 0f,
        isDimMode: Boolean = false,
    ) {
        WhirTheme(
            themeMode = settings.themeMode,
            pureBlackAmoled = settings.pureBlackAmoled,
            dynamicColor = false,
        ) {
            WhirScreen(
                settings = settings,
                session = session,
                displayRemainingMs = displayRemainingMs,
                showExactAlarmWarning = false,
                focusAngleDegProvider = { focusAngle },
                runningRotorAngleDegProvider = { runningRotorAngle },
                fidgetAngleDegProvider = { fidgetAngle },
                stillModeActive = false,
                isDimMode = isDimMode,
                onSelectMode = {},
                onSelectProfile = {},
                onTaskTextChange = {},
                onClearTask = {},
                onAllowExactAlarms = {},
                onFocusDragStart = {},
                onFocusDragDelta = { _, _ -> },
                onFocusDragEnd = {},
                onRunningRotorDragStart = {},
                onRunningRotorDragDelta = { _, _ -> },
                onRunningRotorDragEnd = {},
                onFocusSetMinutes = {},
                onFocusStepMinutes = {},
                onFocusCenterClick = {},
                onFocusResume = {},
                onFocusCancel = {},
                onFocusPlusFive = {},
                onFocusDone = {},
                onFidgetDragStart = {},
                onFidgetDragDelta = { _, _ -> },
                onFidgetDragEnd = {},
                onFidgetClickCapPress = {},
                onFidgetAccessibilitySpin = {},
                onOpenDim = {},
                onExitDim = {},
                onOpenSettings = {},
            )
        }
    }

    @Test
    fun focusIdleLight() {
        composeRule.setContent {
            SampleWhir(
                settings = WhirSettings(themeMode = ThemeMode.LIGHT, lastMode = WhirMode.FOCUS),
                session = WhirSession(taskText = "Draft design doc"),
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/focus_idle_light.png")
    }

    @Test
    fun focusIdleDark() {
        composeRule.setContent {
            SampleWhir(
                settings = WhirSettings(themeMode = ThemeMode.DARK, lastMode = WhirMode.FOCUS),
                session = WhirSession(taskText = "Draft design doc"),
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/focus_idle_dark.png")
    }

    @Test
    fun focusRunningDark() {
        composeRule.setContent {
            SampleWhir(
                settings = WhirSettings(themeMode = ThemeMode.DARK, lastMode = WhirMode.FOCUS),
                session =
                    WhirSession(
                        status = SessionStatus.RUNNING,
                        totalMs = 600_000L,
                        remainingMs = 420_000L,
                        taskText = "Draft design doc",
                    ),
                displayRemainingMs = 420_000L,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/focus_running_dark.png")
    }

    @Test
    fun focusPausedDark() {
        composeRule.setContent {
            SampleWhir(
                settings = WhirSettings(themeMode = ThemeMode.DARK, lastMode = WhirMode.FOCUS),
                session =
                    WhirSession(
                        status = SessionStatus.PAUSED,
                        totalMs = 600_000L,
                        remainingMs = 275_000L,
                        taskText = "Draft design doc",
                    ),
                displayRemainingMs = 275_000L,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/focus_paused_dark.png")
    }

    @Test
    fun focusCompletedDark() {
        composeRule.setContent {
            SampleWhir(
                settings = WhirSettings(themeMode = ThemeMode.DARK, lastMode = WhirMode.FOCUS),
                session =
                    WhirSession(
                        status = SessionStatus.COMPLETED,
                        totalMs = 600_000L,
                        remainingMs = 0L,
                        taskText = "Draft design doc",
                    ),
                displayRemainingMs = 0L,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/focus_completed_dark.png")
    }

    @Test
    fun fidgetRunningPillDark() {
        composeRule.setContent {
            SampleWhir(
                settings =
                    WhirSettings(
                        themeMode = ThemeMode.DARK,
                        lastMode = WhirMode.FIDGET,
                        fidgetProfile = FidgetProfile.FREEWHEEL,
                    ),
                session =
                    WhirSession(
                        status = SessionStatus.RUNNING,
                        totalMs = 600_000L,
                        remainingMs = 314_000L,
                    ),
                displayRemainingMs = 314_000L,
                fidgetAngle = 24f,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/fidget_running_pill_dark.png")
    }

    @Test
    fun fidgetClickDark() {
        composeRule.setContent {
            SampleWhir(
                settings =
                    WhirSettings(
                        themeMode = ThemeMode.DARK,
                        lastMode = WhirMode.FIDGET,
                        fidgetProfile = FidgetProfile.CLICK_DIAL,
                    ),
                fidgetAngle = 42f,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/fidget_click_dark.png")
    }

    @Test
    fun fidgetRatchetDark() {
        composeRule.setContent {
            SampleWhir(
                settings =
                    WhirSettings(
                        themeMode = ThemeMode.DARK,
                        lastMode = WhirMode.FIDGET,
                        fidgetProfile = FidgetProfile.HEAVY_RATCHET,
                    ),
                fidgetAngle = 120f,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/fidget_ratchet_dark.png")
    }

    @Test
    fun fidgetFreewheelDark() {
        composeRule.setContent {
            SampleWhir(
                settings =
                    WhirSettings(
                        themeMode = ThemeMode.DARK,
                        lastMode = WhirMode.FIDGET,
                        fidgetProfile = FidgetProfile.FREEWHEEL,
                    ),
                fidgetAngle = 24f,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/fidget_freewheel_dark.png")
    }

    @Test
    fun fidgetDim() {
        composeRule.setContent {
            SampleWhir(
                settings =
                    WhirSettings(
                        themeMode = ThemeMode.DARK,
                        lastMode = WhirMode.FIDGET,
                        fidgetProfile = FidgetProfile.HEAVY_RATCHET,
                    ),
                isDimMode = true,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/fidget_dim.png")
    }

    @Test
    fun fidgetAmoled() {
        composeRule.setContent {
            SampleWhir(
                settings =
                    WhirSettings(
                        themeMode = ThemeMode.DARK,
                        pureBlackAmoled = true,
                        lastMode = WhirMode.FIDGET,
                        fidgetProfile = FidgetProfile.CLICK_DIAL,
                    ),
                fidgetAngle = 30f,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/fidget_amoled.png")
    }

    @Test
    @Config(qualifiers = "w891dp-h411dp-xxhdpi")
    fun fidgetTwoPaneLandscape() {
        composeRule.setContent {
            SampleWhir(
                settings =
                    WhirSettings(
                        themeMode = ThemeMode.DARK,
                        lastMode = WhirMode.FIDGET,
                        fidgetProfile = FidgetProfile.FREEWHEEL,
                    ),
                fidgetAngle = 15f,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/fidget_twopane_landscape.png")
    }

    @Test
    fun settingsWarningsDark() {
        composeRule.setContent {
            WhirTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                    SettingsSheetContent(
                        settings =
                            WhirSettings(
                                themeMode = ThemeMode.DARK,
                                hapticStrength = HapticStrength.OFF,
                                completionChimeEnabled = false,
                            ),
                        status =
                            HapticSystemStatus(
                                osTouchHapticsDisabled = true,
                                batterySaverActive = true,
                                allCompletionOutputsMuted = true,
                            ),
                        diagnostics =
                            DebugDiagnostics(
                                versionName = "0.3.0",
                                versionCode = 300L,
                                certSha256 =
                                    "8999EE777469422322E70273BB8C624917FBB761F17966C5EE06FD5C3522952C",
                                hapticTier = "PWLE_API36",
                                envelopeSupported = true,
                                exactAlarmsGranted = true,
                                notificationsGranted = true,
                                promotedLiveUpdatesEligible = true,
                            ),
                        onHapticStrengthChange = {},
                        onTestFeel = {},
                        onMicroClicksChange = {},
                        onCompletionChimeChange = {},
                        onKeepScreenOnChange = {},
                        onThemeModeChange = {},
                        onPureBlackAmoledChange = {},
                        onStillModeChange = {},
                    )
                }
            }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/settings_warnings_dark.png")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    fun focusIdleFontScale2x() {
        composeRule.setContent {
            SampleWhir(
                settings = WhirSettings(themeMode = ThemeMode.DARK, lastMode = WhirMode.FOCUS),
                session = WhirSession(taskText = "Draft design doc"),
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/focus_idle_font_scale_2x.png")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi", fontScale = 2.0f)
    fun fidgetFontScale2x() {
        composeRule.setContent {
            SampleWhir(
                settings =
                    WhirSettings(
                        themeMode = ThemeMode.DARK,
                        lastMode = WhirMode.FIDGET,
                        fidgetProfile = FidgetProfile.FREEWHEEL,
                    ),
                fidgetAngle = 24f,
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/fidget_font_scale_2x.png")
    }
}
