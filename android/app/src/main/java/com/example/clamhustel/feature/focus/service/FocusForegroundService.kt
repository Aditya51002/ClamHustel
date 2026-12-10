package com.example.clamhustel.feature.focus.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.clamhustel.MainActivity
import com.example.clamhustel.R
import com.example.clamhustel.core.datastore.NotificationPreferencesSnapshot
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.DistractionItemDto
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.core.notifications.AppNotificationChannels
import com.example.clamhustel.core.offline.FocusOfflineSyncPayload
import com.example.clamhustel.feature.study.notifications.StudyReminderConfig
import com.example.clamhustel.feature.focus.data.ActiveFocusSessionStore
import com.example.clamhustel.feature.focus.data.FocusRepository
import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import com.example.clamhustel.feature.focus.domain.FocusSessionSessionState
import com.example.clamhustel.feature.focus.domain.FocusSessionState
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.feature.focus.domain.PomodoroPhase
import com.example.clamhustel.feature.focus.ui.BlockActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.Locale
import javax.inject.Inject

sealed interface FocusServiceEvent {
    data class SessionCompleted(val response: FocusSessionResponse, val syncFailed: Boolean = false) : FocusServiceEvent
    data class UsageAccessRevoked(val message: String) : FocusServiceEvent
    data class PhaseChanged(val phase: PomodoroPhase, val cycleCount: Int) : FocusServiceEvent
}

@AndroidEntryPoint
class FocusForegroundService : Service() {

    @Inject
    lateinit var focusSessionManager: FocusSessionManager

    @Inject
    lateinit var focusRepository: FocusRepository

    @Inject
    lateinit var activeFocusSessionStore: ActiveFocusSessionStore

