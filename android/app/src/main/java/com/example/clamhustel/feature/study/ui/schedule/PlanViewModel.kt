package com.example.clamhustel.feature.study.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.StudySessionStatus
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.notifications.StudyReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class TodayAccountabilityMetrics(
    val upcomingCount: Int = 0,
    val inProgressCount: Int = 0,
    val attentionCount: Int = 0,
    val completedCount: Int = 0,
    val missedCount: Int = 0,
    val xpEarnedToday: Int = 0,
    val potentialXpRemaining: Int = 0,
    val remainingPlannedMinutes: Int = 0,
    val nextSessionCountdownMinutes: Int? = null
)

data class PlanUiState(
    val selectedDate: LocalDate = LocalDate.now(),
    val sessions: List<StudySessionEntity> = emptyList(),
    val allSessions: List<StudySessionEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val todayAccountability: TodayAccountabilityMetrics = TodayAccountabilityMetrics(),
    val isAddSheetOpen: Boolean = false,
    val subjectId: String = "",
    val startMin: Int = 540, // 09:00
    val durationMin: Int = 60,
    val goal: String = "",
    val overlapError: String? = null,
    val rescheduleSession: StudySessionEntity? = null,
    val rescheduleDate: LocalDate = LocalDate.now(),
    val rescheduleStartMin: Int = 540,
    val rescheduleDurationMin: Int = 60,
    val rescheduleError: String? = null,
    val statusMessage: String? = null
)

