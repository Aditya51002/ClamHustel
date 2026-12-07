package com.example.clamhustel.feature.study.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.SectionHeader
import com.example.clamhustel.core.designsystem.glass.glassOutlinedTextFieldColors
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.network.SessionRequest
import com.example.clamhustel.core.network.StudyPlanDto
import com.example.clamhustel.feature.study.data.local.SubjectEntity
import com.example.clamhustel.feature.study.data.local.TaskEntity
import com.example.clamhustel.feature.study.domain.DraftValidationResult
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

internal fun formatMinutesAsClock(totalMin: Int): String {
    val safe = totalMin.coerceIn(0, 1439)
    return String.format(Locale.getDefault(), "%02d:%02d", safe / 60, safe % 60)
}

internal fun formatMinutesRange(startMin: Int, durationMin: Int): String {
    val endMin = (startMin + durationMin).coerceAtMost(1440)
    val startStr = formatMinutesAsClock(startMin)
    val endStr = if (endMin == 1440) "24:00" else formatMinutesAsClock(endMin)
    return "$startStr – $endStr"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanConfigurationForm(
    uiState: PlanPreviewUiState,
    onToggleSubject: (String) -> Unit,
    onSetSubjectPriority: (String, Int) -> Unit,
    onRequestSubjectExamDate: (String) -> Unit,
    onClearSubjectExamDate: (String) -> Unit,
    onRequestStartDate: () -> Unit,
    onSetHorizonDays: (Int) -> Unit,
    onRequestTargetExamDate: () -> Unit,
    onClearTargetExamDate: () -> Unit,
    onRequirementsChange: (String) -> Unit,
    onIncludeTasksChange: (Boolean) -> Unit,
    onToggleTask: (String) -> Unit,
    onSetDayEnabled: (Int, Boolean) -> Unit,
    onRequestDayTime: (day: Int, isStart: Boolean, currentMin: Int) -> Unit,
    onSetMaxDailyMinutes: (Int) -> Unit,
    onSetPreferredPeriod: (String) -> Unit,
    onSetBreakMinutes: (Int) -> Unit,
    onUseLearningProfileChange: (Boolean) -> Unit,
    onIncludeMoodContextChange: (Boolean) -> Unit,
    onGeneratePlan: () -> Unit,
    onClearForm: () -> Unit,
    onSelectAllTasks: () -> Unit = {},
    onDeselectAllTasks: () -> Unit = {},
    onTaskSearchQueryChange: (String) -> Unit = {},
    onToggleShowAllTasks: () -> Unit = {}
) {
    val dateFormatter = remember { DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_planner_form"),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
    ) {
        // A. Subjects to prepare
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                .padding(GlassSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            SectionHeader(title = "Subjects to prepare")
            if (uiState.subjects.isEmpty()) {
                Text(
                    text = "No subjects found yet. Add subjects in the Subjects tab first.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Glass.colors.textSecondary
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                ) {
                    uiState.subjects.forEach { subject ->
                        val key = subject.remoteId ?: subject.localId.toString()
                        val selected = key in uiState.selectedSubjectIds
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleSubject(key) },
                            label = {
                                Text("${subject.name} · D${subject.difficulty}")
                            },
                            leadingIcon = if (selected) {
                                { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier.testTag("planner_subject_chip_${subject.name}")
                        )
                    }
                }

                val selectedSubjects = uiState.subjects.filter {
                    (it.remoteId ?: it.localId.toString()) in uiState.selectedSubjectIds
                }
                if (selectedSubjects.isNotEmpty()) {
                    HorizontalDivider(color = Glass.colors.borderSubtle)
                    selectedSubjects.forEach { subject ->
                        val key = subject.remoteId ?: subject.localId.toString()
                        val priority = uiState.subjectPriorities[key] ?: subject.difficulty.coerceIn(1, 5)
                        val examDate = uiState.subjectExamOverrides[key]
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = subject.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = Glass.colors.textPrimary
                                )
                                Text(
                                    text = examDate?.let { "Exam: ${it.format(dateFormatter)}" } ?: "No exam date",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Glass.colors.textSecondary
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                            ) {
                                FilterChip(
                                    selected = priority >= 4,
                                    onClick = { onSetSubjectPriority(key, if (priority >= 4) 3 else 5) },
                                    label = { Text(if (priority >= 4) "High priority" else "Normal") }
                                )
                                IconButton(
                                    onClick = { onRequestSubjectExamDate(key) },
                                    modifier = Modifier.size(GlassSpacing.ControlTarget)
                                ) {
                                    Icon(
                                        Icons.Default.CalendarToday,
                                        contentDescription = "Set exam date for ${subject.name}",
                                        modifier = Modifier.size(GlassSpacing.IconSize)
                                    )
                                }
                                if (examDate != null) {
                                    IconButton(
                                        onClick = { onClearSubjectExamDate(key) },
                                        modifier = Modifier.size(GlassSpacing.ControlTarget)
                                    ) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Clear exam date for ${subject.name}",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // B. Exam schedule & planning horizon
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                .padding(GlassSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            SectionHeader(title = "Planning window & target exam")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                OutlinedButton(
                    onClick = onRequestStartDate,
                    modifier = Modifier.weight(1f).heightIn(min = GlassSpacing.ControlTarget),
                    shape = GlassShapes.Button
                ) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(GlassSpacing.Space4))
                    Text("Start: ${uiState.startDate.format(dateFormatter)}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onRequestTargetExamDate,
                    modifier = Modifier.weight(1f).heightIn(min = GlassSpacing.ControlTarget),
                    shape = GlassShapes.Button
                ) {
                    Text(
                        text = uiState.targetExamDate?.let { "Exam: ${it.format(dateFormatter)}" } ?: "Target exam (opt.)",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (uiState.targetExamDate != null) {
                    IconButton(
                        onClick = onClearTargetExamDate,
                        modifier = Modifier.size(GlassSpacing.ControlTarget)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Clear target exam date")
                    }
                }
            }

            Text(
                text = "Planning horizon",
                style = MaterialTheme.typography.labelMedium,
                color = Glass.colors.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
            ) {
                listOf(3, 5, 7, 14).forEach { days ->
                    FilterChip(
                        selected = uiState.horizonDays == days,
                        onClick = { onSetHorizonDays(days) },
                        label = { Text("$days days") },
                        modifier = Modifier.testTag("planner_horizon_$days")
                    )
                }
            }
        }

        // C. Topics, units & tasks
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                .padding(GlassSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            SectionHeader(title = "Topics, units & tasks")
            OutlinedTextField(
                value = uiState.requirements,
                onValueChange = onRequirementsChange,
                label = { Text("Topics, weak units, chapters or practice goals") },
                placeholder = { Text("e.g. Revise Unit 3 graphs, practice 2 past papers") },
                modifier = Modifier.fillMaxWidth().testTag("planner_requirements_input"),
                minLines = 2,
                maxLines = 4,
                shape = GlassShapes.Button,
                colors = glassOutlinedTextFieldColors()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Include open planner tasks", style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textPrimary)
                    Text(
                        text = "${uiState.openTasks.size} incomplete tasks available",
                        style = MaterialTheme.typography.bodySmall,
                        color = Glass.colors.textSecondary
                    )
                }
                Switch(
                    checked = uiState.includeExistingTasks,
                    onCheckedChange = onIncludeTasksChange
                )
            }

            if (uiState.includeExistingTasks && uiState.openTasks.isNotEmpty()) {
                val query = uiState.taskSearchQuery.trim()
                val matchingTasks = if (query.isBlank()) {
                    uiState.openTasks
                } else {
                    uiState.openTasks.filter { it.title.contains(query, ignoreCase = true) }
                }
                val visibleTasks = if (uiState.showAllTasks || query.isNotBlank() || matchingTasks.size <= 8) {
                    matchingTasks
                } else {
                    matchingTasks.take(8)
                }
                val unsyncedSelectedCount = uiState.openTasks.count { task ->
                    val key = task.remoteId ?: task.localId.toString()
                    key in uiState.selectedTaskIds && task.remoteId == null
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${uiState.selectedTaskIds.size} of ${uiState.openTasks.size} selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = Glass.colors.accentAlt
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
                        TextButton(
                            onClick = onSelectAllTasks,
                            modifier = Modifier.testTag("planner_select_all_tasks")
                        ) {
                            Text("Select all")
                        }
                        TextButton(
                            onClick = onDeselectAllTasks,
                            modifier = Modifier.testTag("planner_deselect_all_tasks")
                        ) {
                            Text("Deselect all")
                        }
                    }
                }

                if (unsyncedSelectedCount > 0) {
                    Text(
                        text = "$unsyncedSelectedCount selected task(s) are local-only and will sync before plan generation.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Glass.colors.textSecondary
                    )
                }

                if (uiState.openTasks.size > 5) {
                    OutlinedTextField(
                        value = uiState.taskSearchQuery,
                        onValueChange = onTaskSearchQueryChange,
                        label = { Text("Search open tasks") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("planner_task_search_input"),
                        shape = GlassShapes.Button,
                        colors = glassOutlinedTextFieldColors()
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                ) {
                    visibleTasks.forEach { task ->
                        val key = task.remoteId ?: task.localId.toString()
                        val selected = key in uiState.selectedTaskIds
                        val syncSuffix = if (task.remoteId == null) " · Local" else ""
                        FilterChip(
                            selected = selected,
                            onClick = { onToggleTask(key) },
                            label = {
                                Text(
                                    "${task.title}$syncSuffix",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }

                if (matchingTasks.size > 8 && query.isBlank()) {
                    TextButton(
                        onClick = onToggleShowAllTasks,
                        modifier = Modifier.testTag("planner_toggle_all_tasks")
                    ) {
                        Text(
                            if (uiState.showAllTasks) {
                                "Show fewer tasks"
                            } else {
                                "Show all ${matchingTasks.size} tasks"
                            }
                        )
                    }
                }
            }
        }

        // D. Student-controlled daily availability
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                .padding(GlassSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            SectionHeader(title = "Daily availability")
            uiState.dayAvailability.forEach { daySlot ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = GlassSpacing.ControlTarget),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                        modifier = Modifier.weight(0.9f)
                    ) {
                        Switch(
                            checked = daySlot.enabled,
                            onCheckedChange = { onSetDayEnabled(daySlot.day, it) },
                            modifier = Modifier.testTag("availability_toggle_${daySlot.label}")
                        )
                        Text(
                            text = daySlot.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = if (daySlot.enabled) Glass.colors.textPrimary else Glass.colors.textTertiary
                        )
                    }

                    if (daySlot.enabled) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { onRequestDayTime(daySlot.day, true, daySlot.startMin) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = GlassShapes.Button
                            ) {
                                Text(formatMinutesAsClock(daySlot.startMin), style = MaterialTheme.typography.labelMedium)
                            }
                            Text("–", color = Glass.colors.textSecondary)
                            OutlinedButton(
                                onClick = { onRequestDayTime(daySlot.day, false, daySlot.endMin) },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = GlassShapes.Button
                            ) {
                                Text(formatMinutesAsClock(daySlot.endMin), style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    } else {
                        Text(
                            text = "Unavailable",
                            style = MaterialTheme.typography.bodySmall,
                            color = Glass.colors.textTertiary
                        )
                    }
                }
            }

            HorizontalDivider(color = Glass.colors.borderSubtle)

            Text(
                text = "Max daily study time (${uiState.maxDailyMinutes / 60}h ${uiState.maxDailyMinutes % 60}m)",
                style = MaterialTheme.typography.labelMedium,
                color = Glass.colors.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
            ) {
                listOf(120 to "2h", 180 to "3h", 240 to "4h", 300 to "5h", 360 to "6h").forEach { (mins, label) ->
                    FilterChip(
                        selected = uiState.maxDailyMinutes == mins,
                        onClick = { onSetMaxDailyMinutes(mins) },
                        label = { Text(label) }
                    )
                }
            }

            Text(
                text = "Preferred study period",
                style = MaterialTheme.typography.labelMedium,
                color = Glass.colors.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
            ) {
                listOf("flexible" to "Flexible", "morning" to "Morning", "afternoon" to "Afternoon", "evening" to "Evening").forEach { (key, label) ->
                    FilterChip(
                        selected = uiState.preferredStudyPeriod == key,
                        onClick = { onSetPreferredPeriod(key) },
                        label = { Text(label) }
                    )
                }
            }

            Text(
                text = "Break preference",
                style = MaterialTheme.typography.labelMedium,
                color = Glass.colors.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
            ) {
                listOf(0 to "None", 5 to "5 min", 10 to "10 min", 15 to "15 min").forEach { (mins, label) ->
                    FilterChip(
                        selected = uiState.breakMinutes == mins,
                        onClick = { onSetBreakMinutes(mins) },
                        label = { Text(label) }
                    )
                }
            }
        }

        // E. Learning preferences & optional personalized context
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                .padding(GlassSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            SectionHeader(title = "Learning preferences")
            val lp = uiState.learningProfile
            val profileSummary = if (lp != null) {
                buildList {
                    lp.peakFocusPeriod?.let { add("Peak: $it") }
                    lp.preferredSessionMin?.let { add("${it}m blocks") }
                    lp.preferredBreakMin?.let { add("${it}m breaks") }
                    lp.weeklyStudyHoursTarget?.let { add("${it}h/wk goal") }
                }.joinToString(" · ").ifEmpty { "Profile configured" }
            } else {
                "No learning profile saved yet"
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Use Learning Profile", style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textPrimary)
                    Text(
                        text = if (uiState.useLearningProfile) {
                            "$profileSummary (applied at generation)"
                        } else {
                            "Disabled · using your manual schedule preferences"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Glass.colors.textSecondary
                    )
                }
                Switch(
                    checked = uiState.useLearningProfile,
                    onCheckedChange = onUseLearningProfileChange
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Include 7-day mood & workload context", style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textPrimary)
                    Text(
                        text = "Optional aggregate mood summary only; journals are never shared.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Glass.colors.textSecondary
                    )
                }
                Switch(
                    checked = uiState.includeMoodContext,
                    onCheckedChange = onIncludeMoodContextChange
                )
            }
        }

        // F. Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
        ) {
            OutlinedButton(
                onClick = onClearForm,
                enabled = !uiState.isLoading,
                modifier = Modifier.weight(0.36f).heightIn(min = GlassSpacing.ControlTarget),
                shape = GlassShapes.Button
            ) {
                Text("Clear")
            }
            Box(modifier = Modifier.weight(0.64f)) {
                PrimaryButton(
                    text = if (uiState.isLoading) "Generating..." else "Generate Study Plan",
                    onClick = onGeneratePlan,
                    enabled = !uiState.isLoading,
                    modifier = Modifier.testTag("generate_study_plan_button")
                )
            }
        }
    }
}

@Composable
fun DraftPlanSummaryCard(
    plan: StudyPlanDto?,
    sessions: List<SessionRequest>,
    warnings: List<String>,
    validationResult: DraftValidationResult,
    isAccepted: Boolean,
    isRejected: Boolean
) {
    val totalMinutes = sessions.sumOf { it.durationMin }
    val totalHoursText = String.format(Locale.getDefault(), "%.1f h", totalMinutes / 60f)
    val subjectCount = sessions.map { it.subjectId }.distinct().size
    val dates = sessions.map { it.date }.distinct().sorted()
    val dateRange = when {
        dates.isEmpty() -> "No dates"
        dates.size == 1 -> dates.first()
        else -> "${dates.first()} – ${dates.last()}"
    }
    val statusText = when {
        isAccepted -> "ACCEPTED"
        isRejected -> "REJECTED"
        else -> plan?.status ?: "DRAFT"
    }

    FocalCard(modifier = Modifier.testTag("draft_plan_summary_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = plan?.title ?: "AI Study Plan Draft",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Glass.colors.textPrimary
                )
                plan?.summary?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Glass.colors.textSecondary)
                }
            }
            Surface(
                color = Glass.colors.surfaceRaised,
                shape = GlassShapes.Pill
            ) {
                Text(
                    text = if ((plan?.version ?: 1) > 1) "$statusText · v${plan?.version}" else statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isRejected) MaterialTheme.colorScheme.error else Glass.colors.accentAlt,
                    modifier = Modifier.padding(horizontal = GlassSpacing.Space10, vertical = GlassSpacing.Space4)
                )
            }
        }

        Spacer(Modifier.height(GlassSpacing.ItemGap))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
        ) {
            SummaryStatPill("${sessions.size} sessions", Modifier.weight(1f))
            SummaryStatPill(totalHoursText, Modifier.weight(1f))
            SummaryStatPill("$subjectCount subjects", Modifier.weight(1f))
        }
        Spacer(Modifier.height(GlassSpacing.Space8))
        Text(
            text = "Dates: $dateRange",
            style = MaterialTheme.typography.labelSmall,
            color = Glass.colors.textSecondary
        )

        val allAlerts = (validationResult.errors + warnings).distinct()
        if (allAlerts.isNotEmpty()) {
            Spacer(Modifier.height(GlassSpacing.Space8))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(GlassShapes.Button)
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f))
                    .padding(GlassSpacing.Space10),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (!validationResult.isValid) "Resolve conflicts before accepting" else "Plan notes",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
                allAlerts.take(4).forEach { msg ->
                    Text(
                        text = "• $msg",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryStatPill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = Glass.colors.surfaceQuiet,
        shape = GlassShapes.Button
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = Glass.colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = GlassSpacing.Space8, vertical = GlassSpacing.Space8)
        )
    }
}

