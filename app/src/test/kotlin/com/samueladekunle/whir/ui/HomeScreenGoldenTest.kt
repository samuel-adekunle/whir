package com.samueladekunle.whir.ui

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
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
class HomeScreenGoldenTest {
    @get:Rule val composeRule = createComposeRule()

    @Test
    fun homeScreenLight() {
        composeRule.setContent {
            WhirTheme(darkTheme = false, dynamicColor = false) { HomeScreen(versionName = "0.1.0") }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_light.png")
    }

    @Test
    fun homeScreenDark() {
        composeRule.setContent {
            WhirTheme(darkTheme = true, dynamicColor = false) { HomeScreen(versionName = "0.1.0") }
        }
        composeRule.onRoot().captureRoboImage("src/test/screenshots/home_dark.png")
    }
}
