package com.example.clamhustel.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.clamhustel.core.offline.OfflineCacheDao
import com.example.clamhustel.core.offline.PendingSyncOpDao
import com.example.clamhustel.feature.wellness.data.local.JournalDao
import com.example.clamhustel.feature.wellness.data.local.MoodDao
import com.example.clamhustel.feature.study.data.local.SubjectDao
import com.example.clamhustel.feature.study.data.local.TaskDao
import com.example.clamhustel.feature.study.data.local.StudySessionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `offline_cache` (`cacheKey` TEXT NOT NULL, `payloadJson` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`cacheKey`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `pending_sync_ops` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `opType` TEXT NOT NULL, `resourceId` TEXT, `payloadJson` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `retryCount` INTEGER NOT NULL, `lastError` TEXT)"
            )
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ClamHustleDatabase {
        return Room.databaseBuilder(
            context,
            ClamHustleDatabase::class.java,
            "clamhustle.db"
        )
            .addMigrations(MIGRATION_1_2)
            .build()
    }

    @Provides
    fun provideMoodDao(database: ClamHustleDatabase): MoodDao = database.moodDao()

    @Provides
    fun provideJournalDao(database: ClamHustleDatabase): JournalDao = database.journalDao()

    @Provides
    fun provideSubjectDao(database: ClamHustleDatabase): SubjectDao = database.subjectDao()

    @Provides
    fun provideTaskDao(database: ClamHustleDatabase): TaskDao = database.taskDao()

    @Provides
    fun provideStudySessionDao(database: ClamHustleDatabase): StudySessionDao = database.studySessionDao()

    @Provides
    fun provideOfflineCacheDao(database: ClamHustleDatabase): OfflineCacheDao = database.offlineCacheDao()

    @Provides
    fun providePendingSyncOpDao(database: ClamHustleDatabase): PendingSyncOpDao = database.pendingSyncOpDao()
}
