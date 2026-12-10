package com.example.clamhustel.feature.study.ui.quizzes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ProgressBar
import com.example.clamhustel.core.designsystem.glass.SecondaryButton
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuizPlayerScreen(
    onFinished: () -> Unit,
    viewModel: QuizzesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val quiz = uiState.currentQuiz

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Quiz: ${quiz?.topic ?: "Session"}") },
                colors = glassTopAppBarColors()
            )
        },
        snackbarHost = {}
    ) { padding ->
        if (quiz == null || quiz.questions.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("No active quiz.", style = MaterialTheme.typography.bodyLarge, color = Glass.colors.textSecondary)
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
                    .navigationBarsPadding()
                    .padding(GlassSpacing.ScreenHorizontal)
            ) {
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            buildAnnotatedString {
                                append("Question ")
                                withStyle(SpanStyle(color = Glass.colors.accentAlt, fontSize = 28.sp, fontWeight = FontWeight.Bold)) {
                                    append("${qIndex + 1}")
                                }
                                append(" of $total")
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Glass.colors.textSecondary
                        )
                        Text(
                            "${uiState.selectedAnswers.size} answered",
                            style = MaterialTheme.typography.bodySmall,
                            color = Glass.colors.textSecondary
                        )
                    }
                    ProgressBar(
                        progress = (qIndex + 1).toFloat() / total,
                        modifier = Modifier.fillMaxWidth()
                    )

                    FocalCard {
                        Text(
                            question.text,
                            style = MaterialTheme.typography.titleLarge,
                            color = Glass.colors.textPrimary
                        )
                    }

                    question.options.forEachIndexed { optIdx, option ->
                        val selected = selectedOption == optIdx
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = GlassSpacing.RowMinHeight)
                                .glassSurface(
                                    level = if (selected) GlassLevel.Focal else GlassLevel.Quiet,
                                    shape = GlassShapes.Card
                                )
                                .border(
                                    2.dp,
                                    if (selected) Glass.colors.accent else Color.Transparent,
                                    GlassShapes.Card
                                )
                                .selectable(
                                    selected = selected,
                                    role = Role.RadioButton,
                                    onClick = { viewModel.selectAnswer(qIndex, optIdx) }
                                )
                                .padding(horizontal = GlassSpacing.CardPadding, vertical = GlassSpacing.ItemGap),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(
                                        if (selected) Glass.colors.accent else Glass.colors.accent.copy(alpha = 0.18f),
                                        CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${'A' + optIdx}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) Glass.colors.onAccent else Glass.colors.textPrimary
                                )
                            }
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Glass.colors.textPrimary
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = GlassSpacing.ItemGap),
                    horizontalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                ) {
                    if (qIndex > 0) {
                        SecondaryButton(
                            text = "Previous",
                            onClick = viewModel::previousQuestion,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (qIndex < total - 1) {
                        PrimaryButton(
                            text = "Next",
                            onClick = viewModel::nextQuestion,
                            enabled = selectedOption != null,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        PrimaryButton(
                            text = if (uiState.isGenerating) "Submitting..." else "Submit quiz",
                            onClick = { viewModel.submitQuiz(onFinished) },
                            enabled = selectedOption != null && !uiState.isGenerating,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
