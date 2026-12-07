package com.example.clamhustel.feature.home.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.datastore.UserPreferencesManager
import com.example.clamhustel.core.network.*
import com.example.clamhustel.core.offline.OfflineCacheManager
import com.example.clamhustel.core.offline.OfflineSyncCoordinator
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.wellness.data.remote.WellnessApiService
import com.example.clamhustel.feature.wellness.data.remote.MoodSummaryResponse
import com.example.clamhustel.feature.wellness.data.remote.InsightsResponse
import kotlinx.serialization.Serializable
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

@Serializable
data class ScheduleTasksData(
    val schedules: List<StudySessionDto>,
    val tasks: List<TaskDto>
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val mainApiService: MainApiService,
    private val wellnessApiService: WellnessApiService,
    private val userPreferencesManager: UserPreferencesManager,
    private val offlineCacheManager: OfflineCacheManager? = null,
    private val offlineSyncCoordinator: OfflineSyncCoordinator? = null,
    private val studyRepository: StudyRepository? = null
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
        offlineSyncCoordinator?.let { coordinator ->
            viewModelScope.launch {
                coordinator.syncCompletedEvents.collect { summary ->
                    if (summary.syncedOps > 0) loadAllSections()
                }
            }
        }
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
            if (_overviewState.value !is SectionState.Success) {
                _overviewState.value = SectionState.Loading
            }
            try {
                val overview = offlineCacheManager?.fetchWithCache("progress_overview_7") {
                    mainApiService.getProgressOverview()
                } ?: mainApiService.getProgressOverview()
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
            if (_dailyGoalState.value !is SectionState.Success) {
                _dailyGoalState.value = SectionState.Loading
            }
            try {
                val goal = offlineCacheManager?.fetchWithCache("daily_goal_today") {
                    mainApiService.getTodayGoal()
                } ?: mainApiService.getTodayGoal()
                _dailyGoalState.value = SectionState.Success(goal)
            } catch (e: Exception) {
                _dailyGoalState.value = SectionState.Error(e.localizedMessage ?: "Failed to load daily goal")
            }
        }
    }

    fun loadScheduleTasks() {
        viewModelScope.launch {
            if (_scheduleTasksState.value !is SectionState.Success) {
                _scheduleTasksState.value = SectionState.Loading
            }
            val today = LocalDate.now().toString()
            val cacheKey = "home_schedule_tasks_$today"
            try {
                val fresh = run {
                    val sched = mainApiService.getSchedules(from = today, to = today)
                    val tasks = mainApiService.getTasks(status = "todo")
                    ScheduleTasksData(schedules = sched.sessions, tasks = tasks.tasks)
                }
                offlineCacheManager?.put(cacheKey, fresh)
                _scheduleTasksState.value = SectionState.Success(fresh)
            } catch (e: Exception) {
                val cached = offlineCacheManager?.get<ScheduleTasksData>(cacheKey)
                val localFallback = if (cached == null && studyRepository != null) {
                    val localSessions = studyRepository.getSessionsForDate(today).first().map { s ->
                        StudySessionDto(
                            _id = s.remoteId ?: "local_${s.localId}",
                            subjectId = s.subjectId,
                            taskId = s.taskId,
<<<<<<< HEAD
=======
                            title = s.title,
>>>>>>> d8deaea (ui refactor 9 added offline sync support)
                            date = s.date,
                            startMin = s.startMin,
                            durationMin = s.durationMin,
                            goal = s.goal,
<<<<<<< HEAD
=======
                            status = s.status,
                            xpEarned = s.xpEarned,
                            xpAwarded = s.xpAwarded,
                            potentialXp = s.potentialXp,
                            requiresAttention = s.requiresAttention,
>>>>>>> d8deaea (ui refactor 9 added offline sync support)
                            done = s.done,
                            completed = s.done
                        )
                    }
                    val localTasks = studyRepository.tasks.first().filter { it.status == "todo" }.map { t ->
                        TaskDto(
                            _id = t.remoteId ?: "local_${t.localId}",
                            subjectId = t.subjectId,
                            title = t.title,
                            status = t.status,
                            priority = t.priority,
                            estimatedMin = t.estimatedMin,
                            dueAt = t.dueAt
                        )
                    }
                    if (localSessions.isNotEmpty() || localTasks.isNotEmpty()) {
                        ScheduleTasksData(schedules = localSessions, tasks = localTasks)
                    } else null
                } else null

                val fallback = cached ?: localFallback
                if (fallback != null) {
                    _scheduleTasksState.value = SectionState.Success(fallback)
                } else {
                    _scheduleTasksState.value = SectionState.Error(e.localizedMessage ?: "Failed to load schedule & tasks")
                }
            }
        }
    }

    fun loadWellness() {
        viewModelScope.launch {
            if (_wellnessState.value !is SectionState.Success) {
                _wellnessState.value = SectionState.Loading
            }
            try {
                val summary = offlineCacheManager?.fetchWithCache("mood_summary_7") {
                    wellnessApiService.getMoodSummary(7)
                } ?: wellnessApiService.getMoodSummary(7)
                _wellnessState.value = SectionState.Success(summary)
            } catch (e: Exception) {
                _wellnessState.value = SectionState.Error(e.localizedMessage ?: "Failed to load wellness prompt")
            }
        }
    }

    fun loadInsights() {
        viewModelScope.launch {
            if (_insightsState.value !is SectionState.Success) {
                _insightsState.value = SectionState.Loading
            }
            try {
                val insights = offlineCacheManager?.fetchWithCache("insights_7") {
                    wellnessApiService.getInsights(7)
                } ?: wellnessApiService.getInsights(7)
                _insightsState.value = SectionState.Success(insights)
            } catch (e: Exception) {
                _insightsState.value = SectionState.Error(e.localizedMessage ?: "Failed to load AI tip")
            }
        }
    }

    fun loadUser() {
        viewModelScope.launch {
            try {
                val user = offlineCacheManager?.fetchWithCache("user_profile") {
                    mainApiService.getMe().user
                } ?: mainApiService.getMe().user
                _userState.value = SectionState.Success(user)
            } catch (e: Exception) {
                _userState.value = SectionState.Error(e.localizedMessage ?: "Failed to load profile")
            }
        }
    }

    fun dismissCelebration() {
        _celebratedLevel.value = null
    }
}
