package com.notch.app

import android.app.Application
import com.notch.app.data.NotchRepository
import com.notch.app.data.local.NotchDatabase
import com.notch.app.data.prefs.AppPreferences
import com.notch.app.sync.GoogleSheetsSyncClient
import com.notch.app.sync.LocalBackupManager

class NotchApplication : Application() {

    lateinit var repository: NotchRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = NotchDatabase.getInstance(this)
        val preferences = AppPreferences(this)
        val backupManager = LocalBackupManager(this)
        val sheetsClient = GoogleSheetsSyncClient()
        repository = NotchRepository(
            dao = database.notchDao(),
            preferences = preferences,
            backupManager = backupManager,
            sheetsClient = sheetsClient
        )
    }
}
