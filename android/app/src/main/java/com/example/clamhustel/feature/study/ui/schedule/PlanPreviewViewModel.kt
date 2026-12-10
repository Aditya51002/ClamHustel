package com.example.clamhustel.feature.study.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.AvailabilityDto
import com.example.clamhustel.core.network.GenerateScheduleRequest
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.core.network.SessionRequest
import com.example.clamhustel.core.network.StudyPlanDto
import com.example.clamhustel.core.network.userMessage
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.data.local.TaskEntity
import com.example.clamhustel.feature.study.domain.DraftValidationResult
import com.example.clamhustel.feature.study.domain.SchedulePreviewValidator
import com.example.clamhustel.feature.wellness.data.remote.LearningProfileDto
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class DayAvailabilityUi(
    val day: Int, // 0=Sun, 1=Mon..6=Sat
    val label: String,
    val enabled: Boolean,
    val startMin: Int,
    val endMin: Int
)

fun defaultDayAvailability(): List<DayAvailabilityUi> = listOf(
    DayAvailabilityUi(1, "Mon", enabled = true, startMin = 17 * 60, endMin = 20 * 60),
    DayAvailabilityUi(2, "Tue", enabled = true, startMin = 17 * 60, endMin = 20 * 60),
    DayAvailabilityUi(3, "Wed", enabled = true, startMin = 17 * 60, endMin = 20 * 60),
    DayAvailabilityUi(4, "Thu", enabled = true, startMin = 17 * 60, endMin = 20 * 60),
    DayAvailabilityUi(5, "Fri", enabled = true, startMin = 17 * 60, endMin = 20 * 60),
    DayAvailabilityUi(6, "Sat", enabled = true, startMin = 10 * 60, endMin = 13 * 60),
    DayAvailabilityUi(0, "Sun", enabled = false, startMin = 14 * 60, endMin = 17 * 60)
)

data class PlanPreviewUiState(
    // Source data
    val subjects: List<SubjectEntity> = emptyList(),
    val openTasks: List<TaskEntity> = emptyList(),
    val existingSessions: List<StudySessionEntity> = emptyList(),
    // Student planner inputs
    val selectedSubjectIds: Set<String> = emptySet(),
    val subjectPriorities: Map<String, Int> = emptyMap(),
    val subjectExamOverrides: Map<String, LocalDate> = emptyMap(),
    val startDate: LocalDate = LocalDate.now(),
    val horizonDays: Int = 7,
    val targetExamDate: LocalDate? = null,
    val requirements: String = "",
    val includeExistingTasks: Boolean = true,
    val selectedTaskIds: Set<String> = emptySet(),
    val hasUserModifiedTaskSelection: Boolean = false,
    val taskSearchQuery: String = "",
    val showAllTasks: Boolean = false,
    val dayAvailability: List<DayAvailabilityUi> = defaultDayAvailability(),
    val maxDailyMinutes: Int = 180,
    val preferredStudyPeriod: String = "flexible",
    val breakMinutes: Int = 10,
    val manualSessionMinutes: Int = 50,
    val useLearningProfile: Boolean = true,
    val includeMoodContext: Boolean = false,
    val learningProfile: LearningProfileDto? = null,
    // Draft & review state
    val draftPlan: StudyPlanDto? = null,
    val sessions: List<SessionRequest> = emptyList(),
    val warnings: List<String> = emptyList(),
    val validationResult: DraftValidationResult = DraftValidationResult(isValid = true),
    val planHistory: List<StudyPlanDto> = emptyList(),
    val showHistorySheet: Boolean = false,
    val isLoading: Boolean = false,
    val isAccepted: Boolean = false,
    val isRejected: Boolean = false,
    val errorMessage: String? = null
)

