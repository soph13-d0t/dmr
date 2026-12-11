package com.s0ph13.drm.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class Status { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED }

@Entity(tableName = "downloads")
data class DownloadItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    val filePath: String,
    /** True when the user supplied the name; a server Content-Disposition name must not override it. */
    @ColumnInfo(defaultValue = "0")
    val nameLocked: Boolean = false,
    val totalBytes: Long = -1,
    val downloadedBytes: Long = 0,
    val status: Status = Status.QUEUED,
    val error: String? = null,
    /** True when the last failure was a network error, so it can be retried automatically on reconnect. */
    @ColumnInfo(defaultValue = "0")
    val retryOnReconnect: Boolean = false,
    /** content:// Uri of the finished file once moved to public Downloads (MediaStore) or the user's chosen folder (SAF); null otherwise. */
    val publicUri: String? = null,
    /** Validators from the original response, used to detect a changed file on resume. */
    val etag: String? = null,
    val lastModified: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)
