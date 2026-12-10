package com.example.clamhustel.feature.wellness.ui.insights

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.component.PullToRefreshBox
import com.example.clamhustel.core.designsystem.glass.FeatureRow
import com.example.clamhustel.core.designsystem.glass.FocalCard
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.state.StateContainer
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassSpacing

@Composable
fun InsightsScreen(
    onNavigateToAction: (String) -> Unit,
    viewModel: InsightsViewModel = androidx.hilt.navigation.compose.hiltViewModel()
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
                    .verticalScroll(rememberScrollState())
                    .padding(dockContentPadding(includeTopBar = false))
                    .padding(GlassSpacing.ScreenHorizontal)
            ) {
                Text(
                    stringResource(R.string.insights_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Glass.colors.textPrimary
                )
                Spacer(Modifier.height(GlassSpacing.ItemGap))

                FocalCard {
                    Text(
                        stringResource(R.string.insights_summary_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = Glass.colors.textSecondary
                    )
                    Spacer(Modifier.height(GlassSpacing.Space8))
                    Text(
                        insights.summary,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Glass.colors.textPrimary
                    )
                }

                Spacer(Modifier.height(GlassSpacing.SectionGap))
                Text(
                    stringResource(R.string.insights_patterns_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = Glass.colors.textPrimary
                )
                Spacer(Modifier.height(GlassSpacing.Space4))
                insights.patterns.forEach { pattern ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = GlassSpacing.Space8),
                        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                    ) {
                        Icon(
                            Icons.Default.Info,
                            contentDescription = null,
                            tint = Glass.colors.accentMuted
                        )
                        Text(
                            pattern,
                            modifier = Modifier.weight(1f),
                            color = Glass.colors.textPrimary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    HorizontalDivider(color = Glass.colors.borderSubtle)
                }

                Spacer(Modifier.height(GlassSpacing.SectionGap))
                Text(
                    stringResource(R.string.insights_recommendations_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = Glass.colors.textPrimary
                )
                Spacer(Modifier.height(GlassSpacing.Space4))
                insights.recommendations.forEach { recommendation ->
                    FeatureRow(
                        title = recommendation.text,
                        subtitle = stringResource(R.string.insights_recommendation_action),
                        icon = Icons.Default.Star,
                        onClick = { onNavigateToAction(recommendation.type) }
                    )
                }
            }
        }
    }
}
