package com.example.di

import android.content.Context
import com.example.data.local.AppPreferences
import com.example.data.local.BddhrdDatabase
import com.example.data.repository.PijarRepository
import com.example.data.sync.SyncManager
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: BddhrdDatabase = BddhrdDatabase.getInstance(appContext)
    val preferences: AppPreferences = AppPreferences(appContext)
    val syncManager: SyncManager = SyncManager(appContext, database, preferences)
    val repository: PijarRepository = PijarRepository(
        db = database,
        preferences = preferences,
        syncManager = syncManager,
        newsImageDir = File(appContext.filesDir, "news_images"),
        karyawanPhotoDir = File(appContext.filesDir, "karyawan_photos")
    )

    init {
        syncManager.startPeriodicSync()
    }
}
