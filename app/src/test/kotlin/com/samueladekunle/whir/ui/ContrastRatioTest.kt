package com.samueladekunle.whir.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.samueladekunle.whir.ui.theme.WhirDarkColors
import com.samueladekunle.whir.ui.theme.WhirLightColors
import com.samueladekunle.whir.ui.theme.toAmoled
import com.samueladekunle.whir.ui.theme.withHighContrast
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastRatioTest {
    private fun relativeLuminance(color: Color): Double {
        fun linear(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(color.red) +
            0.7152 * linear(color.green) +
            0.0722 * linear(color.blue)
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        val hi = max(la, lb)
        val lo = min(la, lb)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertSchemeContrast(name: String, scheme: ColorScheme) {
        val primaryOnSurfaceHigh = contrastRatio(scheme.primary, scheme.surfaceContainerHigh)
        val primaryOnBackground = contrastRatio(scheme.primary, scheme.background)
        val onSurfaceOnContainer = contrastRatio(scheme.onSurface, scheme.surfaceContainer)

        assertTrue(
            "$name primary vs surfaceContainerHigh ratio $primaryOnSurfaceHigh < 3.0",
            primaryOnSurfaceHigh >= 3.0,
        )
        assertTrue(
            "$name primary vs background ratio $primaryOnBackground < 3.0",
            primaryOnBackground >= 3.0,
        )
        assertTrue(
            "$name onSurface vs surfaceContainer ratio $onSurfaceOnContainer < 4.5",
            onSurfaceOnContainer >= 4.5,
        )
    }

    @Test
    fun allPalettesMeetWcagContrastMinimums() {
        assertSchemeContrast("Light", WhirLightColors)
        assertSchemeContrast("Dark", WhirDarkColors)
        assertSchemeContrast("AMOLED", WhirDarkColors.toAmoled())
        assertSchemeContrast("Light High-Contrast", WhirLightColors.withHighContrast(false))
        assertSchemeContrast("Dark High-Contrast", WhirDarkColors.withHighContrast(true))
        assertSchemeContrast(
            "AMOLED High-Contrast",
            WhirDarkColors.withHighContrast(true).toAmoled(),
        )
    }
}
