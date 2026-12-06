package com.example.clamhustel.feature.focus.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.clamhustel.core.network.FocusSessionResponse
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.feature.focus.domain.loadFocusThemes

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusScreen(
    viewModel: FocusViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val themes = remember { loadFocusThemes(context) }
    val currentTheme = themes.find { it.id == uiState.selectedThemeId } ?: themes.first()

    val primaryColor = try { Color(android.graphics.Color.parseColor(currentTheme.primaryColor)) } catch (_: Exception) { MaterialTheme.colorScheme.primary }
    val backgroundColor = try { Color(android.graphics.Color.parseColor(currentTheme.backgroundColor)) } catch (_: Exception) { MaterialTheme.colorScheme.background }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
    ) {
        when {
            uiState.showResultScreen -> {
                FocusResultScreen(
                    result = uiState.lastSessionResult,
                    onLogMood = {
                        viewModel.dismissResultScreen()
                    },
                    onDone = {
                        viewModel.dismissResultScreen()
                    }
                )
            }
            uiState.isRunning -> {
                FocusRunningScreen(
                    uiState = uiState,
                    primaryColor = primaryColor,
                    onPause = { viewModel.pauseSession() },
                    onResume = { viewModel.resumeSession() },
                    onEnd = { viewModel.requestEndSession(context) },
                    onConfirmStrictEnd = { viewModel.confirmStrictEnd(context) },
                    onDismissCooldown = { /* hide cooldown */ }
                )
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    // Segmented Control
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(24.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(4.dp)
                    ) {
                        listOf("Pomodoro", "Deep Focus").forEach { tab ->
                            val selected = uiState.activeTab == tab
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (selected) primaryColor else Color.Transparent)
                                    .clickable { viewModel.setActiveTab(tab) }
                                    .padding(vertical = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tab,
                                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        item {
                            // Setup Card
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Duration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(15, 25, 45, 60).forEach { min ->
                                            FilterChip(
                                                selected = uiState.selectedDurationMinutes == min,
                                                onClick = { viewModel.selectDuration(min) },
                                                label = { Text("${min}m") }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedTextField(
                                        value = uiState.customDurationInput,
                                        onValueChange = { viewModel.updateCustomDuration(it) },
                                        label = { Text("Custom duration (min)") },
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text("Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        themes.forEach { theme ->
                                            val isSelected = theme.id == uiState.selectedThemeId
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = { viewModel.setTheme(theme.id) },
                                                label = { Text(theme.name) }
                                            )
                                        }
                                    }

                                    if (uiState.activeTab == "Deep Focus") {
                                        Spacer(modifier = Modifier.height(16.dp))
                                        HorizontalDivider()
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text("Strict Mode", fontWeight = FontWeight.Bold)
                                                Text(
                                                    if (uiState.isStrict) "Strict: no pausing, blocking enabled, cooldown on exit."
                                                    else "Normal: pause anytime, no strict blocking.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Switch(
                                                checked = uiState.isStrict,
                                                onCheckedChange = { viewModel.setStrict(it, context) }
                                            )
                                        }

                                        Spacer(modifier = Modifier.height(12.dp))
                                        OutlinedButton(
                                            onClick = { viewModel.openAppPicker(true) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = null)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Apps to block (${uiState.blockedApps.size} selected)")
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            // Big Start Button
                            Button(
                                onClick = { viewModel.startSession(context) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = primaryColor)
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Start ${uiState.activeTab}", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        item {
                            // Focus Stats Card
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("Focus Overview (7d)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val stats = uiState.focusStats
                                    if (uiState.statsLoading) {
                                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                                    } else if (stats != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            StatItem("Total Time", "${stats.totalMinutes} min")
                                            StatItem("Completion", "${stats.completionRate}%")
                                            StatItem("Sessions", "${stats.totalSessions}")
                                        }
                                        if (stats.topDistractingApps.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Text("Top Distracting Apps:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                            stats.topDistractingApps.forEach { app ->
                                                Text("• ${app.label ?: app._id} (${app.count} attempts)", style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    } else {
                                        Text("No focus stats available.")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (uiState.showPermissionWizard) {
            PermissionWizardDialog(
                step = uiState.permissionStep,
                onNext = { viewModel.nextPermissionStep() },
                onDismiss = { viewModel.dismissPermissionWizard() },
                context = context
            )
        }

        if (uiState.showAppPicker) {
            AppPickerDialog(
                currentBlocked = uiState.blockedApps,
                onSave = { apps ->
                    viewModel.setBlockedApps(apps)
                    viewModel.openAppPicker(false)
                },
                onDismiss = { viewModel.openAppPicker(false) },
                context = context
            )
        }
    }
}

@Composable
fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PermissionWizardDialog(
    step: Int,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    context: android.content.Context
) {
    val titles = listOf(
        "1. Accessibility Service",
        "2. Usage Access",
        "3. Notifications",
        "4. Battery Optimization"
    )
    val descriptions = listOf(
        "Required to detect when distracting apps are opened and block them during Deep Focus sessions.",
        "Required to monitor active app usage and enforce focus rules.",
        "Required to show ongoing focus timer in the notification shade.",
        "Required to keep the focus timer running reliably in the background without being killed."
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(titles[step]) },
        text = {
            Column {
                Text(descriptions[step])
                Spacer(modifier = Modifier.height(16.dp))
                val granted = when (step) {
                    0 -> PermissionHelper.isAccessibilityEnabled(context)
                    1 -> PermissionHelper.isUsageAccessGranted(context)
                    2 -> PermissionHelper.isNotificationGranted(context)
                    else -> PermissionHelper.isBatteryOptimizationIgnored(context)
                }
                Text(
                    if (granted) "Status: GRANTED" else "Status: NOT GRANTED",
                    fontWeight = FontWeight.Bold,
                    color = if (granted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                when (step) {
                    0 -> context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    1 -> context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    2 -> {}
                    3 -> {}
                }
                onNext()
            }) {
                Text("Open Setting / Next")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Skip / Close")
            }
        }
    )
}

@Composable
fun AppPickerDialog(
    currentBlocked: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    context: android.content.Context
) {
    val pm = context.packageManager
    val installedApps = remember {
        pm.getInstalledApplications(0).filter { (it.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) == 0 }
    }
    var selected by remember { mutableStateOf(currentBlocked) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = installedApps.filter {
        it.loadLabel(pm).toString().contains(searchQuery, ignoreCase = true) || it.packageName.contains(searchQuery, ignoreCase = true)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Apps to Block") },
        text = {
            Column(modifier = Modifier.height(400.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search apps") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(filteredApps) { app ->
                        val pkg = app.packageName
                        val label = app.loadLabel(pm).toString()
                        val isChecked = selected.contains(pkg)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selected = if (isChecked) selected - pkg else selected + pkg
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + pkg else selected - pkg
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selected) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun FocusRunningScreen(
    uiState: FocusUiState,
    primaryColor: Color,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onEnd: () -> Unit,
    onConfirmStrictEnd: () -> Unit,
    onDismissCooldown: () -> Unit
) {
    val minutes = uiState.timeLeftSec / 60
    val seconds = uiState.timeLeftSec % 60
    val timeStr = String.format("%02d:%02d", minutes, seconds)
    val progress = uiState.timeLeftSec.toFloat() / uiState.totalPlannedSec.toFloat()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = uiState.activeTab,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = primaryColor
            )
            Spacer(modifier = Modifier.height(24.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(220.dp)
            ) {
                CircularProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxSize(),
                    color = primaryColor,
                    strokeWidth = 12.dp,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (uiState.isPaused) "PAUSED" else "Remaining",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
            Text("Distractions blocked: ${uiState.distractionCount}", style = MaterialTheme.typography.bodyMedium)

            Spacer(modifier = Modifier.height(48.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiState.activeTab != "Deep Focus" || !uiState.isStrict) {
                    Button(
                        onClick = { if (uiState.isPaused) onResume() else onPause() },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface)
                    ) {
                        Text(if (uiState.isPaused) "Resume" else "Pause")
                    }
                }

                Button(
                    onClick = onEnd,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("End Session")
                }
            }
        }

        if (uiState.requiresCooldown) {
            var confirmText by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = {},
                title = { Text("End Strict Session Early?") },
                text = {
                    Column {
                        Text("Strict mode requires typing 'I AM FOCUSED' to end early.")
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = confirmText,
                            onValueChange = { confirmText = it },
                            label = { Text("Type I AM FOCUSED") }
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (confirmText.trim().uppercase() == "I AM FOCUSED") {
                                onConfirmStrictEnd()
                            }
                        },
                        enabled = confirmText.trim().uppercase() == "I AM FOCUSED"
                    ) {
                        Text("Confirm End")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissCooldown) {
                        Text("Continue Focusing")
                    }
                }
            )
        }
    }
}

@Composable
fun FocusResultScreen(
    result: FocusSessionResponse?,
    onLogMood: () -> Unit,
    onDone: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = if (result?.completed == true) "Focus Session Completed!" else "Session Ended",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text("Minutes Focused: ${result?.actualMin ?: 0} min", style = MaterialTheme.typography.bodyLarge)
                Text("Distractions: ${result?.distractionCount ?: 0}", style = MaterialTheme.typography.bodyLarge)
                Text("XP Earned: +${(result?.actualMin ?: 0) * 2}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                Spacer(modifier = Modifier.height(32.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    OutlinedButton(
                        onClick = onLogMood,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Log Mood")
                    }
                    Button(
                        onClick = onDone,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Done")
                    }
                }
            }
        }
    }
}
