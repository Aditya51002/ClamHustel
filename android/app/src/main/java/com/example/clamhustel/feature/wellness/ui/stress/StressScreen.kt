package com.example.clamhustel.feature.wellness.ui.stress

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
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (content.isSubmitting) {
                CircularProgressIndicator()
                Spacer(modifier = Modifier.height(16.dp))
                Text("Analyzing assessment…")
            } else if (content.result != null) {
                Text("Assessment Complete", style = MaterialTheme.typography.headlineMedium)
                Spacer(modifier = Modifier.height(16.dp))
                Text("Your Stress Score: ${content.result!!.score}", style = MaterialTheme.typography.headlineLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Band: ${content.result!!.band.uppercase()}", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(32.dp))
                Button(onClick = viewModel::reset) {
                    Text("Retake Assessment")
                }
            } else {
                val progress = (content.currentQuestionIndex) / content.questions.size.toFloat()
                LinearProgressIndicator(progress = progress, modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Question ${content.currentQuestionIndex + 1} of ${content.questions.size}",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = content.questions[content.currentQuestionIndex],
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(32.dp))

                val options = listOf("Never", "Almost Never", "Sometimes", "Fairly Often", "Very Often")
                options.forEachIndexed { index, option ->
                    Button(
                        onClick = { viewModel.answerQuestion(index) },
                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    ) {
                        Text(option)
                    }
                }
            }
        }
    }
}
