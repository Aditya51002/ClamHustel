package com.example.clamhustel.feature.study

import app.cash.turbine.test
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.data.local.TaskEntity
import com.example.clamhustel.feature.study.ui.tasks.TaskFilter
import com.example.clamhustel.feature.study.ui.tasks.TasksViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalCoroutinesApi::class)
class TasksViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var studyRepository: StudyRepository
    private lateinit var viewModel: TasksViewModel

    private val tasksFlow = MutableStateFlow<List<TaskEntity>>(emptyList())
    private val subjectsFlow = MutableStateFlow<List<SubjectEntity>>(emptyList())

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        studyRepository = mockk(relaxed = true)
        every { studyRepository.tasks } returns tasksFlow
        every { studyRepository.subjects } returns subjectsFlow
        viewModel = TasksViewModel(studyRepository)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `filter ALL excludes done tasks`() = runTest {
        val todayMillis = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val mockTasks = listOf(
            TaskEntity(localId = 1, remoteId = "r1", subjectId = "s1", title = "Todo Task", dueAt = todayMillis, priority = "med", estimatedMin = 30, status = "todo", completedAt = null),
            TaskEntity(localId = 2, remoteId = "r2", subjectId = "s1", title = "Done Task", dueAt = todayMillis, priority = "med", estimatedMin = 30, status = "done", completedAt = todayMillis)
        )

        viewModel.uiState.test {
            // initial state
            awaitItem()

            tasksFlow.value = mockTasks
            val state = awaitItem()
            assertEquals(1, state.tasks.size)
            assertEquals("Todo Task", state.tasks[0].title)
        }
    }

    @Test
    fun `filter TODAY returns tasks due today`() = runTest {
        val todayMillis = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val tomorrowMillis = LocalDate.now().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val mockTasks = listOf(
            TaskEntity(localId = 1, remoteId = "r1", subjectId = "s1", title = "Today Task", dueAt = todayMillis, priority = "med", estimatedMin = 30, status = "todo", completedAt = null),
            TaskEntity(localId = 2, remoteId = "r2", subjectId = "s1", title = "Tomorrow Task", dueAt = tomorrowMillis, priority = "med", estimatedMin = 30, status = "todo", completedAt = null)
        )

        viewModel.uiState.test {
            awaitItem()
            viewModel.setFilter(TaskFilter.TODAY)
            val state1 = awaitItem()
            assertEquals(TaskFilter.TODAY, state1.filter)

            tasksFlow.value = mockTasks
            val state2 = awaitItem()
            assertEquals(1, state2.tasks.size)
            assertEquals("Today Task", state2.tasks[0].title)
        }
    }
}
