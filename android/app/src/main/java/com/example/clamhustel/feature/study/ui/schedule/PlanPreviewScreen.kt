package com.example.clamhustel.feature.study.ui.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.SecondaryButton
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import com.example.clamhustel.ui.theme.forToken
import java.time.LocalDate

private sealed interface DatePickerTarget {
    data object StartDate : DatePickerTarget
    data object TargetExamDate : DatePickerTarget
    data class SubjectExamDate(val subjectKey: String) : DatePickerTarget
}

private data class TimePickerTarget(
    val day: Int,
    val isStart: Boolean,
    val initialMinutes: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanPreviewScreen(
    onAccepted: () -> Unit,
    onBack: () -> Unit = onAccepted,
    viewModel: PlanPreviewViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showConfigForm by rememberSaveable { mutableStateOf(true) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var datePickerTarget by remember { mutableStateOf<DatePickerTarget?>(null) }
    var timePickerTarget by remember { mutableStateOf<TimePickerTarget?>(null) }

    val subjectLookup = remember(uiState.subjects) {
        uiState.subjects.associateBy { it.remoteId ?: it.localId.toString() }
    }
    val taskLookup = remember(uiState.openTasks) {
        uiState.openTasks.associateBy { it.remoteId ?: it.localId.toString() }
    }

    val hasDraft = uiState.sessions.isNotEmpty() || uiState.draftPlan != null

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("AI Study Planner") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    if (hasDraft) {
                        TextButton(onClick = { showConfigForm = !showConfigForm }) {
                            Text(if (showConfigForm) "View Draft" else "Edit Inputs")
                        }
                    }
                    IconButton(
                        onClick = { viewModel.setHistorySheetVisible(true) },
                        modifier = Modifier.size(GlassSpacing.ControlTarget).testTag("planner_history_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Plan History")
                    }
                },
                colors = glassTopAppBarColors()
            )
        },
        bottomBar = {
            if (hasDraft && !showConfigForm) {
                val editable = !uiState.isLoading && !uiState.isAccepted && !uiState.isRejected
                Surface(color = Glass.colors.surfaceSolid) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(GlassSpacing.ScreenHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                    ) {
                        if (editable) {
                            SecondaryButton(
                                text = "Reject",
                                onClick = viewModel::rejectPlan,
                                modifier = Modifier.weight(0.28f),
                                enabled = !uiState.isLoading
                            )
                            IconButton(
                                onClick = viewModel::regenerate,
                                enabled = !uiState.isLoading,
                                modifier = Modifier.size(GlassSpacing.ControlTarget).testTag("regenerate_plan_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = "Regenerate plan")
                            }
                            PrimaryButton(
                                text = "Accept Plan",
                                onClick = { viewModel.acceptPreview(onAccepted) },
                                modifier = Modifier.weight(0.55f).testTag("accept_plan_button"),
                                enabled = !uiState.isLoading &&
                                    uiState.sessions.isNotEmpty() &&
                                    uiState.validationResult.isValid
                            )
                        } else {
                            PrimaryButton(
                                text = "Create New Plan",
                                onClick = { showConfigForm = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (uiState.isLoading && !hasDraft) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    Text(
                        stringResource(R.string.ai_loading_building_plan),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Glass.colors.textSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = GlassSpacing.ScreenHorizontal,
                        end = GlassSpacing.ScreenHorizontal,
                        top = GlassSpacing.Space8,
                        bottom = GlassSpacing.SectionGap
                    ),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                ) {
                    if (uiState.errorMessage != null) {
                        item(key = "planner-error") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .glassSurface(GlassLevel.Raised, GlassShapes.Card)
                                    .padding(GlassSpacing.CardPadding),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = uiState.errorMessage.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = viewModel::dismissError) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }

                    if (showConfigForm || !hasDraft) {
                        item(key = "planner-config-form") {
                            PlanConfigurationForm(
                                uiState = uiState,
                                onToggleSubject = viewModel::toggleSubject,
                                onSetSubjectPriority = viewModel::setSubjectPriority,
                                onRequestSubjectExamDate = { key ->
                                    datePickerTarget = DatePickerTarget.SubjectExamDate(key)
                                },
                                onClearSubjectExamDate = { key ->
                                    viewModel.setSubjectExamOverride(key, null)
                                },
                                onRequestStartDate = { datePickerTarget = DatePickerTarget.StartDate },
                                onSetHorizonDays = viewModel::setHorizonDays,
                                onRequestTargetExamDate = { datePickerTarget = DatePickerTarget.TargetExamDate },
                                onClearTargetExamDate = { viewModel.setTargetExamDate(null) },
                                onRequirementsChange = viewModel::setRequirements,
                                onIncludeTasksChange = viewModel::setIncludeExistingTasks,
                                onToggleTask = viewModel::toggleTask,
                                onSetDayEnabled = viewModel::setDayEnabled,
                                onRequestDayTime = { day, isStart, currentMin ->
                                    timePickerTarget = TimePickerTarget(day, isStart, currentMin)
                                },
                                onSetMaxDailyMinutes = viewModel::setMaxDailyMinutes,
                                onSetPreferredPeriod = viewModel::setPreferredStudyPeriod,
                                onSetBreakMinutes = viewModel::setBreakMinutes,
                                onUseLearningProfileChange = viewModel::setUseLearningProfile,
                                onIncludeMoodContextChange = viewModel::setIncludeMoodContext,
                                onGeneratePlan = {
                                    viewModel.generatePlan()
                                    showConfigForm = false
                                },
                                onClearForm = viewModel::clearForm,
                                onSelectAllTasks = viewModel::selectAllTasks,
                                onDeselectAllTasks = viewModel::deselectAllTasks,
                                onTaskSearchQueryChange = viewModel::setTaskSearchQuery,
                                onToggleShowAllTasks = viewModel::toggleShowAllTasks
                            )
                        }
                    } else {
                        item(key = "draft-summary") {
                            DraftPlanSummaryCard(
                                plan = uiState.draftPlan,
                                sessions = uiState.sessions,
                                warnings = uiState.warnings,
                                validationResult = uiState.validationResult,
                                isAccepted = uiState.isAccepted,
                                isRejected = uiState.isRejected
                            )
                        }

                        if (uiState.sessions.isEmpty()) {
                            item(key = "empty-draft") {
                                Text(
                                    text = "All proposed sessions were removed. Regenerate or adjust inputs.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary
                                )
                            }
                        } else {
                            val indexedSessions = uiState.sessions.mapIndexed { idx, session -> idx to session }
                            val groupedByDate = indexedSessions.groupBy { (_, session) -> session.date }
                                .toSortedMap()

                            groupedByDate.forEach { (date, entries) ->
                                item(key = "date-header-$date") {
                                    Text(
                                        text = date,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Glass.colors.accentAlt,
                                        modifier = Modifier.padding(top = GlassSpacing.Space4)
                                    )
                                }
                                itemsIndexed(
                                    entries,
                                    key = { _, (origIdx, s) -> "$origIdx-${s.subjectId}-${s.date}-${s.startMin}" }
                                ) { _, (originalIndex, session) ->
                                    val subj = subjectLookup[session.subjectId]
                                    val taskTitle = session.taskId?.let { taskLookup[it]?.title }
                                    val editable = !uiState.isLoading && !uiState.isAccepted && !uiState.isRejected
                                    ProposedSessionItem(
                                        session = session,
                                        subjectName = subj?.name ?: "Study",
                                        subjectColor = Glass.colors.forToken(subj?.color ?: "accent"),
                                        taskTitle = taskTitle,
                                        hasConflict = originalIndex in uiState.validationResult.conflictingIndices,
                                        editable = editable,
                                        onEdit = { editingIndex = originalIndex },
                                        onRemove = { viewModel.removeSession(originalIndex) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingIndex?.let { index ->
        val session = uiState.sessions.getOrNull(index)
        if (session != null) {
            EditProposedSessionDialog(
                session = session,
                subjects = uiState.subjects,
                onDismiss = { editingIndex = null },
                onSave = { updated ->
                    viewModel.editSession(index, updated)
                    editingIndex = null
                }
            )
        }
    }

    if (uiState.showHistorySheet) {
        PlanHistorySheet(
            plans = uiState.planHistory,
            subjects = uiState.subjects,
            onSelectPlan = { plan ->
                viewModel.reopenPlanFromHistory(plan)
                showConfigForm = false
            },
            onDismiss = { viewModel.setHistorySheetVisible(false) }
        )
    }

    datePickerTarget?.let { target ->
        val initial = when (target) {
            DatePickerTarget.StartDate -> uiState.startDate
            DatePickerTarget.TargetExamDate -> uiState.targetExamDate ?: uiState.startDate.plusDays(7)
            is DatePickerTarget.SubjectExamDate ->
                uiState.subjectExamOverrides[target.subjectKey] ?: uiState.startDate.plusDays(7)
        }
        PlannerDatePickerDialog(
            initialDate = initial,
            onDismiss = { datePickerTarget = null },
            onConfirm = { picked ->
                when (target) {
                    DatePickerTarget.StartDate -> viewModel.setStartDate(picked)
                    DatePickerTarget.TargetExamDate -> viewModel.setTargetExamDate(picked)
                    is DatePickerTarget.SubjectExamDate -> viewModel.setSubjectExamOverride(target.subjectKey, picked)
                }
                datePickerTarget = null
            }
        )
    }

    timePickerTarget?.let { target ->
        PlannerTimePickerDialog(
            initialMinutes = target.initialMinutes,
            onDismiss = { timePickerTarget = null },
            onConfirm = { pickedMin ->
                val current = uiState.dayAvailability.find { it.day == target.day }
                if (current != null) {
                    if (target.isStart) {
                        val end = if (pickedMin >= current.endMin) (pickedMin + 60).coerceAtMost(1440) else current.endMin
                        viewModel.setDayTimeWindow(target.day, pickedMin, end)
                    } else {
                        val start = if (pickedMin <= current.startMin) (pickedMin - 60).coerceAtLeast(0) else current.startMin
                        viewModel.setDayTimeWindow(target.day, start, pickedMin)
                    }
                }
                timePickerTarget = null
            }
        )
    }
}
