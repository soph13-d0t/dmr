package com.s0ph13.drm.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SiteCredentialDao {
    @Query("SELECT * FROM site_credentials ORDER BY host")
    fun observeAll(): Flow<List<SiteCredential>>

    @Upsert
    suspend fun upsert(credential: SiteCredential)

    @Query("DELETE FROM site_credentials WHERE host = :host")
    suspend fun delete(host: String)

    @Query("SELECT * FROM site_credentials WHERE host = :host LIMIT 1")
    suspend fun findByHost(host: String): SiteCredential?

    @Query("SELECT * FROM site_credentials")
    suspend fun findAll(): List<SiteCredential>
}
