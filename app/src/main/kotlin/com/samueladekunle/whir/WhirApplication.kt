package com.samueladekunle.whir

import android.app.Application
import com.samueladekunle.whir.audio.SoundEffectsEngine
import com.samueladekunle.whir.data.SessionRepository
import com.samueladekunle.whir.data.SettingsRepository
import com.samueladekunle.whir.data.createSessionDataStore
import com.samueladekunle.whir.data.createSettingsDataStore
import com.samueladekunle.whir.data.sessionDataStoreFile
import com.samueladekunle.whir.data.settingsDataStoreFile
import com.samueladekunle.whir.haptics.HapticsEngine
import com.samueladekunle.whir.timer.CompletionAudioPlayer
import com.samueladekunle.whir.timer.TimerAlarmScheduler
import com.samueladekunle.whir.timer.TimerController
import com.samueladekunle.whir.timer.TimerNotificationManager

class WhirAppContainer(application: Application) {
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(createSettingsDataStore({ application.settingsDataStoreFile() }))
    }

    val sessionRepository: SessionRepository by lazy {
        SessionRepository(createSessionDataStore({ application.sessionDataStoreFile() }))
    }

    val hapticsEngine: HapticsEngine by lazy { HapticsEngine(application) }

    val soundEffectsEngine: SoundEffectsEngine by lazy { SoundEffectsEngine(application) }

    val alarmScheduler: TimerAlarmScheduler by lazy { TimerAlarmScheduler(application) }

    val notificationManager: TimerNotificationManager by lazy {
        TimerNotificationManager(application)
    }

    val completionAudioPlayer: CompletionAudioPlayer by lazy { CompletionAudioPlayer(application) }

    val timerController: TimerController by lazy {
        TimerController(
            context = application,
            settingsRepository = settingsRepository,
            sessionRepository = sessionRepository,
            hapticsEngine = hapticsEngine,
            alarmScheduler = alarmScheduler,
            notificationManager = notificationManager,
            audioPlayer = completionAudioPlayer,
        )
    }
}

class WhirApplication : Application() {
    val container: WhirAppContainer by lazy { WhirAppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.notificationManager.ensureChannels()
    }

    override fun onTerminate() {
        container.soundEffectsEngine.release()
        super.onTerminate()
    }
}
