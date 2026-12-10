package com.example.clamhustel.feature.study.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.GlassTextField
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.LocalDockVisible
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.dockOverlayBottomClearance
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.StudySessionStatus
import com.example.clamhustel.feature.study.data.local.TaskEntity
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import com.example.clamhustel.ui.theme.forToken
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TasksScreen(
    snackbarHostState: androidx.compose.material3.SnackbarHostState,
    viewModel: TasksViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThreshold = with(density) { GlassSpacing.ControlTarget.toPx() }
    val undoLabel = stringResource(R.string.undo)

    suspend fun deleteWithUndo(task: TaskEntity, message: String) {
        val remoteWasDeleted = viewModel.deleteTask(task)
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = undoLabel,
            withDismissAction = true,
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.restoreTask(task, remoteWasDeleted)
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = viewModel::openAddSheet,
                modifier = Modifier.padding(
                    bottom = if (LocalDockVisible.current) {
                        dockOverlayBottomClearance() - GlassSpacing.Space18
                    } else {
                        GlassSpacing.Space0
                    }
                ),
                containerColor = Glass.colors.accent,
                contentColor = Glass.colors.onAccent
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.task_add))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = GlassSpacing.ScreenHorizontal)
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(vertical = GlassSpacing.Space8),
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                items(TaskFilter.entries) { filter ->
                    val selected = uiState.filter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setFilter(filter) },
                        label = {
                            Text(
                                when (filter) {
                                    TaskFilter.ALL -> stringResource(R.string.task_filter_all)
                                    TaskFilter.TODAY -> stringResource(R.string.task_filter_today)
                                    TaskFilter.UPCOMING -> stringResource(R.string.task_filter_upcoming)
                                    TaskFilter.DONE -> stringResource(R.string.task_filter_done)
                                }
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Glass.colors.surfaceQuiet,
                            labelColor = Glass.colors.textSecondary,
                            selectedContainerColor = Glass.colors.surfaceFocal,
                            selectedLabelColor = Glass.colors.accent
                        )
                    )
                }
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                item {
                    FilterChip(
                        selected = uiState.selectedSubjectId == null,
                        onClick = { viewModel.setSubjectFilter(null) },
                        label = { Text(stringResource(R.string.all_subjects)) }
                    )
                }
                items(uiState.subjects, key = { it.localId }) { subject ->
                    val subjectId = subject.remoteId ?: subject.localId.toString()
                    FilterChip(
                        selected = uiState.selectedSubjectId == subjectId,
                        onClick = { viewModel.setSubjectFilter(subjectId) },
                        label = { Text(subject.name) }
                    )
                }
            }

            if (uiState.tasks.isEmpty()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(GlassSpacing.ScreenHorizontal),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.task_empty), style = MaterialTheme.typography.bodyLarge, color = Glass.colors.textSecondary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = dockContentPadding(hasFab = true, includeTopBar = false),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                ) {
                    items(uiState.tasks, key = { it.localId }) { task ->
                        val subject = uiState.subjects.find {
                            it.remoteId == task.subjectId || it.localId.toString() == task.subjectId
                        }
                        val subjectColor = Glass.colors.forToken(subject?.color ?: "accent")
                        val dueDate = task.dueAt?.let {
                            stringResource(
                                R.string.task_due_date_format,
                                Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault())
                                    .toLocalDate().format(DateTimeFormatter.ofPattern("MMM d", Locale.getDefault()))
                            )
                        } ?: stringResource(R.string.task_no_due_date)
                        val priority = stringResource(priorityLabel(task.priority))
                        val meta = stringResource(R.string.task_meta_format, dueDate, priority, task.estimatedMin)
                        val deleteMessage = stringResource(R.string.task_deleted_format, task.title)
                        var menuExpanded by remember(task.localId) { mutableStateOf(false) }
                        var swipeOffset by remember(task.localId) { mutableFloatStateOf(0f) }

                        Box(
                            modifier = Modifier.fillMaxWidth()
                                .clip(GlassShapes.Button)
                                .background(MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.task_swipe_delete),
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.align(Alignment.CenterEnd).padding(end = GlassSpacing.ItemGap)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth()
                                    .offset { IntOffset(swipeOffset.roundToInt(), 0) }
                                    .clip(GlassShapes.Button)
                                    .background(Glass.colors.surfaceRaised)
                                    .pointerInput(task.localId) {
                                        var dragDistance = 0f
                                        detectHorizontalDragGestures(
                                            onDragStart = {
                                                dragDistance = 0f
                                                swipeOffset = 0f
                                            },
                                            onHorizontalDrag = { change, amount ->
                                                dragDistance += amount
                                                swipeOffset = (swipeOffset + amount).coerceIn(-swipeThreshold * 1.5f, 0f)
                                                change.consume()
                                            },
                                            onDragEnd = {
                                                if (dragDistance < -swipeThreshold) {
                                                    scope.launch { deleteWithUndo(task, deleteMessage) }
                                                }
                                                swipeOffset = 0f
                                            },
                                            onDragCancel = { swipeOffset = 0f }
                                        )
                                    }
                                    .toggleable(
                                        value = task.status == "done",
                                        role = Role.Checkbox,
                                        onValueChange = { viewModel.toggleTaskComplete(task) }
                                    )
                                    .padding(horizontal = GlassSpacing.Space8, vertical = GlassSpacing.Space4),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                            ) {
                                Checkbox(
                                    checked = task.status == "done",
                                    onCheckedChange = null
                                )
                                Box(
                                    Modifier.size(GlassSpacing.Space10)
                                        .clip(GlassShapes.Pill)
                                        .background(subjectColor)
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
                                    Text(
                                        task.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = if (task.status == "done") Glass.colors.textSecondary else Glass.colors.textPrimary
                                    )
                                    Text(
                                        subject?.name?.let { "$it · $meta" } ?: meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Glass.colors.textSecondary
                                    )
                                    val linkedList = task.remoteId?.let { uiState.linkedSessionsByTaskId[it] }.orEmpty()
                                    if (linkedList.isNotEmpty()) {
                                        val primarySession = linkedList.firstOrNull {
                                            it.status == StudySessionStatus.IN_PROGRESS || it.status == StudySessionStatus.SCHEDULED
                                        } ?: linkedList.first()
                                        val timeFormatter = remember { DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT) }
                                        val startClock = LocalTime.of((primarySession.startMin / 60).coerceIn(0, 23), (primarySession.startMin % 60).coerceIn(0, 59))
                                        val endMinTotal = (primarySession.startMin + primarySession.durationMin).coerceAtMost(1439)
                                        val endClock = LocalTime.of(endMinTotal / 60, endMinTotal % 60)
                                        val sessionStatusLabel = when {
                                            primarySession.done || primarySession.status == StudySessionStatus.COMPLETED -> "Completed (+${primarySession.xpEarned} XP)"
                                            primarySession.status == StudySessionStatus.IN_PROGRESS -> {
                                                val xp = StudyRepository.computePotentialXp(primarySession.durationMin, primarySession.lateStartMinutes)
                                                "In Progress · $xp XP"
                                            }
                                            primarySession.status == StudySessionStatus.MISSED -> "Missed · 0 XP"
                                            else -> "Upcoming · ${primarySession.potentialXp} XP"
                                        }
                                        val sessionCountHint = if (linkedList.size > 1) " (${linkedList.size} sessions)" else ""
                                        Text(
                                            text = "Planned ${primarySession.date} · ${startClock.format(timeFormatter)}–${endClock.format(timeFormatter)} · $sessionStatusLabel$sessionCountHint",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Glass.colors.accentAlt
                                        )
                                    } else if (task.status != "done") {
                                        val standaloneXp = when (task.priority) {
                                            "high" -> 100
                                            "med" -> 75
                                            else -> 50
                                        }
                                        Text(
                                            text = "Reward: $standaloneXp XP",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Glass.colors.accent
                                        )
                                    }
                                }
                                Box {
                                    IconButton(onClick = { menuExpanded = true }) {
                                        Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.task_actions))
                                    }
                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.edit)) },
                                            onClick = {
                                                menuExpanded = false
                                                viewModel.openEditSheet(task)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.delete)) },
                                            leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                scope.launch { deleteWithUndo(task, deleteMessage) }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                        androidx.compose.material3.HorizontalDivider(color = Glass.colors.borderSubtle)
                    }
                }
            }
        }

        if (uiState.isSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = viewModel::closeSheet,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .imePadding()
                        .navigationBarsPadding()
                        .padding(GlassSpacing.SectionGap),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.ScreenHorizontal)
                ) {
                    Text(
                        stringResource(if (uiState.editingTask == null) R.string.task_add_title else R.string.task_edit_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    GlassTextField(
                        value = uiState.title,
                        onValueChange = viewModel::onTitleChange,
                        label = stringResource(R.string.task_title)
                    )
                    Text(stringResource(R.string.study_subject_label), style = MaterialTheme.typography.bodyMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                        item {
                            FilterChip(
                                selected = uiState.subjectId == null,
                                onClick = { viewModel.onSubjectSelected(null) },
                                label = { Text(stringResource(R.string.none_option)) }
                            )
                        }
                        items(uiState.subjects, key = { it.localId }) { subject ->
                            val subjectId = subject.remoteId ?: subject.localId.toString()
                            FilterChip(
                                selected = uiState.subjectId == subjectId,
                                onClick = { viewModel.onSubjectSelected(subjectId) },
                                label = { Text(subject.name) }
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.task_priority, stringResource(priorityLabel(uiState.priority))),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                        listOf("low", "med", "high").forEach { priority ->
                            FilterChip(
                                selected = uiState.priority == priority,
                                onClick = { viewModel.onPriorityChange(priority) },
                                label = { Text(stringResource(priorityLabel(priority))) }
                            )
                        }
                    }
                    Text(stringResource(R.string.task_estimated_minutes, uiState.estimatedMin), style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = uiState.estimatedMin.toFloat(),
                        onValueChange = { viewModel.onEstimatedMinChange(it.toInt()) },
                        valueRange = 10f..120f,
                        steps = 11
                    )
                    PrimaryButton(
                        text = stringResource(R.string.save_task),
                        onClick = viewModel::saveTask,
                        enabled = uiState.title.isNotBlank()
                    )
                    Spacer(Modifier.height(GlassSpacing.ScreenHorizontal))
                }
            }
        }
    }
}

private fun priorityLabel(priority: String): Int = when (priority) {
    "low" -> R.string.task_priority_low
    "high" -> R.string.task_priority_high
    else -> R.string.task_priority_medium
}
