package com.samueladekunle.whir.ui.dial

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.samueladekunle.whir.R
import com.samueladekunle.whir.data.SessionStatus
import com.samueladekunle.whir.physics.FidgetProfile
import com.samueladekunle.whir.physics.FocusDialMath
import com.samueladekunle.whir.timer.TimerStateMachine
import com.samueladekunle.whir.ui.theme.withTabularNumbers
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

internal fun shortestSignedAngleDeltaDeg(prevDeg: Double, nextDeg: Double): Double {
    var diff = nextDeg - prevDeg
    while (diff > 180.0) diff -= 360.0
    while (diff < -180.0) diff += 360.0
    return diff
}

private fun pointerAngleDeg(position: Offset, center: Offset): Double =
    atan2((position.y - center.y).toDouble(), (position.x - center.x).toDouble()) * 180.0 / PI

@Composable
fun FocusDial(
    status: SessionStatus,
    minutes: Int,
    remainingMs: Long,
    totalMs: Long,
    angleDegProvider: () -> Float,
    runningRotorAngleDegProvider: () -> Float,
    stillMode: Boolean,
    onDragStart: () -> Unit,
    onDragDelta: (deltaDeg: Double, instantOmegaDegPerSec: Double) -> Unit,
    onDragEnd: () -> Unit,
    onRunningRotorDragStart: () -> Unit,
    onRunningRotorDragDelta: (deltaDeg: Double, instantOmegaDegPerSec: Double) -> Unit,
    onRunningRotorDragEnd: (flingOmegaDegPerSec: Double) -> Unit,
    onSetMinutes: (Int) -> Unit,
    onCenterClick: () -> Unit,
    modifier: Modifier = Modifier,
    maxDialSize: Dp = 320.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val dialDesc =
        stringResource(
            if (status == SessionStatus.RUNNING) R.string.focus_running_rotor_description
            else R.string.focus_dial_description
        )
    val minus5Label = stringResource(R.string.a11y_adjust_minus_5)
    val minus1Label = stringResource(R.string.a11y_adjust_minus_1)
    val plus1Label = stringResource(R.string.a11y_adjust_plus_1)
    val plus5Label = stringResource(R.string.a11y_adjust_plus_5)
    val durationText = pluralStringResource(R.plurals.duration_minutes, minutes, minutes)
    val resources = LocalResources.current
    val formattedRemaining =
        remember(status, minutes, remainingMs) {
            if (status == SessionStatus.IDLE) "%02d:00".format(minutes)
            else TimerStateMachine.formatMmSs(remainingMs)
        }
    val spokenRemaining =
        remember(resources, remainingMs) {
            TimerStateMachine.formatSpokenDuration(resources, remainingMs)
        }
    val centerA11y =
        when (status) {
            SessionStatus.IDLE -> stringResource(R.string.a11y_start_timer, durationText)
            SessionStatus.RUNNING -> stringResource(R.string.a11y_pause_timer, spokenRemaining)
            SessionStatus.PAUSED -> stringResource(R.string.a11y_resume_timer, spokenRemaining)
            SessionStatus.COMPLETED -> stringResource(R.string.a11y_complete_done)
        }
    val centerCaption =
        stringResource(
            when (status) {
                SessionStatus.IDLE -> R.string.focus_start
                SessionStatus.RUNNING -> R.string.focus_pause
                SessionStatus.PAUSED -> R.string.focus_paused
                SessionStatus.COMPLETED -> R.string.focus_done
            }
        )
    val progressFraction =
        if (totalMs > 0L) (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f
    val density = LocalDensity.current

    Box(
        modifier = modifier.size(maxDialSize).aspectRatio(1f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier =
                Modifier.fillMaxSize()
                    .semantics {
                        contentDescription = dialDesc
                        if (status == SessionStatus.IDLE) {
                            progressBarRangeInfo =
                                ProgressBarRangeInfo(minutes.toFloat(), 1f..60f, 58)
                            setProgress { value ->
                                onSetMinutes(value.roundToInt().coerceIn(1, 60))
                                true
                            }
                            customActions =
                                listOf(
                                    CustomAccessibilityAction(minus5Label) {
                                        onSetMinutes((minutes - 5).coerceIn(1, 60))
                                        true
                                    },
                                    CustomAccessibilityAction(minus1Label) {
                                        onSetMinutes((minutes - 1).coerceIn(1, 60))
                                        true
                                    },
                                    CustomAccessibilityAction(plus1Label) {
                                        onSetMinutes((minutes + 1).coerceIn(1, 60))
                                        true
                                    },
                                    CustomAccessibilityAction(plus5Label) {
                                        onSetMinutes((minutes + 5).coerceIn(1, 60))
                                        true
                                    },
                                )
                        }
                    }
                    .pointerInput(status) {
                        val hubRadiusPx = with(density) { 64.dp.toPx() }
                        when (status) {
                            SessionStatus.IDLE ->
                                trackRotaryGesture(
                                    hubExcludeRadiusPx = hubRadiusPx,
                                    onStart = onDragStart,
                                    onDelta = onDragDelta,
                                    onRelease = { onDragEnd() },
                                )
                            SessionStatus.RUNNING ->
                                trackRotaryGesture(
                                    hubExcludeRadiusPx = hubRadiusPx,
                                    onStart = onRunningRotorDragStart,
                                    onDelta = onRunningRotorDragDelta,
                                    onRelease = onRunningRotorDragEnd,
                                )
                            SessionStatus.PAUSED,
                            SessionStatus.COMPLETED -> Unit
                        }
                    }
                    .pointerInput(status, minutes) {
                        if (status == SessionStatus.IDLE || status == SessionStatus.RUNNING) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Scroll) {
                                        val scrollY =
                                            event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                        if (scrollY != 0f) {
                                            event.changes.forEach { it.consume() }
                                            if (status == SessionStatus.IDLE) {
                                                val deltaMin = if (scrollY < 0f) 1 else -1
                                                onSetMinutes((minutes + deltaMin).coerceIn(1, 60))
                                            } else {
                                                val omega = if (scrollY < 0f) 240.0 else -240.0
                                                onRunningRotorDragEnd(omega)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
        ) {
            when (status) {
                SessionStatus.IDLE ->
                    drawMachinedFocusDial(
                        angleDeg = angleDegProvider(),
                        ringTrackColor = scheme.surfaceContainerHigh,
                        ringRimColor = scheme.outlineVariant.copy(alpha = 0.5f),
                        arcColor = scheme.primary,
                        tickMinorColor = scheme.onSurfaceVariant.copy(alpha = 0.42f),
                        tickMajorColor = scheme.onSurface.copy(alpha = 0.80f),
                        tickMagneticColor = scheme.primary.copy(alpha = 0.90f),
                        dimpleFill = scheme.primary,
                        dimpleRing = scheme.surfaceContainerLowest,
                    )
                SessionStatus.RUNNING,
                SessionStatus.PAUSED ->
                    drawRunningFocusDial(
                        progressFraction = progressFraction,
                        rotorAngleDeg = runningRotorAngleDegProvider(),
                        isPaused = status == SessionStatus.PAUSED,
                        ringTrackColor = scheme.surfaceContainerHigh,
                        ringRimColor = scheme.outlineVariant.copy(alpha = 0.5f),
                        arcColor =
                            if (status == SessionStatus.PAUSED) scheme.primary.copy(alpha = 0.55f)
                            else scheme.primary,
                        rotorTrackColor = scheme.surfaceContainer,
                        tickMinorColor = scheme.onSurfaceVariant.copy(alpha = 0.34f),
                        tickMajorColor = scheme.onSurface.copy(alpha = 0.65f),
                        dimpleFill = scheme.secondary,
                        dimpleRing = scheme.surfaceContainerLowest,
                    )
                SessionStatus.COMPLETED ->
                    drawCompletedFocusDial(
                        ringColor = scheme.primary.copy(alpha = if (stillMode) 0.55f else 0.72f),
                        outerHaloColor = scheme.primaryContainer.copy(alpha = 0.45f),
                    )
            }
        }

        // Separated center hub button (>= 48dp touch target, independent semantics from outer
        // dial).
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        Box(
            modifier =
                Modifier.size(116.dp)
                    .graphicsLayer {
                        val s = if (pressed && !stillMode) 0.96f else 1f
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(
                        if (status == SessionStatus.COMPLETED) scheme.primaryContainer
                        else scheme.surfaceContainer
                    )
                    .border(
                        width = if (status == SessionStatus.RUNNING) 1.5.dp else 1.dp,
                        color =
                            if (status == SessionStatus.COMPLETED) scheme.primary
                            else scheme.outlineVariant.copy(alpha = 0.45f),
                        shape = CircleShape,
                    )
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onCenterClick,
                    )
                    .semantics(mergeDescendants = true) {
                        contentDescription = centerA11y
                        role = Role.Button
                    },
            contentAlignment = Alignment.Center,
        ) {
            // Cap fontScale inside the 116dp circular hub so time and caption never clip.
            val hubDensity =
                remember(density) {
                    Density(
                        density = density.density,
                        fontScale = density.fontScale.coerceAtMost(1.15f),
                    )
                }
            CompositionLocalProvider(LocalDensity provides hubDensity) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formattedRemaining,
                        style = MaterialTheme.typography.headlineLarge.withTabularNumbers(),
                        maxLines = 1,
                        softWrap = false,
                        color =
                            if (status == SessionStatus.COMPLETED) scheme.onPrimaryContainer
                            else scheme.onSurface,
                    )
                    Text(
                        text = centerCaption,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        softWrap = false,
                        color =
                            if (status == SessionStatus.COMPLETED)
                                scheme.onPrimaryContainer.copy(alpha = 0.85f)
                            else scheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
fun FidgetDial(
    profile: FidgetProfile,
    angleDegProvider: () -> Float,
    stillMode: Boolean,
    onDragStart: () -> Unit,
    onDragDelta: (deltaDeg: Double, instantOmegaDegPerSec: Double) -> Unit,
    onDragEnd: (flingOmegaDegPerSec: Double) -> Unit,
    onClickCapPress: () -> Unit,
    onAccessibilitySpin: () -> Unit,
    modifier: Modifier = Modifier,
    maxDialSize: Dp = 320.dp,
) {
    val scheme = MaterialTheme.colorScheme
    val profileName =
        stringResource(
            when (profile) {
                FidgetProfile.CLICK_DIAL -> R.string.profile_click
                FidgetProfile.HEAVY_RATCHET -> R.string.profile_ratchet
                FidgetProfile.FREEWHEEL -> R.string.profile_freewheel
            }
        )
    val dialDesc = stringResource(R.string.a11y_fidget_dial, profileName)
    val spinAction = stringResource(R.string.a11y_fidget_spin)
    val capDesc = stringResource(R.string.a11y_click_cap)
    val density = LocalDensity.current

    Box(
        modifier = modifier.size(maxDialSize).aspectRatio(1f),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier =
                Modifier.fillMaxSize()
                    .semantics {
                        contentDescription = dialDesc
                        customActions =
                            listOf(
                                CustomAccessibilityAction(spinAction) {
                                    onAccessibilitySpin()
                                    true
                                }
                            )
                    }
                    .pointerInput(profile) {
                        val hubRadiusPx = with(density) { 58.dp.toPx() }
                        trackRotaryGesture(
                            hubExcludeRadiusPx = hubRadiusPx,
                            onStart = onDragStart,
                            onDelta = onDragDelta,
                            onRelease = onDragEnd,
                        )
                    }
                    .pointerInput(profile) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Scroll) {
                                    val scrollY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                                    if (scrollY != 0f) {
                                        event.changes.forEach { it.consume() }
                                        val omega =
                                            (-scrollY.toDouble() * 320.0).coerceIn(-1200.0, 1200.0)
                                        onDragEnd(omega)
                                    }
                                }
                            }
                        }
                    }
        ) {
            val angleDeg = angleDegProvider()
            val outerRadius = size.minDimension * 0.45f
            when (profile) {
                FidgetProfile.CLICK_DIAL ->
                    drawMachinedFidgetDial(
                        angleDeg = angleDeg,
                        detentCount = 60,
                        majorEvery = 5,
                        trackColor = scheme.surfaceContainerHigh,
                        rimColor = scheme.outlineVariant.copy(alpha = 0.50f),
                        tickMinorColor = scheme.onSurfaceVariant.copy(alpha = 0.40f),
                        tickMajorColor = scheme.onSurface.copy(alpha = 0.82f),
                        dimpleFill = scheme.primary,
                        dimpleInner = scheme.surfaceContainerLowest,
                        heavyNotches = false,
                    )
                FidgetProfile.HEAVY_RATCHET ->
                    drawMachinedFidgetDial(
                        angleDeg = angleDeg,
                        detentCount = 12,
                        majorEvery = 1,
                        trackColor = scheme.surfaceContainerHigh,
                        rimColor = scheme.outlineVariant.copy(alpha = 0.55f),
                        tickMinorColor = scheme.onSurface.copy(alpha = 0.78f),
                        tickMajorColor = scheme.onSurface.copy(alpha = 0.90f),
                        dimpleFill = scheme.primary,
                        dimpleInner = scheme.surfaceContainerLowest,
                        heavyNotches = true,
                    )
                FidgetProfile.FREEWHEEL ->
                    drawThreeLobeRotor(
                        center = center,
                        outerRadius = outerRadius,
                        angleDeg = angleDeg,
                        palette =
                            ThreeLobePalette(
                                guideRing = scheme.surfaceContainerHigh,
                                bodyFill = scheme.surfaceContainer,
                                bodyStroke = scheme.outlineVariant.copy(alpha = 0.55f),
                                weightOuter = scheme.surfaceContainerHighest,
                                weightInner = scheme.outlineVariant.copy(alpha = 0.6f),
                                accentDot = scheme.primary.copy(alpha = 0.90f),
                            ),
                        weightCutoutFill = scheme.background,
                    )
            }
        }

        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val capDiameter = if (profile == FidgetProfile.FREEWHEEL) 84.dp else 112.dp
        val innerRingDiameter = if (profile == FidgetProfile.FREEWHEEL) 54.dp else 72.dp
        val dotDiameter = if (profile == FidgetProfile.FREEWHEEL) 18.dp else 22.dp
        Box(
            modifier =
                Modifier.size(capDiameter)
                    .graphicsLayer {
                        val s = if (pressed && !stillMode) 0.93f else 1f
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(
                        if (pressed) scheme.surfaceContainerHighest else scheme.surfaceContainer
                    )
                    .border(
                        width = if (pressed) 2.dp else 1.dp,
                        color =
                            if (pressed) scheme.primary
                            else scheme.outlineVariant.copy(alpha = 0.55f),
                        shape = CircleShape,
                    )
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Button,
                        onClick = onClickCapPress,
                    )
                    .semantics {
                        contentDescription = capDesc
                        role = Role.Button
                    },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier.size(innerRingDiameter)
                        .clip(CircleShape)
                        .background(scheme.surfaceContainerLow)
                        .border(1.dp, scheme.outlineVariant.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier.size(dotDiameter)
                            .clip(CircleShape)
                            .background(if (pressed) scheme.onPrimaryContainer else scheme.primary)
                )
            }
        }
    }
}

private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.trackRotaryGesture(
    hubExcludeRadiusPx: Float,
    onStart: () -> Unit,
    onDelta: (deltaDeg: Double, instantOmegaDegPerSec: Double) -> Unit,
    onRelease: (flingOmegaDegPerSec: Double) -> Unit,
) {
    val center = Offset(size.width / 2f, size.height / 2f)
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val dist = hypot(down.position.x - center.x, down.position.y - center.y)
        if (dist < hubExcludeRadiusPx) return@awaitEachGesture

        val activeId: PointerId = down.id
        var prevAngle = pointerAngleDeg(down.position, center)
        var prevTimeNs = down.uptimeMillis * 1_000_000L
        var smoothedOmega = 0.0
        onStart()

        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == activeId } ?: break
            if (!change.pressed) {
                change.consume()
                onRelease(smoothedOmega)
                break
            }
            val pos = change.position
            val currDist = hypot(pos.x - center.x, pos.y - center.y)
            if (currDist > hubExcludeRadiusPx * 0.45f) {
                val currAngle = pointerAngleDeg(pos, center)
                val delta = shortestSignedAngleDeltaDeg(prevAngle, currAngle)
                val nowNs = change.uptimeMillis * 1_000_000L
                val dtSec = ((nowNs - prevTimeNs) / 1_000_000_000.0).coerceAtLeast(0.001)
                val instantOmega = delta / dtSec
                smoothedOmega = 0.65 * smoothedOmega + 0.35 * instantOmega
                prevAngle = currAngle
                prevTimeNs = nowNs
                if (delta != 0.0) {
                    onDelta(delta, smoothedOmega)
                }
            }
            change.consume()
        }
    }
}

