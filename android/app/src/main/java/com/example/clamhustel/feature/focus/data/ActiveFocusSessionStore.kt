package com.example.clamhustel.feature.focus.data

import android.content.Context
import android.os.SystemClock
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.clamhustel.feature.focus.domain.FocusSessionState
import com.example.clamhustel.feature.focus.domain.PomodoroPhase
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

private val Context.focusSessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "active_focus_session")

data class PersistedFocusSession(
    val sessionId: String? = null,
    val localSessionKey: String? = null,
    val plannedSessionId: String? = null,
    val state: FocusSessionState = FocusSessionState.IDLE,
    val focusKind: String = "Pomodoro", // "Pomodoro" | "Deep Focus"
    val mode: String = "normal",        // "normal" | "strict"
    val taskName: String = "",
    val subjectId: String? = null,
    val themeId: String = "default",
    val plannedMin: Int = 25,
    val phasePlannedSec: Int = 25 * 60,
    val timeLeftSec: Int = 25 * 60,
    val elapsedSec: Int = 0,
    val startedWallMs: Long = 0L,
    val startedElapsedMs: Long = 0L,
    val pausedAtElapsedMs: Long? = null,
    val accumulatedPausedMs: Long = 0L,
    val lastSavedWallMs: Long = 0L,
    val pomodoroPhase: PomodoroPhase = PomodoroPhase.FOCUS,
    val pomodoroCycle: Int = 0,
    val totalFocusCycles: Int = 4,
    val distractionCount: Int = 0,
    val requiresCooldown: Boolean = false
)

enum class RecoveryOutcome {
    NONE,
    RESUMED_RUNNING,
    RESTORED_PAUSED,
    COMPLETED_WHILE_AWAY,
    INTERRUPTED_REBOOT_STRICT,
    CLEARED_INVALID
}

data class RecoveredSessionResult(
    val outcome: RecoveryOutcome,
    val session: PersistedFocusSession? = null,
    val message: String? = null
)

