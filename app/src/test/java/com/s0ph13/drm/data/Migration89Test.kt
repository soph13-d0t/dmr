package com.s0ph13.drm.data

import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Migration89Test {

    @Test
    fun `migration 8 to 9 adds download limits and the credentials table`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { db ->
            db.createStatement().use { it.execute("CREATE TABLE downloads (id INTEGER PRIMARY KEY)") }

            MIGRATION_8_9_SQL.forEach { sql -> db.createStatement().use { it.execute(sql) } }

            val downloadColumns = columns(db, "downloads")
            assertTrue("speedLimitBps" in downloadColumns)
            assertTrue("segmentConnections" in downloadColumns)

            val credentialColumns = columns(db, "site_credentials")
            assertEquals(setOf("host", "username", "password"), credentialColumns)
        }
    }

    @Test
    fun `credentials are unique per host`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { db ->
            db.createStatement().use { it.execute("CREATE TABLE downloads (id INTEGER PRIMARY KEY)") }
            MIGRATION_8_9_SQL.forEach { sql -> db.createStatement().use { it.execute(sql) } }

            db.createStatement().use {
                it.execute("INSERT INTO site_credentials VALUES ('example.com', 'user', 'pass')")
            }
            var duplicateRejected = false
            try {
                db.createStatement().use {
                    it.execute("INSERT INTO site_credentials VALUES ('example.com', 'other', 'pass')")
                }
            } catch (_: SQLException) {
                duplicateRejected = true
            }
            assertTrue(duplicateRejected)
        }
    }

    private fun columns(db: Connection, table: String): Set<String> =
        db.createStatement().use { statement ->
            statement.executeQuery("PRAGMA table_info($table)").use { rows ->
                buildSet {
                    while (rows.next()) add(rows.getString("name"))
                }
            }
        }
}
