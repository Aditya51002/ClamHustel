package com.example.clamhustel.feature.wellness.ui.insights

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.core.designsystem.component.PullToRefreshBox
import com.example.clamhustel.core.designsystem.state.StateContainer

@Composable
fun InsightsScreen(
    onNavigateToAction: (String) -> Unit,
    viewModel: InsightsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }

    StateContainer(
        state = uiState,
        onRetry = { viewModel.loadInsights() },
        isList = false
    ) { insights ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                viewModel.loadInsights()
                isRefreshing = false
            },
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text("Weekly Insights", style = MaterialTheme.typography.headlineMedium)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Text(
                        text = insights.summary,
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }

                Text("Observed Patterns", style = MaterialTheme.typography.titleLarge)
                insights.patterns.forEach { pattern ->
                    Text("• $pattern", style = MaterialTheme.typography.bodyMedium)
                }

                Text("Recommendations", style = MaterialTheme.typography.titleLarge)
                insights.recommendations.forEach { rec ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(rec.text, style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { onNavigateToAction(rec.type) }) {
                                Text("Try This")
                            }
                        }
                    }
                }
            }
        }
    }
}
