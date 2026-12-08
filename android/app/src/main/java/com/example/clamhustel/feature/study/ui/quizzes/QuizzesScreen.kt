package com.example.clamhustel.feature.study.ui.quizzes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizzesScreen(
    onStartQuiz: () -> Unit,
    viewModel: QuizzesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var subjectMenuExpanded by remember { mutableStateOf(false) }
    val selectedSubject = uiState.subjects.find {
        (it.remoteId ?: it.localId.toString()) == uiState.selectedSubjectId
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(padding).padding(horizontal = GlassSpacing.ScreenHorizontal),
            contentPadding = dockContentPadding(
                existing = PaddingValues(top = GlassSpacing.SectionGap),
                includeTopBar = false
            )
        ) {
            item {
                FocalCard {
                    Text(stringResource(R.string.quiz_generate_title), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(GlassSpacing.ItemGap))

                    Text(stringResource(R.string.study_subject_label), style = MaterialTheme.typography.bodyMedium)
                    ExposedDropdownMenuBox(
                        expanded = subjectMenuExpanded,
                        onExpandedChange = { subjectMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = selectedSubject?.name.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            enabled = uiState.subjects.isNotEmpty(),
                            label = { Text(stringResource(R.string.study_subject_label)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = subjectMenuExpanded) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(),
                            shape = GlassShapes.Button
                        )
                        ExposedDropdownMenu(
                            expanded = subjectMenuExpanded,
                            onDismissRequest = { subjectMenuExpanded = false }
                        ) {
                            uiState.subjects.forEach { subject ->
                                val subjectId = subject.remoteId ?: subject.localId.toString()
                                DropdownMenuItem(
                                    text = { Text(subject.name) },
                                    onClick = {
                                        viewModel.onSubjectSelected(subjectId)
                                        subjectMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    OutlinedTextField(
                        value = uiState.topic,
                        onValueChange = viewModel::onTopicChange,
                        label = { Text(stringResource(R.string.topic_chapter)) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = GlassShapes.Button,
                        singleLine = true
                    )
                    if (uiState.topic.isBlank()) {
                        Text(
                            stringResource(R.string.quiz_topic_required),
                            color = Glass.colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (selectedSubject == null) {
                        Text(
                            stringResource(R.string.quiz_subject_required),
                            color = Glass.colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }

                    Spacer(Modifier.height(GlassSpacing.ItemGap))
                    Text(
                        stringResource(R.string.quiz_difficulty_format, uiState.difficulty),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Slider(
                        value = uiState.difficulty.toFloat(),
                        onValueChange = { viewModel.onDifficultyChange(it.toInt()) },
                        valueRange = 1f..5f,
                        steps = 3
                    )

                    if (uiState.generationFailed) {
                        Text(
                            stringResource(R.string.quiz_generate_error),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (uiState.isGenerating) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = GlassSpacing.Space8),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(GlassSpacing.IconSize),
                                strokeWidth = GlassSpacing.Space2
                            )
                            Text(
                                stringResource(R.string.ai_loading_quiz),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Glass.colors.textSecondary
                            )
                        }
                    } else {
                        PrimaryButton(
                            text = stringResource(R.string.generate_start_quiz),
                            onClick = { viewModel.generateQuiz(onStartQuiz) },
                            enabled = uiState.topic.isNotBlank() && selectedSubject != null
                        )
                    }
                }
                Spacer(Modifier.height(GlassSpacing.SectionGap))
                Text(stringResource(R.string.quiz_history_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(GlassSpacing.Space8))
                uiState.quizResults?.let { results ->
                    if (results.attempts.isNotEmpty()) {
                        Text(
                            stringResource(R.string.quiz_average_score_format, results.averageScore.toInt()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Glass.colors.textSecondary
                        )
                        Spacer(Modifier.height(GlassSpacing.Space8))
                    }
                }
            }

            val attempts = uiState.quizResults?.attempts.orEmpty()
            if (attempts.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.quiz_history_empty),
                        modifier = Modifier.padding(vertical = GlassSpacing.ItemGap),
                        color = Glass.colors.textSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                items(attempts, key = { it._id }) { attempt ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = GlassSpacing.Space8),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space2)) {
                            Text(
                                stringResource(R.string.quiz_attempt_score_format, attempt.score),
                                style = MaterialTheme.typography.bodyLarge,
                                color = Glass.colors.textPrimary
                            )
                            Text(
                                stringResource(R.string.quiz_attempt_questions_format, attempt.totalQuestions),
                                style = MaterialTheme.typography.bodySmall,
                                color = Glass.colors.textSecondary
                            )
                        }
                        Text(
                            attempt.attemptedAt.take(10),
                            style = MaterialTheme.typography.bodySmall,
                            color = Glass.colors.textSecondary
                        )
                    }
                    HorizontalDivider(color = Glass.colors.borderSubtle)
                }
            }
        }
    }
}