    @Inject
    lateinit var userPreferencesManager: UserPreferencesManager

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Default + serviceJob)

    private var timerJob: Job? = null
    private var collectorJob: Job? = null
    private var lastBlockedPkg: String? = null
    private var lastBlockElapsedMs: Long = 0L
    private var lastUsageQueryWallMs: Long = 0L
    private var currentUsageForegroundPkg: String? = null
    private var usageRevokedNotified: Boolean = false
    private val phaseMutex = Mutex()

    companion object {
        private const val TAG = "FocusForegroundService"
        const val CHANNEL_ID = AppNotificationChannels.FOCUS_TIMER_SILENT_V2
        const val COMPLETION_CHANNEL_ID = AppNotificationChannels.FOCUS_COMPLETION_V2
        const val NOTIFICATION_ID = 1001
        const val COMPLETION_NOTIFICATION_ID = 1002
        const val DEBOUNCE_WINDOW_MS = 2000L

        const val ACTION_START = "com.example.clamhustel.focus.START"
        const val ACTION_PAUSE = "com.example.clamhustel.focus.PAUSE"
        const val ACTION_RESUME = "com.example.clamhustel.focus.RESUME"
        const val ACTION_SKIP_PHASE = "com.example.clamhustel.focus.SKIP_PHASE"
        const val ACTION_END = "com.example.clamhustel.focus.END"

        const val EXTRA_SESSION_ID = "SESSION_ID"
        const val EXTRA_LOCAL_SESSION_KEY = "LOCAL_SESSION_KEY"
        const val EXTRA_PLANNED_SESSION_ID = "PLANNED_SESSION_ID"
        const val EXTRA_STARTED_AT = "STARTED_AT"
        const val EXTRA_PLANNED_MIN = "PLANNED_MIN"
        const val EXTRA_MODE = "MODE"
        const val EXTRA_FOCUS_KIND = "FOCUS_KIND"
        const val EXTRA_TASK_NAME = "TASK_NAME"
        const val EXTRA_SUBJECT_ID = "SUBJECT_ID"
        const val EXTRA_THEME_ID = "THEME_ID"
        const val EXTRA_RESTORE = "RESTORE"

        private val _serviceEvents = MutableSharedFlow<FocusServiceEvent>(extraBufferCapacity = 8)
        val serviceEvents: SharedFlow<FocusServiceEvent> = _serviceEvents.asSharedFlow()
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        collectorJob = serviceScope.launch {
            launch {
                focusRepository.blockedAppsFlow.collect { apps ->
                    focusSessionManager.updateBlockedAppsCache(apps)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                focusSessionManager.pause()
                persistCurrentState()
                updateNotification(focusSessionManager.getState())
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                focusSessionManager.resume()
                persistCurrentState()
                updateNotification(focusSessionManager.getState())
                startSingleTimerLoop()
                return START_NOT_STICKY
            }
            ACTION_SKIP_PHASE -> {
                serviceScope.launch {
                    handlePhaseTransition()
                }
                return START_NOT_STICKY
            }
            ACTION_END -> {
                serviceScope.launch {
                    completeAndStop(completed = false)
                }
                return START_NOT_STICKY
            }
        }

        val isRestore = intent?.getBooleanExtra(EXTRA_RESTORE, false) == true
        if (!isRestore) {
            val plannedMin = intent?.getIntExtra(EXTRA_PLANNED_MIN, -1) ?: -1
            if (plannedMin <= 0) {
                Log.w(TAG, "Ignoring start with invalid plannedMin=$plannedMin")
                stopSelf()
                return START_NOT_STICKY
            }

            val current = focusSessionManager.getState()
            val requestedId = intent?.getStringExtra(EXTRA_SESSION_ID)
            val requestedLocalKey = intent?.getStringExtra(EXTRA_LOCAL_SESSION_KEY)
            val plannedSessionId = intent?.getStringExtra(EXTRA_PLANNED_SESSION_ID)
            val alreadyRunningSameSession = current.state == FocusSessionState.RUNNING && (
                (requestedLocalKey != null && requestedLocalKey == current.localSessionKey) ||
                    (requestedId != null && requestedId == current.sessionId)
                )

            if (!alreadyRunningSameSession) {
                val startedAt = intent?.getLongExtra(EXTRA_STARTED_AT, System.currentTimeMillis())
                    ?: System.currentTimeMillis()
                val mode = intent?.getStringExtra(EXTRA_MODE) ?: "normal"
                val focusKind = intent?.getStringExtra(EXTRA_FOCUS_KIND) ?: "Pomodoro"
                val taskName = intent?.getStringExtra(EXTRA_TASK_NAME)
                    ?: getString(R.string.focus_session_default_name)
                val subjectId = intent?.getStringExtra(EXTRA_SUBJECT_ID)
                val themeId = intent?.getStringExtra(EXTRA_THEME_ID) ?: "default"

                serviceScope.launch {
                    runCatching { focusRepository.blockedAppsFlow.first() }
                        .getOrNull()
                        ?.let { focusSessionManager.updateBlockedAppsCache(it) }
                    val pomoConfig = runCatching { focusRepository.pomodoroConfigFlow.first() }
                        .getOrDefault(current.pomodoroConfig)
                    focusSessionManager.start(
                        startedAt = startedAt,
                        plannedMin = plannedMin,
                        sessionId = requestedId,
                        localSessionKey = requestedLocalKey ?: requestedId ?: "local_$startedAt",
                        plannedSessionId = plannedSessionId,
                        focusKind = focusKind,
                        mode = mode,
                        taskName = taskName,
                        subjectId = subjectId,
                        themeId = themeId,
                        pomodoroPhase = PomodoroPhase.FOCUS,
                        pomodoroCycle = 0,
                        pomodoroConfig = pomoConfig
                    )
                    persistCurrentState()
                    updateNotification(focusSessionManager.getState())
                }
            }
        }

        usageRevokedNotified = false
        lastBlockedPkg = null
        currentUsageForegroundPkg = null
        lastUsageQueryWallMs = System.currentTimeMillis() - 3000L
        val snapshot = focusSessionManager.getState()
        val initialNotification = createNotification(snapshot)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, initialNotification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, initialNotification)
        }

        startSingleTimerLoop()
        return START_NOT_STICKY
    }

    private fun startSingleTimerLoop() {
        timerJob?.cancel()
        timerJob = serviceScope.launch {
            var lastUsageCheckElapsed = SystemClock.elapsedRealtime()
            var lastPersistElapsed = SystemClock.elapsedRealtime()

            while (isActive) {
                val state = focusSessionManager.syncMonotonic()
                updateNotification(state)

                if (state.state == FocusSessionState.COMPLETED) {
                    if (state.focusKind == "Pomodoro") {
                        handlePhaseTransition(expectedPhase = state.pomodoroPhase)
                    } else {
                        completeAndStop(completed = true)
                        break
                    }
                } else if (state.state == FocusSessionState.BROKEN || state.state == FocusSessionState.IDLE) {
                    stopSelf()
                    break
                }

                val nowElapsed = SystemClock.elapsedRealtime()
                if (nowElapsed - lastPersistElapsed >= 15_000L) {
                    lastPersistElapsed = nowElapsed
                    runCatching { activeFocusSessionStore.save(focusSessionManager.toPersistedSession()) }
                }

                if (focusSessionManager.isBlockingActive() &&
                    !PermissionHelper.isAccessibilityEnabled(this@FocusForegroundService) &&
                    PermissionHelper.isUsageAccessGranted(this@FocusForegroundService)
                ) {
                    if (nowElapsed - lastUsageCheckElapsed >= 1500L) {
                        lastUsageCheckElapsed = nowElapsed
                        checkUsageStatsFallback()
                    }
                }

                delay(1000L)
            }
        }
    }

    private suspend fun handlePhaseTransition(expectedPhase: PomodoroPhase? = null) = phaseMutex.withLock {
        val current = focusSessionManager.getState()
        if (current.state == FocusSessionState.IDLE || current.state == FocusSessionState.BROKEN) {
            return@withLock
        }
        if (expectedPhase != null && expectedPhase != current.pomodoroPhase) {
            return@withLock
        }
        if (current.pomodoroPhase == PomodoroPhase.FOCUS) {
            // Finalize backend focus record ONLY for actual focus minutes (never breaks!)
            val focusMinutesSpent = ((current.phasePlannedSec - current.timeLeftSec) / 60).coerceAtLeast(1)
            val sessionId = current.sessionId
            if (!sessionId.isNullOrBlank() && !sessionId.startsWith("local_")) {
                runCatching {
                    focusRepository.endSession(
                        sessionId = sessionId,
                        completed = current.timeLeftSec <= 0,
                        actualMin = focusMinutesSpent
                    )
                }.onFailure { err ->
                    Log.w(TAG, "Failed to complete Pomodoro focus block on backend", err)
                }
            }
            val next = focusSessionManager.advancePomodoroPhase()
            _serviceEvents.tryEmit(FocusServiceEvent.PhaseChanged(next.pomodoroPhase, next.pomodoroCycle))
            persistCurrentState()
            updateNotification(next)
        } else {
            // Leaving break -> starting next Focus block on backend
            var nextRemoteId: String? = null
            runCatching {
                val res = focusRepository.startSession(
                    mode = current.mode,
                    plannedMin = current.plannedMin,
                    themeId = current.themeId,
                    subjectId = current.subjectId,
                    taskName = current.taskName,
                    plannedSessionId = current.plannedSessionId
                )
                nextRemoteId = res._id
            }.onFailure { err ->
                Log.w(TAG, "Failed to start next Pomodoro focus block on backend", err)
            }
            val next = focusSessionManager.advancePomodoroPhase(newSessionId = nextRemoteId)
            _serviceEvents.tryEmit(FocusServiceEvent.PhaseChanged(next.pomodoroPhase, next.pomodoroCycle))
            persistCurrentState()
            updateNotification(next)
        }
    }

    private suspend fun completeAndStop(completed: Boolean) {
        timerJob?.cancel()
        val state = focusSessionManager.getState()
        val elapsedFocusSec = if (state.pomodoroPhase == PomodoroPhase.FOCUS) {
            (state.phasePlannedSec - state.timeLeftSec).coerceAtLeast(0)
        } else {
            0
        }
        val actualMin = if (state.pomodoroPhase == PomodoroPhase.FOCUS) {
            (elapsedFocusSec / 60).coerceAtLeast(1)
        } else {
            0
        }

        if (completed) {
            focusSessionManager.completeManually()
            if (state.timeLeftSec <= 0) {
                showFocusCompletionNotification(
                    taskName = state.taskName.ifBlank { getString(R.string.focus_session_default_name) },
                    completedMin = actualMin,
                    hasPlannedSession = !state.plannedSessionId.isNullOrBlank()
                )
            }
        } else {
            focusSessionManager.requestEndEarly()
        }

        var response: FocusSessionResponse? = null
        var syncFailed = false
        val sessionId = state.sessionId
        val localKey = state.localSessionKey ?: sessionId ?: "local_${state.startedAt}"
        val roomDistractions = runCatching { focusRepository.getUnsyncedDistractions(localKey) }.getOrDefault(emptyList())
        val memoryDistractions = focusSessionManager.consumeRecordedDistractions()
        val distractions = (roomDistractions + memoryDistractions)
            .distinctBy { it.eventId ?: "${it.packageName}_${it.at}" }

        if (!sessionId.isNullOrBlank() && !sessionId.startsWith("local_") && state.pomodoroPhase == PomodoroPhase.FOCUS) {
            if (distractions.isNotEmpty()) {
                runCatching {
                    focusRepository.submitDistractions(sessionId, distractions)
                    focusRepository.markDistractionsSynced(distractions.mapNotNull { it.eventId })
                }
            }
            runCatching {
                response = focusRepository.endSession(sessionId, completed, actualMin)
            }.onFailure { err ->
                syncFailed = true
                focusRepository.enqueueOfflineSession(
                    FocusOfflineSyncPayload(
                        mode = state.mode,
                        plannedMin = state.plannedMin,
                        startedAtIso = Instant.ofEpochMilli(state.startedAt.takeIf { it > 0 } ?: System.currentTimeMillis()).toString(),
                        themeId = state.themeId,
                        subjectId = state.subjectId,
                        taskName = state.taskName.takeIf { it.isNotBlank() },
                        plannedSessionId = state.plannedSessionId,
                        completed = completed,
                        actualMin = actualMin,
                        distractions = distractions
                    )
                )
                Log.e(TAG, "Failed to sync focus end to backend; queued for retry", err)
            }
        } else if (sessionId?.startsWith("local_") == true && state.pomodoroPhase == PomodoroPhase.FOCUS) {
            syncFailed = true
            focusRepository.enqueueOfflineSession(
                FocusOfflineSyncPayload(
                    mode = state.mode,
                    plannedMin = state.plannedMin,
                    startedAtIso = Instant.ofEpochMilli(state.startedAt.takeIf { it > 0 } ?: System.currentTimeMillis()).toString(),
                    themeId = state.themeId,
                    subjectId = state.subjectId,
                    taskName = state.taskName.takeIf { it.isNotBlank() },
                    plannedSessionId = state.plannedSessionId,
                    completed = completed,
                    actualMin = actualMin,
                    distractions = distractions
                )
            )
            runCatching {
                focusRepository.markDistractionsSynced(distractions.mapNotNull { it.eventId })
            }
        }

        val finalResult = response ?: FocusSessionResponse(
            _id = sessionId ?: "local_${System.currentTimeMillis()}",
            userId = "local",
            mode = state.mode,
            plannedMin = state.plannedMin,
            startedAt = Instant.ofEpochMilli(state.startedAt.takeIf { it > 0 } ?: System.currentTimeMillis()).toString(),
            endedAt = Instant.now().toString(),
            completed = completed,
            actualMin = actualMin,
            distractionCount = state.distractionCount,
            status = if (completed) "completed" else "broken",
            subjectId = state.subjectId,
            taskName = state.taskName
        )

        runCatching { activeFocusSessionStore.clear() }
        lastBlockedPkg = null
        currentUsageForegroundPkg = null
        _serviceEvents.tryEmit(FocusServiceEvent.SessionCompleted(finalResult, syncFailed))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun checkUsageStatsFallback() {
        try {
            val usageStatsManager = getSystemService(USAGE_STATS_SERVICE) as? UsageStatsManager ?: return
            val endTime = System.currentTimeMillis()
            val startTime = if (lastUsageQueryWallMs > 0L) {
                (lastUsageQueryWallMs - 200L).coerceAtLeast(endTime - 10_000L)
            } else {
                endTime - 3000L
            }
            val events = usageStatsManager.queryEvents(startTime, endTime)
            if (events == null) {
                if (!usageRevokedNotified && !PermissionHelper.isUsageAccessGranted(this)) {
                    usageRevokedNotified = true
                    _serviceEvents.tryEmit(FocusServiceEvent.UsageAccessRevoked("Usage Access permission was revoked."))
                }
                return
            }
            lastUsageQueryWallMs = endTime

            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                    currentUsageForegroundPkg = event.packageName
                }
            }

            val foregroundPkg = currentUsageForegroundPkg
            if (foregroundPkg != null && focusSessionManager.isBlockingActive() && focusSessionManager.shouldBlock(foregroundPkg)) {
                val nowElapsed = SystemClock.elapsedRealtime()
                val shouldRecordAttempt = foregroundPkg != lastBlockedPkg || (nowElapsed - lastBlockElapsedMs) >= DEBOUNCE_WINDOW_MS
                if (shouldRecordAttempt) {
                    lastBlockedPkg = foregroundPkg
                    lastBlockElapsedMs = nowElapsed
                    focusSessionManager.addDistraction()
                }

                val label = focusSessionManager.resolveAppLabel(foregroundPkg)
                val state = focusSessionManager.getState()
                if (shouldRecordAttempt) {
                    val eventId = java.util.UUID.randomUUID().toString()
                    val nowMs = System.currentTimeMillis()
                    val atIso = Instant.ofEpochMilli(nowMs).toString()
                    val attempt = DistractionItemDto(
                        eventId = eventId,
                        packageName = foregroundPkg,
                        appLabel = label,
                        at = atIso
                    )
                    val localKey = state.localSessionKey ?: state.sessionId ?: "local_${state.startedAt}"
                    serviceScope.launch {
                        runCatching { activeFocusSessionStore.save(focusSessionManager.toPersistedSession()) }
                        runCatching {
                            focusRepository.persistDistractionLocally(
                                localSessionKey = localKey,
                                remoteSessionId = state.sessionId,
                                eventId = eventId,
                                packageName = foregroundPkg,
                                appLabel = label,
                                atIso = atIso,
                                occurredAtMs = nowMs
                            )
                        }
                        val sessionId = state.sessionId
                        if (!sessionId.isNullOrBlank() && !sessionId.startsWith("local_")) {
                            runCatching {
                                focusRepository.submitDistractions(sessionId, listOf(attempt))
                                focusRepository.markDistractionsSynced(listOf(eventId))
                            }.onFailure { err ->
                                focusSessionManager.recordDistractionItem(attempt)
                                Log.w(TAG, "Failed to log UsageStats distraction attempt", err)
                            }
                        } else {
                            focusSessionManager.recordDistractionItem(attempt)
                        }
                    }
                }

                val homeIntent = Intent(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_HOME)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(homeIntent)

                val blockIntent = Intent(this, BlockActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_NO_ANIMATION
                    )
                    putExtra(BlockActivity.EXTRA_BLOCKED_PACKAGE, foregroundPkg)
                    putExtra(BlockActivity.EXTRA_BLOCKED_LABEL, label)
                    putExtra(BlockActivity.EXTRA_TASK_NAME, state.taskName)
                    putExtra(BlockActivity.EXTRA_TIME_LEFT_SEC, state.timeLeftSec)
                }
                startActivity(blockIntent)
            }
        } catch (sec: SecurityException) {
            Log.w(TAG, "UsageStats permission missing or revoked", sec)
            if (!usageRevokedNotified) {
                usageRevokedNotified = true
                _serviceEvents.tryEmit(FocusServiceEvent.UsageAccessRevoked("Usage Access permission is unavailable."))
            }
        } catch (e: Exception) {
            Log.w(TAG, "UsageStats fallback check failed", e)
        }
    }

    private fun persistCurrentState() {
        serviceScope.launch {
            runCatching { activeFocusSessionStore.save(focusSessionManager.toPersistedSession()) }
        }
    }

    private fun createNotificationChannel() {
        AppNotificationChannels.ensureAll(this)
    }

    private suspend fun showFocusCompletionNotification(
        taskName: String,
        completedMin: Int,
        hasPlannedSession: Boolean
    ) {
        if (!PermissionHelper.isNotificationGranted(this)) return
        AppNotificationChannels.ensureAll(this)
        val prefs = runCatching { userPreferencesManager.notificationPreferencesFlow.first() }.getOrNull()
            ?: NotificationPreferencesSnapshot()

        val title = getString(R.string.focus_completed_notif_title, taskName)
        val body = getString(R.string.focus_completed_notif_body, completedMin, taskName)

        fun buildActionPi(action: String, reqCode: Int): PendingIntent {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(StudyReminderConfig.MAIN_EXTRA_FOCUS_ACTION, action)
            }
            return PendingIntent.getActivity(
                this,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val builder = NotificationCompat.Builder(this, COMPLETION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(buildActionPi(if (hasPlannedSession) "open_focus_prompt" else "start_another", 700))
            .addAction(0, getString(R.string.focus_notif_action_another), buildActionPi("start_another", 701))
            .addAction(0, getString(R.string.focus_notif_action_break), buildActionPi("take_break", 702))
            .addAction(0, getString(R.string.focus_notif_action_planner), buildActionPi("open_planner", 703))

        if (!prefs.focusCompletionSoundEnabled && !prefs.focusCompletionVibrationEnabled) {
            builder.setSilent(true)
        }
        getSystemService(NotificationManager::class.java)?.notify(COMPLETION_NOTIFICATION_ID, builder.build())
    }

    private fun updateNotification(state: FocusSessionSessionState) {
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, createNotification(state))
    }

    private fun createNotification(state: FocusSessionSessionState): Notification {
        val sec = state.timeLeftSec.coerceAtLeast(0)
        val timeStr = String.format(Locale.getDefault(), "%02d:%02d", sec / 60, sec % 60)

        val phaseLabel = when {
            state.focusKind == "Deep Focus" -> if (state.mode == "strict") "Deep Focus (Strict)" else "Deep Focus"
            state.pomodoroPhase == PomodoroPhase.SHORT_BREAK -> "Short Break"
            state.pomodoroPhase == PomodoroPhase.LONG_BREAK -> "Long Break"
            else -> "Focus · Cycle ${state.pomodoroCycle + 1}/${state.totalFocusCycles}"
        }
        val taskLabel = state.taskName.ifBlank { getString(R.string.focus_session_default_name) }
        val title = "$taskLabel · $phaseLabel"
        val body = if (state.state == FocusSessionState.PAUSED) {
            "Paused · $timeStr remaining"
        } else {
            getString(R.string.focus_notification_text, timeStr)
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this, 0, openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$phaseLabel · $body"))
            .setSmallIcon(R.drawable.ic_logo)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)

        if (state.mode != "strict") {
            val toggleAction = if (state.state == FocusSessionState.PAUSED) ACTION_RESUME else ACTION_PAUSE
            val toggleLabel = if (state.state == FocusSessionState.PAUSED) "Resume" else "Pause"
            val togglePi = PendingIntent.getService(
                this,
                1,
                Intent(this, FocusForegroundService::class.java).setAction(toggleAction),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, toggleLabel, togglePi)

            if (state.focusKind == "Pomodoro" && state.pomodoroPhase.isBreak) {
                val skipPi = PendingIntent.getService(
                    this,
                    2,
                    Intent(this, FocusForegroundService::class.java).setAction(ACTION_SKIP_PHASE),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, "Skip Break", skipPi)
            }
        }

        return builder.build()
    }

    override fun onDestroy() {
        timerJob?.cancel()
        collectorJob?.cancel()
        serviceJob.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
