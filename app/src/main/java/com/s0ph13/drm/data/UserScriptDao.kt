package com.s0ph13.drm.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserScriptDao {
    @Query("SELECT * FROM user_scripts ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<UserScript>>

    @Insert
    suspend fun insert(script: UserScript): Long

    @Update
    suspend fun update(script: UserScript)

    @Delete
    suspend fun delete(script: UserScript)

    @Query("DELETE FROM user_scripts WHERE id = :id")
    suspend fun deleteById(id: Long)
}