@HiltViewModel
class PlanViewModel @Inject constructor(
    private val studyRepository: StudyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlanUiState())
    val uiState: StateFlow<PlanUiState> = combine(
        _uiState,
        studyRepository.sessions,
        studyRepository.subjects
    ) { state, sessions, subjects ->
        val dateStr = state.selectedDate.format(DateTimeFormatter.ISO_DATE)
        val daySessions = sessions.filter {
            it.date == dateStr && it.status != StudySessionStatus.CANCELLED
        }
        val todayStr = LocalDate.now().format(DateTimeFormatter.ISO_DATE)
        val accountability = computeTodayAccountability(sessions, todayStr, System.currentTimeMillis())
        state.copy(
            sessions = daySessions,
            allSessions = sessions,
            subjects = subjects,
            todayAccountability = accountability
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlanUiState())

    init {
        viewModelScope.launch {
            runCatching { studyRepository.reconcileLocalSessionsAndReschedule() }
        }
    }

    fun setSelectedDate(date: LocalDate) {
        _uiState.update { it.copy(selectedDate = date) }
    }

    fun openAddSheet() {
        val defaultSubjectId = uiState.value.subjects.firstOrNull()?.let { it.remoteId ?: it.localId.toString() } ?: ""
        _uiState.update {
            it.copy(
                isAddSheetOpen = true,
                subjectId = defaultSubjectId,
                startMin = 540,
                durationMin = 60,
                goal = "",
                overlapError = null
            )
        }
    }

    fun closeAddSheet() {
        _uiState.update { it.copy(isAddSheetOpen = false, overlapError = null) }
    }

    fun onSubjectChange(subjectId: String) {
        _uiState.update { it.copy(subjectId = subjectId) }
    }

    fun onStartMinChange(startMin: Int) {
        _uiState.update { it.copy(startMin = startMin, overlapError = null) }
    }

    fun onDurationChange(durationMin: Int) {
        _uiState.update { it.copy(durationMin = durationMin, overlapError = null) }
    }

    fun onGoalChange(goal: String) {
        _uiState.update { it.copy(goal = goal) }
    }

    fun saveManualSession() {
        val state = _uiState.value
        if (state.subjectId.isBlank()) return

        val newStart = state.startMin
        val newEnd = state.startMin + state.durationMin

        val hasOverlap = uiState.value.sessions
            .filter { it.status !in setOf(StudySessionStatus.CANCELLED, StudySessionStatus.MISSED) }
            .any { s ->
                val sStart = s.startMin
                val sEnd = s.startMin + s.durationMin
                !(newEnd <= sStart || newStart >= sEnd)
            }

        if (hasOverlap) {
            _uiState.update { it.copy(overlapError = "Time slot overlaps with an existing study session.") }
            return
        }

        viewModelScope.launch {
            studyRepository.addSession(
                StudySessionEntity(
                    subjectId = state.subjectId,
                    taskId = null,
                    date = state.selectedDate.format(DateTimeFormatter.ISO_DATE),
                    startMin = state.startMin,
                    durationMin = state.durationMin,
                    goal = state.goal,
                    source = "manual",
                    done = false,
                    status = StudySessionStatus.SCHEDULED
                )
            )
            closeAddSheet()
        }
    }

    fun startSession(session: StudySessionEntity) {
        viewModelScope.launch {
            studyRepository.startStudySession(session)
        }
    }

    fun completeSession(session: StudySessionEntity) {
        viewModelScope.launch {
            val completed = studyRepository.completeStudySession(session)
            _uiState.update {
                it.copy(statusMessage = "Session completed · +${completed.xpEarned} XP")
            }
        }
    }

    fun missSession(session: StudySessionEntity) {
        viewModelScope.launch {
            studyRepository.missStudySession(session)
        }
    }

    fun openRescheduleSheet(session: StudySessionEntity) {
        if (session.status == StudySessionStatus.COMPLETED || session.status == StudySessionStatus.CANCELLED || session.done) {
            return
        }
        val parsedDate = runCatching { LocalDate.parse(session.date.take(10)) }.getOrElse { LocalDate.now() }
        val fallbackDate = if (parsedDate.isBefore(LocalDate.now())) LocalDate.now() else parsedDate
        _uiState.update {
            it.copy(
                rescheduleSession = session,
                rescheduleDate = fallbackDate,
                rescheduleStartMin = session.startMin,
                rescheduleDurationMin = session.durationMin,
                rescheduleError = null
            )
        }
    }

    fun closeRescheduleSheet() {
        _uiState.update { it.copy(rescheduleSession = null, rescheduleError = null) }
    }

    fun onRescheduleDateChange(date: LocalDate) {
        _uiState.update { it.copy(rescheduleDate = date, rescheduleError = null) }
    }

    fun onRescheduleStartMinChange(startMin: Int) {
        _uiState.update { it.copy(rescheduleStartMin = startMin, rescheduleError = null) }
    }

    fun onRescheduleDurationChange(durationMin: Int) {
        _uiState.update { it.copy(rescheduleDurationMin = durationMin, rescheduleError = null) }
    }

    fun confirmReschedule() {
        val state = uiState.value
        val target = state.rescheduleSession ?: return
        val newDateStr = state.rescheduleDate.format(DateTimeFormatter.ISO_DATE)
        if (state.rescheduleDate.isBefore(LocalDate.now())) {
            _uiState.update { it.copy(rescheduleError = "Cannot reschedule into a past date.") }
            return
        }
        val newStart = state.rescheduleStartMin
        val newEnd = newStart + state.rescheduleDurationMin
        if (newStart < 0 || newEnd > 1440) {
            _uiState.update { it.copy(rescheduleError = "Time slot must stay within 00:00–24:00.") }
            return
        }
        val hasOverlap = state.allSessions
            .filter {
                it.localId != target.localId &&
                    it.date == newDateStr &&
                    it.status !in setOf(StudySessionStatus.CANCELLED, StudySessionStatus.MISSED)
            }
            .any { s ->
                val sEnd = s.startMin + s.durationMin
                !(newEnd <= s.startMin || newStart >= sEnd)
            }
        if (hasOverlap) {
            _uiState.update { it.copy(rescheduleError = "Rescheduled slot overlaps with another active session.") }
            return
        }

        viewModelScope.launch {
            studyRepository.rescheduleStudySession(
                session = target,
                newDate = newDateStr,
                newStartMin = newStart,
                newDurationMin = state.rescheduleDurationMin
            )
            _uiState.update {
                it.copy(
                    selectedDate = state.rescheduleDate,
                    rescheduleSession = null,
                    rescheduleError = null,
                    statusMessage = "Session rescheduled"
                )
            }
        }
    }

    fun openSessionFromNotification(
        sessionKey: String,
        action: String,
        onLaunchFocus: (StudySessionEntity, String?) -> Unit = { _, _ -> }
    ) {
        val all = uiState.value.allSessions
        val match = all.find { StudyReminderScheduler.sessionKeyFor(it) == sessionKey } ?: return
        val subjectName = uiState.value.subjects.find {
            (it.remoteId ?: it.localId.toString()) == match.subjectId
        }?.name
        runCatching { LocalDate.parse(match.date.take(10)) }.getOrNull()?.let { date ->
            setSelectedDate(date)
        }
        when (action) {
            "reschedule" -> openRescheduleSheet(match)
            "start_focus" -> {
                startSession(match)
                onLaunchFocus(match, subjectName)
            }
            "continue_studying" -> {
                viewModelScope.launch {
                    val extMin = studyRepository.getPreferredExtensionMinutes()
                    val result = studyRepository.extendStudySession(match, extMin)
                    val msg = if (result.conflicts.isNotEmpty()) {
                        "Extended +${extMin}m. ${result.conflicts.size} upcoming session(s) need manual rescheduling."
                    } else if (result.shiftedSessions.isNotEmpty()) {
                        "Extended +${extMin}m and shifted ${result.shiftedSessions.size} upcoming session(s)."
                    } else {
                        "Extended study session by +${extMin}m."
                    }
                    _uiState.update { it.copy(statusMessage = msg) }
                    onLaunchFocus(result.extendedSession, subjectName)
                }
            }
        }
    }

    fun dismissStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun toggleSessionDone(session: StudySessionEntity) {
        if (session.done || session.status == StudySessionStatus.COMPLETED || session.status == StudySessionStatus.MISSED) {
            return
        }
        completeSession(session)
    }

    fun deleteSession(session: StudySessionEntity) {
        viewModelScope.launch {
            studyRepository.deleteSession(session)
        }
    }

    companion object {
        fun computeTodayAccountability(
            sessions: List<StudySessionEntity>,
            todayIso: String,
            nowMs: Long
        ): TodayAccountabilityMetrics {
            val todaySessions = sessions.filter {
                it.date == todayIso && it.status != StudySessionStatus.CANCELLED
            }
            var upcoming = 0
            var inProgress = 0
            var attention = 0
            var completed = 0
            var missed = 0
            var xpEarned = 0
            var potentialRemaining = 0
            var remainingMinutes = 0
            var earliestFutureStartMs: Long? = null

            todaySessions.forEach { session ->
                val (startMs, endMs) = StudyReminderScheduler.resolveStartEndMillis(session)
                val isCompleted = session.done || session.status == StudySessionStatus.COMPLETED
                val isMissed = session.status == StudySessionStatus.MISSED
                when {
                    isCompleted -> {
                        completed++
                        xpEarned += session.xpEarned
                    }
                    isMissed -> missed++
                    nowMs >= endMs || session.requiresAttention -> {
                        attention++
                        remainingMinutes += session.durationMin
                        val lateMin = if (session.actualStartedAt != null) session.lateStartMinutes else 0
                        potentialRemaining += StudyRepository.computePotentialXp(session.durationMin, lateMin)
                    }
                    session.status == StudySessionStatus.IN_PROGRESS -> {
                        inProgress++
                        remainingMinutes += session.durationMin
                        potentialRemaining += StudyRepository.computePotentialXp(
                            session.durationMin,
                            session.lateStartMinutes
                        )
                    }
                    else -> {
                        upcoming++
                        remainingMinutes += session.durationMin
                        val prospectiveLate = ((nowMs - startMs) / 60_000L).toInt().coerceAtLeast(0)
                        potentialRemaining += StudyRepository.computePotentialXp(session.durationMin, prospectiveLate)
                        if (startMs >= nowMs && (earliestFutureStartMs == null || startMs < earliestFutureStartMs!!)) {
                            earliestFutureStartMs = startMs
                        }
                    }
                }
            }

            val countdownMin = earliestFutureStartMs?.let {
                ((it - nowMs) / 60_000L).toInt().coerceAtLeast(0)
            }

            return TodayAccountabilityMetrics(
                upcomingCount = upcoming,
                inProgressCount = inProgress,
                attentionCount = attention,
                completedCount = completed,
                missedCount = missed,
                xpEarnedToday = xpEarned,
                potentialXpRemaining = potentialRemaining,
                remainingPlannedMinutes = remainingMinutes,
                nextSessionCountdownMinutes = countdownMin
            )
        }
    }
}
