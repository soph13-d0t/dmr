package com.s0ph13.drm.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class Status { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, SCHEDULED }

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
    /** JSON object of extra request headers captured from the browser or entered by the user. */
    val headersJson: String? = null,
    /** MIME type reported by the browser or a previous response, used to detect DASH manifests. */
    val contentType: String? = null,
    /** Epoch millis at which a scheduled download should start; null for normal downloads. */
    val scheduledAt: Long? = null,
    /** Ordering key for queued downloads. Lower values start first. */
    @ColumnInfo(defaultValue = "0")
    val queuePosition: Int = 0,
    /** Per-download cap in bytes/second; null uses the global setting. */
    val speedLimitBps: Long? = null,
    /** Per-download range connection count; null uses the global setting. */
    val segmentConnections: Int? = null,
    val createdAt: Long = System.currentTimeMillis()
)
