package com.example.clamhustel.feature.study.ui.quizzes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizzesScreen(
    onStartQuiz: () -> Unit,
    viewModel: QuizzesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("AI Quizzes & History") })
        },
        snackbarHost = {}
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Generate New Quiz", style = MaterialTheme.typography.titleMedium)

                    // Subject selector
                    Text("Subject", style = MaterialTheme.typography.bodyMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(uiState.subjects, key = { it.localId }) { subject ->
                            val subId = subject.remoteId ?: subject.localId.toString()
                            FilterChip(
                                selected = uiState.selectedSubjectId == subId,
                                onClick = { viewModel.onSubjectSelected(subId) },
                                label = { Text(subject.name) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = uiState.topic,
                        onValueChange = viewModel::onTopicChange,
                        label = { Text("Topic / Chapter") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Difficulty: ${uiState.difficulty}/5", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = uiState.difficulty.toFloat(),
                        onValueChange = { viewModel.onDifficultyChange(it.toInt()) },
                        valueRange = 1f..5f,
                        steps = 3
                    )

                    Button(
                        onClick = { viewModel.generateQuiz(onStartQuiz) },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !uiState.isGenerating && uiState.topic.isNotBlank() && uiState.selectedSubjectId.isNotBlank()
                    ) {
                        if (uiState.isGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Generate & Start Quiz")
                        }
                    }
                }
            }

            // History / Results overview
            Text("Quiz History & Statistics", style = MaterialTheme.typography.titleMedium)
            val results = uiState.quizResults
            if (results == null || results.attempts.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("No quiz attempts yet.", style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Column {
                    Text("Average Score: ${results.averageScore}%", style = MaterialTheme.typography.bodyLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(results.attempts, key = { it._id }) { attempt ->
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Score: ${attempt.score}%", style = MaterialTheme.typography.titleSmall)
                                        Text("Questions: ${attempt.totalQuestions}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(attempt._id.takeLast(6), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
