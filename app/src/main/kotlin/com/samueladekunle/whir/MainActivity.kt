package com.samueladekunle.whir

import android.Manifest
import android.animation.ValueAnimator
import android.app.UiModeManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.samueladekunle.whir.data.SessionStatus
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
import com.samueladekunle.whir.timer.TimerController
import com.samueladekunle.whir.timer.TimerStateMachine
import com.samueladekunle.whir.ui.SettingsModalSheet
import com.samueladekunle.whir.ui.WhirScreen
import com.samueladekunle.whir.ui.buildDiagnostics
import com.samueladekunle.whir.ui.readSigningCertSha256
import com.samueladekunle.whir.ui.theme.WhirTheme
import com.samueladekunle.whir.ui.theme.isEffectiveDarkTheme
import kotlin.math.abs
import kotlinx.coroutines.delay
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
        val certSha256 = readSigningCertSha256(this)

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
            val notifPermLauncher =
                rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { granted ->
                    if (granted) {
                        scope.launch { appContainer.timerController.refreshNotification() }
                    }
                }

            var taskDraft by remember { mutableStateOf("") }
            var taskDraftDirty by remember { mutableStateOf(false) }

            var showSettings by remember { mutableStateOf(false) }
            var isDimMode by remember { mutableStateOf(false) }
            var animatorsEnabled by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
            var systemContrast by remember { mutableFloatStateOf(readSystemContrast()) }
            var canExactAlarms by remember {
                mutableStateOf(appContainer.alarmScheduler.canScheduleExactAlarms())
            }
            var displayRemainingMs by remember { mutableLongStateOf(0L) }

            val focusAngleDeg = remember {
                mutableFloatStateOf(
                    FocusDialMath.minutesToAngleDeg(settings.lastDurationMin).toFloat()
                )
            }
            var focusRawAngleDeg by remember {
                mutableDoubleStateOf(FocusDialMath.minutesToAngleDeg(settings.lastDurationMin))
            }
            var isFocusDragging by remember { mutableStateOf(false) }

            val runningRotorAngleDeg = remember { mutableFloatStateOf(0f) }
            var runningRotorState by remember { mutableStateOf(RotorState()) }
            var runningRotorActive by remember { mutableStateOf(false) }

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

            // Hold FLAG_KEEP_SCREEN_ON only while Focus is RUNNING (Dim overlay manages its own).
            DisposableEffect(settings.keepScreenOn, session.status, isDimMode) {
                val keepOn =
                    !isDimMode && settings.keepScreenOn && session.status == SessionStatus.RUNNING
                if (keepOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else if (!isDimMode) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    if (!isDimMode) {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }
            }

            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                animatorsEnabled = ValueAnimator.areAnimatorsEnabled()
                systemContrast = readSystemContrast()
                canExactAlarms = appContainer.alarmScheduler.canScheduleExactAlarms()
                scope.launch {
                    appContainer.timerController.reconcileSystemState(
                        TimerController.REASON_APP_RESUME
                    )
                }
            }

            LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
                if (taskDraftDirty) {
                    val snapshot = taskDraft
                    taskDraftDirty = false
                    scope.launch { appContainer.sessionRepository.setTaskText(snapshot) }
                }
            }

            LaunchedEffect(session.taskText, session.status) {
                if (!taskDraftDirty) {
                    taskDraft = session.taskText
                }
            }

            LaunchedEffect(taskDraft, taskDraftDirty) {
                if (taskDraftDirty) {
                    delay(150L)
                    appContainer.sessionRepository.setTaskText(taskDraft)
                    taskDraftDirty = false
                }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            // 1-second aligned countdown ticker runs only while visible; hands off atomically at 0.
            LaunchedEffect(
                lifecycleOwner,
                session.status,
                session.sessionId,
                session.endElapsedRealtime,
            ) {
                when (session.status) {
                    SessionStatus.RUNNING -> {
                        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                            while (true) {
                                val rem =
                                    TimerStateMachine.remainingMsAt(
                                        session,
                                        SystemClock.elapsedRealtime(),
                                    )
                                displayRemainingMs = rem
                                if (rem <= 0L) {
                                    appContainer.timerController.handleExpiry(
                                        expectedSessionId = session.sessionId,
                                        postNotification = true,
                                    )
                                    break
                                }
                                val nextTickDelay = ((rem - 1L) % 1000L) + 17L
                                delay(nextTickDelay)
                            }
                        }
                    }
                    SessionStatus.PAUSED -> displayRemainingMs = session.remainingMs
                    SessionStatus.COMPLETED,
                    SessionStatus.IDLE -> displayRemainingMs = 0L
                }
            }

            LaunchedEffect(settings.lastDurationMin, isFocusDragging) {
                if (!isFocusDragging) {
                    val snapped = FocusDialMath.snapToMinute(settings.lastDurationMin)
                    focusRawAngleDeg = snapped
                    focusAngleDeg.floatValue = snapped.toFloat()
                }
            }

            fun requestNotifPermissionIfNeeded() {
                if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !settings.notificationPrompted &&
                        !appContainer.notificationManager.canPostNotifications()
                ) {
                    scope.launch { appContainer.settingsRepository.setNotificationPrompted(true) }
                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            LaunchedEffect(pendingShortcutAction) {
                when (pendingShortcutAction) {
                    ACTION_OPEN_FIDGET -> {
                        appContainer.settingsRepository.setLastMode(WhirMode.FIDGET)
                        isDimMode = false
                        pendingShortcutAction = null
                    }
                    ACTION_START_25_MIN -> {
                        appContainer.settingsRepository.setLastMode(WhirMode.FOCUS)
                        isDimMode = false
                        if (taskDraftDirty) {
                            appContainer.sessionRepository.setTaskText(taskDraft)
                            taskDraftDirty = false
                        }
                        appContainer.timerController.start(25)
                        requestNotifPermissionIfNeeded()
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

            // Event-driven physics frame loop for Fidget mode (0 fps when resting).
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

            // Event-driven physics loop for the decoupled Focus RUNNING inner rotor.
            LaunchedEffect(runningRotorActive, stillModeActive) {
                if (!runningRotorActive || stillModeActive) {
                    if (stillModeActive && runningRotorActive) {
                        runningRotorState = RotorPhysicsEngine.brake(runningRotorState)
                        runningRotorActive = false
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
                        RotorPhysicsEngine.step(runningRotorState, FidgetProfile.CLICK_DIAL, dtSec)
                    runningRotorState = next
                    runningRotorAngleDeg.floatValue = next.normalizedAngleDeg
                    dispatchEvents(events, FidgetProfile.CLICK_DIAL)
                    if (RotorPhysicsEngine.isSleeping(next, FidgetProfile.CLICK_DIAL)) {
                        runningRotorActive = false
                        break
                    }
                }
            }

            val showExactAlarmWarning =
                Build.VERSION.SDK_INT in Build.VERSION_CODES.S..Build.VERSION_CODES.S_V2 &&
                    !canExactAlarms

            WhirTheme(
                themeMode = settings.themeMode,
                pureBlackAmoled = settings.pureBlackAmoled,
                highContrast = systemContrast >= 0.5f,
            ) {
                WhirScreen(
                    settings = settings,
                    session =
                        if (session.status == SessionStatus.IDLE) session.copy(taskText = taskDraft)
                        else session,
                    displayRemainingMs = displayRemainingMs,
                    showExactAlarmWarning = showExactAlarmWarning,
                    focusAngleDegProvider = { focusAngleDeg.floatValue },
                    runningRotorAngleDegProvider = { runningRotorAngleDeg.floatValue },
                    fidgetAngleDegProvider = { fidgetAngleDeg.floatValue },
                    stillModeActive = stillModeActive,
                    isDimMode = isDimMode,
                    onSelectMode = { mode ->
                        if (mode != settings.lastMode) {
                            isDimMode = false
                            rotorState = RotorPhysicsEngine.brake(rotorState)
                            rotorRunning = false
                            runningRotorState = RotorPhysicsEngine.brake(runningRotorState)
                            runningRotorActive = false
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
                        taskDraft = text
                        taskDraftDirty = true
                    },
                    onClearTask = {
                        taskDraft = ""
                        taskDraftDirty = false
                        scope.launch { appContainer.sessionRepository.clearTaskText() }
                    },
                    onAllowExactAlarms = {
                        try {
                            startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                        } catch (_: Throwable) {}
                    },
                    onFocusDragStart = { isFocusDragging = true },
                    onFocusDragDelta = { deltaDeg, instantOmega ->
                        val velNorm = (abs(instantOmega) / 480.0).toFloat().coerceIn(0.2f, 1.0f)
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
                    onRunningRotorDragStart = {
                        runningRotorActive = false
                        runningRotorState = RotorPhysicsEngine.startDrag(runningRotorState)
                    },
                    onRunningRotorDragDelta = { deltaDeg, instantOmega ->
                        val (next, events) =
                            RotorPhysicsEngine.applyDragDelta(
                                state = runningRotorState,
                                profile = FidgetProfile.CLICK_DIAL,
                                deltaDeg = deltaDeg,
                                instantOmegaDegPerSec = instantOmega,
                            )
                        runningRotorState = next
                        runningRotorAngleDeg.floatValue = next.normalizedAngleDeg
                        dispatchEvents(events, FidgetProfile.CLICK_DIAL)
                    },
                    onRunningRotorDragEnd = { flingOmega ->
                        val released = RotorPhysicsEngine.releaseDrag(runningRotorState, flingOmega)
                        runningRotorState = released
                        runningRotorActive =
                            !stillModeActive &&
                                !RotorPhysicsEngine.isSleeping(released, FidgetProfile.CLICK_DIAL)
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
                    onFocusCenterClick = {
                        appContainer.hapticsEngine.play(
                            HapticCue.CLICK_CAP,
                            settings.hapticStrength,
                            0.85f,
                            bypassRateLimit = true,
                        )
                        appContainer.soundEffectsEngine.playClickCap(
                            settings.dialMicroClicksEnabled
                        )
                        when (session.status) {
                            SessionStatus.IDLE -> {
                                val pendingTask = if (taskDraftDirty) taskDraft else null
                                taskDraftDirty = false
                                scope.launch {
                                    if (pendingTask != null) {
                                        appContainer.sessionRepository.setTaskText(pendingTask)
                                    }
                                    appContainer.timerController.start(settings.lastDurationMin)
                                }
                                requestNotifPermissionIfNeeded()
                            }
                            SessionStatus.RUNNING -> {
                                runningRotorActive = false
                                runningRotorState = RotorPhysicsEngine.brake(runningRotorState)
                                scope.launch { appContainer.timerController.pause() }
                            }
                            SessionStatus.PAUSED -> {
                                scope.launch { appContainer.timerController.resume() }
                            }
                            SessionStatus.COMPLETED -> {
                                scope.launch { appContainer.timerController.done() }
                            }
                        }
                    },
                    onFocusResume = { scope.launch { appContainer.timerController.resume() } },
                    onFocusCancel = { scope.launch { appContainer.timerController.cancel() } },
                    onFocusPlusFive = {
                        scope.launch { appContainer.timerController.plusFiveMin() }
                    },
                    onFocusDone = { scope.launch { appContainer.timerController.done() } },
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
                                abs(flingOmega) > 220.0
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
                    val diagnostics =
                        buildDiagnostics(
                            versionName = versionName,
                            versionCode = versionCode,
                            certSha256 = certSha256,
                            hapticCapabilities = appContainer.hapticsEngine.capabilities,
                            exactAlarmsGranted =
                                appContainer.alarmScheduler.canScheduleExactAlarms(),
                            notificationsGranted =
                                appContainer.notificationManager.canPostNotifications(),
                            promotedLiveUpdatesEligible =
                                appContainer.notificationManager.canPostPromotedNotifications(),
                        )
                    SettingsModalSheet(
                        settings = settings,
                        status = status,
                        diagnostics = diagnostics,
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

    private fun readSystemContrast(): Float =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            getSystemService(UiModeManager::class.java)?.contrast ?: 0f
        } else {
            0f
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
