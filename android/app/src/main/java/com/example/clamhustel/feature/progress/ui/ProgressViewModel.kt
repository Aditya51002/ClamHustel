package com.example.clamhustel.feature.progress.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.DailyStudyMinuteDto
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.core.network.MainApiService
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.SubjectDto
import com.example.clamhustel.core.network.SubjectsResponse
import com.example.clamhustel.core.offline.OfflineCacheManager
import com.example.clamhustel.core.offline.OfflineSyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class DailyChartBar(
    val date: String,
    val shortLabel: String,
    val minutes: Int,
    val sessionCount: Int
)

data class SubjectProgressBreakdown(
    val subjectId: String?,
    val name: String,
    val minutes: Int,
    val sharePercent: Int,
    val sessionCount: Int,
    val difficulty: Int?,
    val examDate: String?
)

data class WeeklyStudySummary(
    val totalMinutes: Int,
    val completedSessions: Int,
    val activeDaysCount: Int,
    val avgMinutesPerActiveDay: Int,
    val topSubjectName: String?
)

data class ProgressDashboardData(
    val selectedDays: Int,
    val overview: ProgressOverviewDto,
    val subjectNames: Map<String, String>,
    val subjectsById: Map<String, SubjectDto>,
    val focusStats: FocusStatsDto?,
    val dailyBars: List<DailyChartBar>,
    val studySummary: WeeklyStudySummary,
    val subjectBreakdowns: List<SubjectProgressBreakdown>,
    val hasAnyActivity: Boolean,
    val partialWarnings: List<String> = emptyList()
)

sealed interface ProgressUiState {
    object Loading : ProgressUiState
    data class Success(val dashboard: ProgressDashboardData) : ProgressUiState
    data class Error(val message: String, val selectedDays: Int = 7) : ProgressUiState
}

internal fun buildDailyStudySeries(
    dailyMinutes: List<DailyStudyMinuteDto>,
    days: Int,
    today: LocalDate = LocalDate.now()
): List<DailyChartBar> {
    val byDate = dailyMinutes.associateBy { it.date }
    val dayFmt = DateTimeFormatter.ofPattern(if (days <= 7) "EEE" else "M/d")
    return (days - 1 downTo 0).map { offset ->
        val date = today.minusDays(offset.toLong())
        val iso = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val entry = byDate[iso]
        DailyChartBar(
            date = iso,
            shortLabel = date.format(dayFmt),
            minutes = entry?.totalMin ?: 0,
            sessionCount = entry?.sessionCount ?: 0
        )
    }
}

internal fun buildSubjectBreakdown(
    overview: ProgressOverviewDto,
    subjectsById: Map<String, SubjectDto>
): List<SubjectProgressBreakdown> {
    val rows = overview.weeklyStudyMinutes.filter { it.totalMin > 0 }.sortedByDescending { it.totalMin }
    val grandTotal = rows.sumOf { it.totalMin }.coerceAtLeast(1)
    return rows.map { row ->
        val subject = row._id?.let { subjectsById[it] }
        SubjectProgressBreakdown(
            subjectId = row._id,
            name = subject?.name ?: "Unassigned",
            minutes = row.totalMin,
            sharePercent = ((row.totalMin * 100f) / grandTotal).toInt().coerceIn(0, 100),
            sessionCount = row.sessionCount,
            difficulty = subject?.difficulty,
            examDate = subject?.examDate?.take(10)
        )
    }
}

internal fun computeWeeklyStudySummary(
    overview: ProgressOverviewDto,
    subjectBreakdowns: List<SubjectProgressBreakdown>
): WeeklyStudySummary {
    val totalMinutes = if (overview.totalCompletedStudyMinutes > 0) {
        overview.totalCompletedStudyMinutes
    } else {
        overview.weeklyStudyMinutes.sumOf { it.totalMin }
    }
    val completedSessions = overview.completedStudySessions
    val activeDays = overview.dailyStudyMinutes.count { it.totalMin > 0 }
    val avgPerActiveDay = if (activeDays > 0) totalMinutes / activeDays else 0
    return WeeklyStudySummary(
        totalMinutes = totalMinutes,
        completedSessions = completedSessions,
        activeDaysCount = activeDays,
        avgMinutesPerActiveDay = avgPerActiveDay,
        topSubjectName = subjectBreakdowns.firstOrNull()?.name
    )
}

