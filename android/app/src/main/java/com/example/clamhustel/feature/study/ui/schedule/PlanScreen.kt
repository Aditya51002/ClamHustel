package com.example.clamhustel.feature.study.ui.schedule

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.EmptyState
import com.example.clamhustel.core.designsystem.glass.GlassTextField
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanScreen(
    onNavigateToAvailability: () -> Unit,
    snackbarHostState: androidx.compose.material3.SnackbarHostState,
    viewModel: PlanViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()
    var sessionMenuId by remember { mutableStateOf<Long?>(null) }
    val today = LocalDate.now()
    val firstDayOfWeek = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val days = remember(firstDayOfWeek) { (0..6).map { firstDayOfWeek.plusDays(it.toLong()) } }
    val sessionDeletedMessage = stringResource(R.string.study_session_deleted)

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            FloatingActionButton(
                onClick = viewModel::openAddSheet,
                containerColor = Glass.colors.accent,
                contentColor = Glass.colors.onAccent
            ) {
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.study_add_session))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = GlassSpacing.ScreenHorizontal),
            verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
        ) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8),
                contentPadding = PaddingValues(vertical = GlassSpacing.Space4)
            ) {
                items(days, key = { it.toString() }) { date ->
                    val selected = date == uiState.selectedDate
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setSelectedDate(date) },
                        label = {
                            Text(
                                text = date.format(DateTimeFormatter.ofPattern("EEE d", Locale.getDefault())),
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        leadingIcon = if (selected) {
                            { Icon(Icons.Default.Check, contentDescription = stringResource(R.string.study_selected_date)) }
                        } else null,
                        colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                            containerColor = Glass.colors.surfaceRaised,
                            labelColor = Glass.colors.textSecondary,
                            selectedContainerColor = Glass.colors.surfaceFocal,
                            selectedLabelColor = Glass.colors.accentAlt
                        ),
                        border = androidx.compose.material3.FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = Glass.colors.borderSubtle,
                            selectedBorderColor = Glass.colors.accent
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = uiState.selectedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault())),
                    style = MaterialTheme.typography.titleMedium,
                    color = Glass.colors.textPrimary
                )
                OutlinedButton(
                    onClick = onNavigateToAvailability,
                    shape = GlassShapes.Button,
                    border = BorderStroke(GlassSpacing.Space1, Glass.colors.borderFocal)
                ) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = null,
                        modifier = Modifier.size(GlassSpacing.IconSize)
                    )
                    Spacer(Modifier.width(GlassSpacing.Space4))
                    Text(stringResource(R.string.study_plan_with_ai))
                }
            }

            if (uiState.sessions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = GlassSpacing.SectionGap),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyState(
                        title = stringResource(R.string.study_empty_day),
                        message = stringResource(R.string.home_plan_day_message),
                        primaryActionLabel = stringResource(R.string.study_plan_with_ai),
                        onPrimaryAction = onNavigateToAvailability,
                        secondaryActionLabel = stringResource(R.string.study_add_session),
                        onSecondaryAction = viewModel::openAddSheet
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = dockContentPadding(hasFab = true),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                ) {
                    items(uiState.sessions, key = { it.localId }) { session ->
                        val subject = uiState.subjects.find {
                            it.remoteId == session.subjectId || it.localId.toString() == session.subjectId
                        }
                        val startHour = session.startMin / 60
                        val startMinute = session.startMin % 60
                        val endMinutes = session.startMin + session.durationMin
                        val endHour = endMinutes / 60
                        val endMinute = endMinutes % 60
                        val nowMinute = LocalTime.now().let { it.hour * 60 + it.minute }
                        val overdue = !session.done && (
                            uiState.selectedDate.isBefore(today) ||
                                (uiState.selectedDate == today && endMinutes < nowMinute)
                            )
                        val status = when {
                            session.done -> stringResource(R.string.study_status_done)
                            overdue -> stringResource(R.string.study_status_overdue)
                            else -> stringResource(R.string.study_status_upcoming)
                        }
                        val statusColor = when {
                            session.done -> Glass.colors.textSecondary
                            overdue -> MaterialTheme.colorScheme.error
                            else -> Glass.colors.accent
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = GlassSpacing.Space4),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = session.done,
                                onCheckedChange = { viewModel.toggleSessionDone(session) }
                            )
                            Column(
                                modifier = Modifier.width(GlassSpacing.Space64).padding(start = GlassSpacing.Space4),
                                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space2)
                            ) {
                                Text(
                                    stringResource(R.string.study_time_range, startHour, startMinute, endHour, endMinute),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Glass.colors.textPrimary
                                )
                                Text(
                                    stringResource(R.string.study_minutes, session.durationMin),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Glass.colors.textSecondary
                                )
                            }
                            Box(
                                modifier = Modifier.padding(horizontal = GlassSpacing.Space8)
                                    .size(GlassSpacing.Space8)
                                    .clip(GlassShapes.Pill)
                                    .background(statusColor)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
                            ) {
                                Text(
                                    session.goal?.takeIf { it.isNotBlank() }
                                        ?: subject?.name
                                        ?: stringResource(R.string.study_session_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Glass.colors.textPrimary
                                )
                                Text(
                                    subject?.name ?: stringResource(R.string.study_no_subject),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Glass.colors.textSecondary
                                )
                                Text(status, style = MaterialTheme.typography.labelSmall, color = statusColor)
                            }
                            Box {
                                IconButton(onClick = { sessionMenuId = session.localId }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.study_session_actions))
                                }
                                DropdownMenu(
                                    expanded = sessionMenuId == session.localId,
                                    onDismissRequest = { sessionMenuId = null }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(R.string.delete)) },
                                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                                        onClick = {
                                            sessionMenuId = null
                                            viewModel.deleteSession(session)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    sessionDeletedMessage
                                                )
                                            }
                                        }
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = Glass.colors.borderSubtle)
                    }
                }
            }
        }

        if (uiState.isAddSheetOpen) {
            ModalBottomSheet(
                onDismissRequest = viewModel::closeAddSheet,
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
                    Text(stringResource(R.string.study_add_session_title), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.study_subject_label), style = MaterialTheme.typography.bodyMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                        items(uiState.subjects, key = { it.localId }) { subject ->
                            val subjectId = subject.remoteId ?: subject.localId.toString()
                            FilterChip(
                                selected = uiState.subjectId == subjectId,
                                onClick = { viewModel.onSubjectChange(subjectId) },
                                label = { Text(subject.name) }
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.study_start_time, uiState.startMin / 60, uiState.startMin % 60),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = uiState.startMin.toFloat(),
                        onValueChange = { viewModel.onStartMinChange(it.toInt()) },
                        valueRange = 0f..1400f,
                        steps = 28
                    )
                    Text(stringResource(R.string.study_duration, uiState.durationMin), style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = uiState.durationMin.toFloat(),
                        onValueChange = { viewModel.onDurationChange(it.toInt()) },
                        valueRange = 15f..180f,
                        steps = 10
                    )
                    GlassTextField(
                        value = uiState.goal,
                        onValueChange = viewModel::onGoalChange,
                        label = stringResource(R.string.goal_topic_optional)
                    )
                    uiState.overlapError?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    PrimaryButton(
                        text = stringResource(R.string.save_session),
                        onClick = viewModel::saveManualSession,
                        enabled = uiState.subjectId.isNotBlank()
                    )
                    Spacer(Modifier.height(GlassSpacing.ScreenHorizontal))
                }
            }
        }
    }
}
