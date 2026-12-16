package com.s0ph13.drm.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Query("SELECT * FROM downloads ORDER BY CASE status WHEN 'DOWNLOADING' THEN 0 WHEN 'QUEUED' THEN 1 WHEN 'SCHEDULED' THEN 2 ELSE 3 END, queuePosition ASC, createdAt DESC")
    fun observeAll(): Flow<List<DownloadItem>>

    @Query("SELECT * FROM downloads WHERE status IN ('QUEUED','DOWNLOADING')")
    fun observeActive(): Flow<List<DownloadItem>>

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun get(id: Long): DownloadItem?

    @Query("SELECT * FROM downloads")
    suspend fun all(): List<DownloadItem>

    @Query("SELECT * FROM downloads WHERE status = 'QUEUED' ORDER BY queuePosition ASC, createdAt ASC")
    suspend fun queued(): List<DownloadItem>

    @Query("SELECT COALESCE(MAX(queuePosition), 0) + 1 FROM downloads")
    suspend fun nextQueuePosition(): Int

    @Query("UPDATE downloads SET queuePosition = :position WHERE id = :id")
    suspend fun updateQueuePosition(id: Long, position: Int)

    @Query("SELECT * FROM downloads WHERE status = 'SCHEDULED' ORDER BY scheduledAt ASC")
    suspend fun scheduled(): List<DownloadItem>

    @Query("UPDATE downloads SET scheduledAt = NULL, status = 'QUEUED', error = NULL WHERE id = :id")
    suspend fun clearSchedule(id: Long)

    @Query("UPDATE downloads SET speedLimitBps = :speedLimitBps, segmentConnections = :segmentConnections WHERE id = :id")
    suspend fun updateLimits(id: Long, speedLimitBps: Long?, segmentConnections: Int?)

    @Insert
    suspend fun insert(item: DownloadItem): Long

    @Query("UPDATE downloads SET downloadedBytes = :downloaded, totalBytes = :total WHERE id = :id")
    suspend fun updateProgress(id: Long, downloaded: Long, total: Long)

    @Query("UPDATE downloads SET etag = :etag, lastModified = :lastModified WHERE id = :id")
    suspend fun updateValidators(id: Long, etag: String?, lastModified: String?)

    @Query("UPDATE downloads SET fileName = :name, filePath = :path WHERE id = :id")
    suspend fun updateFileName(id: Long, name: String, path: String)

    @Query("UPDATE downloads SET headersJson = :json WHERE id = :id")
    suspend fun updateHeadersJson(id: Long, json: String?)

    @Query("UPDATE downloads SET status = :status, error = :error WHERE id = :id")
    suspend fun updateStatus(id: Long, status: Status, error: String?)

    @Query("UPDATE downloads SET status = 'FAILED', error = :error, retryOnReconnect = :retryOnReconnect WHERE id = :id")
    suspend fun fail(id: Long, error: String?, retryOnReconnect: Boolean)

    @Query("UPDATE downloads SET retryOnReconnect = 0 WHERE id = :id")
    suspend fun clearRetryOnReconnect(id: Long)

    @Query("SELECT * FROM downloads WHERE status = 'FAILED' AND retryOnReconnect = 1 ORDER BY queuePosition ASC, createdAt ASC")
    suspend fun retryable(): List<DownloadItem>

    @Query("UPDATE downloads SET status = 'COMPLETED', downloadedBytes = :bytes, totalBytes = :bytes, error = NULL WHERE id = :id")
    suspend fun complete(id: Long, bytes: Long)

    @Query("UPDATE downloads SET status = 'COMPLETED', downloadedBytes = :bytes, totalBytes = :bytes, error = NULL, publicUri = :uri, fileName = :name WHERE id = :id")
    suspend fun completePublished(id: Long, bytes: Long, uri: String, name: String)

    @Query("UPDATE downloads SET status = 'PAUSED' WHERE id = :id AND status IN ('QUEUED','DOWNLOADING')")
    suspend fun pause(id: Long)

    @Query("SELECT id FROM downloads WHERE status IN ('QUEUED','DOWNLOADING') ORDER BY queuePosition ASC, createdAt ASC")
    suspend fun interruptedIds(): List<Long>

    /** Called on app start: anything left "running" belongs to a dead process. */
    @Query("UPDATE downloads SET status = 'PAUSED' WHERE status IN ('QUEUED','DOWNLOADING')")
    suspend fun pauseInterrupted()

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun delete(id: Long)
}
