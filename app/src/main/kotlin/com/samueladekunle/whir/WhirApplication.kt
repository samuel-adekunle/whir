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

class WhirAppContainer(application: Application) {
    val settingsRepository: SettingsRepository by lazy {
        SettingsRepository(createSettingsDataStore({ application.settingsDataStoreFile() }))
    }

    val sessionRepository: SessionRepository by lazy {
        SessionRepository(createSessionDataStore({ application.sessionDataStoreFile() }))
    }

    val hapticsEngine: HapticsEngine by lazy { HapticsEngine(application) }

    val soundEffectsEngine: SoundEffectsEngine by lazy { SoundEffectsEngine(application) }
}

class WhirApplication : Application() {
    val container: WhirAppContainer by lazy { WhirAppContainer(this) }

    override fun onTerminate() {
        container.soundEffectsEngine.release()
        super.onTerminate()
    }
}
