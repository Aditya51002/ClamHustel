package com.example.clamhustel.feature.onboarding

import com.example.clamhustel.ui.theme.GlassSpacing
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    onNavigateToHome: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val pagerState = rememberPagerState(pageCount = { 3 })
    val coroutineScope = rememberCoroutineScope()

    Scaffold(
        bottomBar = {
            Surface(
                tonalElevation = GlassSpacing.Space3,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(GlassSpacing.ScreenHorizontal),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (pagerState.currentPage > 0) {
                        TextButton(onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(pagerState.currentPage - 1)
                            }
                        }) {
                            Text("Back")
                        }
                    } else {
                        TextButton(onClick = onNavigateToHome) {
                            Text("Skip")
                        }
                    }

                    Button(
                        onClick = {
                            if (pagerState.currentPage < 2) {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            } else {
                                viewModel.finishOnboarding(onNavigateToHome)
                            }
                        },
                        enabled = !uiState.isLoading
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(GlassSpacing.SectionGap))
                        } else {
                            Text(if (pagerState.currentPage == 2) "Finish" else "Next")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            when (page) {
                0 -> OnboardingPage1()
                1 -> OnboardingPage2()
                2 -> OnboardingPage3(uiState = uiState, viewModel = viewModel)
            }
        }
    }
}

@Composable
fun OnboardingPage1() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(GlassSpacing.SectionGap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Welcome to ClamHustel", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
        Text(
            "Your all-in-one companion for mental wellness, study tracking, and focus. Balance your academic hustle with inner peace.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun OnboardingPage2() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(GlassSpacing.SectionGap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Permissions & Privacy", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
        Text(
            "ClamHustel may ask for notification permissions to remind you of study sessions, breaks, and daily check-ins. Your data is secure and private.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun OnboardingPage3(
    uiState: OnboardingUiState,
    viewModel: OnboardingViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(GlassSpacing.SectionGap),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Learning Profile", style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
        Text(
            "When do you feel most focused?",
            style = MaterialTheme.typography.titleMedium
        )
        val focusOptions = listOf("morning" to "Morning", "afternoon" to "Afternoon", "evening" to "Evening", "night" to "Night")
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            focusOptions.forEach { (value, label) ->
                FilterChip(
                    selected = uiState.peakFocusPeriod == value,
                    onClick = { viewModel.onPeakFocusChanged(value) },
                    label = { Text(label) }
                )
            }
        }
        Spacer(modifier = Modifier.height(GlassSpacing.ScreenHorizontal))
        Text(
            "Target Weekly Study Hours: ${uiState.weeklyStudyHoursTarget}h",
            style = MaterialTheme.typography.titleMedium
        )
        Slider(
            value = uiState.weeklyStudyHoursTarget.toFloat(),
            onValueChange = { viewModel.onWeeklyHoursChanged(it.toInt()) },
            valueRange = 5f..50f,
            steps = 9
        )
    }
}
