package com.example.clamhustel.feature.wellness.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MoodDao {
    @Query("SELECT * FROM mood_entries ORDER BY loggedAt DESC")
    fun getAllMoods(): Flow<List<MoodEntity>>

    @Query("SELECT * FROM mood_entries WHERE isSynced = 0")
    suspend fun getUnsyncedMoods(): List<MoodEntity>

    @Insert
    suspend fun insertMood(mood: MoodEntity): Long

    @Update
    suspend fun updateMood(mood: MoodEntity)

    @Query("UPDATE mood_entries SET remoteId = :remoteId, isSynced = 1 WHERE localId = :localId")
    suspend fun markSynced(localId: Long, remoteId: String)
}
