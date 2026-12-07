package com.example.clamhustel.feature.study.ui.quizzes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizResultScreen(
    onDone: () -> Unit,
    viewModel: QuizzesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val result = uiState.lastAttemptResult

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Quiz results") },
                colors = glassTopAppBarColors()
            )
        },
        snackbarHost = {}
    ) { padding ->
        if (result == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No result available.", style = MaterialTheme.typography.bodyLarge, color = Glass.colors.textSecondary)
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(GlassSpacing.ScreenHorizontal),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
            ) {
                FocalCard {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                    ) {
                        if (result.attemptId == "offline_pending") {
                            Text(
                                "Saved Offline",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Glass.colors.textPrimary
                            )
                            Text(
                                "${result.total} answers queued — will be graded & synced when connected.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Glass.colors.textSecondary
                            )
                        } else {
                            Text(
                                "Score: ${result.score}%",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Glass.colors.textPrimary
                            )
                            Text(
                                "Correct answers: ${result.correctCount} / ${result.total}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = Glass.colors.textSecondary
                            )
                        }
                    }
                }

                Text(
                    "Review explanations",
                    style = MaterialTheme.typography.titleMedium,
                    color = Glass.colors.textPrimary
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = dockContentPadding(),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                ) {
                    itemsIndexed(result.questionsWithExplanations) { index, q ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glassSurface(GlassLevel.Quiet, GlassShapes.Card)
                                .padding(GlassSpacing.CardPadding),
                            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                        ) {
                            Text(
                                "Q${index + 1}: ${q.text}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Glass.colors.textPrimary
                            )
                            Text(
                                "Correct option: ${('A' + q.correctIndex)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Glass.colors.accentAlt
                            )
                            Text(
                                "Explanation: ${q.explanation}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Glass.colors.textSecondary
                            )
                        }
                    }
                }

                PrimaryButton(
                    text = "Done",
                    onClick = onDone
                )
            }
        }
    }
}
