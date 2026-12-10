package com.example.clamhustel.feature.wellness.ui.learningprofile

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.PrimaryButton
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.core.designsystem.state.StateContainer
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassSpacing
import kotlinx.coroutines.flow.collectLatest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearningProfileScreen(
    viewModel: LearningProfileViewModel = hiltViewModel(),
    snackbarHostState: SnackbarHostState,
    onBack: (() -> Unit)? = null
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

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            if (onBack != null) {
                TopAppBar(
                    title = { Text("Learning Profile") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    colors = glassTopAppBarColors()
                )
            }
        }
    ) { scaffoldPadding ->
        StateContainer(
            state = uiState,
            onRetry = viewModel::loadProfile,
            modifier = Modifier.padding(scaffoldPadding)
        ) { content ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
                    .padding(horizontal = GlassSpacing.ScreenHorizontal, vertical = GlassSpacing.ItemGap)
                    .verticalScroll(rememberScrollState())
            ) {
                if (onBack == null) {
                    Text("Learning Profile", style = MaterialTheme.typography.headlineMedium, color = Glass.colors.textPrimary)
                    Spacer(modifier = Modifier.height(GlassSpacing.SectionGap))
                }

                Text("When do you feel most focused?", style = MaterialTheme.typography.titleMedium, color = Glass.colors.textPrimary)
                val focusOptions = listOf(
                    "morning" to "Morning (6 AM - 12 PM)",
                    "afternoon" to "Afternoon (12 PM - 6 PM)",
                    "evening" to "Evening (6 PM - 12 AM)",
                    "night" to "Night (12 AM - 6 AM)"
                )
                Column {
                    focusOptions.forEach { (value, label) ->
                        val selected = content.peakFocusPeriod == value
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = GlassSpacing.ControlTarget)
                                .selectable(selected = selected, role = Role.RadioButton, onClick = { viewModel.onPeakFocusChanged(value) }),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Spacer(Modifier.width(GlassSpacing.Space8))
                            Text(label, color = Glass.colors.textPrimary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))

                Text("How long can you study before needing a break?", style = MaterialTheme.typography.titleMedium, color = Glass.colors.textPrimary)
                val sessionOptions = listOf(25 to "25 minutes (Pomodoro)", 45 to "45 minutes", 60 to "60 minutes", 90 to "90 minutes")
                Column {
                    sessionOptions.forEach { (value, label) ->
                        val selected = content.preferredSessionMin == value
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = GlassSpacing.ControlTarget)
                                .selectable(selected = selected, role = Role.RadioButton, onClick = { viewModel.onSessionMinChanged(value) }),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Spacer(Modifier.width(GlassSpacing.Space8))
                            Text(label, color = Glass.colors.textPrimary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))

                Text("How long do you prefer your breaks to be?", style = MaterialTheme.typography.titleMedium, color = Glass.colors.textPrimary)
                val breakOptions = listOf(5 to "5 minutes", 10 to "10 minutes", 15 to "15 minutes", 30 to "30 minutes")
                Column {
                    breakOptions.forEach { (value, label) ->
                        val selected = content.preferredBreakMin == value
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = GlassSpacing.ControlTarget)
                                .selectable(selected = selected, role = Role.RadioButton, onClick = { viewModel.onBreakMinChanged(value) }),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Spacer(Modifier.width(GlassSpacing.Space8))
                            Text(label, color = Glass.colors.textPrimary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(GlassSpacing.ItemGap))

                Text("What is your target study hours per week?", style = MaterialTheme.typography.titleMedium, color = Glass.colors.textPrimary)
                val hoursOptions = listOf(10 to "Less than 10 hours", 20 to "10-20 hours", 30 to "20-30 hours", 40 to "30+ hours")
                Column {
                    hoursOptions.forEach { (value, label) ->
                        val selected = content.weeklyStudyHoursTarget == value
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = GlassSpacing.ControlTarget)
                                .selectable(selected = selected, role = Role.RadioButton, onClick = { viewModel.onWeeklyHoursChanged(value) }),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Spacer(Modifier.width(GlassSpacing.Space8))
                            Text(label, color = Glass.colors.textPrimary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(GlassSpacing.SectionGap))

                PrimaryButton(
                    text = if (content.isSaving) "Saving..." else "Save Profile",
                    onClick = viewModel::saveProfile,
                    enabled = !content.isSaving
                )
            }
        }
    }
}
