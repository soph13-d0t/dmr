package com.s0ph13.drm

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.room.Room
import com.s0ph13.drm.data.AppDatabase
import com.s0ph13.drm.data.AppSettings
import com.s0ph13.drm.data.MIGRATION_1_2
import com.s0ph13.drm.data.MIGRATION_2_3
import com.s0ph13.drm.data.MIGRATION_3_4
import com.s0ph13.drm.data.MIGRATION_4_5
import com.s0ph13.drm.data.MIGRATION_5_6
import com.s0ph13.drm.data.MIGRATION_6_7
import com.s0ph13.drm.data.MIGRATION_7_8
import com.s0ph13.drm.data.MIGRATION_8_9
import com.s0ph13.drm.download.DownloadEngine
import com.s0ph13.drm.download.DownloadService

class App : Application() {
    lateinit var db: AppDatabase
        private set
    lateinit var settings: AppSettings
        private set
    lateinit var engine: DownloadEngine
        private set

    override fun onCreate() {
        super.onCreate()
        db = Room.databaseBuilder(this, AppDatabase::class.java, "downloads.db")
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9
            )
            .build()
        settings = AppSettings(this)
        engine = DownloadEngine(this, db.dao(), db.siteCredentialDao(), settings)

        val channel = NotificationChannel(
            DownloadService.CHANNEL_ID,
            "Downloads",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        engine.recoverInterrupted()
    }
}
