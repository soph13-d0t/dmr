package com.s0ph13.drm.data

import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Migration910Test {

    @Test
    fun `migration 9 to 10 moves credentials to https origins`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { db ->
            db.createStatement().use {
                it.execute(
                    "CREATE TABLE site_credentials (" +
                        "host TEXT NOT NULL PRIMARY KEY, " +
                        "username TEXT NOT NULL, " +
                        "password TEXT NOT NULL)"
                )
            }
            db.createStatement().use {
                it.execute("INSERT INTO site_credentials VALUES ('example.com', 'user', 'pass')")
            }

            MIGRATION_9_10_SQL.forEach { sql -> db.createStatement().use { it.execute(sql) } }

            assertEquals(setOf("origin", "username", "password"), columns(db, "site_credentials"))
            db.createStatement().use { statement ->
                statement.executeQuery("SELECT origin, username, password FROM site_credentials")
                    .use { rows ->
                        assertTrue(rows.next())
                        assertEquals("https://example.com:443", rows.getString("origin"))
                        assertEquals("user", rows.getString("username"))
                        assertEquals("pass", rows.getString("password"))
                    }
            }
        }
    }

    @Test
    fun `migrated credentials are unique per origin`() {
        DriverManager.getConnection("jdbc:sqlite::memory:").use { db ->
            db.createStatement().use {
                it.execute(
                    "CREATE TABLE site_credentials (" +
                        "host TEXT NOT NULL PRIMARY KEY, " +
                        "username TEXT NOT NULL, " +
                        "password TEXT NOT NULL)"
                )
            }
            db.createStatement().use {
                it.execute("INSERT INTO site_credentials VALUES ('example.com', 'user', 'pass')")
            }
            MIGRATION_9_10_SQL.forEach { sql -> db.createStatement().use { it.execute(sql) } }

            var duplicateRejected = false
            try {
                db.createStatement().use {
                    it.execute(
                        "INSERT INTO site_credentials " +
                            "VALUES ('https://example.com:443', 'other', 'pass')"
                    )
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
