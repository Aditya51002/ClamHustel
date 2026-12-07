package com.example.clamhustel

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.data.local.TaskEntity
import com.example.clamhustel.feature.study.ui.schedule.PlanConfigurationForm
import com.example.clamhustel.feature.study.ui.schedule.PlanPreviewUiState
import com.example.clamhustel.ui.theme.AppTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class StudyAccountabilityUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun plannerConfigFormExposesOver10TasksWithSearchSelectAllAndDeselectAll() {
        var selectAllClicked = false
        var deselectAllClicked = false
        var searchQuery = ""

        val tasks = (1..12).map { i ->
            TaskEntity(
                localId = i.toLong(),
                remoteId = if (i <= 10) "t_$i" else null,
                subjectId = "s1",
                title = "Chapter $i",
                dueAt = null,
                priority = "med",
                estimatedMin = 30,
                status = "todo",
                completedAt = null,
                isSynced = i <= 10
            )
        }

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PlanConfigurationForm(
                    uiState = PlanPreviewUiState(
                        subjects = listOf(SubjectEntity(1, "s1", "Physics", "accent", 4, null)),
                        openTasks = tasks,
                        selectedTaskIds = setOf("t_1", "t_2"),
                        showAllTasks = true,
                        startDate = LocalDate.of(2026, 12, 8)
                    ),
                    onToggleSubject = {},
                    onSetSubjectPriority = { _, _ -> },
                    onRequestSubjectExamDate = {},
                    onClearSubjectExamDate = {},
                    onRequestStartDate = {},
                    onSetHorizonDays = {},
                    onRequestTargetExamDate = {},
                    onClearTargetExamDate = {},
                    onRequirementsChange = {},
                    onIncludeTasksChange = {},
                    onToggleTask = {},
                    onSetDayEnabled = { _, _ -> },
                    onRequestDayTime = { _, _, _ -> },
                    onSetMaxDailyMinutes = {},
                    onSetPreferredPeriod = {},
                    onSetBreakMinutes = {},
                    onUseLearningProfileChange = {},
                    onIncludeMoodContextChange = {},
                    onGeneratePlan = {},
                    onClearForm = {},
                    onSelectAllTasks = { selectAllClicked = true },
                    onDeselectAllTasks = { deselectAllClicked = true },
                    onTaskSearchQueryChange = { searchQuery = it }
                )
            }
        }

        composeRule.onNodeWithText("2 of 12 selected").assertIsDisplayed()
        composeRule.onNodeWithText("Chapter 12 · Local").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("planner_select_all_tasks").performScrollTo().performClick()
        assertTrue(selectAllClicked)

        composeRule.onNodeWithTag("planner_deselect_all_tasks").performScrollTo().performClick()
        assertTrue(deselectAllClicked)

        composeRule.onNodeWithTag("planner_task_search_input").performScrollTo().performTextInput("Chapter 12")
        assertTrue(searchQuery.contains("Chapter 12"))
    }
}
