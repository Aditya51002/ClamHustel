package com.example.clamhustel.feature.wellness.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "mood_entries")
data class MoodEntity(val userId: String = "", 
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val remoteId: String? = null,
    val score: Int,
    val tags: String, // Comma separated for room simplicity without TypeConverters if simple
    val note: String?,
    val loggedAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
)
