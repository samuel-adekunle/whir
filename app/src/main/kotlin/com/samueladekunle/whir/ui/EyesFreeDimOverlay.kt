package com.samueladekunle.whir.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.samueladekunle.whir.R
import com.samueladekunle.whir.physics.FidgetProfile
import kotlin.math.abs
import kotlin.math.hypot
import kotlinx.coroutines.delay

private const val DIM_INACTIVITY_TIMEOUT_MS = 300_000L
private const val DIM_HOLD_EXIT_MS = 650L
private const val DIM_PIXEL_SHIFT_INTERVAL_MS = 60_000L
private const val DIM_SCRUB_DEG_PER_DP = 1.45

private val DimInk = Color(0xFF3A3E3C) // ~22% luminance on pure black OLED.
private val DimBorder = Color(0xFF282B2A)
private val DimFill = Color(0xFF1E2421)

@Composable
fun EyesFreeDimOverlay(
    profile: FidgetProfile,
    stillMode: Boolean,
    onDragStart: () -> Unit,
    onScrubDelta: (deltaDeg: Double, instantOmegaDegPerSec: Double) -> Unit,
    onScrubEnd: (flingOmegaDegPerSec: Double) -> Unit,
    onClickCapPress: () -> Unit,
    onExitDim: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    var lastTouchAt by remember { mutableLongStateOf(0L) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var shiftStep by remember { mutableIntStateOf(0) }

    BackHandler(onBack = onExitDim)

    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        activity?.let { act -> restoreWindowForExit(act) }
    }

    DisposableEffect(activity) {
        val window = activity?.window
        val origBrightness =
            window?.attributes?.screenBrightness
                ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        val origKeepScreenOn =
            (window?.attributes?.flags ?: 0) and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON != 0

        if (window != null) {
            val attrs = window.attributes
            attrs.screenBrightness = 0.04f
            window.attributes = attrs
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }

        onDispose {
            if (window != null) {
                val attrs = window.attributes
                attrs.screenBrightness = origBrightness
                window.attributes = attrs
                if (!origKeepScreenOn) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // 5-minute touch-inactivity timeout releases wake lock and exits Dim automatically.
    LaunchedEffect(lastTouchAt) {
        delay(DIM_INACTIVITY_TIMEOUT_MS)
        onExitDim()
    }

    // Slow pixel-shift burn-in protection for the low-luminance exit pill.
    LaunchedEffect(stillMode) {
        if (stillMode) {
            shiftStep = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(DIM_PIXEL_SHIFT_INTERVAL_MS)
            shiftStep = (shiftStep + 1) % 4
        }
    }

    val shiftOffset =
        remember(shiftStep, stillMode, density) {
            if (stillMode) {
                IntOffset.Zero
            } else {
                val dx =
                    with(density) {
                        (if (shiftStep == 1) 6.dp else if (shiftStep == 3) (-6).dp else 0.dp)
                            .roundToPx()
                    }
                val dy = with(density) { (if (shiftStep == 2) (-4).dp else 0.dp).roundToPx() }
                IntOffset(dx, dy)
            }
        }

    val systemGestures = WindowInsets.systemGestures
    val horizontalGuard =
        with(density) {
            val leftInset = systemGestures.getLeft(this, layoutDirection).toDp()
            val rightInset = systemGestures.getRight(this, layoutDirection).toDp()
            maxOf(28.dp, leftInset, rightInset)
        }

    val profileName =
        stringResource(
            when (profile) {
                FidgetProfile.CLICK_DIAL -> R.string.profile_click
                FidgetProfile.HEAVY_RATCHET -> R.string.profile_ratchet
                FidgetProfile.FREEWHEEL -> R.string.profile_freewheel
            }
        )
    val scrubDesc = stringResource(R.string.dim_scrub_a11y, profileName)
    val holdLabel = stringResource(R.string.dim_hold_to_exit)
    val exitA11y = stringResource(R.string.dim_exit_a11y)

    Box(modifier = modifier.fillMaxSize().background(Color.Black)) {
        // Center-independent scrub surface eliminates polar center singularity and edge Back
        // conflicts.
        Box(
            modifier =
                Modifier.fillMaxSize()
                    .padding(horizontal = horizontalGuard)
                    .semantics {
                        contentDescription = scrubDesc
                        customActions =
                            listOf(
                                CustomAccessibilityAction(exitA11y) {
                                    onExitDim()
                                    true
                                }
                            )
                    }
                    .pointerInput(profile) {
                        val slopPx = viewConfiguration.touchSlop
                        val degPerPx = DIM_SCRUB_DEG_PER_DP / density.density
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val activeId: PointerId = down.id
                            val startPos = down.position
                            var prevPos = startPos
                            var prevNs = down.uptimeMillis * 1_000_000L
                            val downMs = down.uptimeMillis
                            var moved = false
                            var smoothedOmega = 0.0
                            lastTouchAt++
                            onDragStart()

                            while (true) {
                                val event = awaitPointerEvent()
                                val change =
                                    event.changes.firstOrNull { it.id == activeId } ?: break
                                if (!change.pressed) {
                                    change.consume()
                                    if (!moved && change.uptimeMillis - downMs < 200L) {
                                        onClickCapPress()
                                        onScrubEnd(0.0)
                                    } else {
                                        onScrubEnd(smoothedOmega)
                                    }
                                    break
                                }
                                val pos = change.position
                                if (
                                    !moved &&
                                        hypot(pos.x - startPos.x, pos.y - startPos.y) >= slopPx
                                ) {
                                    moved = true
                                }
                                if (moved) {
                                    val dx = pos.x - prevPos.x
                                    val dy = pos.y - prevPos.y
                                    // Dominant axis gives natural horizontal or vertical thumb
                                    // scrubbing anywhere.
                                    val linear = if (abs(dx) >= abs(dy)) dx else -dy
                                    val deltaDeg = linear * degPerPx
                                    val nowNs = change.uptimeMillis * 1_000_000L
                                    val dtSec =
                                        ((nowNs - prevNs) / 1_000_000_000.0).coerceAtLeast(0.001)
                                    val instantOmega = deltaDeg / dtSec
                                    smoothedOmega = 0.65 * smoothedOmega + 0.35 * instantOmega
                                    prevPos = pos
                                    prevNs = nowNs
                                    if (deltaDeg != 0.0) {
                                        onScrubDelta(deltaDeg, smoothedOmega)
                                    }
                                }
                                change.consume()
                            }
                        }
                    }
        )

        // Low-luminance bottom press-and-hold exit pill with accessible instant Exit Dim action.
        Box(
            modifier =
                Modifier.align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 32.dp)
                    .offset { shiftOffset }
                    .heightIn(min = 48.dp)
                    .widthIn(min = 148.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .border(1.dp, DimBorder, RoundedCornerShape(24.dp))
                    .drawBehind {
                        if (holdProgress > 0f) {
                            drawRect(
                                color = DimFill,
                                topLeft = Offset.Zero,
                                size =
                                    Size(size.width * holdProgress.coerceIn(0f, 1f), size.height),
                            )
                        }
                    }
                    .semantics(mergeDescendants = true) {
                        role = Role.Button
                        contentDescription = exitA11y
                        onClick(label = exitA11y) {
                            onExitDim()
                            true
                        }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = true)
                            val activeId = down.id
                            val startMs = down.uptimeMillis
                            lastTouchAt++
                            var exited = false
                            while (true) {
                                val elapsed = android.os.SystemClock.uptimeMillis() - startMs
                                holdProgress =
                                    (elapsed.toFloat() / DIM_HOLD_EXIT_MS).coerceIn(0f, 1f)
                                if (elapsed >= DIM_HOLD_EXIT_MS && !exited) {
                                    exited = true
                                    holdProgress = 0f
                                    onExitDim()
                                    break
                                }
                                val event = withTimeoutOrNull(16L) { awaitPointerEvent() }
                                if (event != null) {
                                    val ch = event.changes.firstOrNull { it.id == activeId }
                                    if (ch == null || !ch.pressed) {
                                        ch?.consume()
                                        holdProgress = 0f
                                        break
                                    }
                                    ch.consume()
                                }
                            }
                        }
                    }
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = holdLabel,
                style = MaterialTheme.typography.labelLarge,
                color = DimInk,
            )
        }
    }
}

private fun restoreWindowForExit(activity: Activity) {
    val window = activity.window ?: return
    val attrs = window.attributes
    attrs.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
    window.attributes = attrs
    WindowCompat.getInsetsController(window, window.decorView)
        .show(WindowInsetsCompat.Type.systemBars())
}

private tailrec fun Context.findActivity(): Activity? =
    when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
