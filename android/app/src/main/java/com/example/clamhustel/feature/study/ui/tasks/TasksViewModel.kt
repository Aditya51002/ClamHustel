package com.example.clamhustel.feature.study.ui.tasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.StudySessionStatus
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.data.local.TaskEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

enum class TaskFilter { ALL, TODAY, UPCOMING, DONE }

data class TasksUiState(
    val tasks: List<TaskEntity> = emptyList(),
    val subjects: List<SubjectEntity> = emptyList(),
    val linkedSessionsByTaskId: Map<String, List<StudySessionEntity>> = emptyMap(),
    val filter: TaskFilter = TaskFilter.ALL,
    val selectedSubjectId: String? = null,
    val isSheetOpen: Boolean = false,
    val editingTask: TaskEntity? = null,
    val title: String = "",
    val subjectId: String? = null,
    val priority: String = "med",
    val estimatedMin: Int = 30,
    val dueAt: Long? = null,
    val animatingXpTaskId: Long? = null
)

@HiltViewModel
class TasksViewModel @Inject constructor(
    private val studyRepository: StudyRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TasksUiState())
    private val safeSessionsFlow: Flow<List<StudySessionEntity>> =
        runCatching { studyRepository.sessions }.getOrNull()?.onStart { emit(emptyList()) } ?: flowOf(emptyList())

    val uiState: StateFlow<TasksUiState> = combine(
        _uiState,
        studyRepository.tasks,
        studyRepository.subjects,
        safeSessionsFlow
    ) { state, tasks, subjects, sessions ->
        val sessionsByTask = sessions
            .filter { !it.taskId.isNullOrBlank() && it.status != StudySessionStatus.CANCELLED }
            .groupBy { it.taskId!! }
        val filteredTasks = tasks.filter { task ->
            val matchesSubject = state.selectedSubjectId == null || task.subjectId == state.selectedSubjectId
            val matchesFilter = when (state.filter) {
                TaskFilter.ALL -> task.status != "done"
                TaskFilter.TODAY -> {
                    if (task.status == "done") false
                    else {
                        task.dueAt?.let { millis ->
                            val due = java.time.Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                            due == LocalDate.now()
                        } ?: false
                    }
                }
                TaskFilter.UPCOMING -> {
                    if (task.status == "done") false
                    else {
                        task.dueAt?.let { millis ->
                            val due = java.time.Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()
                            due.isAfter(LocalDate.now())
                        } ?: false
                    }
                }
                TaskFilter.DONE -> task.status == "done"
            }
            matchesSubject && matchesFilter
        }
        state.copy(
            tasks = filteredTasks,
            subjects = subjects,
            linkedSessionsByTaskId = sessionsByTask
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TasksUiState())

    fun setFilter(filter: TaskFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun setSubjectFilter(subjectId: String?) {
        _uiState.update { it.copy(selectedSubjectId = subjectId) }
    }

    fun openAddSheet() {
        _uiState.update {
            it.copy(
                isSheetOpen = true,
                editingTask = null,
                title = "",
                subjectId = null,
                priority = "med",
                estimatedMin = 30,
                dueAt = System.currentTimeMillis() + 86400000L
            )
        }
    }

    fun openEditSheet(task: TaskEntity) {
        _uiState.update {
            it.copy(
                isSheetOpen = true,
                editingTask = task,
                title = task.title,
                subjectId = task.subjectId,
                priority = task.priority,
                estimatedMin = task.estimatedMin,
                dueAt = task.dueAt
            )
        }
    }

    fun closeSheet() {
        _uiState.update { it.copy(isSheetOpen = false, editingTask = null) }
    }

    fun onTitleChange(title: String) {
        _uiState.update { it.copy(title = title) }
    }

    fun onSubjectSelected(subjectId: String?) {
        _uiState.update { it.copy(subjectId = subjectId) }
    }

    fun onPriorityChange(priority: String) {
        _uiState.update { it.copy(priority = priority) }
    }

    fun onEstimatedMinChange(min: Int) {
        _uiState.update { it.copy(estimatedMin = min) }
    }

    fun onDueAtChange(dueAt: Long?) {
        _uiState.update { it.copy(dueAt = dueAt) }
    }

    fun saveTask() {
        val state = _uiState.value
        if (state.title.isBlank()) return
        viewModelScope.launch {
            if (state.editingTask != null) {
                studyRepository.updateTask(
                    state.editingTask.copy(
                        title = state.title,
                        subjectId = state.subjectId,
                        priority = state.priority,
                        estimatedMin = state.estimatedMin,
                        dueAt = state.dueAt
                    )
                )
            } else {
                studyRepository.addTask(
                    title = state.title,
                    subjectId = state.subjectId,
                    priority = state.priority,
                    estimatedMin = state.estimatedMin,
                    dueAt = state.dueAt
                )
            }
            closeSheet()
        }
    }

    fun toggleTaskComplete(task: TaskEntity) {
        viewModelScope.launch {
            val linkedSessions = task.remoteId?.let { uiState.value.linkedSessionsByTaskId[it] }.orEmpty()
            val openLinked = linkedSessions
                .filter { !it.done && it.status in setOf(StudySessionStatus.SCHEDULED, StudySessionStatus.IN_PROGRESS) }
                .minWithOrNull(compareBy<StudySessionEntity> { it.date }.thenBy { it.startMin })

            if (task.status != "done" && openLinked != null) {
                _uiState.update { it.copy(animatingXpTaskId = task.localId) }
                kotlinx.coroutines.delay(400)
                _uiState.update { it.copy(animatingXpTaskId = null) }
                // Completing via the linked planned session keeps session XP ownership and prevents duplicate task XP
                studyRepository.completeStudySession(openLinked)
                return@launch
            }

            val newStatus = if (task.status == "done") "todo" else "done"
            if (newStatus == "done") {
                _uiState.update { it.copy(animatingXpTaskId = task.localId) }
                kotlinx.coroutines.delay(1000)
                _uiState.update { it.copy(animatingXpTaskId = null) }
            }
            studyRepository.updateTask(
                task.copy(
                    status = newStatus,
                    completedAt = if (newStatus == "done") System.currentTimeMillis() else null
                )
            )
        }
    }

    suspend fun deleteTask(task: TaskEntity): Boolean {
        return studyRepository.deleteTask(task)
    }

    suspend fun restoreTask(task: TaskEntity, remoteWasDeleted: Boolean) {
        studyRepository.restoreTask(task, remoteWasDeleted)
    }
}
