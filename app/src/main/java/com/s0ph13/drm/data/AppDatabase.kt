package com.s0ph13.drm.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        DownloadItem::class,
        Bookmark::class,
        HistoryEntry::class,
        UserScript::class,
        SiteCredential::class
    ],
    version = 10,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): DownloadDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun userScriptDao(): UserScriptDao
    abstract fun siteCredentialDao(): SiteCredentialDao
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE downloads ADD COLUMN publicUri TEXT")
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE downloads ADD COLUMN etag TEXT")
        db.execSQL("ALTER TABLE downloads ADD COLUMN lastModified TEXT")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE downloads ADD COLUMN nameLocked INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE downloads ADD COLUMN retryOnReconnect INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `bookmarks` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`url` TEXT NOT NULL, " +
                "`createdAt` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `history` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, " +
                "`url` TEXT NOT NULL, " +
                "`visitedAt` INTEGER NOT NULL)"
        )
    }
}

val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE downloads ADD COLUMN headersJson TEXT")
        db.execSQL("ALTER TABLE downloads ADD COLUMN scheduledAt INTEGER")
        db.execSQL("ALTER TABLE downloads ADD COLUMN queuePosition INTEGER NOT NULL DEFAULT 0")
    }
}

val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE downloads ADD COLUMN contentType TEXT")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `user_scripts` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, " +
                "`urlPattern` TEXT NOT NULL, " +
                "`code` TEXT NOT NULL, " +
                "`enabled` INTEGER NOT NULL DEFAULT 1)"
        )
    }
}

internal val MIGRATION_8_9_SQL = listOf(
    "ALTER TABLE downloads ADD COLUMN speedLimitBps INTEGER",
    "ALTER TABLE downloads ADD COLUMN segmentConnections INTEGER",
    "CREATE TABLE IF NOT EXISTS `site_credentials` (" +
        "`host` TEXT NOT NULL, " +
        "`username` TEXT NOT NULL, " +
        "`password` TEXT NOT NULL, " +
        "PRIMARY KEY(`host`))"
)

val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_8_9_SQL.forEach(db::execSQL)
    }
}

internal val MIGRATION_9_10_SQL = listOf(
    "CREATE TABLE IF NOT EXISTS `site_credentials_new` (" +
        "`origin` TEXT NOT NULL, " +
        "`username` TEXT NOT NULL, " +
        "`password` TEXT NOT NULL, " +
        "PRIMARY KEY(`origin`))",
    "INSERT OR REPLACE INTO `site_credentials_new` (`origin`, `username`, `password`) " +
        "SELECT CASE WHEN instr(`host`, '://') > 0 THEN `host` " +
        "ELSE 'https://' || lower(`host`) || ':443' END, `username`, `password` " +
        "FROM `site_credentials`",
    "DROP TABLE `site_credentials`",
    "ALTER TABLE `site_credentials_new` RENAME TO `site_credentials`"
)

val MIGRATION_9_10 = object : Migration(9, 10) {
    override fun migrate(db: SupportSQLiteDatabase) {
        MIGRATION_9_10_SQL.forEach(db::execSQL)
    }
}
