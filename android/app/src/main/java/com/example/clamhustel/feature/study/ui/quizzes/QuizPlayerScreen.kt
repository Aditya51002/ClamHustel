package com.example.clamhustel.feature.study.ui.quizzes

import com.example.clamhustel.ui.theme.GlassSpacing
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizPlayerScreen(
    onFinished: () -> Unit,
    viewModel: QuizzesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val quiz = uiState.currentQuiz

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Quiz: ${quiz?.topic ?: "Session"}") }
            )
        },
        snackbarHost = {}
    ) { padding ->
        if (quiz == null || quiz.questions.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No active quiz.", style = MaterialTheme.typography.bodyLarge)
            }
        } else {
            val qIndex = uiState.currentQuestionIndex
            val question = quiz.questions[qIndex]
            val total = quiz.questions.size
            val selectedOption = uiState.selectedAnswers[qIndex]

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(GlassSpacing.SectionGap),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.ScreenHorizontal)) {
                    // Progress bar
                    LinearProgressIndicator(
                        progress = { (qIndex + 1).toFloat() / total },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Question ${qIndex + 1} of $total", style = MaterialTheme.typography.bodyMedium)

                    Text(question.text, style = MaterialTheme.typography.titleLarge)

                    question.options.forEachIndexed { optIdx, option ->
                        Card(
                            onClick = { viewModel.selectAnswer(qIndex, optIdx) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selectedOption == optIdx) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Text(
                                text = "${('A' + optIdx)}. $option",
                                modifier = Modifier.padding(GlassSpacing.ScreenHorizontal),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (qIndex > 0) {
                        OutlinedButton(onClick = viewModel::previousQuestion) {
                            Text("Previous")
                        }
                    } else {
                        Spacer(modifier = Modifier.width(GlassSpacing.Space1))
                    }

                    if (qIndex < total - 1) {
                        Button(
                            onClick = viewModel::nextQuestion,
                            enabled = selectedOption != null
                        ) {
                            Text("Next")
                        }
                    } else {
                        Button(
                            onClick = { viewModel.submitQuiz(onFinished) },
                            enabled = selectedOption != null && !uiState.isGenerating
                        ) {
                            if (uiState.isGenerating) {
                                CircularProgressIndicator(modifier = Modifier.size(GlassSpacing.Space20), strokeWidth = GlassSpacing.Space2)
                            } else {
                                Text("Submit Quiz")
                            }
                        }
                    }
                }
            }
        }
    }
}
