package com.notch.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.notch.app.data.model.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.notchDataStore: DataStore<Preferences> by preferencesDataStore(name = "notch_prefs")

data class UserSettings(
    val unitSystem: UnitSystem = UnitSystem.IMPERIAL,
    val driveFileId: String? = null,
    val driveFileName: String = "notch.json",
    val driveFolderId: String? = null,
    val driveConnected: Boolean = false,
    val lastSyncedAtEpochMs: Long? = null,
    val autoSyncOnChange: Boolean = true,
    val deviceId: String = ""
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val DRIVE_FILE_ID = stringPreferencesKey("drive_file_id")
        val DRIVE_FILE_NAME = stringPreferencesKey("drive_file_name")
        val DRIVE_FOLDER_ID = stringPreferencesKey("drive_folder_id")
        val DRIVE_CONNECTED = booleanPreferencesKey("drive_connected")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val DEVICE_ID = stringPreferencesKey("device_id")
    }

    val settingsFlow: Flow<UserSettings> = context.notchDataStore.data.map { prefs ->
        UserSettings(
            unitSystem = UnitSystem.fromStorage(prefs[Keys.UNIT_SYSTEM]),
            driveFileId = prefs[Keys.DRIVE_FILE_ID],
            driveFileName = prefs[Keys.DRIVE_FILE_NAME] ?: "notch.json",
            driveFolderId = prefs[Keys.DRIVE_FOLDER_ID],
            driveConnected = prefs[Keys.DRIVE_CONNECTED] ?: false,
            lastSyncedAtEpochMs = prefs[Keys.LAST_SYNCED_AT],
            autoSyncOnChange = prefs[Keys.AUTO_SYNC] ?: true,
            deviceId = prefs[Keys.DEVICE_ID] ?: ""
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val current = context.notchDataStore.data.first()[Keys.DEVICE_ID]
        if (!current.isNullOrBlank()) return current
        val created = UUID.randomUUID().toString()
        context.notchDataStore.edit { it[Keys.DEVICE_ID] = created }
        return created
    }

    suspend fun setUnitSystem(unitSystem: UnitSystem) {
        context.notchDataStore.edit { it[Keys.UNIT_SYSTEM] = unitSystem.storageValue }
    }

    suspend fun setAutoSyncOnChange(enabled: Boolean) {
        context.notchDataStore.edit { it[Keys.AUTO_SYNC] = enabled }
    }

    suspend fun setDriveConnection(
        fileId: String,
        fileName: String = "notch.json",
        folderId: String? = null
    ) {
        context.notchDataStore.edit {
            it[Keys.DRIVE_FILE_ID] = fileId
            it[Keys.DRIVE_FILE_NAME] = fileName
            if (folderId != null) {
                it[Keys.DRIVE_FOLDER_ID] = folderId
            }
            it[Keys.DRIVE_CONNECTED] = true
        }
    }

    suspend fun setLastSyncedAt(epochMs: Long) {
        context.notchDataStore.edit { it[Keys.LAST_SYNCED_AT] = epochMs }
    }

    suspend fun clearDriveConnection() {
        context.notchDataStore.edit {
            it.remove(Keys.DRIVE_FILE_ID)
            it.remove(Keys.DRIVE_FOLDER_ID)
            it[Keys.DRIVE_CONNECTED] = false
        }
    }
}
