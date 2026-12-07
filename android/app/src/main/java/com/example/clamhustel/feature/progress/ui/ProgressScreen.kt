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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.component.PullToRefreshBox
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.SectionHeader
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.feature.progress.ui.components.ChallengeProgressCard
import com.example.clamhustel.feature.progress.ui.components.FocusStatsCard
import com.example.clamhustel.feature.progress.ui.components.LevelUnlocksCard
import com.example.clamhustel.feature.progress.ui.components.ProgressEmptyState
import com.example.clamhustel.feature.progress.ui.components.ProgressMetricCard
import com.example.clamhustel.feature.progress.ui.components.QuizPerformanceCard
import com.example.clamhustel.feature.progress.ui.components.StreakCardRow
import com.example.clamhustel.feature.progress.ui.components.SubjectProgressCard
import com.example.clamhustel.feature.progress.ui.components.WeeklyStudyChart
import com.example.clamhustel.feature.progress.ui.components.WellnessSnapshotCard
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressScreen(
    onBack: () -> Unit = {},
    onNavigateToFocus: () -> Unit = {},
    onNavigateToPlanner: () -> Unit = {},
    onNavigateToQuizzes: () -> Unit = {},
    viewModel: ProgressViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(uiState) {
        if (uiState !is ProgressUiState.Loading) isRefreshing = false
    }

    ProgressDashboardContent(
        uiState = uiState,
        isRefreshing = isRefreshing,
        onRefresh = {
            isRefreshing = true
            viewModel.loadProgress()
        },
        onSelectDays = viewModel::setPeriodDays,
        onBack = onBack,
        onNavigateToFocus = onNavigateToFocus,
        onNavigateToPlanner = onNavigateToPlanner,
        onNavigateToQuizzes = onNavigateToQuizzes
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProgressDashboardContent(
    uiState: ProgressUiState,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onSelectDays: (Int) -> Unit,
    onBack: () -> Unit,
    onNavigateToFocus: () -> Unit = {},
    onNavigateToPlanner: () -> Unit = {},
    onNavigateToQuizzes: () -> Unit = {}
) {
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.progress)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = glassTopAppBarColors()
            )
        }
    ) { scaffoldPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.padding(scaffoldPadding)
        ) {
            when (uiState) {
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
                        Text(uiState.message, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(GlassSpacing.ItemGap))
                        PrimaryButton(
                            text = stringResource(R.string.retry),
                            onClick = onRefresh
                        )
                    }
                }
                is ProgressUiState.Success -> {
                    val dashboard = uiState.dashboard
                    val overview = dashboard.overview
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = GlassSpacing.ScreenHorizontal)
                            .testTag("progress_dashboard_list"),
                        contentPadding = dockContentPadding(),
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                    ) {
                        if (dashboard.partialWarnings.isNotEmpty()) {
                            item(key = "partial-warnings") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .glassSurface(GlassLevel.Raised, GlassShapes.Card)
                                        .padding(GlassSpacing.CardPadding)
                                        .testTag("progress_partial_warning")
                                ) {
                                    Text(
                                        text = dashboard.partialWarnings.joinToString(" "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Glass.colors.textSecondary
                                    )
                                }
                            }
                        }

                        // A. Level & XP Overview
                        item(key = "level-card") {
                            ProgressMetricCard(overview = overview)
                        }

                        if (!dashboard.hasAnyActivity) {
                            item(key = "first-week-empty") {
                                ProgressEmptyState(
                                    onStartFocus = onNavigateToFocus,
                                    onPlanStudy = onNavigateToPlanner,
                                    onAttemptQuiz = onNavigateToQuizzes
                                )
                            }
                        } else {
                            // B. Weekly / 30d Study Summary & Chart
                            item(key = "weekly-study-chart") {
                                WeeklyStudyChart(
                                    selectedDays = dashboard.selectedDays,
                                    summary = dashboard.studySummary,
                                    dailyBars = dashboard.dailyBars,
                                    onSelectDays = onSelectDays
                                )
                            }

                            // C. Subject Performance
                            item(key = "subject-breakdown") {
                                SubjectProgressCard(breakdowns = dashboard.subjectBreakdowns)
                            }

                            // D. Focus Statistics (from /api/v1/focus/stats)
                            item(key = "focus-stats") {
                                FocusStatsCard(
                                    focusStats = dashboard.focusStats,
                                    selectedDays = dashboard.selectedDays
                                )
                            }

                            // E. Quiz Performance
                            item(key = "quiz-performance") {
                                QuizPerformanceCard(
                                    overview = overview,
                                    onAttemptQuiz = onNavigateToQuizzes
                                )
                            }

                            // F. Wellness Snapshot
                            item(key = "wellness-snapshot") {
                                WellnessSnapshotCard(
                                    overview = overview,
                                    selectedDays = dashboard.selectedDays
                                )
                            }
                        }

                        // G. Streaks (rendered only if non-empty)
                        val hasStreaks = overview.streaks.any { it.currentStreak > 0 || it.longestStreak > 0 }
                        if (hasStreaks) {
                            item(key = "streaks") {
                                StreakCardRow(streaks = overview.streaks)
                            }
                        }

                        // H. Active Challenges
                        if (overview.activeChallenges.isNotEmpty()) {
                            item(key = "challenges-header") {
                                SectionHeader(title = stringResource(R.string.challenges))
                            }
                            items(
                                overview.activeChallenges,
                                key = { "${it.challengeId}-${it.periodStart}" }
                            ) { challenge ->
                                ChallengeProgressCard(challenge = challenge)
                            }
                        }

                        // I. Level-Based Feature Unlocks
                        item(key = "level-unlocks") {
                            LevelUnlocksCard(currentLevel = overview.level)
                        }
                    }
                }
            }
        }
    }
}
