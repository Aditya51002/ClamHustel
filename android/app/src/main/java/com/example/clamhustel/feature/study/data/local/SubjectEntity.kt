package com.example.clamhustel.feature.study.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "subjects")
data class SubjectEntity(val userId: String = "", 
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val remoteId: String? = null,
    val name: String,
    val color: String,
    val difficulty: Int,
    val examDate: Long?,
    val isSynced: Boolean = false
)
