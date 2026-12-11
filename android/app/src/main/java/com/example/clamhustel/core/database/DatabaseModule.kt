package com.example.clamhustel.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.clamhustel.core.offline.OfflineCacheDao
import com.example.clamhustel.core.offline.PendingSyncOpDao
import com.example.clamhustel.core.network.TokenManager
import com.example.clamhustel.feature.wellness.data.local.JournalDao
import com.example.clamhustel.feature.wellness.data.local.MoodDao
import com.example.clamhustel.feature.study.data.local.SubjectDao
import com.example.clamhustel.feature.study.data.local.TaskDao
import com.example.clamhustel.feature.study.data.local.StudySessionDao
import com.example.clamhustel.feature.focus.data.local.FocusDistractionDao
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

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `title` TEXT")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `priority` TEXT NOT NULL DEFAULT 'med'")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `status` TEXT NOT NULL DEFAULT 'SCHEDULED'")
            db.execSQL("UPDATE `study_sessions` SET `status` = 'COMPLETED' WHERE `done` = 1")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `timezone` TEXT NOT NULL DEFAULT 'UTC'")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `scheduledStartAt` INTEGER")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `scheduledEndAt` INTEGER")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `actualStartedAt` INTEGER")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `completedAt` INTEGER")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `missedAt` INTEGER")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `lateStartMinutes` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `xpEarned` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `xpAwarded` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `potentialXp` INTEGER NOT NULL DEFAULT 20")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `requiresAttention` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `rescheduledCount` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `focusSessionId` TEXT")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `focus_distraction_events` (`eventId` TEXT NOT NULL, `localSessionKey` TEXT NOT NULL, `remoteSessionId` TEXT, `packageName` TEXT NOT NULL, `appLabel` TEXT NOT NULL, `occurredAtIso` TEXT NOT NULL, `occurredAtMs` INTEGER NOT NULL, `isSynced` INTEGER NOT NULL, PRIMARY KEY(`eventId`))"
            )
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `originalDate` TEXT")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `originalStartMin` INTEGER")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `originalDurationMin` INTEGER")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `extensionMinutes` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `extensionCount` INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE `study_sessions` ADD COLUMN `adjustmentReason` TEXT")
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context, tokenManager: TokenManager): ClamHustleDatabase {
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val userId = tokenManager.getUserId() ?: ""
                val tables = listOf("moods", "journals", "subjects", "tasks", "study_sessions", "offline_cache", "pending_sync_ops", "focus_distraction_events")
                for (table in tables) {
                    db.execSQL("ALTER TABLE `$table` ADD COLUMN `userId` TEXT NOT NULL DEFAULT ''")
                    db.execSQL("UPDATE `$table` SET `userId` = ?", arrayOf(userId))
                }
            }
        }
        return Room.databaseBuilder(
            context,
            ClamHustleDatabase::class.java,
            "clamhustle.db"
        )
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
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

    @Provides
    fun provideFocusDistractionDao(database: ClamHustleDatabase): FocusDistractionDao = database.focusDistractionDao()
}
