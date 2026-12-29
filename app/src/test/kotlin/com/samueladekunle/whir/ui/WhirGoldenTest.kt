package com.samueladekunle.whir.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.samueladekunle.whir.data.HapticStrength
import com.samueladekunle.whir.data.ThemeMode
import com.samueladekunle.whir.data.WhirMode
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
        taskText: String = "",
        focusAngle: Float = 60f,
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
                taskText = taskText,
                focusAngleDegProvider = { focusAngle },
                fidgetAngleDegProvider = { fidgetAngle },
                stillModeActive = false,
                isDimMode = isDimMode,
                snackbarHostState = SnackbarHostState(),
                onSelectMode = {},
                onSelectProfile = {},
                onTaskTextChange = {},
                onClearTask = {},
                onFocusDragStart = {},
                onFocusDragDelta = { _, _ -> },
                onFocusDragEnd = {},
                onFocusSetMinutes = {},
                onFocusStepMinutes = {},
                onFocusStartClick = {},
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
                taskText = "Draft design doc",
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/focus_idle_light.png")
    }

    @Test
    fun focusIdleDark() {
        composeRule.setContent {
            SampleWhir(
                settings = WhirSettings(themeMode = ThemeMode.DARK, lastMode = WhirMode.FOCUS),
                taskText = "Draft design doc",
            )
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/focus_idle_dark.png")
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
                        versionName = "0.2.0",
                        versionCode = 200L,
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
}
