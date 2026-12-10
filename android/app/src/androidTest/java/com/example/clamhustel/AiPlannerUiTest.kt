package com.example.clamhustel

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.clamhustel.core.network.SessionRequest
import com.example.clamhustel.core.network.StudyPlanDto
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.domain.DraftValidationResult
import com.example.clamhustel.feature.study.ui.schedule.DraftPlanSummaryCard
import com.example.clamhustel.feature.study.ui.schedule.PlanConfigurationForm
import com.example.clamhustel.feature.study.ui.schedule.PlanPreviewUiState
import com.example.clamhustel.feature.study.ui.schedule.ProposedSessionItem
import com.example.clamhustel.ui.theme.AppTheme
import com.example.clamhustel.ui.theme.Glass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class AiPlannerUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun configurationFormSupportsSubjectSelectionAndGenerateTrigger() {
        val toggledIds = mutableListOf<String>()
        var generated = false

        val math = SubjectEntity(localId = 1, remoteId = "s1", name = "Mathematics", color = "accent", difficulty = 4, examDate = null)
        val chem = SubjectEntity(localId = 2, remoteId = "s2", name = "Chemistry", color = "accentAlt", difficulty = 3, examDate = null)

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PlanConfigurationForm(
                    uiState = PlanPreviewUiState(
                        subjects = listOf(math, chem),
                        selectedSubjectIds = setOf("s1"),
                        startDate = LocalDate.of(2026, 12, 7)
                    ),
                    onToggleSubject = { toggledIds += it },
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
                    onGeneratePlan = { generated = true },
                    onClearForm = {}
                )
            }
        }

        composeRule.onNodeWithTag("planner_subject_chip_Mathematics").assertIsDisplayed()
        composeRule.onNodeWithTag("planner_subject_chip_Chemistry").performClick()
        assertEquals(listOf("s2"), toggledIds)

        composeRule.onNodeWithTag("generate_study_plan_button").performClick()
        assertTrue(generated)
    }

    @Test
    fun draftSummaryAndProposedSessionItemShowMetadataAndEditActions() {
        var edited = false
        var removed = false
        val session = SessionRequest(
            subjectId = "s1",
            taskId = "t1",
            date = "2026-12-08",
            startMin = 1020,
            durationMin = 60,
            goal = "Solve integrals",
            title = "Calculus Block",
            priority = "high"
        )
        val plan = StudyPlanDto(
            _id = "p1",
            title = "Midterm Prep",
            summary = "1 session scheduled",
            status = "DRAFT",
            proposedSessions = listOf(session)
        )

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Column {
                    DraftPlanSummaryCard(
                        plan = plan,
                        sessions = listOf(session),
                        warnings = emptyList(),
                        validationResult = DraftValidationResult(isValid = true),
                        isAccepted = false,
                        isRejected = false
                    )
                    ProposedSessionItem(
                        session = session,
                        subjectName = "Mathematics",
                        subjectColor = Glass.colors.accent,
                        taskTitle = "Homework 4",
                        hasConflict = false,
                        editable = true,
                        onEdit = { edited = true },
                        onRemove = { removed = true }
                    )
                }
            }
        }

        composeRule.onNodeWithText("Midterm Prep").assertIsDisplayed()
        composeRule.onNodeWithText("1 sessions").assertIsDisplayed()
        composeRule.onNodeWithText("Calculus Block").assertIsDisplayed()
        composeRule.onNodeWithText("Task: Homework 4").assertIsDisplayed()
        composeRule.onNodeWithTag("draft_plan_summary_card").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Edit session").performClick()
        assertTrue(edited)
        composeRule.onNodeWithContentDescription("Remove session").performClick()
        assertTrue(removed)
    }
}
