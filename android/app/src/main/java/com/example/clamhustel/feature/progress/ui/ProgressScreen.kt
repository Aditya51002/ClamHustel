package com.example.clamhustel.feature.progress.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.component.PullToRefreshBox
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ProgressBar
import com.example.clamhustel.core.designsystem.glass.SectionHeader
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(
    onBack: () -> Unit = {},
    viewModel: ProgressViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(uiState) {
        if (uiState !is ProgressUiState.Loading) isRefreshing = false
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.progress)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = glassTopAppBarColors()
            )
        }
    ) { scaffoldPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                viewModel.loadProgress()
            },
            modifier = Modifier.padding(scaffoldPadding)
        ) {
            when (val state = uiState) {
                is ProgressUiState.Loading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is ProgressUiState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(GlassSpacing.ScreenHorizontal),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(GlassSpacing.ItemGap))
                        PrimaryButton(
                            text = stringResource(R.string.retry),
                            onClick = viewModel::loadProgress
                        )
                    }
                }
                is ProgressUiState.Success -> {
                    val data = state.data
                    val studyRows = data.weeklyStudyMinutes.sortedByDescending { it.totalMin }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = GlassSpacing.ScreenHorizontal),
                        contentPadding = dockContentPadding(),
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                    ) {
                        item {
                            val xpProgress = if (data.xpForNext > 0) {
                                data.xpIntoLevel.toFloat() / data.xpForNext.toFloat()
                            } else 0f
                            FocalCard {
                                Text(
                                    stringResource(R.string.progress_level_xp_format, data.level, data.xp),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Glass.colors.textPrimary
                                )
                                Spacer(Modifier.height(GlassSpacing.Space8))
                                ProgressBar(progress = xpProgress)
                                Spacer(Modifier.height(GlassSpacing.Space4))
                                Text(
                                    stringResource(R.string.progress_level_progress_format, data.xpIntoLevel, data.xpForNext),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Glass.colors.textSecondary
                                )
                            }
                        }

                        item {
                            SectionHeader(stringResource(R.string.progress_study_chart_title, studyRows.sumOf { it.totalMin }))
                            Text(
                                stringResource(R.string.progress_study_chart_range),
                                style = MaterialTheme.typography.bodySmall,
                                color = Glass.colors.textSecondary
                            )
                            if (studyRows.isEmpty() || studyRows.all { it.totalMin <= 0 }) {
                                Text(
                                    stringResource(R.string.progress_study_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary
                                )
                            } else {
                                val maxMinutes = studyRows.maxOf { it.totalMin }.coerceAtLeast(1)
                                studyRows.forEachIndexed { index, row ->
                                    val label = row._id?.let(state.subjectNames::get)
                                        ?: stringResource(R.string.progress_unassigned_subject)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                                    ) {
                                        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                        Text(
                                            stringResource(R.string.progress_minutes_format, row.totalMin),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Glass.colors.textSecondary
                                        )
                                    }
                                    ProgressBar(row.totalMin.toFloat() / maxMinutes)
                                    if (index < studyRows.lastIndex) {
                                        HorizontalDivider(color = Glass.colors.borderSubtle)
                                    }
                                }
                            }
                        }

                        item {
                            SectionHeader(stringResource(R.string.progress_focus_title))
                            if (data.focusMinutes > 0) {
                                Text(
                                    stringResource(R.string.progress_focus_value, data.focusMinutes),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            } else {
                                Text(
                                    stringResource(R.string.progress_focus_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary
                                )
                            }
                        }

                        item {
                            SectionHeader(stringResource(R.string.progress_quiz_title))
                            Text(
                                if (data.quizAverage > 0) {
                                    stringResource(R.string.progress_quiz_value, data.quizAverage)
                                } else {
                                    stringResource(R.string.progress_quiz_empty)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (data.quizAverage > 0) Glass.colors.textPrimary else Glass.colors.textSecondary
                            )
                        }

                        item {
                            SectionHeader(stringResource(R.string.progress_mood_title))
                            Text(
                                if (data.moodAverage > 0.0) {
                                    stringResource(R.string.progress_mood_value, data.moodAverage)
                                } else {
                                    stringResource(R.string.progress_mood_empty)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (data.moodAverage > 0.0) Glass.colors.textPrimary else Glass.colors.textSecondary
                            )
                        }

                        item { SectionHeader(stringResource(R.string.progress_streaks_title)) }
                        if (data.streaks.isEmpty()) {
                            item {
                                Text(
                                    stringResource(R.string.progress_streaks_empty),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary
                                )
                            }
                        } else {
                            items(data.streaks) { streak ->
                                Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            streak.activity.replaceFirstChar { it.uppercase() },
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            stringResource(R.string.progress_current_streak_format, streak.currentStreak),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Glass.colors.accentMuted
                                        )
                                    }
                                    Text(
                                        stringResource(R.string.progress_best_streak_format, streak.longestStreak),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Glass.colors.textSecondary
                                    )
                                    HorizontalDivider(color = Glass.colors.borderSubtle)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