internal fun hasAnyProgressActivity(
    overview: ProgressOverviewDto,
    focusStats: FocusStatsDto?
): Boolean {
    val studyMin = overview.totalCompletedStudyMinutes + overview.weeklyStudyMinutes.sumOf { it.totalMin }
    val focusMin = (focusStats?.totalMinutes ?: 0) + overview.focusMinutes
    val focusSessions = focusStats?.totalSessions ?: 0
    val quizAttempts = overview.quizAttemptCount
    val moodEntries = overview.moodEntryCount
    return studyMin > 0 ||
        focusMin > 0 ||
        focusSessions > 0 ||
        quizAttempts > 0 ||
        overview.quizAverage > 0 ||
        moodEntries > 0 ||
        overview.moodAverage > 0.0 ||
        overview.xp > 0
}

@HiltViewModel
class ProgressViewModel @Inject constructor(
    private val mainApiService: MainApiService,
    private val offlineCacheManager: OfflineCacheManager? = null,
    private val offlineSyncCoordinator: OfflineSyncCoordinator? = null
) : ViewModel() {

    private var selectedDays: Int = 7
    private val _uiState = MutableStateFlow<ProgressUiState>(ProgressUiState.Loading)
    val uiState: StateFlow<ProgressUiState> = _uiState.asStateFlow()

    init {
        loadProgress(7)
        offlineSyncCoordinator?.let { coordinator ->
            viewModelScope.launch {
                coordinator.syncCompletedEvents.collect { summary ->
                    if (summary.syncedOps > 0) loadProgress(selectedDays)
                }
            }
        }
    }

    fun setPeriodDays(days: Int) {
        val normalized = if (days == 30) 30 else 7
        if (normalized == selectedDays && _uiState.value is ProgressUiState.Success) return
        selectedDays = normalized
        loadProgress(normalized)
    }

    fun loadProgress(days: Int = selectedDays) {
        val requestedDays = if (days == 30) 30 else 7
        selectedDays = requestedDays

        viewModelScope.launch {
            if (_uiState.value !is ProgressUiState.Success) {
                _uiState.value = ProgressUiState.Loading
            }
            try {
                val dashboard = supervisorScope {
                    val overviewDeferred = async {
                        offlineCacheManager?.fetchWithCache("progress_overview_$requestedDays") {
                            mainApiService.getProgressOverview(requestedDays)
                        } ?: mainApiService.getProgressOverview(requestedDays)
                    }
                    val subjectsDeferred = async {
                        runCatching {
                            offlineCacheManager?.fetchWithCache("subjects_list") {
                                mainApiService.getSubjects()
                            } ?: mainApiService.getSubjects()
                        }
                    }
                    val focusDeferred = async {
                        runCatching {
                            offlineCacheManager?.fetchWithCache("focus_stats_$requestedDays") {
                                mainApiService.getFocusStats(requestedDays)
                            } ?: mainApiService.getFocusStats(requestedDays)
                        }
                    }

                    val overview = overviewDeferred.await()
                    val warnings = mutableListOf<String>()

                    val subjectsResult = subjectsDeferred.await()
                    val subjectsList = subjectsResult.getOrNull()?.subjects ?: run {
                        warnings += "Subject names could not be loaded."
                        emptyList()
                    }
                    val subjectsById = subjectsList.associateBy { it._id }
                    val subjectNames = subjectsList.associate { it._id to it.name }

                    val focusResult = focusDeferred.await()
                    val focusStats = focusResult.getOrNull() ?: overview.focusStats
                    if (focusResult.isFailure && focusStats == null) {
                        warnings += "Focus statistics are temporarily unavailable."
                    }

                    val dailyBars = buildDailyStudySeries(overview.dailyStudyMinutes, requestedDays)
                    val subjectBreakdowns = buildSubjectBreakdown(overview, subjectsById)
                    val studySummary = computeWeeklyStudySummary(overview, subjectBreakdowns)
                    val active = hasAnyProgressActivity(overview, focusStats)

                    ProgressDashboardData(
                        selectedDays = requestedDays,
                        overview = overview,
                        subjectNames = subjectNames,
                        subjectsById = subjectsById,
                        focusStats = focusStats,
                        dailyBars = dailyBars,
                        studySummary = studySummary,
                        subjectBreakdowns = subjectBreakdowns,
                        hasAnyActivity = active,
                        partialWarnings = warnings
                    )
                }
                _uiState.value = ProgressUiState.Success(dashboard)
            } catch (e: Exception) {
                _uiState.value = ProgressUiState.Error(
                    message = e.localizedMessage ?: "Failed to load progress overview",
                    selectedDays = requestedDays
                )
            }
        }
    }
}
