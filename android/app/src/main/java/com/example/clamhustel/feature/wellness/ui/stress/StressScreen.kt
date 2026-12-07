package com.example.clamhustel.feature.wellness.ui.stress

import com.example.clamhustel.ui.theme.GlassSpacing
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.core.designsystem.state.StateContainer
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
                val progress = (content.currentQuestionIndex) / content.questions.size.toFloat()
                LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
                Text(
                    text = "Question ${content.currentQuestionIndex + 1} of ${content.questions.size}",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(GlassSpacing.Space32))

                Text(
                    text = content.questions[content.currentQuestionIndex],
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(GlassSpacing.Space32))

                val options = listOf("Never", "Almost Never", "Sometimes", "Fairly Often", "Very Often")
                options.forEachIndexed { index, option ->
                    Button(
                        onClick = { viewModel.answerQuestion(index) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = GlassSpacing.Space4)
                    ) {
                        Text(option)
                    }
                }
            }
        }
    }
}
