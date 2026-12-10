package com.example.clamhustel.feature.progress.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.core.network.ChallengeDto
import com.example.clamhustel.core.network.MainApiService
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.offline.OfflineCacheManager
import com.example.clamhustel.core.offline.OfflineSyncCoordinator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ChallengeDisplayItem(
    val id: String,
    val title: String,
    val target: Int,
    val progress: Int,
    val period: String,
    val xpReward: Int,
    val completedAt: String?
)

sealed interface ChallengesUiState {
    object Loading : ChallengesUiState
    data class Success(val challenges: List<ChallengeDisplayItem>) : ChallengesUiState
    data class Error(val message: String) : ChallengesUiState
}

@HiltViewModel
class ChallengesViewModel @Inject constructor(
    private val mainApiService: MainApiService,
    private val offlineCacheManager: OfflineCacheManager? = null,
    private val offlineSyncCoordinator: OfflineSyncCoordinator? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow<ChallengesUiState>(ChallengesUiState.Loading)
    val uiState: StateFlow<ChallengesUiState> = _uiState.asStateFlow()

    private val staticChallengeDefinitions = listOf(
        Triple("study_3_days", "Study 3 Days in a Week", 200),
        Triple("complete_5_tasks", "Complete 5 Tasks", 150)
    )

    init {
        loadChallenges()
        offlineSyncCoordinator?.let { coordinator ->
            viewModelScope.launch {
                coordinator.syncCompletedEvents.collect { summary ->
                    if (summary.syncedOps > 0) loadChallenges()
                }
            }
        }
    }

    fun loadChallenges() {
        viewModelScope.launch {
            if (_uiState.value !is ChallengesUiState.Success) {
                _uiState.value = ChallengesUiState.Loading
            }
            try {
                val questsRes = runCatching {
                    offlineCacheManager?.fetchWithCache("gamification_quests") {
                        mainApiService.getQuests()
                    } ?: mainApiService.getQuests()
                }.getOrNull()

                val items = if (questsRes != null && questsRes.quests.isNotEmpty()) {
                    questsRes.quests.map { q ->
                        ChallengeDisplayItem(
                            id = q.id,
                            title = q.title,
                            target = q.target,
                            progress = q.progress,
                            period = q.window.replaceFirstChar { it.uppercase() },
                            xpReward = q.xpReward,
                            completedAt = q.completedAt
                        )
                    }
                } else {
                    val overview = offlineCacheManager?.fetchWithCache("progress_overview_7") {
                        mainApiService.getProgressOverview()
                    } ?: mainApiService.getProgressOverview()
                    val activeMap = overview.activeChallenges.associateBy { it.challengeId }
                    staticChallengeDefinitions.map { (id, title, xpReward) ->
                        val userCh = activeMap[id]
                        ChallengeDisplayItem(
                            id = id,
                            title = title,
                            target = if (id == "study_3_days") 3 else 5,
                            progress = userCh?.progress ?: 0,
                            period = "Weekly",
                            xpReward = xpReward,
                            completedAt = userCh?.completedAt
                        )
                    }
                }

                _uiState.value = ChallengesUiState.Success(items)
            } catch (e: Exception) {
                _uiState.value = ChallengesUiState.Error(e.localizedMessage ?: "Failed to load challenges")
            }
        }
    }
}