@Singleton
class ActiveFocusSessionStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.focusSessionDataStore

    private object Keys {
        val SESSION_ID = stringPreferencesKey("session_id")
        val LOCAL_SESSION_KEY = stringPreferencesKey("local_session_key")
        val PLANNED_SESSION_ID = stringPreferencesKey("planned_session_id")
        val STATE = stringPreferencesKey("state")
        val FOCUS_KIND = stringPreferencesKey("focus_kind")
        val MODE = stringPreferencesKey("mode")
        val TASK_NAME = stringPreferencesKey("task_name")
        val SUBJECT_ID = stringPreferencesKey("subject_id")
        val THEME_ID = stringPreferencesKey("theme_id")
        val PLANNED_MIN = intPreferencesKey("planned_min")
        val PHASE_PLANNED_SEC = intPreferencesKey("phase_planned_sec")
        val TIME_LEFT_SEC = intPreferencesKey("time_left_sec")
        val ELAPSED_SEC = intPreferencesKey("elapsed_sec")
        val STARTED_WALL_MS = longPreferencesKey("started_wall_ms")
        val STARTED_ELAPSED_MS = longPreferencesKey("started_elapsed_ms")
        val PAUSED_AT_ELAPSED_MS = longPreferencesKey("paused_at_elapsed_ms")
        val ACCUMULATED_PAUSED_MS = longPreferencesKey("accumulated_paused_ms")
        val LAST_SAVED_WALL_MS = longPreferencesKey("last_saved_wall_ms")
        val POMODORO_PHASE = stringPreferencesKey("pomodoro_phase")
        val POMODORO_CYCLE = intPreferencesKey("pomodoro_cycle")
        val TOTAL_CYCLES = intPreferencesKey("total_cycles")
        val DISTRACTION_COUNT = intPreferencesKey("distraction_count")
        val REQUIRES_COOLDOWN = booleanPreferencesKey("requires_cooldown")
    }

    suspend fun save(session: PersistedFocusSession) {
        val nowWall = System.currentTimeMillis()
        dataStore.edit { prefs ->
            if (session.sessionId != null) prefs[Keys.SESSION_ID] = session.sessionId else prefs.remove(Keys.SESSION_ID)
            if (session.localSessionKey != null) prefs[Keys.LOCAL_SESSION_KEY] = session.localSessionKey else prefs.remove(Keys.LOCAL_SESSION_KEY)
            if (session.plannedSessionId != null) prefs[Keys.PLANNED_SESSION_ID] = session.plannedSessionId else prefs.remove(Keys.PLANNED_SESSION_ID)
            prefs[Keys.STATE] = session.state.name
            prefs[Keys.FOCUS_KIND] = session.focusKind
            prefs[Keys.MODE] = session.mode
            prefs[Keys.TASK_NAME] = session.taskName
            if (session.subjectId != null) prefs[Keys.SUBJECT_ID] = session.subjectId else prefs.remove(Keys.SUBJECT_ID)
            prefs[Keys.THEME_ID] = session.themeId
            prefs[Keys.PLANNED_MIN] = session.plannedMin
            prefs[Keys.PHASE_PLANNED_SEC] = session.phasePlannedSec
            prefs[Keys.TIME_LEFT_SEC] = session.timeLeftSec
            prefs[Keys.ELAPSED_SEC] = session.elapsedSec
            prefs[Keys.STARTED_WALL_MS] = session.startedWallMs
            prefs[Keys.STARTED_ELAPSED_MS] = session.startedElapsedMs
            if (session.pausedAtElapsedMs != null) {
                prefs[Keys.PAUSED_AT_ELAPSED_MS] = session.pausedAtElapsedMs
            } else {
                prefs.remove(Keys.PAUSED_AT_ELAPSED_MS)
            }
            prefs[Keys.ACCUMULATED_PAUSED_MS] = session.accumulatedPausedMs
            prefs[Keys.LAST_SAVED_WALL_MS] = if (session.lastSavedWallMs > 0L) session.lastSavedWallMs else nowWall
            prefs[Keys.POMODORO_PHASE] = session.pomodoroPhase.name
            prefs[Keys.POMODORO_CYCLE] = session.pomodoroCycle
            prefs[Keys.TOTAL_CYCLES] = session.totalFocusCycles
            prefs[Keys.DISTRACTION_COUNT] = session.distractionCount
            prefs[Keys.REQUIRES_COOLDOWN] = session.requiresCooldown
        }
    }

    suspend fun load(): PersistedFocusSession? {
        val prefs = dataStore.data.first()
        val stateName = prefs[Keys.STATE] ?: return null
        val state = runCatching { FocusSessionState.valueOf(stateName) }.getOrNull() ?: return null
        if (state == FocusSessionState.IDLE) return null

        val phase = runCatching {
            PomodoroPhase.valueOf(prefs[Keys.POMODORO_PHASE] ?: PomodoroPhase.FOCUS.name)
        }.getOrDefault(PomodoroPhase.FOCUS)

        return PersistedFocusSession(
            sessionId = prefs[Keys.SESSION_ID],
            localSessionKey = prefs[Keys.LOCAL_SESSION_KEY],
            plannedSessionId = prefs[Keys.PLANNED_SESSION_ID],
            state = state,
            focusKind = prefs[Keys.FOCUS_KIND] ?: "Pomodoro",
            mode = prefs[Keys.MODE] ?: "normal",
            taskName = prefs[Keys.TASK_NAME] ?: "",
            subjectId = prefs[Keys.SUBJECT_ID],
            themeId = prefs[Keys.THEME_ID] ?: "default",
            plannedMin = prefs[Keys.PLANNED_MIN] ?: 25,
            phasePlannedSec = prefs[Keys.PHASE_PLANNED_SEC] ?: ((prefs[Keys.PLANNED_MIN] ?: 25) * 60),
            timeLeftSec = prefs[Keys.TIME_LEFT_SEC] ?: 0,
            elapsedSec = prefs[Keys.ELAPSED_SEC] ?: 0,
            startedWallMs = prefs[Keys.STARTED_WALL_MS] ?: 0L,
            startedElapsedMs = prefs[Keys.STARTED_ELAPSED_MS] ?: 0L,
            pausedAtElapsedMs = prefs[Keys.PAUSED_AT_ELAPSED_MS],
            accumulatedPausedMs = prefs[Keys.ACCUMULATED_PAUSED_MS] ?: 0L,
            lastSavedWallMs = prefs[Keys.LAST_SAVED_WALL_MS] ?: 0L,
            pomodoroPhase = phase,
            pomodoroCycle = prefs[Keys.POMODORO_CYCLE] ?: 0,
            totalFocusCycles = prefs[Keys.TOTAL_CYCLES] ?: 4,
            distractionCount = prefs[Keys.DISTRACTION_COUNT] ?: 0,
            requiresCooldown = prefs[Keys.REQUIRES_COOLDOWN] ?: false
        )
    }

    suspend fun clear() {
        dataStore.edit { it.clear() }
    }
}

/**
 * Pure deterministic recovery policy used across app reopen, process death, and device reboot.
 */
object FocusRecoveryEvaluator {
    private fun safeElapsedRealtime(): Long = runCatching { SystemClock.elapsedRealtime() }.getOrElse { 0L }

