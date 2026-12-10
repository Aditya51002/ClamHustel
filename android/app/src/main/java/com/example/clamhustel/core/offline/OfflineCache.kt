package com.example.clamhustel.core.offline

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Entity(tableName = "offline_cache")
data class OfflineCacheEntity(val userId: String = "", 
    @PrimaryKey val cacheKey: String,
    val payloadJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Dao
interface OfflineCacheDao {
    @Query("SELECT * FROM offline_cache WHERE cacheKey = :key LIMIT 1")
    suspend fun getByKey(key: String): OfflineCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: OfflineCacheEntity)

    @Query("DELETE FROM offline_cache WHERE cacheKey = :key")
    suspend fun deleteByKey(key: String)

    @Query("DELETE FROM offline_cache")
    suspend fun clearAll()
}

@Singleton
class OfflineCacheManager @Inject constructor(
    @PublishedApi internal val dao: OfflineCacheDao,
    @PublishedApi internal val json: Json
) {
    suspend inline fun <reified T> put(key: String, value: T) {
        runCatching {
            val encoded = json.encodeToString(value)
            dao.upsert(OfflineCacheEntity(cacheKey = key, payloadJson = encoded, updatedAt = System.currentTimeMillis()))
        }
    }

    suspend inline fun <reified T> get(key: String): T? {
        return runCatching {
            val entry = dao.getByKey(key) ?: return null
            json.decodeFromString<T>(entry.payloadJson)
        }.getOrNull()
    }

    suspend fun remove(key: String) {
        runCatching { dao.deleteByKey(key) }
    }

    /**
     * Fetches fresh remote data and persists it to cache; falls back to cached snapshot on failure.
     */
    suspend inline fun <reified T> fetchWithCache(
        key: String,
        crossinline fetchRemote: suspend () -> T
    ): T {
        return try {
            val fresh = fetchRemote()
            put(key, fresh)
            fresh
        } catch (err: Exception) {
            get<T>(key) ?: throw err
        }
    }
}
