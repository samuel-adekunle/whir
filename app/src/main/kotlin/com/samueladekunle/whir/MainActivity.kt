package com.samueladekunle.whir

import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samueladekunle.whir.data.StillMode
import com.samueladekunle.whir.data.WhirMode
import com.samueladekunle.whir.data.WhirSession
import com.samueladekunle.whir.data.WhirSettings
import com.samueladekunle.whir.haptics.HapticCue
import com.samueladekunle.whir.physics.FidgetProfile
import com.samueladekunle.whir.physics.FocusDialMath
import com.samueladekunle.whir.physics.RotorEvent
import com.samueladekunle.whir.physics.RotorPhysicsEngine
import com.samueladekunle.whir.physics.RotorState
import com.samueladekunle.whir.ui.SettingsModalSheet
import com.samueladekunle.whir.ui.WhirScreen
import com.samueladekunle.whir.ui.theme.WhirTheme
import com.samueladekunle.whir.ui.theme.isEffectiveDarkTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    companion object {
        const val ACTION_START_25_MIN = "com.samueladekunle.whir.action.START_25_MIN"
        const val ACTION_OPEN_FIDGET = "com.samueladekunle.whir.action.OPEN_FIDGET"
    }

    private var pendingShortcutAction by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingShortcutAction = intent?.action
        val appContainer = (application as WhirApplication).container
        val (versionName, versionCode) = installedVersionInfo()

        setContent {
            val settings by
                appContainer.settingsRepository.settings.collectAsStateWithLifecycle(
                    initialValue = WhirSettings()
                )
            val session by
                appContainer.sessionRepository.session.collectAsStateWithLifecycle(
                    initialValue = WhirSession()
                )
            val scope = rememberCoroutineScope()
            val snackbarHostState = remember { SnackbarHostState() }

            var showSettings by remember { mutableStateOf(false) }
            var isDimMode by remember { mutableStateOf(false) }
            var animatorsEnabled by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }

            // Draw-phase angle holders prevent 120 Hz screen recompositions.
            val focusAngleDeg = remember {
                mutableFloatStateOf(
                    FocusDialMath.minutesToAngleDeg(settings.lastDurationMin).toFloat()
                )
            }
            var focusRawAngleDeg by remember {
                mutableDoubleStateOf(FocusDialMath.minutesToAngleDeg(settings.lastDurationMin))
            }
            var isFocusDragging by remember { mutableStateOf(false) }

            val fidgetAngleDeg = remember { mutableFloatStateOf(0f) }
            var rotorState by remember { mutableStateOf(RotorState()) }
            var rotorRunning by remember { mutableStateOf(false) }

            val stillModeActive =
                when (settings.stillMode) {
                    StillMode.AUTO -> !animatorsEnabled
                    StillMode.ON -> true
                    StillMode.OFF -> false
                }

            val effectiveDark = isEffectiveDarkTheme(settings.themeMode) || isDimMode
            SideEffect {
                val style =
                    if (effectiveDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                animatorsEnabled = ValueAnimator.areAnimatorsEnabled()
            }

            // Keep visual Focus angle synced when persisted duration changes externally.
            LaunchedEffect(settings.lastDurationMin, isFocusDragging) {
                if (!isFocusDragging) {
                    val snapped = FocusDialMath.snapToMinute(settings.lastDurationMin)
                    focusRawAngleDeg = snapped
                    focusAngleDeg.floatValue = snapped.toFloat()
                }
            }

            // Handle static launcher shortcuts cleanly without forcing extra permissions.
            LaunchedEffect(pendingShortcutAction) {
                when (pendingShortcutAction) {
                    ACTION_OPEN_FIDGET -> {
                        appContainer.settingsRepository.setLastMode(WhirMode.FIDGET)
                        isDimMode = false
                        pendingShortcutAction = null
                    }
                    ACTION_START_25_MIN -> {
                        appContainer.settingsRepository.setLastMode(WhirMode.FOCUS)
                        appContainer.settingsRepository.setLastDurationMin(25)
                        isDimMode = false
                        snackbarHostState.showSnackbar(getString(R.string.focus_start_m2_hint, 25))
                        pendingShortcutAction = null
                    }
                }
            }

            fun dispatchEvents(events: List<RotorEvent>, profile: FidgetProfile?) {
                for (event in events) {
                    when (event) {
                        is RotorEvent.WallHit -> {
                            appContainer.hapticsEngine.play(
                                HapticCue.WALL_HIT,
                                settings.hapticStrength,
                                0.9f,
                            )
                            appContainer.soundEffectsEngine.playRatchet(
                                settings.dialMicroClicksEnabled,
                                0.7f,
                            )
                        }
                        is RotorEvent.BearingTick -> {
                            appContainer.hapticsEngine.play(
                                HapticCue.BEARING_TICK,
                                settings.hapticStrength,
                                event.velocityNorm,
                            )
                            appContainer.soundEffectsEngine.playClick(
                                settings.dialMicroClicksEnabled,
                                event.velocityNorm * 0.6f,
                            )
                        }
                        is RotorEvent.DetentCrossed -> {
                            val cue =
                                when (profile) {
                                    FidgetProfile.HEAVY_RATCHET -> HapticCue.RATCHET_SNAP
                                    FidgetProfile.CLICK_DIAL,
                                    null ->
                                        if (event.isMajor) HapticCue.MAJOR_TICK
                                        else HapticCue.LIGHT_TICK
                                    FidgetProfile.FREEWHEEL -> HapticCue.BEARING_TICK
                                }
                            appContainer.hapticsEngine.play(
                                cue,
                                settings.hapticStrength,
                                event.velocityNorm,
                            )
                            if (profile == FidgetProfile.HEAVY_RATCHET) {
                                appContainer.soundEffectsEngine.playRatchet(
                                    settings.dialMicroClicksEnabled,
                                    event.velocityNorm,
                                )
                            } else {
                                appContainer.soundEffectsEngine.playClick(
                                    settings.dialMicroClicksEnabled,
                                    event.velocityNorm,
                                )
                            }
                        }
                    }
                }
            }

            // Event-driven physics frame loop: suspends completely at 0 fps once resting.
            LaunchedEffect(rotorRunning, settings.fidgetProfile, stillModeActive) {
                if (!rotorRunning || stillModeActive) {
                    if (stillModeActive && rotorRunning) {
                        rotorState = RotorPhysicsEngine.brake(rotorState)
                        rotorRunning = false
                    }
                    return@LaunchedEffect
                }
                var prevNanos = 0L
                while (true) {
                    val frameNanos = withFrameNanos { it }
                    if (prevNanos == 0L) {
                        prevNanos = frameNanos
                        continue
                    }
                    val dtSec = (frameNanos - prevNanos) / 1_000_000_000.0
                    prevNanos = frameNanos
                    val (next, events) =
                        RotorPhysicsEngine.step(rotorState, settings.fidgetProfile, dtSec)
                    rotorState = next
                    fidgetAngleDeg.floatValue = next.normalizedAngleDeg
                    dispatchEvents(events, settings.fidgetProfile)
                    if (RotorPhysicsEngine.isSleeping(next, settings.fidgetProfile)) {
                        rotorRunning = false
                        break
                    }
                }
            }

            WhirTheme(
                themeMode = settings.themeMode,
                pureBlackAmoled = settings.pureBlackAmoled,
            ) {
                WhirScreen(
                    settings = settings,
                    taskText = session.taskText,
                    focusAngleDegProvider = { focusAngleDeg.floatValue },
                    fidgetAngleDegProvider = { fidgetAngleDeg.floatValue },
                    stillModeActive = stillModeActive,
                    isDimMode = isDimMode,
                    snackbarHostState = snackbarHostState,
                    onSelectMode = { mode ->
                        if (mode != settings.lastMode) {
                            isDimMode = false
                            rotorState = RotorPhysicsEngine.brake(rotorState)
                            rotorRunning = false
                            scope.launch { appContainer.settingsRepository.setLastMode(mode) }
                        }
                    },
                    onSelectProfile = { profile ->
                        rotorState =
                            RotorState(
                                angleDeg = rotorState.angleDeg,
                                omegaDegPerSec = 0.0,
                                isDragging = false,
                                activeDetentIndex =
                                    RotorPhysicsEngine.initialIndex(rotorState.angleDeg, profile),
                            )
                        rotorRunning = false
                        fidgetAngleDeg.floatValue = rotorState.normalizedAngleDeg
                        appContainer.hapticsEngine.play(
                            HapticCue.CLICK_CAP,
                            settings.hapticStrength,
                            0.75f,
                            bypassRateLimit = true,
                        )
                        scope.launch { appContainer.settingsRepository.setFidgetProfile(profile) }
                    },
                    onTaskTextChange = { text ->
                        scope.launch { appContainer.sessionRepository.setTaskText(text) }
                    },
                    onClearTask = {
                        scope.launch { appContainer.sessionRepository.clearTaskText() }
                    },
                    onFocusDragStart = { isFocusDragging = true },
                    onFocusDragDelta = { deltaDeg, instantOmega ->
                        val velNorm =
                            (kotlin.math.abs(instantOmega) / 480.0).toFloat().coerceIn(0.2f, 1.0f)
                        val result =
                            FocusDialMath.applyAngleDelta(
                                currentAngleDeg = focusRawAngleDeg,
                                previousMinutes = settings.lastDurationMin,
                                deltaDeg = deltaDeg,
                                velocityNorm = velNorm,
                            )
                        focusRawAngleDeg = result.rawAngleDeg
                        focusAngleDeg.floatValue = result.rawAngleDeg.toFloat()
                        dispatchEvents(result.events, profile = null)
                        if (result.minutes != settings.lastDurationMin) {
                            scope.launch {
                                appContainer.settingsRepository.setLastDurationMin(result.minutes)
                            }
                        }
                    },
                    onFocusDragEnd = {
                        isFocusDragging = false
                        val snapped = FocusDialMath.snapToMinute(settings.lastDurationMin)
                        focusRawAngleDeg = snapped
                        focusAngleDeg.floatValue = snapped.toFloat()
                    },
                    onFocusSetMinutes = { minutes ->
                        val clamped =
                            minutes.coerceIn(FocusDialMath.MIN_MINUTES, FocusDialMath.MAX_MINUTES)
                        val snapped = FocusDialMath.snapToMinute(clamped)
                        focusRawAngleDeg = snapped
                        focusAngleDeg.floatValue = snapped.toFloat()
                        scope.launch { appContainer.settingsRepository.setLastDurationMin(clamped) }
                    },
                    onFocusStepMinutes = { delta ->
                        val result = FocusDialMath.applyMinuteDelta(settings.lastDurationMin, delta)
                        focusRawAngleDeg = result.rawAngleDeg
                        focusAngleDeg.floatValue = result.rawAngleDeg.toFloat()
                        dispatchEvents(result.events, profile = null)
                        scope.launch {
                            appContainer.settingsRepository.setLastDurationMin(result.minutes)
                        }
                    },
                    onFocusStartClick = {
                        appContainer.hapticsEngine.play(
                            HapticCue.CLICK_CAP,
                            settings.hapticStrength,
                            0.85f,
                            bypassRateLimit = true,
                        )
                        appContainer.soundEffectsEngine.playClickCap(
                            settings.dialMicroClicksEnabled
                        )
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                getString(R.string.focus_start_m2_hint, settings.lastDurationMin)
                            )
                        }
                    },
                    onFidgetDragStart = {
                        rotorRunning = false
                        rotorState = RotorPhysicsEngine.startDrag(rotorState)
                    },
                    onFidgetDragDelta = { deltaDeg, instantOmega ->
                        val (next, events) =
                            RotorPhysicsEngine.applyDragDelta(
                                state = rotorState,
                                profile = settings.fidgetProfile,
                                deltaDeg = deltaDeg,
                                instantOmegaDegPerSec = instantOmega,
                            )
                        rotorState = next
                        fidgetAngleDeg.floatValue = next.normalizedAngleDeg
                        dispatchEvents(events, settings.fidgetProfile)
                    },
                    onFidgetDragEnd = { flingOmega ->
                        val released = RotorPhysicsEngine.releaseDrag(rotorState, flingOmega)
                        rotorState = released
                        if (
                            !stillModeActive &&
                                settings.fidgetProfile == FidgetProfile.FREEWHEEL &&
                                kotlin.math.abs(flingOmega) > 220.0
                        ) {
                            appContainer.hapticsEngine.play(
                                HapticCue.FREEWHEEL_IMPULSE,
                                settings.hapticStrength,
                                0.7f,
                                bypassRateLimit = true,
                            )
                        }
                        rotorRunning =
                            !stillModeActive &&
                                !RotorPhysicsEngine.isSleeping(released, settings.fidgetProfile)
                    },
                    onFidgetClickCapPress = {
                        rotorRunning = false
                        rotorState = RotorPhysicsEngine.brake(rotorState)
                        appContainer.hapticsEngine.play(
                            HapticCue.CLICK_CAP,
                            settings.hapticStrength,
                            0.95f,
                            bypassRateLimit = true,
                        )
                        appContainer.soundEffectsEngine.playClickCap(
                            settings.dialMicroClicksEnabled
                        )
                    },
                    onFidgetAccessibilitySpin = {
                        val impulse =
                            if (settings.fidgetProfile == FidgetProfile.FREEWHEEL) 780.0 else 360.0
                        rotorState = RotorPhysicsEngine.releaseDrag(rotorState, impulse)
                        rotorRunning = !stillModeActive
                        appContainer.hapticsEngine.play(
                            HapticCue.CLICK_CAP,
                            settings.hapticStrength,
                            0.8f,
                            bypassRateLimit = true,
                        )
                    },
                    onOpenDim = { isDimMode = true },
                    onExitDim = { isDimMode = false },
                    onOpenSettings = { showSettings = true },
                )

                if (showSettings) {
                    val status =
                        appContainer.hapticsEngine.systemStatus(
                            strength = settings.hapticStrength,
                            chimeEnabled = settings.completionChimeEnabled,
                        )
                    SettingsModalSheet(
                        settings = settings,
                        status = status,
                        versionName = versionName,
                        versionCode = versionCode,
                        onDismiss = { showSettings = false },
                        onHapticStrengthChange = { strength ->
                            scope.launch {
                                appContainer.settingsRepository.setHapticStrength(strength)
                            }
                        },
                        onTestFeel = {
                            appContainer.hapticsEngine.play(
                                HapticCue.COMPLETION_SETTLE,
                                settings.hapticStrength,
                                0.9f,
                                bypassRateLimit = true,
                            )
                            appContainer.soundEffectsEngine.playChimePreview(
                                settings.completionChimeEnabled
                            )
                        },
                        onMicroClicksChange = { enabled ->
                            scope.launch {
                                appContainer.settingsRepository.setDialMicroClicks(enabled)
                            }
                        },
                        onCompletionChimeChange = { enabled ->
                            scope.launch {
                                appContainer.settingsRepository.setCompletionChime(enabled)
                            }
                        },
                        onKeepScreenOnChange = { enabled ->
                            scope.launch {
                                appContainer.settingsRepository.setKeepScreenOn(enabled)
                            }
                        },
                        onThemeModeChange = { mode ->
                            scope.launch { appContainer.settingsRepository.setThemeMode(mode) }
                        },
                        onPureBlackAmoledChange = { enabled ->
                            scope.launch {
                                appContainer.settingsRepository.setPureBlackAmoled(enabled)
                            }
                        },
                        onStillModeChange = { mode ->
                            scope.launch { appContainer.settingsRepository.setStillMode(mode) }
                        },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingShortcutAction = intent.action
    }

    private fun installedVersionInfo(): Pair<String, Long> {
        val info =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION") packageManager.getPackageInfo(packageName, 0)
            }
        return info.versionName.orEmpty() to info.longVersionCode
    }
}