    fun evaluate(
        persisted: PersistedFocusSession?,
        currentElapsedMs: Long = safeElapsedRealtime(),
        currentWallMs: Long = System.currentTimeMillis(),
        afterReboot: Boolean = false
    ): RecoveredSessionResult {
        if (persisted == null || persisted.state == FocusSessionState.IDLE) {
            return RecoveredSessionResult(RecoveryOutcome.NONE)
        }

        if (persisted.phasePlannedSec <= 0 || persisted.plannedMin <= 0) {
            return RecoveredSessionResult(
                outcome = RecoveryOutcome.CLEARED_INVALID,
                message = "Cleared invalid focus session state."
            )
        }

        return when (persisted.state) {
            FocusSessionState.PAUSED -> {
                val clampedLeft = persisted.timeLeftSec.coerceIn(1, persisted.phasePlannedSec)
                val restored = persisted.copy(
                    timeLeftSec = clampedLeft,
                    pausedAtElapsedMs = currentElapsedMs,
                    lastSavedWallMs = currentWallMs
                )
                RecoveredSessionResult(RecoveryOutcome.RESTORED_PAUSED, restored)
            }
            FocusSessionState.RUNNING -> {
                val detectedReboot = afterReboot || currentElapsedMs < persisted.startedElapsedMs
                if (detectedReboot) {
                    val wallDeltaSec = ((currentWallMs - persisted.lastSavedWallMs).coerceAtLeast(0L) / 1000L).toInt()
                    val remainingAfterReboot = (persisted.timeLeftSec - wallDeltaSec).coerceAtLeast(0)
                    val totalElapsed = (persisted.phasePlannedSec - remainingAfterReboot).coerceAtLeast(0)

                    if (remainingAfterReboot <= 0) {
                        RecoveredSessionResult(
                            outcome = RecoveryOutcome.COMPLETED_WHILE_AWAY,
                            session = persisted.copy(
                                state = FocusSessionState.COMPLETED,
                                timeLeftSec = 0,
                                elapsedSec = persisted.phasePlannedSec
                            ),
                            message = "Focus timer elapsed while device rebooted."
                        )
                    } else if (persisted.mode == "strict") {
                        // Strict sessions must not silently auto-resume blocking after reboot without consent.
                        RecoveredSessionResult(
                            outcome = RecoveryOutcome.INTERRUPTED_REBOOT_STRICT,
                            session = persisted.copy(
                                state = FocusSessionState.BROKEN,
                                timeLeftSec = remainingAfterReboot,
                                elapsedSec = totalElapsed
                            ),
                            message = "Strict Deep Focus session was interrupted by device restart."
                        )
                    } else {
                        // Non-strict session restored paused so user explicitly decides whether to resume.
                        RecoveredSessionResult(
                            outcome = RecoveryOutcome.RESTORED_PAUSED,
                            session = persisted.copy(
                                state = FocusSessionState.PAUSED,
                                timeLeftSec = remainingAfterReboot,
                                elapsedSec = totalElapsed,
                                startedElapsedMs = currentElapsedMs - totalElapsed * 1000L,
                                pausedAtElapsedMs = currentElapsedMs,
                                accumulatedPausedMs = 0L,
                                lastSavedWallMs = currentWallMs
                            ),
                            message = "Focus session paused after device restart. Tap Resume to continue."
                        )
                    }
                } else {
                    // Same boot (Activity recreation, process death, or service restart)
                    val activeMs = (currentElapsedMs - persisted.startedElapsedMs - persisted.accumulatedPausedMs)
                        .coerceAtLeast(0L)
                    val elapsedSec = (activeMs / 1000L).toInt()
                    val remainingSec = (persisted.phasePlannedSec - elapsedSec).coerceAtLeast(0)
                    if (remainingSec <= 0) {
                        RecoveredSessionResult(
                            outcome = RecoveryOutcome.COMPLETED_WHILE_AWAY,
                            session = persisted.copy(
                                state = FocusSessionState.COMPLETED,
                                timeLeftSec = 0,
                                elapsedSec = persisted.phasePlannedSec
                            )
                        )
                    } else {
                        RecoveredSessionResult(
                            outcome = RecoveryOutcome.RESUMED_RUNNING,
                            session = persisted.copy(
                                timeLeftSec = remainingSec,
                                elapsedSec = elapsedSec,
                                lastSavedWallMs = currentWallMs
                            )
                        )
                    }
                }
            }
            FocusSessionState.COMPLETED -> RecoveredSessionResult(
                outcome = RecoveryOutcome.COMPLETED_WHILE_AWAY,
                session = persisted
            )
            FocusSessionState.BROKEN -> RecoveredSessionResult(
                outcome = RecoveryOutcome.INTERRUPTED_REBOOT_STRICT,
                session = persisted
            )
            FocusSessionState.IDLE -> RecoveredSessionResult(RecoveryOutcome.NONE)
        }
    }
}
