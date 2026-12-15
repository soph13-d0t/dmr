package com.s0ph13.drm.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** HTTP Basic credentials for one host. Stored in the app-private database. */
@Entity(tableName = "site_credentials")
data class SiteCredential(
    @PrimaryKey val host: String,
    val username: String,
    val password: String
)
