package com.example.clamhustel.feature.home.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.*
import com.example.clamhustel.feature.wellness.data.remote.WellnessApiService
import com.example.clamhustel.feature.wellness.data.remote.MoodSummaryResponse
import com.example.clamhustel.feature.wellness.data.remote.InsightsResponse
import java.time.LocalDate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface SectionState<out T> {
    object Loading : SectionState<Nothing>
    data class Success<T>(val data: T) : SectionState<T>
    data class Error(val message: String) : SectionState<Nothing>
}

data class ScheduleTasksData(
    val schedules: List<StudySessionDto>,
    val tasks: List<TaskDto>
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val mainApiService: MainApiService,
    private val wellnessApiService: WellnessApiService,
    private val userPreferencesManager: UserPreferencesManager
) : ViewModel() {

    private val _overviewState = MutableStateFlow<SectionState<ProgressOverviewDto>>(SectionState.Loading)
    val overviewState: StateFlow<SectionState<ProgressOverviewDto>> = _overviewState.asStateFlow()

    private val _dailyGoalState = MutableStateFlow<SectionState<DailyGoalDto>>(SectionState.Loading)
    val dailyGoalState: StateFlow<SectionState<DailyGoalDto>> = _dailyGoalState.asStateFlow()

    private val _scheduleTasksState = MutableStateFlow<SectionState<ScheduleTasksData>>(SectionState.Loading)
    val scheduleTasksState: StateFlow<SectionState<ScheduleTasksData>> = _scheduleTasksState.asStateFlow()

    private val _wellnessState = MutableStateFlow<SectionState<MoodSummaryResponse>>(SectionState.Loading)
    val wellnessState: StateFlow<SectionState<MoodSummaryResponse>> = _wellnessState.asStateFlow()

    private val _insightsState = MutableStateFlow<SectionState<InsightsResponse>>(SectionState.Loading)
    val insightsState: StateFlow<SectionState<InsightsResponse>> = _insightsState.asStateFlow()

    private val _userState = MutableStateFlow<SectionState<UserProfileDto>>(SectionState.Loading)
    val userState: StateFlow<SectionState<UserProfileDto>> = _userState.asStateFlow()

    private val _celebratedLevel = MutableStateFlow<Int?>(null)
    val celebratedLevel: StateFlow<Int?> = _celebratedLevel.asStateFlow()

    init {
        loadAllSections()
    }

    fun loadAllSections() {
        loadOverview()
        loadDailyGoal()
        loadScheduleTasks()
        loadWellness()
        loadInsights()
        loadUser()
    }

    fun loadOverview() {
        viewModelScope.launch {
            _overviewState.value = SectionState.Loading
            try {
                val overview = mainApiService.getProgressOverview()
                _overviewState.value = SectionState.Success(overview)

                // Check level up celebration
                val lastStored = userPreferencesManager.lastStoredLevelFlow.first()
                if (overview.level > lastStored) {
                    _celebratedLevel.value = overview.level
                    userPreferencesManager.updateLastStoredLevel(overview.level)
                }
            } catch (e: Exception) {
                _overviewState.value = SectionState.Error(e.localizedMessage ?: "Failed to load overview")
            }
        }
    }

    fun loadDailyGoal() {
        viewModelScope.launch {
            _dailyGoalState.value = SectionState.Loading
            try {
                val goal = mainApiService.getTodayGoal()
                _dailyGoalState.value = SectionState.Success(goal)
            } catch (e: Exception) {
                _dailyGoalState.value = SectionState.Error(e.localizedMessage ?: "Failed to load daily goal")
            }
        }
    }

    fun loadScheduleTasks() {
        viewModelScope.launch {
            _scheduleTasksState.value = SectionState.Loading
            try {
                val today = LocalDate.now().toString()
                val sched = mainApiService.getSchedules(from = today, to = today)
                val tasks = mainApiService.getTasks(status = "todo")
                _scheduleTasksState.value = SectionState.Success(
                    ScheduleTasksData(schedules = sched.sessions, tasks = tasks.tasks)
                )
            } catch (e: Exception) {
                _scheduleTasksState.value = SectionState.Error(e.localizedMessage ?: "Failed to load schedule & tasks")
            }
        }
    }

    fun loadWellness() {
        viewModelScope.launch {
            _wellnessState.value = SectionState.Loading
            try {
                val summary = wellnessApiService.getMoodSummary(7)
                _wellnessState.value = SectionState.Success(summary)
            } catch (e: Exception) {
                _wellnessState.value = SectionState.Error(e.localizedMessage ?: "Failed to load wellness prompt")
            }
        }
    }

    fun loadInsights() {
        viewModelScope.launch {
            _insightsState.value = SectionState.Loading
            try {
                _insightsState.value = SectionState.Success(wellnessApiService.getInsights(7))
            } catch (e: Exception) {
                _insightsState.value = SectionState.Error(e.localizedMessage ?: "Failed to load AI tip")
            }
        }
    }

    private fun loadUser() {
        viewModelScope.launch {
            try {
                _userState.value = SectionState.Success(mainApiService.getMe().user)
            } catch (e: Exception) {
                _userState.value = SectionState.Error(e.localizedMessage ?: "Failed to load profile")
            }
        }
    }

    fun dismissCelebration() {
        _celebratedLevel.value = null
    }
}
