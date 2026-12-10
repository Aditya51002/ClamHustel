package com.example.clamhustel.feature.wellness.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "journal_entries")
data class JournalEntity(val userId: String = "", 
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val remoteId: String? = null,
    val title: String?,
    val body: String,
    val mood: String?,
    val sentiment: Double?,
    val themes: String?, // Comma separated
    val crisis: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val isSynced: Boolean = false
)
