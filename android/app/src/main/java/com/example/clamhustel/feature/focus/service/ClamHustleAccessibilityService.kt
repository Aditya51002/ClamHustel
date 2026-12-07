package com.example.clamhustel.feature.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.DistractionItemDto
import com.example.clamhustel.feature.focus.data.ActiveFocusSessionStore
import com.example.clamhustel.feature.focus.data.FocusRepository
import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import com.example.clamhustel.feature.focus.ui.BlockActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.Instant
import javax.inject.Inject

@AndroidEntryPoint
class ClamHustleAccessibilityService : AccessibilityService() {

    @Inject
    lateinit var focusSessionManager: FocusSessionManager

    @Inject
    lateinit var userPreferencesManager: UserPreferencesManager

    @Inject
    lateinit var focusRepository: FocusRepository

    @Inject
    lateinit var activeFocusSessionStore: ActiveFocusSessionStore

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.IO + serviceJob)

    @Volatile
    private var lastBlockedPkg: String? = null

    @Volatile
    private var lastBlockElapsedMs: Long = 0L

    private companion object {
        const val TAG = "ClamHustleA11y"
        const val DEBOUNCE_WINDOW_MS = 2000L
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceScope.launch {
            userPreferencesManager.blockedAppsFlow.collect { apps ->
                focusSessionManager.updateBlockedAppsCache(apps)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!focusSessionManager.isBlockingActive()) return
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return

        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (!focusSessionManager.shouldBlock(pkg)) return

        val nowElapsed = SystemClock.elapsedRealtime()
        val shouldRecordAttempt = pkg != lastBlockedPkg || (nowElapsed - lastBlockElapsedMs) >= DEBOUNCE_WINDOW_MS
        if (shouldRecordAttempt) {
            lastBlockedPkg = pkg
            lastBlockElapsedMs = nowElapsed
            focusSessionManager.addDistraction()
        }

        val label = focusSessionManager.resolveAppLabel(pkg)
        val state = focusSessionManager.getState()

        if (shouldRecordAttempt) {
<<<<<<< HEAD
            val attempt = DistractionItemDto(packageName = pkg, appLabel = label, at = Instant.now().toString())
=======
            val eventId = java.util.UUID.randomUUID().toString()
            val nowMs = System.currentTimeMillis()
            val atIso = Instant.ofEpochMilli(nowMs).toString()
            val attempt = DistractionItemDto(
                eventId = eventId,
                packageName = pkg,
                appLabel = label,
                at = atIso
            )
            val localKey = state.localSessionKey ?: state.sessionId ?: "local_${state.startedAt}"
>>>>>>> d8deaea (ui refactor 9 added offline sync support)
            serviceScope.launch {
                runCatching { activeFocusSessionStore.save(focusSessionManager.toPersistedSession()) }
                runCatching {
                    focusRepository.persistDistractionLocally(
                        localSessionKey = localKey,
                        remoteSessionId = state.sessionId,
                        eventId = eventId,
                        packageName = pkg,
                        appLabel = label,
                        atIso = atIso,
                        occurredAtMs = nowMs
                    )
                }
                val sessionId = state.sessionId
                if (!sessionId.isNullOrBlank() && !sessionId.startsWith("local_")) {
                    runCatching {
                        focusRepository.submitDistractions(sessionId, listOf(attempt))
<<<<<<< HEAD
=======
                        focusRepository.markDistractionsSynced(listOf(eventId))
>>>>>>> d8deaea (ui refactor 9 added offline sync support)
                    }.onFailure { err ->
                        focusSessionManager.recordDistractionItem(attempt)
                        Log.w(TAG, "Failed to record distraction attempt", err)
                    }
                } else {
                    focusSessionManager.recordDistractionItem(attempt)
                }
            }
        }

        performGlobalAction(GLOBAL_ACTION_HOME)

        val intent = Intent(this, BlockActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_NO_ANIMATION
            )
            putExtra(BlockActivity.EXTRA_BLOCKED_PACKAGE, pkg)
            putExtra(BlockActivity.EXTRA_BLOCKED_LABEL, label)
            putExtra(BlockActivity.EXTRA_TASK_NAME, state.taskName)
            putExtra(BlockActivity.EXTRA_TIME_LEFT_SEC, state.timeLeftSec)
        }
        startActivity(intent)
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        serviceJob.cancel()
        super.onDestroy()
    }
}