private fun DrawScope.drawMachinedFocusDial(
    angleDeg: Float,
    ringTrackColor: Color,
    ringRimColor: Color,
    arcColor: Color,
    tickMinorColor: Color,
    tickMajorColor: Color,
    tickMagneticColor: Color,
    dimpleFill: Color,
    dimpleRing: Color,
) {
    val minDim = size.minDimension
    val trackStroke = minDim * 0.095f
    val ringRadius = minDim * 0.405f
    val topLeft = Offset(center.x - ringRadius, center.y - ringRadius)
    val arcSize = Size(ringRadius * 2f, ringRadius * 2f)

    drawCircle(
        color = ringRimColor,
        radius = ringRadius + trackStroke * 0.56f,
        center = center,
        style = Stroke(width = 1.8f),
    )
    drawCircle(
        color = ringTrackColor,
        radius = ringRadius,
        center = center,
        style = Stroke(width = trackStroke),
    )

    val sweep = angleDeg.coerceIn(6f, 360f)
    drawArc(
        color = arcColor,
        startAngle = -90f,
        sweepAngle = sweep,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = trackStroke, cap = StrokeCap.Butt),
    )

    val outerTick = ringRadius + trackStroke * 0.42f
    for (minute in 1..60) {
        val isMajor = minute % 5 == 0
        val isMagnetic = FocusDialMath.isMagneticStop(minute)
        val innerTick =
            when {
                isMagnetic -> ringRadius - trackStroke * 0.38f
                isMajor -> ringRadius - trackStroke * 0.25f
                else -> ringRadius - trackStroke * 0.12f
            }
        val rad = Math.toRadians(-90.0 + minute * 6.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val tickColor =
            when {
                minute * 6f <= sweep -> dimpleRing.copy(alpha = if (isMajor) 0.72f else 0.42f)
                isMagnetic -> tickMagneticColor
                isMajor -> tickMajorColor
                else -> tickMinorColor
            }
        drawLine(
            color = tickColor,
            start = Offset(center.x + cosA * innerTick, center.y + sinA * innerTick),
            end = Offset(center.x + cosA * outerTick, center.y + sinA * outerTick),
            strokeWidth = if (isMajor) 2.6f else 1.5f,
            cap = StrokeCap.Round,
        )
    }

    val pipRad = Math.toRadians(-90.0 + sweep)
    val pipCenter =
        Offset(
            center.x + cos(pipRad).toFloat() * ringRadius,
            center.y + sin(pipRad).toFloat() * ringRadius,
        )
    drawCircle(color = dimpleRing, radius = trackStroke * 0.56f, center = pipCenter)
    drawCircle(color = dimpleFill, radius = trackStroke * 0.40f, center = pipCenter)
}

