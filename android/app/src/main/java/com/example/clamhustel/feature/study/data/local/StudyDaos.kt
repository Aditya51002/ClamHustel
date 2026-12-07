package com.example.clamhustel.feature.study.data.local

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SubjectDao {
    @Query("SELECT * FROM subjects ORDER BY name ASC")
    fun getAllSubjects(): Flow<List<SubjectEntity>>

    @Query("SELECT * FROM subjects WHERE isSynced = 0")
    suspend fun getUnsyncedSubjects(): List<SubjectEntity>

    @Query("SELECT * FROM subjects WHERE remoteId = :remoteId")
    suspend fun getSubjectByRemoteId(remoteId: String): SubjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(subject: SubjectEntity): Long

    @Update
    suspend fun update(subject: SubjectEntity)

    @Delete
    suspend fun delete(subject: SubjectEntity)

    @Query("DELETE FROM subjects WHERE localId = :localId")
    suspend fun deleteByLocalId(localId: Long)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY dueAt ASC")
    fun getAllTasks(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE isSynced = 0")
    suspend fun getUnsyncedTasks(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE remoteId = :remoteId")
    suspend fun getTaskByRemoteId(remoteId: String): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(task: TaskEntity): Long

    @Update
    suspend fun update(task: TaskEntity)

    @Delete
    suspend fun delete(task: TaskEntity)

    @Query("DELETE FROM tasks WHERE localId = :localId")
    suspend fun deleteByLocalId(localId: Long)
}

@Dao
interface StudySessionDao {
    @Query("SELECT * FROM study_sessions ORDER BY date ASC, startMin ASC")
    fun getAllSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions ORDER BY date ASC, startMin ASC")
    suspend fun getAllSessionsOnce(): List<StudySessionEntity>

    @Query("SELECT * FROM study_sessions WHERE date = :date ORDER BY startMin ASC")
    fun getSessionsForDate(date: String): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions WHERE isSynced = 0")
    suspend fun getUnsyncedSessions(): List<StudySessionEntity>

    @Query("SELECT * FROM study_sessions WHERE localId = :localId")
    suspend fun getSessionByLocalId(localId: Long): StudySessionEntity?

    @Query("SELECT * FROM study_sessions WHERE remoteId = :remoteId")
    suspend fun getSessionByRemoteId(remoteId: String): StudySessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: StudySessionEntity): Long

    @Update
    suspend fun update(session: StudySessionEntity)

    @Delete
    suspend fun delete(session: StudySessionEntity)

    @Query("DELETE FROM study_sessions WHERE localId = :localId")
    suspend fun deleteByLocalId(localId: Long)
}
