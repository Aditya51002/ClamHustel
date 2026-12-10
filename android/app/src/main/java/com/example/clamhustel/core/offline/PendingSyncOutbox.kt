package com.example.clamhustel.core.offline

import android.content.Context
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.clamhustel.core.network.DistractionItemDto
import com.example.clamhustel.core.network.SessionRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

object SyncOpType {
    const val DELETE_SUBJECT = "DELETE_SUBJECT"
    const val DELETE_TASK = "DELETE_TASK"
    const val DELETE_STUDY_SESSION = "DELETE_STUDY_SESSION"
    const val ACCEPT_AI_SCHEDULE = "ACCEPT_AI_SCHEDULE"
    const val ACCEPT_STUDY_PLAN = "ACCEPT_STUDY_PLAN"
    const val UPDATE_ME = "UPDATE_ME"
    const val UPDATE_DAILY_GOAL = "UPDATE_DAILY_GOAL"
    const val UPDATE_LEARNING_PROFILE = "UPDATE_LEARNING_PROFILE"
    const val SUBMIT_STRESS_ASSESSMENT = "SUBMIT_STRESS_ASSESSMENT"
    const val SUBMIT_QUIZ_ATTEMPT = "SUBMIT_QUIZ_ATTEMPT"
    const val FOCUS_RECORD_SESSION = "FOCUS_RECORD_SESSION"
    const val START_STUDY_SESSION = "START_STUDY_SESSION"
    const val COMPLETE_STUDY_SESSION = "COMPLETE_STUDY_SESSION"
    const val MISS_STUDY_SESSION = "MISS_STUDY_SESSION"
    const val CANCEL_STUDY_SESSION = "CANCEL_STUDY_SESSION"
    const val RESCHEDULE_STUDY_SESSION = "RESCHEDULE_STUDY_SESSION"
    const val EXTEND_STUDY_SESSION = "EXTEND_STUDY_SESSION"
}

@Serializable
data class UpdateMeSyncPayload(val name: String? = null, val timezone: String? = null)

@Serializable
data class UpdateDailyGoalSyncPayload(val targetMin: Int)

@Serializable
data class SubmitStressSyncPayload(val answers: List<Int>)

@Serializable
data class SubmitQuizAttemptSyncPayload(
    val quizId: String,
    val answers: List<Int>,
    val durationSec: Int
)

@Serializable
data class AcceptPlanSyncPayload(
    val planId: String? = null,
    val sessions: List<SessionRequest>
)

@Serializable
data class FocusOfflineSyncPayload(
    val mode: String,
    val plannedMin: Int,
    val startedAtIso: String,
    val themeId: String? = null,
    val subjectId: String? = null,
    val taskName: String? = null,
    val plannedSessionId: String? = null,
    val completed: Boolean,
    val actualMin: Int,
    val distractions: List<DistractionItemDto> = emptyList()
)

@Serializable
data class StudySessionActionSyncPayload(
    val remoteId: String? = null,
    val localId: Long = 0L,
    val focusSessionId: String? = null
)

@Serializable
data class RescheduleStudySessionSyncPayload(
    val remoteId: String? = null,
    val localId: Long = 0L,
    val date: String,
    val startMin: Int,
    val durationMin: Int? = null
)

@Serializable
data class ExtendStudySessionSyncPayload(
    val remoteId: String? = null,
    val localId: Long = 0L,
    val extensionMin: Int,
    val autoAdjustUpcoming: Boolean = true,
    val clientEventId: String
)

@Entity(tableName = "pending_sync_ops")
data class PendingSyncOpEntity(val userId: String = "", 
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val opType: String,
    val resourceId: String? = null,
    val payloadJson: String = "{}",
    val createdAt: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val lastError: String? = null
)

@Dao
interface PendingSyncOpDao {
    @Query("SELECT * FROM pending_sync_ops ORDER BY createdAt ASC, id ASC")
    suspend fun getAll(): List<PendingSyncOpEntity>

    @Query("SELECT * FROM pending_sync_ops WHERE opType IN (:types) ORDER BY createdAt ASC, id ASC")
    suspend fun getByTypes(types: List<String>): List<PendingSyncOpEntity>

    @Query("SELECT COUNT(*) FROM pending_sync_ops")
    fun observePendingCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(op: PendingSyncOpEntity): Long

    @Query("DELETE FROM pending_sync_ops WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM pending_sync_ops WHERE opType = :opType AND resourceId = :resourceId")
    suspend fun deleteByTypeAndResource(opType: String, resourceId: String)

    @Query("UPDATE pending_sync_ops SET retryCount = retryCount + 1, lastError = :error WHERE id = :id")
    suspend fun markAttemptFailed(id: Long, error: String?)
}

@Singleton
class PendingSyncEnqueuer @Inject constructor(
    @ApplicationContext private val context: Context,
    @PublishedApi internal val dao: PendingSyncOpDao,
    @PublishedApi internal val json: Json
) {
    suspend inline fun <reified T> enqueue(
        opType: String,
        resourceId: String? = null,
        payload: T
    ): Long {
        val encoded = json.encodeToString(payload)
        return enqueueRaw(opType = opType, resourceId = resourceId, payloadJson = encoded)
    }

    suspend fun enqueueRaw(
        opType: String,
        resourceId: String? = null,
        payloadJson: String = "{}"
    ): Long {
        // Coalesce singleton profile/goal/learning-profile updates to latest value when possible
        if (opType in setOf(SyncOpType.UPDATE_ME, SyncOpType.UPDATE_DAILY_GOAL, SyncOpType.UPDATE_LEARNING_PROFILE)) {
            dao.deleteByTypeAndResource(opType, opType)
            val id = dao.insert(
                PendingSyncOpEntity(
                    opType = opType,
                    resourceId = opType,
                    payloadJson = payloadJson
                )
            )
            scheduleBackgroundSync()
            return id
        }
        val id = dao.insert(
            PendingSyncOpEntity(
                opType = opType,
                resourceId = resourceId,
                payloadJson = payloadJson
            )
        )
        scheduleBackgroundSync()
        return id
    }

    fun scheduleBackgroundSync() {
        runCatching { AppSyncWorker.enqueueConnectedSync(context) }
    }
}