private fun DrawScope.drawRunningFocusDial(
    progressFraction: Float,
    rotorAngleDeg: Float,
    isPaused: Boolean,
    ringTrackColor: Color,
    ringRimColor: Color,
    arcColor: Color,
    rotorTrackColor: Color,
    tickMinorColor: Color,
    tickMajorColor: Color,
    dimpleFill: Color,
    dimpleRing: Color,
) {
    val minDim = size.minDimension
    val outerStroke = minDim * 0.052f
    val outerRadius = minDim * 0.445f
    val topLeft = Offset(center.x - outerRadius, center.y - outerRadius)
    val arcSize = Size(outerRadius * 2f, outerRadius * 2f)

    // Outer progress ring drains clockwise (forced LTR clock geometry).
    drawCircle(
        color = ringTrackColor,
        radius = outerRadius,
        center = center,
        style = Stroke(width = outerStroke),
    )
    if (progressFraction > 0f) {
        drawArc(
            color = arcColor,
            startAngle = -90f,
            sweepAngle = 360f * progressFraction,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = outerStroke, cap = StrokeCap.Round),
        )
    }

    // Inner concentric rotor stays decoupled and freely fidgetable while the timer runs.
    val rotorStroke = minDim * 0.088f
    val rotorRadius = minDim * 0.34f
    drawCircle(
        color = ringRimColor,
        radius = rotorRadius + rotorStroke * 0.54f,
        center = center,
        style = Stroke(width = 1.5f),
    )
    drawCircle(
        color = rotorTrackColor,
        radius = rotorRadius,
        center = center,
        style = Stroke(width = rotorStroke),
    )
    for (i in 0 until 36) {
        val isMajor = i % 3 == 0
        val rad = Math.toRadians(-90.0 + rotorAngleDeg + i * 10.0)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val inner =
            if (isMajor) rotorRadius - rotorStroke * 0.28f else rotorRadius - rotorStroke * 0.14f
        val outer = rotorRadius + rotorStroke * 0.28f
        drawLine(
            color = if (isMajor) tickMajorColor else tickMinorColor,
            start = Offset(center.x + cosA * inner, center.y + sinA * inner),
            end = Offset(center.x + cosA * outer, center.y + sinA * outer),
            strokeWidth = if (isMajor) 2.2f else 1.2f,
            cap = StrokeCap.Round,
        )
    }
    if (!isPaused) {
        val pipRad = Math.toRadians(-90.0 + rotorAngleDeg)
        val pipCenter =
            Offset(
                center.x + cos(pipRad).toFloat() * rotorRadius,
                center.y + sin(pipRad).toFloat() * rotorRadius,
            )
        drawCircle(color = dimpleRing, radius = rotorStroke * 0.38f, center = pipCenter)
        drawCircle(color = dimpleFill, radius = rotorStroke * 0.26f, center = pipCenter)
    }
}

