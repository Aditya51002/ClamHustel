package com.example.clamhustel.feature.focus.data.local

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query

@Entity(tableName = "focus_distraction_events")
data class FocusDistractionEventEntity(
    @PrimaryKey val eventId: String,
    val localSessionKey: String,
    val remoteSessionId: String? = null,
    val packageName: String,
    val appLabel: String,
    val occurredAtIso: String,
    val occurredAtMs: Long,
    val isSynced: Boolean = false
)

@Dao
interface FocusDistractionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(event: FocusDistractionEventEntity)

    @Query("SELECT * FROM focus_distraction_events WHERE localSessionKey = :sessionKey AND isSynced = 0 ORDER BY occurredAtMs ASC")
    suspend fun getUnsyncedForSession(sessionKey: String): List<FocusDistractionEventEntity>

    @Query("SELECT * FROM focus_distraction_events WHERE isSynced = 0 AND remoteSessionId IS NOT NULL ORDER BY occurredAtMs ASC")
    suspend fun getAllUnsyncedWithRemote(): List<FocusDistractionEventEntity>

    @Query("UPDATE focus_distraction_events SET remoteSessionId = :remoteId WHERE localSessionKey = :sessionKey AND remoteSessionId IS NULL")
    suspend fun attachRemoteSessionId(sessionKey: String, remoteId: String)

    @Query("UPDATE focus_distraction_events SET isSynced = 1 WHERE eventId IN (:eventIds)")
    suspend fun markSynced(eventIds: List<String>)

    @Query("DELETE FROM focus_distraction_events WHERE isSynced = 1 AND occurredAtMs < :olderThanMs")
    suspend fun pruneSyncedBefore(olderThanMs: Long)
}
