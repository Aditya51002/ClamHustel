package com.example.clamhustel.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.clamhustel.core.offline.OfflineCacheDao
import com.example.clamhustel.core.offline.OfflineCacheEntity
import com.example.clamhustel.core.offline.PendingSyncOpDao
import com.example.clamhustel.core.offline.PendingSyncOpEntity
import com.example.clamhustel.feature.wellness.data.local.JournalDao
import com.example.clamhustel.feature.wellness.data.local.JournalEntity
import com.example.clamhustel.feature.wellness.data.local.MoodDao
import com.example.clamhustel.feature.wellness.data.local.MoodEntity
import com.example.clamhustel.feature.study.data.local.SubjectDao
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.data.local.TaskDao
import com.example.clamhustel.feature.study.data.local.TaskEntity
import com.example.clamhustel.feature.study.data.local.StudySessionDao
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.focus.data.local.FocusDistractionDao
import com.example.clamhustel.feature.focus.data.local.FocusDistractionEventEntity

@Database(
    entities = [
        MoodEntity::class,
        JournalEntity::class,
        SubjectEntity::class,
        TaskEntity::class,
        StudySessionEntity::class,
        OfflineCacheEntity::class,
<<<<<<< HEAD
        PendingSyncOpEntity::class
    ],
    version = 2,
=======
        PendingSyncOpEntity::class,
        FocusDistractionEventEntity::class
    ],
    version = 3,
>>>>>>> d8deaea (ui refactor 9 added offline sync support)
    exportSchema = true
)
abstract class ClamHustleDatabase : RoomDatabase() {
    abstract fun moodDao(): MoodDao
    abstract fun journalDao(): JournalDao
    abstract fun subjectDao(): SubjectDao
    abstract fun taskDao(): TaskDao
    abstract fun studySessionDao(): StudySessionDao
    abstract fun offlineCacheDao(): OfflineCacheDao
    abstract fun pendingSyncOpDao(): PendingSyncOpDao
<<<<<<< HEAD
=======
    abstract fun focusDistractionDao(): FocusDistractionDao
>>>>>>> d8deaea (ui refactor 9 added offline sync support)
}
