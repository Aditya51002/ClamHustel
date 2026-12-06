package com.example.clamhustel.feature.study.ui.quizzes

import com.example.clamhustel.ui.theme.GlassSpacing
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizResultScreen(
    onDone: () -> Unit,
    viewModel: QuizzesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val result = uiState.lastAttemptResult

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Quiz Results") })
        },
        snackbarHost = {}
    ) { padding ->
        if (result == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No result available.", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(GlassSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.ScreenHorizontal)
            ) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(GlassSpacing.SectionGap),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                    ) {
                        Text("Score: ${result.score}%", style = MaterialTheme.typography.headlineMedium)
                        Text("Correct Answers: ${result.correctCount} / ${result.total}", style = MaterialTheme.typography.bodyLarge)
                    }
                }

                Text("Review Explanations", style = MaterialTheme.typography.titleMedium)

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = dockContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                ) {
                    itemsIndexed(result.questionsWithExplanations) { index, q ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(GlassSpacing.ScreenHorizontal),
                                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                            ) {
                                Text("Q${index + 1}: ${q.text}", style = MaterialTheme.typography.titleSmall)
                                Text("Correct Option: ${('A' + q.correctIndex)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                                Text("Explanation: ${q.explanation}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                Button(
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Done")
                }
            }
        }
    }
}
