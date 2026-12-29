package com.samueladekunle.whir.ui.dial

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal data class ThreeLobePalette(
    val guideRing: Color,
    val bodyFill: Color,
    val bodyStroke: Color,
    val weightOuter: Color,
    val weightInner: Color,
    val accentDot: Color,
)

/**
 * Draws a modern geometric 3-lobe weighted fidget spinner silhouette centered in [center] using
 * exact C1-tangent lobe and concave waist circular arcs.
 */
internal fun DrawScope.drawThreeLobeRotor(
    center: Offset,
    outerRadius: Float,
    angleDeg: Float,
    palette: ThreeLobePalette,
    weightCutoutFill: Color,
) {
    drawCircle(
        color = palette.guideRing,
        radius = outerRadius,
        center = center,
        style = Stroke(width = outerRadius * 0.045f),
    )

    val lobeOrbit = outerRadius * 0.57f
    val lobeRadius = outerRadius * 0.275f
    val waistOrbit = outerRadius * 0.65f
    val bodyPath = buildThreeLobePath(center, lobeOrbit, lobeRadius, waistOrbit)

    rotate(degrees = angleDeg, pivot = center) {
        drawPath(path = bodyPath, color = palette.bodyFill)
        drawPath(
            path = bodyPath,
            color = palette.bodyStroke,
            style = Stroke(width = (outerRadius * 0.015f).coerceAtLeast(1.5f)),
        )

        for (arm in 0 until 3) {
            val theta = Math.toRadians(-90.0 + arm * 120.0)
            val wx = center.x + (cos(theta) * lobeOrbit).toFloat()
            val wy = center.y + (sin(theta) * lobeOrbit).toFloat()
            val weightCenter = Offset(wx, wy)

            drawCircle(
                color = palette.weightOuter,
                radius = lobeRadius * 0.66f,
                center = weightCenter,
            )
            drawCircle(
                color = palette.weightInner,
                radius = lobeRadius * 0.50f,
                center = weightCenter,
                style = Stroke(width = (outerRadius * 0.014f).coerceAtLeast(1.2f)),
            )
            drawCircle(
                color = weightCutoutFill,
                radius = lobeRadius * 0.34f,
                center = weightCenter,
            )
        }

        // Tiny orientation dot on the top arm so motion stays legible at a glance.
        drawCircle(
            color = palette.accentDot,
            radius = (outerRadius * 0.024f).coerceAtLeast(2.5f),
            center = Offset(center.x, center.y - lobeOrbit - lobeRadius * 0.78f),
        )
    }
}

private fun buildThreeLobePath(
    center: Offset,
    lobeOrbit: Float,
    lobeRadius: Float,
    waistOrbit: Float,
): Path {
    // Adjacent lobe (alpha) and waist (alpha + 60 deg) centers satisfy:
    // (lobeRadius + waistRadius)^2 = lobeOrbit^2 + waistOrbit^2 - lobeOrbit * waistOrbit
    val centerDist = sqrt(lobeOrbit * lobeOrbit + waistOrbit * waistOrbit - lobeOrbit * waistOrbit)
    val waistRadius = centerDist - lobeRadius

    fun lobeCenter(i: Int): Offset {
        val rad = (-90.0 + i * 120.0) * PI / 180.0
        return Offset(
            center.x + (cos(rad) * lobeOrbit).toFloat(),
            center.y + (sin(rad) * lobeOrbit).toFloat(),
        )
    }

    fun waistCenter(i: Int): Offset {
        val rad = (-30.0 + i * 120.0) * PI / 180.0
        return Offset(
            center.x + (cos(rad) * waistOrbit).toFloat(),
            center.y + (sin(rad) * waistOrbit).toFloat(),
        )
    }

    fun angleDeg(from: Offset, to: Offset): Float =
        (atan2((to.y - from.y).toDouble(), (to.x - from.x).toDouble()) * 180.0 / PI).toFloat()

    fun positiveSweep(startDeg: Float, endDeg: Float): Float {
        var sweep = (endDeg - startDeg) % 360f
        if (sweep <= 0f) sweep += 360f
        return sweep
    }

    fun negativeSweep(startDeg: Float, endDeg: Float): Float {
        var sweep = (endDeg - startDeg) % 360f
        if (sweep >= 0f) sweep -= 360f
        return sweep
    }

    val path = Path()
    for (i in 0 until 3) {
        val prevWaist = waistCenter((i + 2) % 3)
        val lobe = lobeCenter(i)
        val nextWaist = waistCenter(i)

        val lobeStartDeg = angleDeg(lobe, prevWaist)
        val lobeEndDeg = angleDeg(lobe, nextWaist)
        val lobeSweep = positiveSweep(lobeStartDeg, lobeEndDeg)

        path.arcTo(
            rect = Rect(center = lobe, radius = lobeRadius),
            startAngleDegrees = lobeStartDeg,
            sweepAngleDegrees = lobeSweep,
            forceMoveTo = i == 0,
        )

        val nextLobe = lobeCenter((i + 1) % 3)
        val waistStartDeg = angleDeg(nextWaist, lobe)
        val waistEndDeg = angleDeg(nextWaist, nextLobe)
        val waistSweep = negativeSweep(waistStartDeg, waistEndDeg)

        path.arcTo(
            rect = Rect(center = nextWaist, radius = waistRadius),
            startAngleDegrees = waistStartDeg,
            sweepAngleDegrees = waistSweep,
            forceMoveTo = false,
        )
    }
    path.close()
    return path
}
