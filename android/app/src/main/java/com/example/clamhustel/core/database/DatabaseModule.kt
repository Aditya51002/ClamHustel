package com.example.clamhustel.core.database

import android.content.Context
import androidx.room.Room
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

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): ClamHustleDatabase {
        return Room.databaseBuilder(
            context,
            ClamHustleDatabase::class.java,
            "clamhustle.db"
        ).build()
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
}
