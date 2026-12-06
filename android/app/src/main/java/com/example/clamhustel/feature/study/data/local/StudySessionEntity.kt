package com.example.clamhustel.feature.study.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val remoteId: String? = null,
    val subjectId: String,
    val taskId: String?,
    val date: String,
    val startMin: Int,
    val durationMin: Int,
    val goal: String?,
    val source: String,
    val done: Boolean,
    val isSynced: Boolean = false
)
