package com.example.clamhustel.feature.wellness.ui.stress

import com.example.clamhustel.ui.theme.GlassSpacing
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.core.designsystem.glass.pressable
import com.example.clamhustel.core.designsystem.state.StateContainer
import com.example.clamhustel.ui.theme.Glass
import kotlinx.coroutines.flow.collectLatest

@Composable
fun StressScreen(
    viewModel: StressViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is StressEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
                is StressEvent.AssessmentComplete -> {}
            }
        }
    }

    StateContainer(
        state = uiState,
        onRetry = viewModel::reset
    ) { content ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(GlassSpacing.ScreenHorizontal),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (content.isSubmitting) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
                Text("Analyzing assessment…")
            } else if (content.result != null) {
                Text("Assessment Complete", style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
                Text("Your Stress Score: ${content.result!!.score}", style = MaterialTheme.typography.headlineLarge)
                Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                Text("Band: ${content.result!!.band.uppercase()}", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(GlassSpacing.Space32))
                Button(onClick = viewModel::reset) {
                    Text("Retake Assessment")
                }
            } else {
                QuestionPage(content, viewModel::answerQuestion, viewModel::previousQuestion)
            }
        }
    }
}

// Dots show frequency only: mood faces would bias the reverse-scored questions.
private val stressOptions = listOf("Never", "Almost Never", "Sometimes", "Fairly Often", "Very Often")

@Composable
private fun QuestionPage(content: StressUiContent, onAnswer: (Int) -> Unit, onPrevious: () -> Unit) {
    val total = content.questions.size
    val current = content.currentQuestionIndex
    val haptics = LocalHapticFeedback.current
    val progress by animateFloatAsState((current + 1f) / total, tween(400), label = "stressProgress")

    Box(contentAlignment = Alignment.Center) {
        CircularProgressIndicator(
            progress = progress,
            modifier = Modifier.size(96.dp),
            color = Glass.colors.accent,
            trackColor = Glass.colors.accent.copy(alpha = 0.18f),
            strokeWidth = 8.dp
        )
        Text("${current + 1}/$total", style = MaterialTheme.typography.titleLarge, color = Glass.colors.textPrimary)
    }
    Spacer(Modifier.height(GlassSpacing.SectionGap))

    AnimatedContent(
        targetState = current,
        transitionSpec = {
            val direction = if (targetState > initialState) 1 else -1
            (slideInHorizontally { it * direction } + fadeIn()) togetherWith
                (slideOutHorizontally { -it * direction } + fadeOut())
        },
        label = "stressQuestion"
    ) { index ->
        Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
            FocalCard {
                Text(
                    text = content.questions[index],
                    style = MaterialTheme.typography.titleLarge,
                    color = Glass.colors.textPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Spacer(Modifier.height(GlassSpacing.Space4))
            stressOptions.forEachIndexed { optionIndex, option ->
                val selected = content.answers[index] == optionIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = GlassSpacing.RowMinHeight)
                        // The card sliding out must not answer the next question.
                        .pressable {
                            if (index == current) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAnswer(optionIndex)
                            }
                        }
                        .glassSurface(if (selected) GlassLevel.Focal else GlassLevel.Quiet)
                        .semantics { this.selected = selected }
                        .padding(horizontal = GlassSpacing.CardPadding, vertical = GlassSpacing.ItemGap),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(option, style = MaterialTheme.typography.titleMedium, color = Glass.colors.textPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(stressOptions.size) { dot ->
                            Box(
                                Modifier
                                    .size(8.dp)
                                    .background(
                                        Glass.colors.accent.copy(alpha = if (dot <= optionIndex) 1f else 0.2f),
                                        CircleShape
                                    )
                            )
                        }
                    }
                }
            }
        }
    }

    if (current > 0) {
        TextButton(onClick = onPrevious) { Text("Previous question") }
    }
}
