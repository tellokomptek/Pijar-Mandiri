package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        KaryawanEntity::class,
        SimpananEntity::class,
        PinjamanEntity::class,
        AngsuranEntity::class,
        PengambilanEntity::class,
        NotificationEntity::class,
        SyncLogEntity::class,
        UserSessionEntity::class,
        NewsEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class BddhrdDatabase : RoomDatabase() {
    abstract fun karyawanDao(): KaryawanDao
    abstract fun simpananDao(): SimpananDao
    abstract fun pinjamanDao(): PinjamanDao
    abstract fun angsuranDao(): AngsuranDao
    abstract fun pengambilanDao(): PengambilanDao
    abstract fun notificationDao(): NotificationDao
    abstract fun syncLogDao(): SyncLogDao
    abstract fun userSessionDao(): UserSessionDao
    abstract fun newsDao(): NewsDao

    companion object {
        const val DATABASE_NAME = "bddhrd"

        @Volatile
        private var instance: BddhrdDatabase? = null

        fun getInstance(context: Context): BddhrdDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    BddhrdDatabase::class.java,
                    DATABASE_NAME
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
