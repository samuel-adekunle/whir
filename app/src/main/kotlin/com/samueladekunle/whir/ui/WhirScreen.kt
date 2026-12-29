package com.samueladekunle.whir.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.samueladekunle.whir.R
import com.samueladekunle.whir.data.SessionStatus
import com.samueladekunle.whir.data.WhirMode
import com.samueladekunle.whir.data.WhirSession
import com.samueladekunle.whir.data.WhirSettings
import com.samueladekunle.whir.physics.FidgetProfile
import com.samueladekunle.whir.timer.TimerStateMachine
import com.samueladekunle.whir.ui.dial.FidgetDial
import com.samueladekunle.whir.ui.dial.FocusDial

@Composable
fun WhirScreen(
    settings: WhirSettings,
    session: WhirSession,
    displayRemainingMs: Long,
    showExactAlarmWarning: Boolean,
    focusAngleDegProvider: () -> Float,
    runningRotorAngleDegProvider: () -> Float,
    fidgetAngleDegProvider: () -> Float,
    stillModeActive: Boolean,
    isDimMode: Boolean,
    onSelectMode: (WhirMode) -> Unit,
    onSelectProfile: (FidgetProfile) -> Unit,
    onTaskTextChange: (String) -> Unit,
    onClearTask: () -> Unit,
    onAllowExactAlarms: () -> Unit,
    onFocusDragStart: () -> Unit,
    onFocusDragDelta: (deltaDeg: Double, instantOmegaDegPerSec: Double) -> Unit,
    onFocusDragEnd: () -> Unit,
    onRunningRotorDragStart: () -> Unit,
    onRunningRotorDragDelta: (deltaDeg: Double, instantOmegaDegPerSec: Double) -> Unit,
    onRunningRotorDragEnd: (flingOmegaDegPerSec: Double) -> Unit,
    onFocusSetMinutes: (Int) -> Unit,
    onFocusStepMinutes: (Int) -> Unit,
    onFocusCenterClick: () -> Unit,
    onFocusResume: () -> Unit,
    onFocusCancel: () -> Unit,
    onFocusPlusFive: () -> Unit,
    onFocusDone: () -> Unit,
    onFidgetDragStart: () -> Unit,
    onFidgetDragDelta: (deltaDeg: Double, instantOmegaDegPerSec: Double) -> Unit,
    onFidgetDragEnd: (flingOmegaDegPerSec: Double) -> Unit,
    onFidgetClickCapPress: () -> Unit,
    onFidgetAccessibilitySpin: () -> Unit,
    onOpenDim: () -> Unit,
    onExitDim: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (isDimMode && settings.lastMode == WhirMode.FIDGET) {
        EyesFreeDimOverlay(
            profile = settings.fidgetProfile,
            stillMode = stillModeActive,
            onDragStart = onFidgetDragStart,
            onScrubDelta = onFidgetDragDelta,
            onScrubEnd = onFidgetDragEnd,
            onClickCapPress = onFidgetClickCapPress,
            onExitDim = onExitDim,
            modifier = modifier,
        )
        return
    }

    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val resources = LocalResources.current
    var isTaskFieldFocused by remember { mutableStateOf(false) }
    var previousStatus by remember { mutableStateOf(session.status) }
    var announcement by remember { mutableStateOf("") }

    // Announce timer state transitions politely without firing on initial render or per tick.
    LaunchedEffect(session.status) {
        val prev = previousStatus
        previousStatus = session.status
        if (prev == session.status) return@LaunchedEffect
        announcement =
            when (session.status) {
                SessionStatus.RUNNING -> {
                    val spoken =
                        TimerStateMachine.formatSpokenDuration(
                            resources,
                            displayRemainingMs.takeIf { it > 0L } ?: session.totalMs,
                        )
                    if (prev == SessionStatus.PAUSED) {
                        resources.getString(R.string.a11y_announce_resumed, spoken)
                    } else {
                        resources.getString(R.string.a11y_announce_started, spoken)
                    }
                }
                SessionStatus.PAUSED -> {
                    val spoken =
                        TimerStateMachine.formatSpokenDuration(resources, session.remainingMs)
                    resources.getString(R.string.a11y_announce_paused, spoken)
                }
                SessionStatus.COMPLETED -> resources.getString(R.string.a11y_announce_completed)
                SessionStatus.IDLE ->
                    if (prev == SessionStatus.RUNNING || prev == SessionStatus.PAUSED) {
                        resources.getString(R.string.a11y_announce_cancelled)
                    } else {
                        ""
                    }
            }
    }

    val systemGestures = WindowInsets.systemGestures
    val horizontalInset =
        with(density) {
            val left = systemGestures.getLeft(this, layoutDirection).toDp()
            val right = systemGestures.getRight(this, layoutDirection).toDp()
            maxOf(28.dp, left, right)
        }

    val focusPillText =
        if (session.status == SessionStatus.RUNNING || session.status == SessionStatus.PAUSED) {
            TimerStateMachine.formatMmSs(displayRemainingMs)
        } else {
            null
        }

    Surface(
        modifier =
            modifier.fillMaxSize().focusable().onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || isTaskFieldFocused) {
                    return@onKeyEvent false
                }
                when (settings.lastMode) {
                    WhirMode.FOCUS ->
                        when (event.key) {
                            Key.DirectionUp,
                            Key.DirectionRight ->
                                if (session.status == SessionStatus.IDLE) {
                                    onFocusStepMinutes(1)
                                    true
                                } else {
                                    false
                                }
                            Key.DirectionDown,
                            Key.DirectionLeft ->
                                if (session.status == SessionStatus.IDLE) {
                                    onFocusStepMinutes(-1)
                                    true
                                } else {
                                    false
                                }
                            Key.Enter,
                            Key.NumPadEnter,
                            Key.Spacebar -> {
                                onFocusCenterClick()
                                true
                            }
                            else -> false
                        }
                    WhirMode.FIDGET ->
                        when (event.key) {
                            Key.DirectionUp,
                            Key.DirectionRight -> {
                                onFidgetAccessibilitySpin()
                                true
                            }
                            Key.DirectionDown,
                            Key.DirectionLeft -> {
                                onFidgetDragEnd(-480.0)
                                true
                            }
                            Key.Enter,
                            Key.NumPadEnter,
                            Key.Spacebar -> {
                                onFidgetClickCapPress()
                                true
                            }
                            else -> false
                        }
                }
            },
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
            Box(
                modifier =
                    Modifier.size(1.dp).align(Alignment.TopStart).semantics {
                        liveRegion = LiveRegionMode.Polite
                        if (announcement.isNotEmpty()) {
                            contentDescription = announcement
                        }
                    }
            )
            BoxWithConstraints(
                modifier =
                    Modifier.fillMaxSize().padding(horizontal = horizontalInset, vertical = 12.dp)
            ) {
                val twoPane = maxWidth >= 600.dp || (maxWidth > maxHeight && maxWidth >= 480.dp)
                val dialSize =
                    if (twoPane) {
                        minOf(maxHeight - 24.dp, maxWidth * 0.46f, 360.dp).coerceAtLeast(180.dp)
                    } else {
                        minOf(maxWidth, maxHeight * 0.56f, 332.dp).coerceAtLeast(180.dp)
                    }

                val dismissFocusAnd: (() -> Unit) -> Unit = { action ->
                    focusManager.clearFocus()
                    action()
                }

                if (twoPane) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            contentAlignment = Alignment.Center,
                        ) {
                            ActiveDial(
                                settings = settings,
                                session = session,
                                displayRemainingMs = displayRemainingMs,
                                dialSize = dialSize,
                                focusAngleDegProvider = focusAngleDegProvider,
                                runningRotorAngleDegProvider = runningRotorAngleDegProvider,
                                fidgetAngleDegProvider = fidgetAngleDegProvider,
                                stillModeActive = stillModeActive,
                                onFocusDragStart = { dismissFocusAnd(onFocusDragStart) },
                                onFocusDragDelta = onFocusDragDelta,
                                onFocusDragEnd = onFocusDragEnd,
                                onRunningRotorDragStart = onRunningRotorDragStart,
                                onRunningRotorDragDelta = onRunningRotorDragDelta,
                                onRunningRotorDragEnd = onRunningRotorDragEnd,
                                onFocusSetMinutes = onFocusSetMinutes,
                                onFocusCenterClick = { dismissFocusAnd(onFocusCenterClick) },
                                onFidgetDragStart = onFidgetDragStart,
                                onFidgetDragDelta = onFidgetDragDelta,
                                onFidgetDragEnd = onFidgetDragEnd,
                                onFidgetClickCapPress = onFidgetClickCapPress,
                                onFidgetAccessibilitySpin = onFidgetAccessibilitySpin,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                WhirTopBar(
                                    mode = settings.lastMode,
                                    focusPillText = focusPillText,
                                    focusRemainingMs = displayRemainingMs,
                                    onSelectMode = onSelectMode,
                                    onOpenDim = onOpenDim,
                                    onOpenSettings = onOpenSettings,
                                )
                                if (settings.lastMode == WhirMode.FOCUS) {
                                    if (showExactAlarmWarning) {
                                        ExactAlarmWarningBanner(onAllowClick = onAllowExactAlarms)
                                    }
                                    FocusHeaderField(
                                        session = session,
                                        onTaskTextChange = onTaskTextChange,
                                        onClearTask = onClearTask,
                                        onDone = { focusManager.clearFocus() },
                                        onTaskFieldFocusChanged = { isTaskFieldFocused = it },
                                    )
                                } else if (session.status == SessionStatus.COMPLETED) {
                                    FocusCompleteBanner(
                                        onPlusFive = onFocusPlusFive,
                                        onDone = onFocusDone,
                                    )
                                }
                            }
                            if (settings.lastMode == WhirMode.FOCUS) {
                                FocusBottomControls(
                                    status = session.status,
                                    minutes = settings.lastDurationMin,
                                    onStepMinutes = { delta ->
                                        focusManager.clearFocus()
                                        onFocusStepMinutes(delta)
                                    },
                                    onResume = onFocusResume,
                                    onCancel = onFocusCancel,
                                    onPlusFive = onFocusPlusFive,
                                    onDone = onFocusDone,
                                )
                            } else {
                                FidgetProfileBar(
                                    selectedProfile = settings.fidgetProfile,
                                    onSelectProfile = onSelectProfile,
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        WhirTopBar(
                            mode = settings.lastMode,
                            focusPillText = focusPillText,
                            focusRemainingMs = displayRemainingMs,
                            onSelectMode = onSelectMode,
                            onOpenDim = onOpenDim,
                            onOpenSettings = onOpenSettings,
                        )
                        if (settings.lastMode == WhirMode.FOCUS) {
                            if (showExactAlarmWarning) {
                                Spacer(modifier = Modifier.height(10.dp))
                                ExactAlarmWarningBanner(onAllowClick = onAllowExactAlarms)
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            FocusHeaderField(
                                session = session,
                                onTaskTextChange = onTaskTextChange,
                                onClearTask = onClearTask,
                                onDone = { focusManager.clearFocus() },
                                onTaskFieldFocusChanged = { isTaskFieldFocused = it },
                            )
                        } else if (session.status == SessionStatus.COMPLETED) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FocusCompleteBanner(onPlusFive = onFocusPlusFive, onDone = onFocusDone)
                        }
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            ActiveDial(
                                settings = settings,
                                session = session,
                                displayRemainingMs = displayRemainingMs,
                                dialSize = dialSize,
                                focusAngleDegProvider = focusAngleDegProvider,
                                runningRotorAngleDegProvider = runningRotorAngleDegProvider,
                                fidgetAngleDegProvider = fidgetAngleDegProvider,
                                stillModeActive = stillModeActive,
                                onFocusDragStart = { dismissFocusAnd(onFocusDragStart) },
                                onFocusDragDelta = onFocusDragDelta,
                                onFocusDragEnd = onFocusDragEnd,
                                onRunningRotorDragStart = onRunningRotorDragStart,
                                onRunningRotorDragDelta = onRunningRotorDragDelta,
                                onRunningRotorDragEnd = onRunningRotorDragEnd,
                                onFocusSetMinutes = onFocusSetMinutes,
                                onFocusCenterClick = { dismissFocusAnd(onFocusCenterClick) },
                                onFidgetDragStart = onFidgetDragStart,
                                onFidgetDragDelta = onFidgetDragDelta,
                                onFidgetDragEnd = onFidgetDragEnd,
                                onFidgetClickCapPress = onFidgetClickCapPress,
                                onFidgetAccessibilitySpin = onFidgetAccessibilitySpin,
                            )
                        }
                        if (settings.lastMode == WhirMode.FOCUS) {
                            FocusBottomControls(
                                status = session.status,
                                minutes = settings.lastDurationMin,
                                onStepMinutes = { delta ->
                                    focusManager.clearFocus()
                                    onFocusStepMinutes(delta)
                                },
                                onResume = onFocusResume,
                                onCancel = onFocusCancel,
                                onPlusFive = onFocusPlusFive,
                                onDone = onFocusDone,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        } else {
                            FidgetProfileBar(
                                selectedProfile = settings.fidgetProfile,
                                onSelectProfile = onSelectProfile,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusHeaderField(
    session: WhirSession,
    onTaskTextChange: (String) -> Unit,
    onClearTask: () -> Unit,
    onDone: () -> Unit,
    onTaskFieldFocusChanged: (Boolean) -> Unit,
) {
    if (session.status == SessionStatus.IDLE) {
        TaskInputField(
            taskText = session.taskText,
            onTaskTextChange = onTaskTextChange,
            onClearTask = onClearTask,
            onDone = onDone,
            onFocusChanged = onTaskFieldFocusChanged,
        )
    } else if (session.taskText.isNotBlank()) {
        ActiveTaskLabel(taskText = session.taskText)
    }
}

@Composable
private fun ActiveDial(
    settings: WhirSettings,
    session: WhirSession,
    displayRemainingMs: Long,
    dialSize: Dp,
    focusAngleDegProvider: () -> Float,
    runningRotorAngleDegProvider: () -> Float,
    fidgetAngleDegProvider: () -> Float,
    stillModeActive: Boolean,
    onFocusDragStart: () -> Unit,
    onFocusDragDelta: (Double, Double) -> Unit,
    onFocusDragEnd: () -> Unit,
    onRunningRotorDragStart: () -> Unit,
    onRunningRotorDragDelta: (Double, Double) -> Unit,
    onRunningRotorDragEnd: (Double) -> Unit,
    onFocusSetMinutes: (Int) -> Unit,
    onFocusCenterClick: () -> Unit,
    onFidgetDragStart: () -> Unit,
    onFidgetDragDelta: (Double, Double) -> Unit,
    onFidgetDragEnd: (Double) -> Unit,
    onFidgetClickCapPress: () -> Unit,
    onFidgetAccessibilitySpin: () -> Unit,
) {
    if (settings.lastMode == WhirMode.FOCUS) {
        FocusDial(
            status = session.status,
            minutes = settings.lastDurationMin,
            remainingMs = displayRemainingMs,
            totalMs = session.totalMs,
            angleDegProvider = focusAngleDegProvider,
            runningRotorAngleDegProvider = runningRotorAngleDegProvider,
            stillMode = stillModeActive,
            onDragStart = onFocusDragStart,
            onDragDelta = onFocusDragDelta,
            onDragEnd = onFocusDragEnd,
            onRunningRotorDragStart = onRunningRotorDragStart,
            onRunningRotorDragDelta = onRunningRotorDragDelta,
            onRunningRotorDragEnd = onRunningRotorDragEnd,
            onSetMinutes = onFocusSetMinutes,
            onCenterClick = onFocusCenterClick,
            maxDialSize = dialSize,
        )
    } else {
        FidgetDial(
            profile = settings.fidgetProfile,
            angleDegProvider = fidgetAngleDegProvider,
            stillMode = stillModeActive,
            onDragStart = onFidgetDragStart,
            onDragDelta = onFidgetDragDelta,
            onDragEnd = onFidgetDragEnd,
            onClickCapPress = onFidgetClickCapPress,
            onAccessibilitySpin = onFidgetAccessibilitySpin,
            maxDialSize = dialSize,
        )
    }
}
