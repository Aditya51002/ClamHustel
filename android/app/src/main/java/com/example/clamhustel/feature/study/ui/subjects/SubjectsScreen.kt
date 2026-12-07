package com.example.clamhustel.feature.study.ui.subjects

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.GlassTextField
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.LocalDockVisible
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.dockOverlayBottomClearance
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import com.example.clamhustel.ui.theme.forToken
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val PresetColors = listOf("accent", "accentAlt", "accentMuted", "textTertiary")

@Composable
@androidx.compose.material3.ExperimentalMaterial3Api
fun SubjectsScreen(
    snackbarHostState: SnackbarHostState,
    viewModel: SubjectsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scope = rememberCoroutineScope()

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
                Icon(Icons.Default.Add, contentDescription = stringResource(R.string.subject_add))
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (uiState.subjects.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(GlassSpacing.ScreenHorizontal),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.subjects_empty), color = Glass.colors.textSecondary)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = GlassSpacing.ScreenHorizontal),
                    contentPadding = dockContentPadding(hasFab = true, includeTopBar = false)
                ) {
                    items(uiState.subjects, key = { it.localId }) { subject ->
                        val subjectColor = Glass.colors.forToken(subject.color)
                        val daysUntilExam = remember(subject.examDate) {
                            subject.examDate?.let { millis ->
                                val examDate = Instant.ofEpochMilli(millis)
                                    .atZone(ZoneId.systemDefault()).toLocalDate()
                                ChronoUnit.DAYS.between(LocalDate.now(), examDate)
                            }
                        }
                        val examMeta = daysUntilExam?.let { days ->
                            when {
                                days > 1 -> stringResource(R.string.subject_exam_days_format, days)
                                days == 1L -> stringResource(R.string.subject_exam_tomorrow)
                                days == 0L -> stringResource(R.string.subject_exam_today)
                                else -> stringResource(R.string.subject_exam_past)
                            }
                        }
                        val deleteMessage = stringResource(R.string.subject_deleted_format, subject.name)

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = GlassSpacing.Space8),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                        ) {
                            Box(
                                Modifier.size(GlassSpacing.Space10)
                                    .clip(GlassShapes.Pill)
                                    .background(subjectColor)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space2)
                            ) {
                                Text(subject.name, style = MaterialTheme.typography.titleSmall, color = Glass.colors.textPrimary)
                                Text(
                                    stringResource(R.string.subject_difficulty_format, subject.difficulty) +
                                        (examMeta?.let { " · $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Glass.colors.textSecondary
                                )
                            }
                            IconButton(onClick = { viewModel.openEditSheet(subject) }) {
                                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.subject_edit))
                            }
                            IconButton(onClick = {
                                viewModel.deleteSubject(subject)
                                scope.launch { snackbarHostState.showSnackbar(deleteMessage) }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                            }
                        }
                        androidx.compose.material3.HorizontalDivider(color = Glass.colors.borderSubtle)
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
                            stringResource(if (uiState.editingSubject == null) R.string.subject_add else R.string.subject_edit),
                            style = MaterialTheme.typography.titleLarge
                        )
                        GlassTextField(
                            value = uiState.name,
                            onValueChange = viewModel::onNameChange,
                            label = stringResource(R.string.subject_name)
                        )
                        Text(stringResource(R.string.subject_color), style = MaterialTheme.typography.bodyMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            PresetColors.forEach { token ->
                                val color = Glass.colors.forToken(token)
                                val isColorSelected = uiState.color == token
                                Box(
                                    modifier = Modifier.size(GlassSpacing.ControlTarget)
                                        .clip(GlassShapes.Pill)
                                        .background(color)
                                        .then(
                                            if (isColorSelected) Modifier.border(
                                                GlassSpacing.Space3,
                                                Glass.colors.textPrimary,
                                                GlassShapes.Pill
                                            ) else Modifier
                                        )
                                        .semantics {
                                            contentDescription = "Subject color $token"
                                            selected = isColorSelected
                                        }
                                        .clickable(role = Role.RadioButton) { viewModel.onColorChange(token) }
                                )
                            }
                        }
                        Text(
                            stringResource(R.string.subject_difficulty_format, uiState.difficulty),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Slider(
                            value = uiState.difficulty.toFloat(),
                            onValueChange = { viewModel.onDifficultyChange(it.toInt()) },
                            valueRange = 1f..5f,
                            steps = 3
                        )
                        PrimaryButton(
                            text = stringResource(R.string.save_subject),
                            onClick = viewModel::saveSubject,
                            enabled = uiState.name.isNotBlank()
                        )
                        Spacer(Modifier.height(GlassSpacing.ScreenHorizontal))
                    }
                }
            }
        }
    }
}