@HiltViewModel
class PlanPreviewViewModel @Inject constructor(
    private val studyRepository: StudyRepository,
    private val wellnessRepository: WellnessRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlanPreviewUiState())
    val uiState: StateFlow<PlanPreviewUiState> = _uiState.asStateFlow()

    init {
        observeStudyData()
        loadInitialContext()
    }

    private fun observeStudyData() {
        viewModelScope.launch {
            studyRepository.subjects.collect { subjects ->
                _uiState.update { state ->
                    val availableKeys = subjects.map { it.remoteId ?: it.localId.toString() }.toSet()
                    val newSelection = if (state.selectedSubjectIds.isEmpty() && availableKeys.isNotEmpty()) {
                        availableKeys
                    } else {
                        state.selectedSubjectIds.intersect(availableKeys)
                    }
                    val examDefaults = state.subjectExamOverrides.toMutableMap()
                    subjects.forEach { subject ->
                        val id = subject.remoteId ?: subject.localId.toString()
                        if (id !in examDefaults && subject.examDate != null) {
                            examDefaults[id] = Instant.ofEpochMilli(subject.examDate)
                                .atZone(ZoneId.systemDefault())
                                .toLocalDate()
                        }
                    }
                    state.copy(
                        subjects = subjects,
                        selectedSubjectIds = newSelection,
                        subjectExamOverrides = examDefaults
                    )
                }
            }
        }

        viewModelScope.launch {
            studyRepository.tasks.collect { tasks ->
                val open = tasks.filter { it.status != "done" }
                _uiState.update { state ->
                    val openKeys = open.map { it.remoteId ?: it.localId.toString() }.toSet()
                    val selectedTasks = when {
                        !state.includeExistingTasks -> emptySet()
                        !state.hasUserModifiedTaskSelection && state.selectedTaskIds.isEmpty() -> openKeys
                        else -> state.selectedTaskIds.intersect(openKeys)
                    }
                    state.copy(openTasks = open, selectedTaskIds = selectedTasks)
                }
            }
        }

        viewModelScope.launch {
            studyRepository.sessions.collect { existing ->
                _uiState.update { state ->
                    val revalidated = revalidateSessions(state.copy(existingSessions = existing), state.sessions)
                    state.copy(existingSessions = existing, validationResult = revalidated)
                }
            }
        }
    }

    private fun loadInitialContext() {
        viewModelScope.launch {
            runCatching { studyRepository.syncWithServer() }
            refreshLearningProfile()
            loadPlanHistory()
        }
    }

    fun refreshLearningProfile() {
        val repo = wellnessRepository ?: return
        viewModelScope.launch {
            when (val profileRes = repo.getLearningProfile()) {
                is Result.Success -> {
                    // Only store learning profile defaults; never overwrite user-selected manual preferences
                    _uiState.update { it.copy(learningProfile = profileRes.data) }
                }
                is Result.Error -> Unit
            }
        }
    }

    fun loadPlanHistory() {
        viewModelScope.launch {
            runCatching { studyRepository.getStudyPlans() }
                .onSuccess { plans -> _uiState.update { it.copy(planHistory = plans) } }
        }
    }

    fun toggleSubject(subjectKey: String) {
        _uiState.update { state ->
            val updated = if (subjectKey in state.selectedSubjectIds) {
                state.selectedSubjectIds - subjectKey
            } else {
                state.selectedSubjectIds + subjectKey
            }
            state.copy(selectedSubjectIds = updated, errorMessage = null)
        }
    }

    fun setSubjectPriority(subjectKey: String, priority: Int) {
        _uiState.update { state ->
            val updated = state.subjectPriorities.toMutableMap().apply {
                put(subjectKey, priority.coerceIn(1, 5))
            }
            state.copy(subjectPriorities = updated)
        }
    }

    fun setSubjectExamOverride(subjectKey: String, examDate: LocalDate?) {
        _uiState.update { state ->
            val updated = state.subjectExamOverrides.toMutableMap()
            if (examDate == null) updated.remove(subjectKey) else updated[subjectKey] = examDate
            state.copy(subjectExamOverrides = updated, errorMessage = null)
        }
    }

    fun setStartDate(date: LocalDate) {
        _uiState.update { state -> state.copy(startDate = date, errorMessage = null) }
    }

    fun setHorizonDays(days: Int) {
        _uiState.update { state -> state.copy(horizonDays = days.coerceIn(1, 30), errorMessage = null) }
    }

    fun setTargetExamDate(date: LocalDate?) {
        _uiState.update { state -> state.copy(targetExamDate = date, errorMessage = null) }
    }

    fun setRequirements(text: String) {
        _uiState.update { it.copy(requirements = text) }
    }

    fun setIncludeExistingTasks(include: Boolean) {
        _uiState.update { state ->
            val openIds = if (include) state.openTasks.map { it.remoteId ?: it.localId.toString() }.toSet() else emptySet()
            state.copy(
                includeExistingTasks = include,
                selectedTaskIds = openIds,
                hasUserModifiedTaskSelection = true
            )
        }
    }

    fun toggleTask(taskKey: String) {
        _uiState.update { state ->
            val updated = if (taskKey in state.selectedTaskIds) {
                state.selectedTaskIds - taskKey
            } else {
                state.selectedTaskIds + taskKey
            }
            state.copy(selectedTaskIds = updated, hasUserModifiedTaskSelection = true)
        }
    }

    fun selectAllTasks() {
        _uiState.update { state ->
            val allKeys = state.openTasks.map { it.remoteId ?: it.localId.toString() }.toSet()
            state.copy(
                includeExistingTasks = true,
                selectedTaskIds = allKeys,
                hasUserModifiedTaskSelection = true
            )
        }
    }

    fun deselectAllTasks() {
        _uiState.update { state ->
            state.copy(
                selectedTaskIds = emptySet(),
                hasUserModifiedTaskSelection = true
            )
        }
    }

    fun setTaskSearchQuery(query: String) {
        _uiState.update { it.copy(taskSearchQuery = query) }
    }

    fun toggleShowAllTasks() {
        _uiState.update { it.copy(showAllTasks = !it.showAllTasks) }
    }

    fun setDayEnabled(day: Int, enabled: Boolean) {
        _uiState.update { state ->
            val updated = state.dayAvailability.map {
                if (it.day == day) it.copy(enabled = enabled) else it
            }
            state.copy(dayAvailability = updated, errorMessage = null)
        }
    }

    fun setDayTimeWindow(day: Int, startMin: Int, endMin: Int) {
        val safeStart = startMin.coerceIn(0, 1410)
        val safeEnd = endMin.coerceIn((safeStart + 30).coerceAtMost(1440), 1440)
        _uiState.update { state ->
            val updated = state.dayAvailability.map {
                if (it.day == day) it.copy(enabled = true, startMin = safeStart, endMin = safeEnd) else it
            }
            state.copy(dayAvailability = updated, errorMessage = null)
        }
    }

    fun setMaxDailyMinutes(minutes: Int) {
        _uiState.update { it.copy(maxDailyMinutes = minutes.coerceIn(30, 600), errorMessage = null) }
    }

    fun setPreferredStudyPeriod(period: String) {
        _uiState.update { it.copy(preferredStudyPeriod = period) }
    }

    fun setBreakMinutes(minutes: Int) {
        _uiState.update { state ->
            val updatedState = state.copy(breakMinutes = minutes.coerceIn(0, 45))
            updatedState.copy(validationResult = revalidateSessions(updatedState, updatedState.sessions))
        }
    }

    fun setUseLearningProfile(enabled: Boolean) {
        _uiState.update { state ->
            val updatedState = state.copy(useLearningProfile = enabled)
            updatedState.copy(validationResult = revalidateSessions(updatedState, updatedState.sessions))
        }
    }

    fun effectiveStudyPeriod(state: PlanPreviewUiState = _uiState.value): String =
        if (state.useLearningProfile) {
            state.learningProfile?.peakFocusPeriod ?: state.preferredStudyPeriod
        } else {
            state.preferredStudyPeriod
        }

    fun effectiveBreakMinutes(state: PlanPreviewUiState = _uiState.value): Int =
        if (state.useLearningProfile) {
            state.learningProfile?.preferredBreakMin ?: state.breakMinutes
        } else {
            state.breakMinutes
        }

    fun effectiveSessionMinutes(state: PlanPreviewUiState = _uiState.value): Int =
        if (state.useLearningProfile) {
            state.learningProfile?.preferredSessionMin ?: state.manualSessionMinutes
        } else {
            state.manualSessionMinutes
        }

    fun setIncludeMoodContext(enabled: Boolean) {
        _uiState.update { it.copy(includeMoodContext = enabled) }
    }

    fun setHistorySheetVisible(visible: Boolean) {
        if (visible) loadPlanHistory()
        _uiState.update { it.copy(showHistorySheet = visible) }
    }

    fun clearForm() {
        val current = _uiState.value
        _uiState.value = PlanPreviewUiState(
            subjects = current.subjects,
            openTasks = current.openTasks,
            existingSessions = current.existingSessions,
            learningProfile = current.learningProfile,
            planHistory = current.planHistory
        )
    }

    fun reopenPlanFromHistory(plan: StudyPlanDto) {
        _uiState.update { state ->
            val sessions = plan.proposedSessions
            state.copy(
                draftPlan = plan,
                sessions = sessions,
                warnings = plan.warnings,
                validationResult = revalidateSessions(state, sessions),
                isAccepted = plan.status == "ACCEPTED" || plan.status == "ACTIVE",
                isRejected = plan.status == "REJECTED",
                showHistorySheet = false,
                errorMessage = null
            )
        }
    }

    fun generatePlan(parentPlanId: String? = null) {
        val state = _uiState.value
        val today = LocalDate.now()
        if (state.startDate.isBefore(today)) {
            _uiState.update { it.copy(errorMessage = "Planning start date cannot be in the past.") }
            return
        }
        if (state.targetExamDate != null && state.targetExamDate.isBefore(state.startDate)) {
            _uiState.update { it.copy(errorMessage = "Target exam date cannot be before planning start date.") }
            return
        }

        val enabledWindows = state.dayAvailability
            .filter { it.enabled && it.endMin > it.startMin }
            .map { AvailabilityDto(day = it.day, startMin = it.startMin, endMin = it.endMin) }
        if (enabledWindows.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Select at least one available day and study window.") }
            return
        }

        if (state.subjects.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Add at least one subject in the Subjects tab first.") }
            return
        }

        if (state.selectedSubjectIds.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Select at least one subject to prepare.") }
            return
        }

        val formatter = DateTimeFormatter.ISO_LOCAL_DATE

        viewModelScope.launch {
            _uiState.update {
                it.copy(isLoading = true, isAccepted = false, isRejected = false, errorMessage = null)
            }
            try {
                // Ensure any local-only subjects or selected tasks sync first so they are never silently dropped
                val hasUnsyncedSelection = state.selectedSubjectIds.any { key ->
                    state.subjects.find { (it.remoteId ?: it.localId.toString()) == key }?.remoteId == null
                } || (state.includeExistingTasks && state.selectedTaskIds.any { key ->
                    state.openTasks.find { (it.remoteId ?: it.localId.toString()) == key }?.remoteId == null
                })

                if (hasUnsyncedSelection) {
                    runCatching { studyRepository.syncUnsyncedPlannerInputs() }
                }

                val latestSubjects = runCatching { studyRepository.subjects.first() }.getOrDefault(state.subjects)
                val latestOpenTasks = runCatching { studyRepository.tasks.first().filter { it.status != "done" } }
                    .getOrDefault(state.openTasks)

                val syncedSubjectIds = state.selectedSubjectIds.mapNotNull { selectedKey ->
                    latestSubjects.find {
                        it.remoteId == selectedKey || it.localId.toString() == selectedKey
                    }?.remoteId
                }.distinct()

                if (syncedSubjectIds.isEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Selected subjects are local-only right now. Connect to sync them before generating an AI plan."
                        )
                    }
                    return@launch
                }

                val examDateMap = state.subjectExamOverrides
                    .mapNotNull { (key, d) ->
                        val remoteKey = latestSubjects.find {
                            it.remoteId == key || it.localId.toString() == key
                        }?.remoteId ?: key
                        if (remoteKey in syncedSubjectIds) remoteKey to d.format(formatter) else null
                    }
                    .toMap()

                val invalidExamSubjects = examDateMap.filterValues { it < state.startDate.format(formatter) }
                if (invalidExamSubjects.isNotEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "A selected subject has an exam date earlier than your planning start date."
                        )
                    }
                    return@launch
                }

                val matchedTasks = if (state.includeExistingTasks) {
                    state.selectedTaskIds.mapNotNull { key ->
                        latestOpenTasks.find { it.remoteId == key || it.localId.toString() == key }
                    }
                } else {
                    emptyList()
                }
                val stillUnsyncedTasks = matchedTasks.filter { it.remoteId == null }
                if (stillUnsyncedTasks.isNotEmpty()) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = "Some selected tasks are not synced yet (${stillUnsyncedTasks.size} local). Sync online or deselect them before planning."
                        )
                    }
                    return@launch
                }

                val syncedTaskIds = matchedTasks.mapNotNull { it.remoteId }.distinct()
                val selectionMode = when {
                    !state.includeExistingTasks -> "NONE"
                    syncedTaskIds.isEmpty() -> "NONE"
                    else -> "SELECTED"
                }

                val request = GenerateScheduleRequest(
                    horizonDays = state.horizonDays,
                    availability = enabledWindows,
                    startDate = state.startDate.format(formatter),
                    targetExamDate = state.targetExamDate?.format(formatter),
                    subjectIds = syncedSubjectIds.takeIf { it.isNotEmpty() },
                    subjectExamDates = examDateMap.takeIf { it.isNotEmpty() },
                    subjectPriorities = state.subjectPriorities
                        .mapNotNull { (key, prio) ->
                            val remoteKey = latestSubjects.find {
                                it.remoteId == key || it.localId.toString() == key
                            }?.remoteId ?: key
                            if (remoteKey in syncedSubjectIds) remoteKey to prio else null
                        }
                        .toMap()
                        .takeIf { it.isNotEmpty() },
                    taskIds = syncedTaskIds,
                    taskSelectionMode = selectionMode,
                    maxDailyMinutes = state.maxDailyMinutes,
                    preferredStudyPeriod = effectiveStudyPeriod(state),
                    breakMinutes = effectiveBreakMinutes(state),
                    preferredSessionMinutes = effectiveSessionMinutes(state),
                    requirements = state.requirements.trim().takeIf { it.isNotEmpty() },
                    includeExistingTasks = state.includeExistingTasks,
                    useLearningProfile = state.useLearningProfile,
                    includeMoodContext = state.includeMoodContext,
                    parentPlanId = parentPlanId
                )

                val draft = studyRepository.generateAiPlanDraft(request)
                _uiState.update { current ->
                    val validation = revalidateSessions(current, draft.proposedSessions)
                    current.copy(
                        draftPlan = draft,
                        sessions = draft.proposedSessions,
                        warnings = draft.warnings,
                        validationResult = validation,
                        isLoading = false
                    )
                }
                loadPlanHistory()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.userMessage ?: "Failed to generate study plan")
                }
            }
        }
    }

    /**
     * Compatibility entry point using current user-configured availability rather than hardcoded 9–5.
     */
    fun generatePreview() {
        val state = _uiState.value
        val enabledWindows = state.dayAvailability
            .filter { it.enabled && it.endMin > it.startMin }
            .map { AvailabilityDto(day = it.day, startMin = it.startMin, endMin = it.endMin) }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val preview = studyRepository.generateAiPreview(
                    horizonDays = state.horizonDays,
                    availability = enabledWindows,
                    startDate = state.startDate
                )
                _uiState.update { current ->
                    val validation = revalidateSessions(current, preview)
                    current.copy(
                        sessions = preview,
                        validationResult = validation,
                        isLoading = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.userMessage ?: "Failed to generate schedule")
                }
            }
        }
    }

    fun editSession(index: Int, updatedSession: SessionRequest) {
        _uiState.update { state ->
            val updated = state.sessions.toMutableList()
            if (index in updated.indices) {
                updated[index] = updatedSession
            }
            val validation = revalidateSessions(state, updated)
            state.copy(
                sessions = updated,
                validationResult = validation,
                errorMessage = null
            )
        }
    }

    fun updateSessionTime(index: Int, startMin: Int, durationMin: Int) {
        val current = _uiState.value.sessions.getOrNull(index) ?: return
        editSession(index, current.copy(startMin = startMin, durationMin = durationMin))
    }

    fun removeSession(index: Int) {
        _uiState.update { state ->
            if (index !in state.sessions.indices) return@update state
            val updated = state.sessions.toMutableList().apply { removeAt(index) }
            val validation = revalidateSessions(state, updated)
            state.copy(
                sessions = updated,
                validationResult = validation,
                errorMessage = null
            )
        }
    }

    fun regenerate() {
        val currentDraft = _uiState.value.draftPlan
        if (currentDraft != null && currentDraft._id.isNotBlank()) {
            generatePlan(parentPlanId = currentDraft._id)
        } else if (_uiState.value.subjects.isNotEmpty()) {
            generatePlan()
        } else {
            generatePreview()
        }
    }

    fun acceptPreview(onAccepted: () -> Unit) {
        val state = _uiState.value
        val validation = revalidateSessions(state, state.sessions)
        if (!validation.isValid) {
            _uiState.update {
                it.copy(
                    validationResult = validation,
                    errorMessage = validation.errors.firstOrNull() ?: "Fix plan conflicts before accepting."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val draftId = state.draftPlan?._id?.takeIf { it.isNotBlank() }
                if (draftId != null) {
                    val accepted = studyRepository.acceptStudyPlan(draftId, state.sessions)
                    _uiState.update {
                        it.copy(
                            draftPlan = accepted.plan,
                            isLoading = false,
                            isAccepted = true,
                            isRejected = false
                        )
                    }
                    loadPlanHistory()
                } else {
                    studyRepository.acceptAiPreview(state.sessions)
                    _uiState.update { it.copy(isLoading = false, isAccepted = true) }
                }
                onAccepted()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.userMessage ?: "Failed to accept study plan")
                }
            }
        }
    }

    fun rejectPlan() {
        val draftId = _uiState.value.draftPlan?._id?.takeIf { it.isNotBlank() }
        if (draftId == null) {
            _uiState.update { it.copy(sessions = emptyList(), isRejected = true, draftPlan = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val rejected = studyRepository.rejectStudyPlan(draftId)
                _uiState.update {
                    it.copy(
                        draftPlan = rejected,
                        isLoading = false,
                        isRejected = true,
                        isAccepted = false
                    )
                }
                loadPlanHistory()
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(isLoading = false, errorMessage = e.userMessage ?: "Failed to reject plan")
                }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun revalidateSessions(
        state: PlanPreviewUiState,
        sessions: List<SessionRequest>
    ): DraftValidationResult {
        if (sessions.isEmpty()) {
            return DraftValidationResult(isValid = false, errors = emptyList())
        }
        val enabledWindows = state.dayAvailability
            .filter { it.enabled && it.endMin > it.startMin }
            .map { AvailabilityDto(day = it.day, startMin = it.startMin, endMin = it.endMin) }
        val validSubjectIds = state.subjects.mapNotNull { it.remoteId }
            .takeIf { it.isNotEmpty() }
            ?.toSet()
        return SchedulePreviewValidator.validateDraftPlan(
            sessions = sessions,
            today = LocalDate.now(),
            startDate = state.startDate,
            horizonDays = state.horizonDays,
            availability = enabledWindows,
            maxDailyMinutes = state.maxDailyMinutes,
            breakMinutes = effectiveBreakMinutes(state),
            targetExamDate = state.targetExamDate,
            subjectExamDates = state.subjectExamOverrides,
            validSubjectIds = validSubjectIds,
            existingSessions = state.existingSessions
        )
    }
}
