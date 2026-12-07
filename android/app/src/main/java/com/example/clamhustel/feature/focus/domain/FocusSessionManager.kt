package com.example.clamhustel.feature.focus.domain

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.DistractionItemDto
import com.example.clamhustel.feature.focus.data.PersistedFocusSession
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

enum class FocusSessionState {
    IDLE, RUNNING, PAUSED, COMPLETED, BROKEN
}

data class FocusSessionSessionState(
    val sessionId: String? = null,
    val localSessionKey: String? = null,
    val plannedSessionId: String? = null,
    val state: FocusSessionState = FocusSessionState.IDLE,
    val focusKind: String = "Pomodoro",
    val mode: String = "normal",
    val taskName: String = "",
    val subjectId: String? = null,
    val themeId: String = "default",
    val plannedMin: Int = 25,
    val phasePlannedSec: Int = 25 * 60,
    val timeLeftSec: Int = 25 * 60,
    val elapsedSec: Int = 0,
    val distractionCount: Int = 0,
    val requiresCooldown: Boolean = false,
    val startedAt: Long = 0L,
    val startedElapsedMs: Long = 0L,
    val pausedAtElapsedMs: Long? = null,
    val accumulatedPausedMs: Long = 0L,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS,
    val pomodoroCycle: Int = 0,
    val totalFocusCycles: Int = 4,
    val pomodoroConfig: PomodoroConfig = PomodoroConfig()
)

