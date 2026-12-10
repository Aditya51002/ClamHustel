package com.example.clamhustel.feature.study.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(val userId: String = "", 
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val remoteId: String? = null,
    val subjectId: String?,
    val title: String,
    val dueAt: Long?,
    val priority: String,
    val estimatedMin: Int,
    val status: String,
    val completedAt: Long?,
    val isSynced: Boolean = false
)
