package com.example.clamhustel.feature.study.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

object StudySessionStatus {
    const val SCHEDULED = "SCHEDULED"
    const val IN_PROGRESS = "IN_PROGRESS"
    const val COMPLETED = "COMPLETED"
    const val MISSED = "MISSED"
    const val CANCELLED = "CANCELLED"
}

@Entity(tableName = "study_sessions")
data class StudySessionEntity(val userId: String = "", 
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val remoteId: String? = null,
    val subjectId: String,
    val taskId: String?,
    val title: String? = null,
    val date: String,
    val startMin: Int,
    val durationMin: Int,
    val goal: String?,
    val priority: String = "med",
    val source: String,
    val done: Boolean,
    val status: String = if (done) StudySessionStatus.COMPLETED else StudySessionStatus.SCHEDULED,
    val timezone: String = "UTC",
    val scheduledStartAt: Long? = null,
    val scheduledEndAt: Long? = null,
    val actualStartedAt: Long? = null,
    val completedAt: Long? = null,
    val missedAt: Long? = null,
    val lateStartMinutes: Int = 0,
    val xpEarned: Int = 0,
    val xpAwarded: Boolean = false,
    val potentialXp: Int = 20,
    val requiresAttention: Boolean = false,
    val rescheduledCount: Int = 0,
    val focusSessionId: String? = null,
    val originalDate: String? = null,
    val originalStartMin: Int? = null,
    val originalDurationMin: Int? = null,
    val extensionMinutes: Int = 0,
    val extensionCount: Int = 0,
    val adjustmentReason: String? = null,
    val isSynced: Boolean = false
)
