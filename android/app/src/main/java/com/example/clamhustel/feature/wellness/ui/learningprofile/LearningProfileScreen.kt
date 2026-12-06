package com.example.clamhustel.feature.wellness.ui.learningprofile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.flow.collectLatest

@Composable
fun LearningProfileScreen(
    viewModel: LearningProfileViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState
) {
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.eventFlow.collectLatest { event ->
            when (event) {
                is LearningProfileEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
                is LearningProfileEvent.ProfileSaved -> snackbarHostState.showSnackbar("Profile saved!")
            }
        }
    }

    if (uiState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text("Learning Profile", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(24.dp))

        // Peak Focus
        Text("When do you feel most focused?", style = MaterialTheme.typography.titleMedium)
        val focusOptions = listOf(
            "morning" to "Morning (6 AM - 12 PM)",
            "afternoon" to "Afternoon (12 PM - 6 PM)",
            "evening" to "Evening (6 PM - 12 AM)",
            "night" to "Night (12 AM - 6 AM)"
        )
        Column {
            focusOptions.forEach { (value, label) ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(
                        selected = uiState.peakFocusPeriod == value,
                        onClick = { viewModel.onPeakFocusChanged(value) }
                    )
                    Text(label)
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        // Session Min
        Text("How long can you study before needing a break?", style = MaterialTheme.typography.titleMedium)
        val sessionOptions = listOf(25 to "25 minutes (Pomodoro)", 45 to "45 minutes", 60 to "60 minutes", 90 to "90 minutes")
        Column {
            sessionOptions.forEach { (value, label) ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(
                        selected = uiState.preferredSessionMin == value,
                        onClick = { viewModel.onSessionMinChanged(value) }
                    )
                    Text(label)
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        // Break Min
        Text("How long do you prefer your breaks to be?", style = MaterialTheme.typography.titleMedium)
        val breakOptions = listOf(5 to "5 minutes", 10 to "10 minutes", 15 to "15 minutes", 30 to "30 minutes")
        Column {
            breakOptions.forEach { (value, label) ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(
                        selected = uiState.preferredBreakMin == value,
                        onClick = { viewModel.onBreakMinChanged(value) }
                    )
                    Text(label)
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        // Weekly Hours
        Text("What is your target study hours per week?", style = MaterialTheme.typography.titleMedium)
        val hoursOptions = listOf(10 to "Less than 10 hours", 20 to "10-20 hours", 30 to "20-30 hours", 40 to "30+ hours")
        Column {
            hoursOptions.forEach { (value, label) ->
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    RadioButton(
                        selected = uiState.weeklyStudyHoursTarget == value,
                        onClick = { viewModel.onWeeklyHoursChanged(value) }
                    )
                    Text(label)
                }
            }
        }
        Spacer(modifier = Modifier.height(32.dp))

        Button(onClick = viewModel::saveProfile, modifier = Modifier.fillMaxWidth()) {
            Text("Save Profile")
        }
    }
}
