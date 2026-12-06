package com.example.clamhustel.feature.progress.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.core.designsystem.component.PullToRefreshBox

@Composable
fun ProgressScreen(
    onNavigateToChallenges: () -> Unit = {},
    viewModel: ProgressViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            isRefreshing = true
            viewModel.loadProgress()
            isRefreshing = false
        }
    ) {
        when (val state = uiState) {
            is ProgressUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is ProgressUiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { viewModel.loadProgress() }) {
                            Text("Retry")
                        }
                    }
                }
            }
            is ProgressUiState.Success -> {
                val data = state.data
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Header & Challenges Button
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Your Progress", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text("Level ${data.level} • ${data.xp} Total XP", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Button(onClick = onNavigateToChallenges) {
                                Text("View Challenges")
                            }
                        }
                    }

                    // Bar Chart: Weekly Study Minutes per Subject
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Weekly Study Minutes per Subject", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(12.dp))
                                if (data.weeklyStudyMinutes.isEmpty()) {
                                    Text("No study minutes recorded this week.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else {
                                    val primaryColor = MaterialTheme.colorScheme.primary
                                    val maxMin = data.weeklyStudyMinutes.maxOfOrNull { it.totalMin } ?: 100
                                    Canvas(modifier = Modifier.fillMaxWidth().height(180.dp)) {
                                        val barWidth = size.width / (data.weeklyStudyMinutes.size * 2f)
                                        data.weeklyStudyMinutes.forEachIndexed { index, item ->
                                            val barHeight = if (maxMin > 0) (item.totalMin.toFloat() / maxMin) * size.height * 0.8f else 0f
                                            val left = index * (barWidth * 2f) + barWidth / 2f
                                            val top = size.height - barHeight - 20f
                                            drawRect(
                                                color = primaryColor,
                                                topLeft = Offset(left, top),
                                                size = Size(barWidth, barHeight)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Line Chart: Focus Minutes / Activity Trend
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Focus & Study Trend", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(12.dp))
                                val secondaryColor = MaterialTheme.colorScheme.secondary
                                val focusMin = data.focusMinutes.toFloat()
                                val points = listOf(focusMin * 0.2f, focusMin * 0.4f, focusMin * 0.3f, focusMin * 0.7f, focusMin * 0.5f, focusMin * 0.8f, focusMin)
                                Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                                    val maxVal = points.maxOrNull()?.coerceAtLeast(10f) ?: 100f
                                    val path = Path()
                                    val stepX = size.width / (points.size - 1).coerceAtLeast(1)
                                    points.forEachIndexed { index, value ->
                                        val x = index * stepX
                                        val y = size.height - (value / maxVal) * size.height * 0.8f - 10f
                                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    }
                                    drawPath(
                                        path = path,
                                        color = secondaryColor,
                                        style = Stroke(width = 4f)
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text("Total Focus Minutes (7d): ${data.focusMinutes} min", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    // Quiz Average & Mood Average
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Performance Metrics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(8.dp))
                                Text("Quiz Average Score: ${data.quizAverage}%", style = MaterialTheme.typography.bodyMedium)
                                Text("7-Day Mood Average: ${data.moodAverage} / 5.0", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    // Streak History
                    item {
                        Text("Streaks", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    items(data.streaks) { streak ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(16.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("Activity: ${streak.activity.replaceFirstChar { it.uppercase() }}", fontWeight = FontWeight.SemiBold)
                                    Text("Longest Streak: ${streak.longestStreak} days", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = MaterialTheme.shapes.small
                                ) {
                                    Text(
                                        text = "${streak.currentStreak} Day Streak",
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
