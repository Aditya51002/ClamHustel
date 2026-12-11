package com.example.clamhustel.core.session

import android.content.Context
import androidx.work.WorkManager
import com.example.clamhustel.core.database.ClamHustleDatabase
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.TokenManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import com.example.clamhustel.feature.focus.data.ActiveFocusSessionStore
import com.example.clamhustel.feature.study.notifications.StudyReminderScheduler
import javax.inject.Singleton

@Singleton
class SessionCleaner @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tokenManager: TokenManager,
    private val db: ClamHustleDatabase,
    private val userPreferencesManager: UserPreferencesManager,
    private val activeFocusSessionStore: ActiveFocusSessionStore,
    private val studyReminderScheduler: StudyReminderScheduler
) {
    suspend fun clearSession(newUserLoginId: String? = null) {
        withContext(Dispatchers.IO) {
            val wm = WorkManager.getInstance(context)
            wm.cancelUniqueWork("offline_sync_work")
            studyReminderScheduler.cancelAllSessions()
            context.stopService(android.content.Intent(context, com.example.clamhustel.feature.focus.service.FocusForegroundService::class.java))
            activeFocusSessionStore.clear()
            val currentUserId = tokenManager.getUserId()
            if (newUserLoginId == null || newUserLoginId != currentUserId) {
                db.clearAllTables()
            }
        }
    }

    suspend fun hasUnsyncedChanges(): Boolean {
        return withContext(Dispatchers.IO) {
            val pendingOps = db.pendingSyncOpDao().getAll().isNotEmpty()
            val unsyncedSubjects = db.subjectDao().getUnsyncedSubjects().isNotEmpty()
            val unsyncedTasks = db.taskDao().getUnsyncedTasks().isNotEmpty()
            val unsyncedSessions = db.studySessionDao().getUnsyncedSessions().isNotEmpty()
            val unsyncedJournals = db.journalDao().getUnsyncedJournals().isNotEmpty()
            val unsyncedMoods = db.moodDao().getUnsyncedMoods().isNotEmpty()
            val unsyncedFocus = db.focusDistractionDao().getAllUnsyncedWithRemote().isNotEmpty()

            pendingOps || unsyncedSubjects || unsyncedTasks || unsyncedSessions || unsyncedJournals || unsyncedMoods || unsyncedFocus
        }
    }
}