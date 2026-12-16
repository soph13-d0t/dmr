package com.s0ph13.drm.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** A user-supplied JavaScript snippet injected into matching pages. */
@Entity(tableName = "user_scripts")
data class UserScript(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val urlPattern: String,
    val code: String,
    @ColumnInfo(defaultValue = "1")
    val enabled: Boolean = true
)