@Singleton
class FocusSessionManager @Inject constructor(
    @ApplicationContext private val context: Context?,
    private val userPreferencesManager: UserPreferencesManager?
) {
    constructor(initialMode: String = "normal", initialPlannedMin: Int = 25) : this(null, null) {
        _stateFlow.value = _stateFlow.value.copy(
            mode = initialMode,
            plannedMin = initialPlannedMin,
            phasePlannedSec = initialPlannedMin * 60,
            timeLeftSec = initialPlannedMin * 60
        )
    }

    private val _stateFlow = MutableStateFlow(FocusSessionSessionState())
    val stateFlow: StateFlow<FocusSessionSessionState> = _stateFlow.asStateFlow()

    @Volatile
    private var cachedBlockedApps: Set<String> = emptySet()

    @Volatile
    private var cachedAllowlist: List<String>? = null

    private val recordedDistractions = java.util.Collections.synchronizedList(mutableListOf<DistractionItemDto>())

    fun recordDistractionItem(item: DistractionItemDto) {
        recordedDistractions.add(item)
    }

    fun consumeRecordedDistractions(): List<DistractionItemDto> {
        synchronized(recordedDistractions) {
            val copy = recordedDistractions.toList()
            recordedDistractions.clear()
            return copy
        }
    }

    fun getState(): FocusSessionSessionState = _stateFlow.value

    /**
     * Blocking and active focus only apply when state is RUNNING (never IDLE, PAUSED, COMPLETED, or BROKEN).
     */
    fun isSessionActive(): Boolean = _stateFlow.value.state == FocusSessionState.RUNNING

    /**
     * App blocking only activates during Deep Focus RUNNING sessions during FOCUS phase.
     */
    fun isBlockingActive(): Boolean {
        val s = _stateFlow.value
        return s.state == FocusSessionState.RUNNING &&
            s.focusKind == "Deep Focus" &&
            s.pomodoroPhase == PomodoroPhase.FOCUS
    }

    fun updateBlockedAppsCache(apps: Set<String>) {
        cachedBlockedApps = apps
    }

    fun start(
        startedAt: Long = System.currentTimeMillis(),
        plannedMin: Int = _stateFlow.value.plannedMin,
        sessionId: String? = null,
        localSessionKey: String? = sessionId ?: "local_$startedAt",
        plannedSessionId: String? = null,
        focusKind: String = _stateFlow.value.focusKind,
        mode: String = _stateFlow.value.mode,
        taskName: String = _stateFlow.value.taskName,
        subjectId: String? = _stateFlow.value.subjectId,
        themeId: String = _stateFlow.value.themeId,
        pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS,
        pomodoroCycle: Int = 0,
        pomodoroConfig: PomodoroConfig = _stateFlow.value.pomodoroConfig,
        elapsedNowMs: Long = currentMonotonicMs()
    ) {
        val phaseDurationSec = when (pomodoroPhase) {
            PomodoroPhase.FOCUS -> plannedMin * 60
            PomodoroPhase.SHORT_BREAK -> pomodoroConfig.shortBreakMin * 60
            PomodoroPhase.LONG_BREAK -> pomodoroConfig.longBreakMin * 60
        }.coerceAtLeast(60)

        _stateFlow.value = FocusSessionSessionState(
            sessionId = sessionId,
            localSessionKey = localSessionKey,
            plannedSessionId = plannedSessionId,
            state = FocusSessionState.RUNNING,
            focusKind = focusKind,
            mode = mode,
            taskName = taskName,
            subjectId = subjectId,
            themeId = themeId,
            plannedMin = plannedMin,
            phasePlannedSec = phaseDurationSec,
            timeLeftSec = phaseDurationSec,
            elapsedSec = 0,
            distractionCount = 0,
            requiresCooldown = false,
            startedAt = startedAt,
            startedElapsedMs = elapsedNowMs,
            pausedAtElapsedMs = null,
            accumulatedPausedMs = 0L,
            pomodoroPhase = pomodoroPhase,
            pomodoroCycle = pomodoroCycle,
            totalFocusCycles = pomodoroConfig.cyclesBeforeLongBreak,
            pomodoroConfig = pomodoroConfig
        )
    }

    fun restoreFromPersisted(persisted: PersistedFocusSession, config: PomodoroConfig = _stateFlow.value.pomodoroConfig) {
        _stateFlow.value = FocusSessionSessionState(
            sessionId = persisted.sessionId,
            localSessionKey = persisted.localSessionKey ?: persisted.sessionId,
            plannedSessionId = persisted.plannedSessionId,
            state = persisted.state,
            focusKind = persisted.focusKind,
            mode = persisted.mode,
            taskName = persisted.taskName,
            subjectId = persisted.subjectId,
            themeId = persisted.themeId,
            plannedMin = persisted.plannedMin,
            phasePlannedSec = persisted.phasePlannedSec,
            timeLeftSec = persisted.timeLeftSec,
            elapsedSec = persisted.elapsedSec,
            distractionCount = persisted.distractionCount,
            requiresCooldown = persisted.requiresCooldown,
            startedAt = persisted.startedWallMs,
            startedElapsedMs = persisted.startedElapsedMs,
            pausedAtElapsedMs = persisted.pausedAtElapsedMs,
            accumulatedPausedMs = persisted.accumulatedPausedMs,
            pomodoroPhase = persisted.pomodoroPhase,
            pomodoroCycle = persisted.pomodoroCycle,
            totalFocusCycles = persisted.totalFocusCycles,
            pomodoroConfig = config
        )
    }

    fun toPersistedSession(): PersistedFocusSession {
        val s = _stateFlow.value
        return PersistedFocusSession(
            sessionId = s.sessionId,
            localSessionKey = s.localSessionKey,
            plannedSessionId = s.plannedSessionId,
            state = s.state,
            focusKind = s.focusKind,
            mode = s.mode,
            taskName = s.taskName,
            subjectId = s.subjectId,
            themeId = s.themeId,
            plannedMin = s.plannedMin,
            phasePlannedSec = s.phasePlannedSec,
            timeLeftSec = s.timeLeftSec,
            elapsedSec = s.elapsedSec,
            startedWallMs = s.startedAt,
            startedElapsedMs = s.startedElapsedMs,
            pausedAtElapsedMs = s.pausedAtElapsedMs,
            accumulatedPausedMs = s.accumulatedPausedMs,
            lastSavedWallMs = System.currentTimeMillis(),
            pomodoroPhase = s.pomodoroPhase,
            pomodoroCycle = s.pomodoroCycle,
            totalFocusCycles = s.totalFocusCycles,
            distractionCount = s.distractionCount,
            requiresCooldown = s.requiresCooldown
        )
    }

    fun updateSessionId(remoteId: String) {
        _stateFlow.update { it.copy(sessionId = remoteId) }
    }

    fun pause(elapsedNowMs: Long = currentMonotonicMs()) {
        val current = _stateFlow.value
        if (current.mode == "strict") return
        if (current.state == FocusSessionState.RUNNING) {
            val activeMs = (elapsedNowMs - current.startedElapsedMs - current.accumulatedPausedMs).coerceAtLeast(0L)
            val elapsedSec = (activeMs / 1000L).toInt().coerceIn(0, current.phasePlannedSec)
            val remaining = (current.phasePlannedSec - elapsedSec).coerceAtLeast(0)
            _stateFlow.value = current.copy(
                state = FocusSessionState.PAUSED,
                pausedAtElapsedMs = elapsedNowMs,
                elapsedSec = elapsedSec,
                timeLeftSec = remaining
            )
        }
    }

    fun resume(elapsedNowMs: Long = currentMonotonicMs()) {
        val current = _stateFlow.value
        if (current.state == FocusSessionState.PAUSED) {
            val pauseDuration = current.pausedAtElapsedMs?.let { (elapsedNowMs - it).coerceAtLeast(0L) } ?: 0L
            _stateFlow.value = current.copy(
                state = FocusSessionState.RUNNING,
                pausedAtElapsedMs = null,
                accumulatedPausedMs = current.accumulatedPausedMs + pauseDuration
            )
        }
    }

    /**
     * Recomputes remaining & elapsed seconds from monotonic clock anchor.
     */
    fun syncMonotonic(elapsedNowMs: Long = currentMonotonicMs()): FocusSessionSessionState {
        val current = _stateFlow.value
        if (current.state != FocusSessionState.RUNNING) return current

        val activeMs = (elapsedNowMs - current.startedElapsedMs - current.accumulatedPausedMs).coerceAtLeast(0L)
        val elapsedSec = (activeMs / 1000L).toInt()
        val remainingSec = (current.phasePlannedSec - elapsedSec).coerceAtLeast(0)
        val next = if (remainingSec <= 0) {
            current.copy(
                timeLeftSec = 0,
                elapsedSec = current.phasePlannedSec,
                state = FocusSessionState.COMPLETED
            )
        } else {
            current.copy(
                timeLeftSec = remainingSec,
                elapsedSec = elapsedSec
            )
        }
        _stateFlow.value = next
        return next
    }

    /**
     * Legacy tick helper preserved for unit tests and step-based simulation.
     */
    fun tick(sec: Int = 1): FocusSessionSessionState {
        val current = _stateFlow.value
        if (current.state != FocusSessionState.RUNNING) return current
        val newTime = current.timeLeftSec - sec
        val newElapsed = current.elapsedSec + sec
        val next = if (newTime <= 0) {
            current.copy(
                timeLeftSec = 0,
                elapsedSec = newElapsed,
                state = FocusSessionState.COMPLETED
            )
        } else {
            current.copy(
                timeLeftSec = newTime,
                elapsedSec = newElapsed
            )
        }
        _stateFlow.value = next
        return next
    }

    /**
     * Transitions Pomodoro phase using PomodoroEngine rules without creating a competing clock.
     */
    fun advancePomodoroPhase(
        newSessionId: String? = null,
        elapsedNowMs: Long = currentMonotonicMs(),
        wallNowMs: Long = System.currentTimeMillis()
    ): FocusSessionSessionState {
        val s = _stateFlow.value
        val engine = PomodoroEngine(
            config = s.pomodoroConfig.copy(focusMin = s.plannedMin)
        ).apply {
            restore(s.pomodoroPhase, s.timeLeftSec, isRunning = true, cycleCount = s.pomodoroCycle)
        }
        val nextPhaseState = engine.skip()
        val nextDurationSec = nextPhaseState.timeLeftSec.coerceAtLeast(60)
        val updated = s.copy(
            sessionId = if (nextPhaseState.phase == PomodoroPhase.FOCUS) newSessionId else s.sessionId,
            state = FocusSessionState.RUNNING,
            pomodoroPhase = nextPhaseState.phase,
            pomodoroCycle = nextPhaseState.cycleCount,
            phasePlannedSec = nextDurationSec,
            timeLeftSec = nextDurationSec,
            elapsedSec = 0,
            distractionCount = if (nextPhaseState.phase == PomodoroPhase.FOCUS) 0 else s.distractionCount,
            startedAt = wallNowMs,
            startedElapsedMs = elapsedNowMs,
            pausedAtElapsedMs = null,
            accumulatedPausedMs = 0L
        )
        _stateFlow.value = updated
        return updated
    }

    fun addDistraction(count: Int = 1) {
        _stateFlow.update { it.copy(distractionCount = it.distractionCount + count) }
    }

    fun requestEndEarly(): Boolean {
        val current = _stateFlow.value
        return if (current.mode == "strict") {
            _stateFlow.value = current.copy(requiresCooldown = true)
            false
        } else {
            _stateFlow.value = current.copy(state = FocusSessionState.BROKEN)
            true
        }
    }

    fun confirmStrictEnd(phrase: String): Boolean {
        return if (phrase.trim().uppercase() == "I AM FOCUSED") {
            _stateFlow.update { it.copy(state = FocusSessionState.BROKEN, requiresCooldown = false) }
            true
        } else {
            false
        }
    }

    fun dismissCooldown() {
        _stateFlow.update { it.copy(requiresCooldown = false) }
    }

    fun completeManually() {
        _stateFlow.update { it.copy(state = FocusSessionState.COMPLETED, timeLeftSec = 0) }
    }

    fun resetToIdle() {
        recordedDistractions.clear()
        _stateFlow.update {
            it.copy(
                sessionId = null,
                localSessionKey = null,
                plannedSessionId = null,
                state = FocusSessionState.IDLE,
                requiresCooldown = false,
                pausedAtElapsedMs = null,
                accumulatedPausedMs = 0L
            )
        }
    }

    /**
     * Non-blocking allowlist and cache check safe for AccessibilityService callback thread.
     */
    fun shouldBlock(pkg: String, customBlocked: List<String>? = null, customAllowlist: List<String>? = null): Boolean {
        if (pkg.isBlank()) return false
        val allowlist = customAllowlist ?: cachedAllowlist ?: buildRuntimeAllowlist().also { cachedAllowlist = it }
        if (allowlist.contains(pkg)) return false
        val blocked = customBlocked ?: cachedBlockedApps.toList()
        return blocked.contains(pkg)
    }

    fun resolveAppLabel(pkg: String): String {
        val ctx = context ?: return pkg
        return try {
            val info = ctx.packageManager.getApplicationInfo(pkg, 0)
            ctx.packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    private fun buildRuntimeAllowlist(): List<String> {
        val list = mutableListOf(
            "com.android.systemui",
            "com.android.settings"
        )
        context?.let { ctx ->
            list.add(ctx.packageName)
            try {
                val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                val resolveInfo = ctx.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                resolveInfo?.activityInfo?.packageName?.let { list.add(it) }
            } catch (_: Exception) {}

            try {
                val settingsIntent = Intent(Settings.ACTION_SETTINGS)
                val settingsInfo = ctx.packageManager.resolveActivity(settingsIntent, PackageManager.MATCH_DEFAULT_ONLY)
                settingsInfo?.activityInfo?.packageName?.let { list.add(it) }
            } catch (_: Exception) {}

            try {
                val telecomManager = ctx.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                telecomManager?.defaultDialerPackage?.let { list.add(it) }
            } catch (_: Exception) {}

            try {
                Telephony.Sms.getDefaultSmsPackage(ctx)?.let { list.add(it) }
            } catch (_: Exception) {}
        }
        return list.distinct()
    }

    private fun currentMonotonicMs(): Long = runCatching {
        SystemClock.elapsedRealtime()
    }.getOrElse { System.currentTimeMillis() }
}
