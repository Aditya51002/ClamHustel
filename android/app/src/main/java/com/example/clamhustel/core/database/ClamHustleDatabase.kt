package com.example.clamhustel.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.clamhustel.feature.wellness.data.local.JournalDao
import com.example.clamhustel.feature.wellness.data.local.JournalEntity
import com.example.clamhustel.feature.wellness.data.local.MoodDao
import com.example.clamhustel.feature.wellness.data.local.MoodEntity

@Database(entities = [MoodEntity::class, JournalEntity::class], version = 1, exportSchema = true)
abstract class ClamHustleDatabase : RoomDatabase() {
    abstract fun moodDao(): MoodDao
    abstract fun journalDao(): JournalDao
}
