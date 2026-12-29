package com.example.di

import android.content.Context
import com.example.data.local.AppPreferences
import com.example.data.local.BddhrdDatabase
import com.example.data.repository.PijarRepository
import com.example.data.sync.SyncManager

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: BddhrdDatabase = BddhrdDatabase.getInstance(appContext)
    val preferences: AppPreferences = AppPreferences(appContext)
    val syncManager: SyncManager = SyncManager(appContext, database, preferences)
    val repository: PijarRepository = PijarRepository(database, preferences, syncManager)

    init {
        syncManager.startPeriodicSync()
    }
}
