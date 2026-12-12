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
    val sheetWebAppUrl: String? = null,
    val sheetSyncSecret: String? = null,
    val sheetName: String = "Google Sheet",
    val sheetConnected: Boolean = false,
    val lastSyncedAtEpochMs: Long? = null,
    val autoSyncOnChange: Boolean = true,
    val deviceId: String = ""
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val SHEET_WEB_APP_URL = stringPreferencesKey("sheet_web_app_url")
        val SHEET_SYNC_SECRET = stringPreferencesKey("sheet_sync_secret")
        val SHEET_NAME = stringPreferencesKey("sheet_name")
        val SHEET_CONNECTED = booleanPreferencesKey("sheet_connected")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val DEVICE_ID = stringPreferencesKey("device_id")
    }

    val settingsFlow: Flow<UserSettings> = context.notchDataStore.data.map { prefs ->
        UserSettings(
            unitSystem = UnitSystem.fromStorage(prefs[Keys.UNIT_SYSTEM]),
            sheetWebAppUrl = prefs[Keys.SHEET_WEB_APP_URL],
            sheetSyncSecret = prefs[Keys.SHEET_SYNC_SECRET],
            sheetName = prefs[Keys.SHEET_NAME] ?: "Google Sheet",
            sheetConnected = prefs[Keys.SHEET_CONNECTED] ?: false,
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

    suspend fun setSheetConnection(
        webAppUrl: String,
        secret: String,
        sheetName: String
    ) {
        context.notchDataStore.edit {
            it[Keys.SHEET_WEB_APP_URL] = webAppUrl.trim()
            it[Keys.SHEET_SYNC_SECRET] = secret.trim()
            it[Keys.SHEET_NAME] = sheetName
            it[Keys.SHEET_CONNECTED] = true
        }
    }

    suspend fun setLastSyncedAt(epochMs: Long) {
        context.notchDataStore.edit { it[Keys.LAST_SYNCED_AT] = epochMs }
    }

    suspend fun clearSheetConnection() {
        context.notchDataStore.edit {
            it.remove(Keys.SHEET_WEB_APP_URL)
            it.remove(Keys.SHEET_SYNC_SECRET)
            it.remove(Keys.SHEET_NAME)
            it[Keys.SHEET_CONNECTED] = false
        }
    }
}
