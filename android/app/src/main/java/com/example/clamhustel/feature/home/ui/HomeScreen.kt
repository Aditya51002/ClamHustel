package com.example.clamhustel.feature.home.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@Composable
fun HomeScreen(
    onNavigateToProgress: () -> Unit = {},
    onNavigateToChallenges: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val overviewState by viewModel.overviewState.collectAsState()
    val dailyGoalState by viewModel.dailyGoalState.collectAsState()
    val scheduleTasksState by viewModel.scheduleTasksState.collectAsState()
    val wellnessState by viewModel.wellnessState.collectAsState()
    val focusStatsState by viewModel.focusStatsState.collectAsState()
    val celebratedLevel by viewModel.celebratedLevel.collectAsState()

    if (celebratedLevel != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissCelebration() },
            title = { Text("🎉 Level Up!") },
            text = { Text("Congratulations! You've reached Level $celebratedLevel! Keep up the amazing work.") },
            confirmButton = {
                Button(onClick = { viewModel.dismissCelebration() }) {
                    Text("Awesome")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Quick Navigation Row for Progress & Challenges
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onNavigateToProgress,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer)
                ) {
                    Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Progress")
                }
                Button(
                    onClick = onNavigateToChallenges,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Challenges")
                }
            }
        }

        // Section 1: Greeting / Streak banner
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Welcome Back!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    when (val state = overviewState) {
                        is SectionState.Loading -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is SectionState.Error -> {
                            ErrorRow(message = state.message, onRetry = { viewModel.loadOverview() })
                        }
                        is SectionState.Success -> {
                            val overview = state.data
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Level ${overview.level} (${overview.xp} XP)", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                    Text("XP to next: ${overview.xpIntoLevel}/${overview.xpForNext}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                val studyStreak = overview.streaks.find { it.activity == "study" }?.currentStreak ?: 0
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Row(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onTertiaryContainer)
                                        Spacer(Modifier.width(4.dp))
                                        Text("$studyStreak Day Streak", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Daily goals progress
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Daily Study Goal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    when (val state = dailyGoalState) {
                        is SectionState.Loading -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is SectionState.Error -> {
                            ErrorRow(message = state.message, onRetry = { viewModel.loadDailyGoal() })
                        }
                        is SectionState.Success -> {
                            val goal = state.data
                            val progress = if (goal.targetMin > 0) (goal.achievedMin.toFloat() / goal.targetMin).coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth().height(8.dp))
                            Spacer(Modifier.height(4.dp))
                            Text("${goal.achievedMin} min achieved of ${goal.targetMin} min target", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Section 3: Today's schedule / tasks
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Today's Schedule & Tasks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    when (val state = scheduleTasksState) {
                        is SectionState.Loading -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is SectionState.Error -> {
                            ErrorRow(message = state.message, onRetry = { viewModel.loadScheduleTasks() })
                        }
                        is SectionState.Success -> {
                            val data = state.data
                            if (data.schedules.isEmpty() && data.tasks.isEmpty()) {
                                Text("No study sessions or tasks scheduled for today.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                if (data.schedules.isNotEmpty()) {
                                    Text("Sessions:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    data.schedules.take(3).forEach { session ->
                                        Text("• ${session.title} (${session.startTime} - ${session.endTime})", style = MaterialTheme.typography.bodyMedium)
                                    }
                                    Spacer(Modifier.height(4.dp))
                                }
                                if (data.tasks.isNotEmpty()) {
                                    Text("Tasks:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    data.tasks.take(3).forEach { task ->
                                        Text("• ${task.title} (${task.priority} priority)", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 4: Quick wellness check-in / mood prompt
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Wellness & Mood", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    when (val state = wellnessState) {
                        is SectionState.Loading -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is SectionState.Error -> {
                            ErrorRow(message = state.message, onRetry = { viewModel.loadWellness() })
                        }
                        is SectionState.Success -> {
                            val summary = state.data
                            Text("7-day Avg Mood Score: ${summary.avg} / 5.0", style = MaterialTheme.typography.bodyMedium)
                            if (summary.topTags.isNotEmpty()) {
                                Text("Top Tags: ${summary.topTags.joinToString(", ")}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Section 5: Recent study stats / focus
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Recent Focus Stats", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    when (val state = focusStatsState) {
                        is SectionState.Loading -> {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        is SectionState.Error -> {
                            ErrorRow(message = state.message, onRetry = { viewModel.loadFocusStats() })
                        }
                        is SectionState.Success -> {
                            val stats = state.data
                            Text("Total Focus Time (7d): ${stats.totalMinutes} minutes", style = MaterialTheme.typography.bodyMedium)
                            Text("Completion Rate: ${stats.completionRate}% (${stats.totalSessions} sessions)", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ErrorRow(message: String, onRetry: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        OutlinedButton(onClick = onRetry) {
            Text("Retry")
        }
    }
}
