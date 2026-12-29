package com.samueladekunle.whir.ui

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
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.samueladekunle.whir.data.WhirMode
import com.samueladekunle.whir.data.WhirSettings
import com.samueladekunle.whir.physics.FidgetProfile
import com.samueladekunle.whir.ui.dial.FidgetDial
import com.samueladekunle.whir.ui.dial.FocusDial

@Composable
fun WhirScreen(
    settings: WhirSettings,
    taskText: String,
    focusAngleDegProvider: () -> Float,
    fidgetAngleDegProvider: () -> Float,
    stillModeActive: Boolean,
    isDimMode: Boolean,
    snackbarHostState: SnackbarHostState,
    onSelectMode: (WhirMode) -> Unit,
    onSelectProfile: (FidgetProfile) -> Unit,
    onTaskTextChange: (String) -> Unit,
    onClearTask: () -> Unit,
    onFocusDragStart: () -> Unit,
    onFocusDragDelta: (deltaDeg: Double, instantOmegaDegPerSec: Double) -> Unit,
    onFocusDragEnd: () -> Unit,
    onFocusSetMinutes: (Int) -> Unit,
    onFocusStepMinutes: (Int) -> Unit,
    onFocusStartClick: () -> Unit,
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
    val systemGestures = WindowInsets.systemGestures
    // Enforce >= 28dp horizontal clearance so edge rotary drags never fight Predictive Back.
    val horizontalInset =
        with(density) {
            val left = systemGestures.getLeft(this, layoutDirection).toDp()
            val right = systemGestures.getRight(this, layoutDirection).toDp()
            maxOf(28.dp, left, right)
        }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(modifier = Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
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
                                dialSize = dialSize,
                                focusAngleDegProvider = focusAngleDegProvider,
                                fidgetAngleDegProvider = fidgetAngleDegProvider,
                                stillModeActive = stillModeActive,
                                onFocusDragStart = { dismissFocusAnd(onFocusDragStart) },
                                onFocusDragDelta = onFocusDragDelta,
                                onFocusDragEnd = onFocusDragEnd,
                                onFocusSetMinutes = onFocusSetMinutes,
                                onFocusStartClick = { dismissFocusAnd(onFocusStartClick) },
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
                            WhirTopBar(
                                mode = settings.lastMode,
                                onSelectMode = onSelectMode,
                                onOpenDim = onOpenDim,
                                onOpenSettings = onOpenSettings,
                            )
                            if (settings.lastMode == WhirMode.FOCUS) {
                                TaskInputField(
                                    taskText = taskText,
                                    onTaskTextChange = onTaskTextChange,
                                    onClearTask = onClearTask,
                                    onDone = { focusManager.clearFocus() },
                                )
                                FocusStepperRow(
                                    minutes = settings.lastDurationMin,
                                    onStepMinutes = { delta ->
                                        focusManager.clearFocus()
                                        onFocusStepMinutes(delta)
                                    },
                                )
                            } else {
                                Spacer(modifier = Modifier.height(1.dp))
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
                            onSelectMode = onSelectMode,
                            onOpenDim = onOpenDim,
                            onOpenSettings = onOpenSettings,
                        )
                        if (settings.lastMode == WhirMode.FOCUS) {
                            Spacer(modifier = Modifier.height(14.dp))
                            TaskInputField(
                                taskText = taskText,
                                onTaskTextChange = onTaskTextChange,
                                onClearTask = onClearTask,
                                onDone = { focusManager.clearFocus() },
                            )
                        }
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            ActiveDial(
                                settings = settings,
                                dialSize = dialSize,
                                focusAngleDegProvider = focusAngleDegProvider,
                                fidgetAngleDegProvider = fidgetAngleDegProvider,
                                stillModeActive = stillModeActive,
                                onFocusDragStart = { dismissFocusAnd(onFocusDragStart) },
                                onFocusDragDelta = onFocusDragDelta,
                                onFocusDragEnd = onFocusDragEnd,
                                onFocusSetMinutes = onFocusSetMinutes,
                                onFocusStartClick = { dismissFocusAnd(onFocusStartClick) },
                                onFidgetDragStart = onFidgetDragStart,
                                onFidgetDragDelta = onFidgetDragDelta,
                                onFidgetDragEnd = onFidgetDragEnd,
                                onFidgetClickCapPress = onFidgetClickCapPress,
                                onFidgetAccessibilitySpin = onFidgetAccessibilitySpin,
                            )
                        }
                        if (settings.lastMode == WhirMode.FOCUS) {
                            FocusStepperRow(
                                minutes = settings.lastDurationMin,
                                onStepMinutes = { delta ->
                                    focusManager.clearFocus()
                                    onFocusStepMinutes(delta)
                                },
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

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 72.dp),
            )
        }
    }
}

@Composable
private fun ActiveDial(
    settings: WhirSettings,
    dialSize: androidx.compose.ui.unit.Dp,
    focusAngleDegProvider: () -> Float,
    fidgetAngleDegProvider: () -> Float,
    stillModeActive: Boolean,
    onFocusDragStart: () -> Unit,
    onFocusDragDelta: (Double, Double) -> Unit,
    onFocusDragEnd: () -> Unit,
    onFocusSetMinutes: (Int) -> Unit,
    onFocusStartClick: () -> Unit,
    onFidgetDragStart: () -> Unit,
    onFidgetDragDelta: (Double, Double) -> Unit,
    onFidgetDragEnd: (Double) -> Unit,
    onFidgetClickCapPress: () -> Unit,
    onFidgetAccessibilitySpin: () -> Unit,
) {
    if (settings.lastMode == WhirMode.FOCUS) {
        FocusDial(
            minutes = settings.lastDurationMin,
            angleDegProvider = focusAngleDegProvider,
            stillMode = stillModeActive,
            onDragStart = onFocusDragStart,
            onDragDelta = onFocusDragDelta,
            onDragEnd = onFocusDragEnd,
            onSetMinutes = onFocusSetMinutes,
            onStartClick = onFocusStartClick,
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