private fun DrawScope.drawCompletedFocusDial(
    ringColor: Color,
    outerHaloColor: Color,
) {
    val minDim = size.minDimension
    val stroke = minDim * 0.068f
    val radius = minDim * 0.41f
    drawCircle(
        color = outerHaloColor,
        radius = radius,
        center = center,
        style = Stroke(width = stroke * 1.9f),
    )
    drawCircle(
        color = ringColor,
        radius = radius,
        center = center,
        style = Stroke(width = stroke),
    )
}

private fun DrawScope.drawMachinedFidgetDial(
    angleDeg: Float,
    detentCount: Int,
    majorEvery: Int,
    trackColor: Color,
    rimColor: Color,
    tickMinorColor: Color,
    tickMajorColor: Color,
    dimpleFill: Color,
    dimpleInner: Color,
    heavyNotches: Boolean,
) {
    val minDim = size.minDimension
    val trackStroke = if (heavyNotches) minDim * 0.14f else minDim * 0.105f
    val ringRadius = minDim * 0.39f

    drawCircle(
        color = rimColor,
        radius = ringRadius + trackStroke * 0.55f,
        center = center,
        style = Stroke(width = 1.8f),
    )
    drawCircle(
        color = trackColor,
        radius = ringRadius,
        center = center,
        style = Stroke(width = trackStroke),
    )
    drawCircle(
        color = rimColor.copy(alpha = 0.4f),
        radius = ringRadius - trackStroke * 0.55f,
        center = center,
        style = Stroke(width = 1.5f),
    )

    val step = 360.0 / detentCount
    for (i in 0 until detentCount) {
        val isMajor = majorEvery > 0 && i % majorEvery == 0
        val rad = Math.toRadians(-90.0 + angleDeg + i * step)
        val cosA = cos(rad).toFloat()
        val sinA = sin(rad).toFloat()
        val inner =
            if (heavyNotches) ringRadius - trackStroke * 0.24f
            else if (isMajor) ringRadius - trackStroke * 0.30f else ringRadius - trackStroke * 0.14f
        val outer =
            if (heavyNotches) ringRadius + trackStroke * 0.24f else ringRadius + trackStroke * 0.32f
        drawLine(
            color = if (isMajor) tickMajorColor else tickMinorColor,
            start = Offset(center.x + cosA * inner, center.y + sinA * inner),
            end = Offset(center.x + cosA * outer, center.y + sinA * outer),
            strokeWidth = if (heavyNotches) 5.5f else if (isMajor) 2.8f else 1.5f,
            cap = StrokeCap.Round,
        )
    }

    if (heavyNotches) {
        val pawlOuter = ringRadius + trackStroke * 0.68f
        val pawlInner = ringRadius + trackStroke * 0.50f
        drawLine(
            color = dimpleFill,
            start = Offset(center.x, center.y - pawlInner),
            end = Offset(center.x, center.y - pawlOuter),
            strokeWidth = 4.5f,
            cap = StrokeCap.Round,
        )
    }

    val pipRad = Math.toRadians(-90.0 + angleDeg)
    val pipCenter =
        Offset(
            center.x + cos(pipRad).toFloat() * ringRadius,
            center.y + sin(pipRad).toFloat() * ringRadius,
        )
    drawCircle(color = dimpleInner, radius = trackStroke * 0.42f, center = pipCenter)
    drawCircle(color = dimpleFill, radius = trackStroke * 0.29f, center = pipCenter)
}
