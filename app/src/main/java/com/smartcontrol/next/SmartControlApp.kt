package com.smartcontrol.next

import android.app.Application
import com.smartcontrol.next.data.SmartControlRepository
import com.smartcontrol.next.data.db.AppDatabase
import com.smartcontrol.next.data.prefs.SettingsStore

class SmartControlApp : Application() {
    lateinit var repository: SmartControlRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.build(this)
        val settingsStore = SettingsStore(this)
        repository = SmartControlRepository(database, settingsStore)
    }
}
