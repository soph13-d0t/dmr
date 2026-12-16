package com.s0ph13.drm

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.room.Room
import com.s0ph13.drm.data.AndroidSecretCipher
import com.s0ph13.drm.data.AppDatabase
import com.s0ph13.drm.data.AppSettings
import com.s0ph13.drm.data.SecretCipher
import com.s0ph13.drm.data.decodeHeaders
import com.s0ph13.drm.data.encodeHeaders
import com.s0ph13.drm.data.encrypted
import com.s0ph13.drm.data.isEncryptedHeaders
import com.s0ph13.drm.data.MIGRATION_1_2
import com.s0ph13.drm.data.MIGRATION_2_3
import com.s0ph13.drm.data.MIGRATION_3_4
import com.s0ph13.drm.data.MIGRATION_4_5
import com.s0ph13.drm.data.MIGRATION_5_6
import com.s0ph13.drm.data.MIGRATION_6_7
import com.s0ph13.drm.data.MIGRATION_7_8
import com.s0ph13.drm.data.MIGRATION_8_9
import com.s0ph13.drm.data.MIGRATION_9_10
import com.s0ph13.drm.download.DownloadEngine
import com.s0ph13.drm.download.DownloadService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class App : Application() {
    lateinit var db: AppDatabase
        private set
    lateinit var settings: AppSettings
        private set
    lateinit var engine: DownloadEngine
        private set
    lateinit var secretCipher: SecretCipher
        private set
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        secretCipher = AndroidSecretCipher()
        db = Room.databaseBuilder(this, AppDatabase::class.java, "downloads.db")
            .addMigrations(
                MIGRATION_1_2,
                MIGRATION_2_3,
                MIGRATION_3_4,
                MIGRATION_4_5,
                MIGRATION_5_6,
                MIGRATION_6_7,
                MIGRATION_7_8,
                MIGRATION_8_9,
                MIGRATION_9_10
            )
            .build()
        settings = AppSettings(this)
        engine = DownloadEngine(this, db.dao(), db.siteCredentialDao(), settings, secretCipher)

        val channel = NotificationChannel(
            DownloadService.CHANNEL_ID,
            "Downloads",
            NotificationManager.IMPORTANCE_LOW
        )
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        engine.recoverInterrupted()
        encryptLegacySecrets()
    }

    /** Encrypts plaintext values written by versions that predate [SecretCipher]. */
    private fun encryptLegacySecrets() {
        appScope.launch {
            runCatching {
                val credentialDao = db.siteCredentialDao()
                credentialDao.findAll().forEach { credential ->
                    if (!secretCipher.isEncrypted(credential.password)) {
                        credentialDao.upsert(credential.encrypted(secretCipher))
                    }
                }
                val downloadDao = db.dao()
                downloadDao.all().forEach { item ->
                    val json = item.headersJson ?: return@forEach
                    if (!isEncryptedHeaders(json)) {
                        val headers = decodeHeaders(json)
                        downloadDao.updateHeadersJson(item.id, encodeHeaders(headers, secretCipher))
                    }
                }
            }
        }
    }
}
