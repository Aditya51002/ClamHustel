package com.example.clamhustel.feature.progress.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.component.PullToRefreshBox
import com.example.clamhustel.core.designsystem.glass.EmptyState
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.ProgressBar
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChallengesScreen(
    onBack: () -> Unit = {},
    viewModel: ChallengesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(uiState) {
        if (uiState !is ChallengesUiState.Loading) isRefreshing = false
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.challenges)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                colors = glassTopAppBarColors()
            )
        }
    ) { scaffoldPadding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                viewModel.loadChallenges()
            },
            modifier = Modifier.padding(scaffoldPadding)
        ) {
            when (val state = uiState) {
                is ChallengesUiState.Loading -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is ChallengesUiState.Error -> {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(GlassSpacing.ScreenHorizontal),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(state.message, color = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.height(GlassSpacing.ItemGap))
                        PrimaryButton(
                            text = stringResource(R.string.retry),
                            onClick = viewModel::loadChallenges
                        )
                    }
                }
                is ChallengesUiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(horizontal = GlassSpacing.ScreenHorizontal),
                        contentPadding = dockContentPadding(),
                        verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
                    ) {
                        item {
                            val completedCount = state.challenges.count { it.completedAt != null }
                            val activeCount = state.challenges.size - completedCount
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.challenges_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Glass.colors.textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (state.challenges.isNotEmpty()) {
                                    Text(
                                        text = "$activeCount active · $completedCount done",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Glass.colors.accentAlt
                                    )
                                }
                            }
                        }
                        if (state.challenges.isEmpty()) {
                            item {
                                EmptyState(
                                    title = stringResource(R.string.challenges),
                                    message = stringResource(R.string.challenges_empty)
                                )
                            }
                        } else {
                            items(state.challenges, key = { it.id }) { challenge ->
                                Column(verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                challenge.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                challenge.period,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Glass.colors.textSecondary
                                            )
                                        }
                                        val isCompleted = challenge.completedAt != null
                                        RewardBadge(
                                            text = if (isCompleted) {
                                                stringResource(R.string.challenge_completed)
                                            } else {
                                                stringResource(R.string.challenge_reward_format, challenge.xpReward)
                                            },
                                            isCompleted = isCompleted
                                        )
                                    }
                                    val progress = if (challenge.target > 0) {
                                        challenge.progress.toFloat() / challenge.target
                                    } else {
                                        0f
                                    }
                                    ProgressBar(progress)
                                    Text(
                                        stringResource(
                                            R.string.challenge_progress_format,
                                            challenge.progress,
                                            challenge.target
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Glass.colors.textSecondary
                                    )
                                    HorizontalDivider(color = Glass.colors.borderSubtle)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RewardBadge(text: String, isCompleted: Boolean) {
    Surface(
        color = if (isCompleted) Glass.colors.surfaceFocal else Glass.colors.surfaceQuiet,
        shape = GlassShapes.Pill
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = GlassSpacing.Space8, vertical = GlassSpacing.Space4),
            style = MaterialTheme.typography.labelSmall,
            color = if (isCompleted) Glass.colors.accentAlt else Glass.colors.textSecondary
        )
    }
}
