package com.samueladekunle.whir.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import com.samueladekunle.whir.data.ThemeMode

val WhirLightColors: ColorScheme =
    lightColorScheme(
        primary = Color(0xFF1D6A4A),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFA6F2C9),
        onPrimaryContainer = Color(0xFF002113),
        secondary = Color(0xFF4D6356),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFCFE9D8),
        onSecondaryContainer = Color(0xFF0A1F15),
        background = Color(0xFFF6FBF6),
        onBackground = Color(0xFF181D1A),
        surface = Color(0xFFF6FBF6),
        onSurface = Color(0xFF181D1A),
        surfaceVariant = Color(0xFFDCE5DD),
        onSurfaceVariant = Color(0xFF404943),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF0F5F0),
        surfaceContainer = Color(0xFFEBEFEA),
        surfaceContainerHigh = Color(0xFFE5EAE5),
        surfaceContainerHighest = Color(0xFFDFE4DF),
        outline = Color(0xFF707972),
        outlineVariant = Color(0xFFC0C9C1),
    )

val WhirDarkColors: ColorScheme =
    darkColorScheme(
        primary = Color(0xFF9CD6B5),
        onPrimary = Color(0xFF003824),
        primaryContainer = Color(0xFF155138),
        onPrimaryContainer = Color(0xFFB7F2D0),
        secondary = Color(0xFFB4CCBC),
        onSecondary = Color(0xFF203529),
        secondaryContainer = Color(0xFF364B3F),
        onSecondaryContainer = Color(0xFFCFE9D8),
        background = Color(0xFF141618),
        onBackground = Color(0xFFE2E5E2),
        surface = Color(0xFF141618),
        onSurface = Color(0xFFE2E5E2),
        surfaceVariant = Color(0xFF2C312F),
        onSurfaceVariant = Color(0xFFC0C9C2),
        surfaceContainerLowest = Color(0xFF0E1011),
        surfaceContainerLow = Color(0xFF1A1D1E),
        surfaceContainer = Color(0xFF202424),
        surfaceContainerHigh = Color(0xFF292E2D),
        surfaceContainerHighest = Color(0xFF333837),
        outline = Color(0xFF8A938D),
        outlineVariant = Color(0xFF404943),
    )

fun ColorScheme.toAmoled(): ColorScheme =
    copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceContainerLowest = Color.Black,
        surfaceContainerLow = Color(0xFF0A0B0C),
        surfaceContainer = Color(0xFF111315),
        surfaceContainerHigh = Color(0xFF181B1E),
        surfaceContainerHighest = Color(0xFF202428),
    )

fun ColorScheme.withHighContrast(darkTheme: Boolean): ColorScheme =
    if (darkTheme) {
        copy(
            primary = Color(0xFFBDF5D3),
            onPrimary = Color(0xFF001A0F),
            primaryContainer = Color(0xFF1B6647),
            onPrimaryContainer = Color(0xFFE7FFF0),
            secondary = Color(0xFFD6EADF),
            onSecondary = Color(0xFF0E2117),
            onBackground = Color.White,
            onSurface = Color.White,
            onSurfaceVariant = Color(0xFFE5ECE7),
            outline = Color(0xFFC2CCC5),
            outlineVariant = Color(0xFF8C9790),
        )
    } else {
        copy(
            primary = Color(0xFF0F4A31),
            onPrimary = Color.White,
            primaryContainer = Color(0xFF88DFB3),
            onPrimaryContainer = Color(0xFF00140A),
            secondary = Color(0xFF2C4034),
            onSecondary = Color.White,
            onBackground = Color.Black,
            onSurface = Color.Black,
            onSurfaceVariant = Color(0xFF1C231F),
            outline = Color(0xFF3E4741),
            outlineVariant = Color(0xFF6B756E),
        )
    }

@Composable
fun isEffectiveDarkTheme(themeMode: ThemeMode): Boolean =
    when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

@Composable
fun WhirTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    pureBlackAmoled: Boolean = false,
    highContrast: Boolean = false,
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val darkTheme = isEffectiveDarkTheme(themeMode)
    val baseScheme =
        when {
            dynamicColor && darkTheme -> dynamicDarkColorScheme(LocalContext.current)
            dynamicColor -> dynamicLightColorScheme(LocalContext.current)
            darkTheme -> WhirDarkColors
            else -> WhirLightColors
        }
    val contrasted = if (highContrast) baseScheme.withHighContrast(darkTheme) else baseScheme
    val finalScheme = if (darkTheme && pureBlackAmoled) contrasted.toAmoled() else contrasted
    MaterialTheme(colorScheme = finalScheme, content = content)
}

fun TextStyle.withTabularNumbers(): TextStyle = copy(fontFeatureSettings = "tnum")
