package com.s0ph13.drm.data

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SiteCredentialDao {
    @Query("SELECT * FROM site_credentials ORDER BY origin")
    fun observeAll(): Flow<List<SiteCredential>>

    @Upsert
    suspend fun upsert(credential: SiteCredential)

    @Query("DELETE FROM site_credentials WHERE origin = :origin")
    suspend fun delete(origin: String)

    @Query("SELECT * FROM site_credentials WHERE origin = :origin LIMIT 1")
    suspend fun findByOrigin(origin: String): SiteCredential?

    @Query("SELECT * FROM site_credentials")
    suspend fun findAll(): List<SiteCredential>
}