@Composable
fun ProposedSessionItem(
    session: SessionRequest,
    subjectName: String,
    subjectColor: Color,
    taskTitle: String?,
    hasConflict: Boolean,
    editable: Boolean,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .glassSurface(
                level = if (hasConflict) GlassLevel.Focal else GlassLevel.Raised,
                shape = GlassShapes.Card
            )
            .padding(GlassSpacing.CardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(subjectColor))
                Text(
                    text = subjectName,
                    style = MaterialTheme.typography.labelMedium,
                    color = Glass.colors.accentAlt
                )
                Surface(color = Glass.colors.surfaceQuiet, shape = GlassShapes.Pill) {
                    Text(
                        text = (session.priority ?: "med").uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Glass.colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                if (hasConflict) {
                    Text(
                        text = "Conflict",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Text(
                text = session.title?.takeIf { it.isNotBlank() } ?: session.goal ?: subjectName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Glass.colors.textPrimary
            )

            session.goal?.takeIf { it.isNotBlank() && it != session.title }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = Glass.colors.textSecondary)
            }

            if (!taskTitle.isNullOrBlank()) {
                Text(
                    text = "Task: $taskTitle",
                    style = MaterialTheme.typography.labelSmall,
                    color = Glass.colors.accent
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
            ) {
                Icon(
                    Icons.Default.Schedule,
                    contentDescription = null,
                    tint = Glass.colors.textSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "${session.date} · ${formatMinutesRange(session.startMin, session.durationMin)} (${session.durationMin} min)",
                    style = MaterialTheme.typography.labelMedium,
                    color = Glass.colors.textSecondary
                )
            }
        }

        if (editable) {
            Row {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(GlassSpacing.ControlTarget)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit session", tint = Glass.colors.accent)
                }
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(GlassSpacing.ControlTarget)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove session", tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditProposedSessionDialog(
    session: SessionRequest,
    subjects: List<SubjectEntity>,
    onDismiss: () -> Unit,
    onSave: (SessionRequest) -> Unit
) {
    var title by rememberSaveable { mutableStateOf(session.title.orEmpty()) }
    var goal by rememberSaveable { mutableStateOf(session.goal.orEmpty()) }
    var subjectId by rememberSaveable { mutableStateOf(session.subjectId) }
    var dateText by rememberSaveable { mutableStateOf(session.date) }
    var startMin by rememberSaveable { mutableIntStateOf(session.startMin) }
    var durationText by rememberSaveable { mutableStateOf(session.durationMin.toString()) }
    var priority by rememberSaveable { mutableStateOf(session.priority ?: "med") }
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Proposed Session") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Session Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = goal,
                    onValueChange = { goal = it },
                    label = { Text("Goal / Topic") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (subjects.isNotEmpty()) {
                    Text("Subject", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
                        subjects.forEach { subj ->
                            val key = subj.remoteId ?: subj.localId.toString()
                            FilterChip(
                                selected = subjectId == key,
                                onClick = { subjectId = key },
                                label = { Text(subj.name) }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(dateText, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Start ${formatMinutesAsClock(startMin)}", maxLines = 1)
                    }
                }
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { durationText = it.filter(Char::isDigit) },
                    label = { Text("Duration (minutes)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                    listOf("low" to "Low", "med" to "Medium", "high" to "High").forEach { (key, label) ->
                        FilterChip(
                            selected = priority == key,
                            onClick = { priority = key },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val mins = durationText.toIntOrNull()?.coerceIn(5, 480) ?: session.durationMin
                onSave(
                    session.copy(
                        subjectId = subjectId,
                        title = title.trim().ifBlank { session.title },
                        goal = goal.trim().ifBlank { session.goal },
                        date = dateText,
                        startMin = startMin,
                        durationMin = mins,
                        priority = priority
                    )
                )
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val initial = runCatching { LocalDate.parse(dateText) }.getOrDefault(LocalDate.now())
        PlannerDatePickerDialog(
            initialDate = initial,
            onDismiss = { showDatePicker = false },
            onConfirm = { picked ->
                dateText = picked.format(DateTimeFormatter.ISO_LOCAL_DATE)
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        PlannerTimePickerDialog(
            initialMinutes = startMin,
            onDismiss = { showTimePicker = false },
            onConfirm = { pickedMin ->
                startMin = pickedMin
                showTimePicker = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanHistorySheet(
    plans: List<StudyPlanDto>,
    subjects: List<SubjectEntity>,
    onSelectPlan: (StudyPlanDto) -> Unit,
    onDismiss: () -> Unit
) {
    val subjectNames = remember(subjects) {
        subjects.associate { (it.remoteId ?: it.localId.toString()) to it.name }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = GlassSpacing.ScreenHorizontal)
                .padding(bottom = GlassSpacing.SectionGap),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
        ) {
            Text(
                text = "Study Plan History",
                style = MaterialTheme.typography.titleLarge,
                color = Glass.colors.textPrimary
            )
            if (plans.isEmpty()) {
                Text(
                    text = "No AI study plans generated yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Glass.colors.textSecondary,
                    modifier = Modifier.padding(vertical = GlassSpacing.ItemGap)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                ) {
                    items(plans, key = { it._id }) { plan ->
                        val names = plan.inputConfig?.subjectIds
                            ?.mapNotNull { subjectNames[it] }
                            ?.distinct()
                            .orEmpty()
                        val dates = plan.proposedSessions.map { it.date }.distinct().sorted()
                        val range = when {
                            dates.isEmpty() -> plan.inputConfig?.startDate.orEmpty()
                            dates.size == 1 -> dates.first()
                            else -> "${dates.first()} – ${dates.last()}"
                        }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                                .clickable { onSelectPlan(plan) }
                                .padding(GlassSpacing.CardPadding),
                            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = plan.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Glass.colors.textPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(color = Glass.colors.surfaceRaised, shape = GlassShapes.Pill) {
                                    Text(
                                        text = plan.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Glass.colors.accentAlt,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (names.isNotEmpty()) {
                                Text(
                                    text = names.joinToString(", "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Glass.colors.textSecondary
                                )
                            }
                            Text(
                                text = "${plan.proposedSessions.size} sessions · $range${plan.createdAt?.take(10)?.let { " · Created $it" } ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Glass.colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerDatePickerDialog(
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit
) {
    val initialMillis = remember(initialDate) {
        initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = datePickerState.selectedDateMillis ?: initialMillis
                val chosen = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                onConfirm(chosen)
            }) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerTimePickerDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = (initialMinutes / 60).coerceIn(0, 23),
        initialMinute = (initialMinutes % 60).coerceIn(0, 59),
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Time") },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
