package com.samueladekunle.whir.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

const val SETTINGS_DATASTORE_NAME: String = "settings"
const val SESSION_DATASTORE_NAME: String = "session"

fun createSettingsDataStore(
    fileProvider: () -> File,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        migrations = listOf(SettingsSchemaMigration()),
        scope = scope,
        produceFile = fileProvider,
    )

fun createSessionDataStore(
    fileProvider: () -> File,
    scope: CoroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
): DataStore<Preferences> =
    PreferenceDataStoreFactory.create(
        migrations = listOf(SessionSchemaMigration()),
        scope = scope,
        produceFile = fileProvider,
    )

fun Context.settingsDataStoreFile(): File = preferencesDataStoreFile(SETTINGS_DATASTORE_NAME)

fun Context.sessionDataStoreFile(): File = preferencesDataStoreFile(SESSION_DATASTORE_NAME)
