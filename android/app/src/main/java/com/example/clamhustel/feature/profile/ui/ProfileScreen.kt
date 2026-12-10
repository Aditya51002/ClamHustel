package com.example.clamhustel.feature.profile.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Build
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.FeatureRow
import com.example.clamhustel.core.designsystem.glass.dockContentPadding
import com.example.clamhustel.core.designsystem.glass.glassTopAppBarColors
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing
import java.time.ZoneId

private enum class ProfileSheet { Account, Focus, Notifications, Appearance, Permissions }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    onBack: () -> Unit = {},
    onNavigateToLogin: () -> Unit = {},
    onNavigateToLearningProfile: () -> Unit = {},
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permissionRefresh by remember { mutableIntStateOf(0) }
    var activeSheet by remember { mutableStateOf<ProfileSheet?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var deleteConfirmText by remember { mutableStateOf("") }
    var showLogoutDialog by remember { mutableStateOf(false) }
    val deviceZone = remember { ZoneId.systemDefault().id }
    val timeZones = remember(deviceZone) {
        (ZoneId.getAvailableZoneIds() + deviceZone).distinct().sorted()
    }

    var nameInput by remember(state.user) { mutableStateOf(state.user?.name.orEmpty()) }
    var timezoneInput by remember(state.user, deviceZone) {
        mutableStateOf(state.user?.timezone?.takeIf { it in timeZones } ?: deviceZone)
    }
    var timezoneMenuExpanded by remember { mutableStateOf(false) }
    var focusMinInput by remember(state.pomodoroFocusMin) { mutableStateOf(state.pomodoroFocusMin.toString()) }
    var shortBreakInput by remember(state.pomodoroShortBreakMin) { mutableStateOf(state.pomodoroShortBreakMin.toString()) }
    var longBreakInput by remember(state.pomodoroLongBreakMin) { mutableStateOf(state.pomodoroLongBreakMin.toString()) }
    var cyclesInput by remember(state.pomodoroCycles) { mutableStateOf(state.pomodoroCycles.toString()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) permissionRefresh += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(state.successMessage) {
        if (state.successMessage != null && activeSheet == ProfileSheet.Account) {
            activeSheet = null
        }
    }

    val permissions = remember(context, permissionRefresh) {
        listOf(
            PermissionStatus(
                R.string.permission_notification_title,
                PermissionHelper.isNotificationGranted(context) &&
                    NotificationManagerCompat.from(context).areNotificationsEnabled(),
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(
                    Settings.EXTRA_APP_PACKAGE,
                    context.packageName
                )
            ),
            PermissionStatus(
                R.string.permission_battery_title,
                PermissionHelper.isBatteryOptimizationIgnored(context),
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
            ),
            PermissionStatus(
                R.string.permission_usage_title,
                PermissionHelper.isUsageAccessGranted(context),
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            ),
            PermissionStatus(
                R.string.permission_accessibility_title,
                PermissionHelper.isAccessibilityEnabled(context),
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            )
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(stringResource(R.string.log_out)) },
            text = {
                    Column {
                        Text(stringResource(R.string.logout_confirmation))
                        if (state.hasUnsyncedChanges) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("Warning: You have unsynced changes that will be lost!", color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    viewModel.logOut(onNavigateToLogin)
                }) {
                    Text(stringResource(R.string.log_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = {
                showDeleteDialog = false
                deleteConfirmText = ""
            },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(stringResource(R.string.delete_account)) },
            text = {
                Column {
                    Text(stringResource(R.string.delete_account_confirmation))
                    Spacer(Modifier.height(GlassSpacing.Space8))
                    OutlinedTextField(
                        value = deleteConfirmText,
                        onValueChange = { deleteConfirmText = it },
                        singleLine = true,
                        placeholder = { Text(stringResource(R.string.delete_confirmation_hint)) }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.deleteAccount(onNavigateToLogin)
                    },
                    enabled = deleteConfirmText == stringResource(R.string.delete_confirmation_hint)
                ) {
                    Text(stringResource(R.string.delete_account), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    deleteConfirmText = ""
                }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Profile & Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                colors = glassTopAppBarColors()
            )
        }
    ) { scaffoldPadding ->
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(scaffoldPadding)
            .padding(horizontal = GlassSpacing.ScreenHorizontal),
        contentPadding = dockContentPadding(),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = GlassSpacing.Space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(GlassSpacing.ControlTarget)
                        .clip(GlassShapes.Pill)
                        .background(Glass.colors.surfaceRaised),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        state.user?.name?.firstOrNull()?.uppercase() ?: stringResource(R.string.profile_initial_fallback),
                        color = Glass.colors.accent,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(GlassSpacing.ItemGap))
                Column(Modifier.weight(1f)) {
                    Text(
                        state.user?.name ?: stringResource(R.string.profile_loading),
                        style = MaterialTheme.typography.titleMedium,
                        color = Glass.colors.textPrimary
                    )
                    Text(
                        state.user?.email.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Glass.colors.textSecondary
                    )
                    Text(
                        stringResource(
                            R.string.profile_level_format,
                            state.overview?.level ?: 1,
                            state.overview?.xp ?: 0
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Glass.colors.accentAlt
                    )
                }
                if (state.isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(GlassSpacing.IconSize),
                        strokeWidth = GlassSpacing.Space2
                    )
                }
            }
        }
        if (state.errorMessage != null) {
            item {
                Text(
                    state.errorMessage.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        if (state.successMessage != null) {
            item {
                Text(
                    state.successMessage.orEmpty(),
                    color = Glass.colors.accentAlt,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        item {
            ProfileGroup(stringResource(R.string.profile_group_account)) {
                FeatureRow(
                    stringResource(R.string.profile_account_title),
                    stringResource(R.string.profile_account_subtitle, timezoneInput),
                    Icons.Default.Person
                ) { activeSheet = ProfileSheet.Account }
            }
        }
        item {
            ProfileGroup(stringResource(R.string.profile_group_learning)) {
                FeatureRow(
                    stringResource(R.string.profile_learning_title),
                    stringResource(R.string.profile_learning_subtitle),
                    Icons.Default.Person,
                    onNavigateToLearningProfile
                )
            }
        }
        item {
            ProfileGroup(stringResource(R.string.profile_group_focus)) {
                FeatureRow(
                    stringResource(R.string.profile_focus_title),
                    stringResource(
                        R.string.profile_focus_subtitle,
                        state.pomodoroFocusMin,
                        state.pomodoroShortBreakMin
                    ),
                    Icons.Default.CheckCircle
                ) { activeSheet = ProfileSheet.Focus }
                FeatureRow(
                    stringResource(R.string.profile_notifications_title),
                    stringResource(
                        R.string.profile_notifications_subtitle,
                        state.notificationPrefs.upcomingReminderMinutes,
                        state.notificationPrefs.defaultExtensionMinutes
                    ),
                    Icons.Default.Notifications
                ) { activeSheet = ProfileSheet.Notifications }
            }
        }
        item {
            val selectedThemeLabel = stringResource(
                when (state.theme) {
                    "light" -> R.string.theme_light
                    "dark" -> R.string.theme_dark
                    else -> R.string.theme_system
                }
            )
            ProfileGroup(stringResource(R.string.profile_group_appearance)) {
                FeatureRow(
                    stringResource(R.string.profile_appearance_title),
                    stringResource(R.string.profile_theme_value, selectedThemeLabel),
                    Icons.Default.Build
                ) { activeSheet = ProfileSheet.Appearance }
            }
        }
        item {
            val grantedCount = permissions.count { it.granted }
            ProfileGroup(stringResource(R.string.profile_group_permissions)) {
                FeatureRow(
                    stringResource(R.string.profile_permissions_title),
                    stringResource(R.string.profile_permissions_summary, grantedCount, permissions.size),
                    Icons.Default.Info
                ) { activeSheet = ProfileSheet.Permissions }
            }
        }
        item {
            TextButton(
                onClick = { showLogoutDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = GlassSpacing.ControlTarget)
            ) {
                Text(stringResource(R.string.log_out))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = GlassSpacing.ControlTarget)
                    .padding(horizontal = GlassSpacing.Space8),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Spacer(Modifier.width(GlassSpacing.Space8))
                TextButton(
                    onClick = { showDeleteDialog = true },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(
                        stringResource(R.string.delete_account),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
    }

    if (activeSheet != null) {
        ModalBottomSheet(
            onDismissRequest = { activeSheet = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = GlassSpacing.ScreenHorizontal)
                    .padding(bottom = GlassSpacing.SectionGap),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                when (activeSheet) {
                    ProfileSheet.Account -> {
                        Text(stringResource(R.string.profile_account_title), style = MaterialTheme.typography.titleLarge)
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text(stringResource(R.string.name)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        ExposedDropdownMenuBox(
                            expanded = timezoneMenuExpanded,
                            onExpandedChange = { timezoneMenuExpanded = it }
                        ) {
                            OutlinedTextField(
                                value = timezoneInput,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(stringResource(R.string.timezone)) },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(timezoneMenuExpanded) },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                            )
                            ExposedDropdownMenu(
                                expanded = timezoneMenuExpanded,
                                onDismissRequest = { timezoneMenuExpanded = false }
                            ) {
                                timeZones.forEach { zone ->
                                    DropdownMenuItem(
                                        text = { Text(zone) },
                                        onClick = {
                                            timezoneInput = zone
                                            timezoneMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        Button(
                            onClick = { viewModel.updateAccount(nameInput, timezoneInput) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = GlassSpacing.ControlTarget),
                            enabled = !state.isLoading && nameInput.isNotBlank()
                        ) {
                            Text(stringResource(R.string.save_account_changes))
                        }
                    }
                    ProfileSheet.Focus -> {
                        Text(stringResource(R.string.profile_focus_title), style = MaterialTheme.typography.titleLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                            ProfileNumberField(
                                value = focusMinInput,
                                label = stringResource(R.string.focus_min),
                                modifier = Modifier.weight(1f),
                                onValueChange = { focusMinInput = it }
                            )
                            ProfileNumberField(
                                value = shortBreakInput,
                                label = stringResource(R.string.short_break),
                                modifier = Modifier.weight(1f),
                                onValueChange = { shortBreakInput = it }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                            ProfileNumberField(
                                value = longBreakInput,
                                label = stringResource(R.string.long_break),
                                modifier = Modifier.weight(1f),
                                onValueChange = { longBreakInput = it }
                            )
                            ProfileNumberField(
                                value = cyclesInput,
                                label = stringResource(R.string.cycles),
                                modifier = Modifier.weight(1f),
                                onValueChange = { cyclesInput = it }
                            )
                        }
                        val focusValues = listOf(focusMinInput, shortBreakInput, longBreakInput, cyclesInput)
                            .mapNotNull { it.toIntOrNull() }
                        val focusValuesValid = focusValues.size == 4 && focusValues.all { it > 0 }
                        Button(
                            onClick = {
                                if (focusValuesValid) {
                                    viewModel.updateFocusDefaults(
                                        focusValues[0],
                                        focusValues[1],
                                        focusValues[2],
                                        focusValues[3]
                                    )
                                    activeSheet = null
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = GlassSpacing.ControlTarget),
                            enabled = focusValuesValid
                        ) {
                            Text(stringResource(R.string.save_focus_defaults))
                        }
                    }
                    ProfileSheet.Appearance -> {
                        Text(stringResource(R.string.profile_appearance_title), style = MaterialTheme.typography.titleLarge)
                        listOf(
                            "system" to R.string.theme_system,
                            "light" to R.string.theme_light,
                            "dark" to R.string.theme_dark
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = state.theme == key,
                                onClick = { viewModel.updateTheme(key) },
                                label = { Text(stringResource(label)) },
                                modifier = Modifier.heightIn(min = GlassSpacing.ControlTarget)
                            )
                        }
                    }
                    ProfileSheet.Permissions -> {
                        Text(stringResource(R.string.profile_permissions_title), style = MaterialTheme.typography.titleLarge)
                        permissions.forEach { permission ->
                            PermissionStatusRow(
                                permission = permission,
                                onClick = {
                                    ContextCompat.startActivity(context, permission.settingsIntent, null)
                                }
                            )
                        }
                    }
                    ProfileSheet.Notifications -> {
                        var draft by remember(state.notificationPrefs) { mutableStateOf(state.notificationPrefs) }
                        Column(
                            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
                        ) {
                            Text(stringResource(R.string.profile_notifications_title), style = MaterialTheme.typography.titleLarge)
                            NotificationToggleRow(
                                label = stringResource(R.string.pref_focus_sound),
                                checked = draft.focusCompletionSoundEnabled,
                                onCheckedChange = { draft = draft.copy(focusCompletionSoundEnabled = it) }
                            )
                            NotificationToggleRow(
                                label = stringResource(R.string.pref_focus_vibration),
                                checked = draft.focusCompletionVibrationEnabled,
                                onCheckedChange = { draft = draft.copy(focusCompletionVibrationEnabled = it) }
                            )
                            NotificationToggleRow(
                                label = stringResource(R.string.pref_study_sound),
                                checked = draft.studyReminderSoundEnabled,
                                onCheckedChange = { draft = draft.copy(studyReminderSoundEnabled = it) }
                            )
                            NotificationToggleRow(
                                label = stringResource(R.string.pref_study_vibration),
                                checked = draft.studyReminderVibrationEnabled,
                                onCheckedChange = { draft = draft.copy(studyReminderVibrationEnabled = it) }
                            )
                            NotificationToggleRow(
                                label = stringResource(R.string.pref_xp_sound),
                                checked = draft.xpNotificationSoundEnabled,
                                onCheckedChange = { draft = draft.copy(xpNotificationSoundEnabled = it) }
                            )
                            NotificationToggleRow(
                                label = stringResource(R.string.pref_smart_continuity),
                                checked = draft.smartFocusContinuityEnabled,
                                onCheckedChange = { draft = draft.copy(smartFocusContinuityEnabled = it) }
                            )
                            NotificationToggleRow(
                                label = stringResource(R.string.pref_auto_adjust_schedule),
                                checked = draft.autoAdjustScheduleEnabled,
                                onCheckedChange = { draft = draft.copy(autoAdjustScheduleEnabled = it) }
                            )
                            Text(stringResource(R.string.pref_upcoming_timing), style = MaterialTheme.typography.labelMedium, color = Glass.colors.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                                listOf(5, 10, 15, 30).forEach { mins ->
                                    FilterChip(
                                        selected = draft.upcomingReminderMinutes == mins,
                                        onClick = { draft = draft.copy(upcomingReminderMinutes = mins) },
                                        label = { Text("${mins}m") }
                                    )
                                }
                            }
                            Text(stringResource(R.string.pref_default_extension), style = MaterialTheme.typography.labelMedium, color = Glass.colors.textSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)) {
                                listOf(15, 20, 25, 30).forEach { mins ->
                                    FilterChip(
                                        selected = draft.defaultExtensionMinutes == mins,
                                        onClick = { draft = draft.copy(defaultExtensionMinutes = mins) },
                                        label = { Text("+${mins}m") }
                                    )
                                }
                            }
                            TextButton(
                                onClick = {
                                    val settingsIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                    ContextCompat.startActivity(context, settingsIntent, null)
                                }
                            ) {
                                Text(stringResource(R.string.pref_open_channel_settings))
                            }
                            Button(
                                onClick = {
                                    viewModel.updateNotificationPreferences(draft)
                                    activeSheet = null
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = GlassSpacing.ControlTarget)
                            ) {
                                Text(stringResource(R.string.save))
                            }
                        }
                    }
                    null -> Unit
                }
            }
        }
    }
}

@Composable
private fun ProfileGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            title,
            modifier = Modifier.padding(vertical = GlassSpacing.Space4),
            style = MaterialTheme.typography.labelMedium,
            color = Glass.colors.textSecondary
        )
        content()
    }
}

@Composable
private fun ProfileNumberField(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        singleLine = true
    )
}

private data class PermissionStatus(
    val label: Int,
    val granted: Boolean,
    val settingsIntent: Intent
)

@Composable
private fun PermissionStatusRow(
    permission: PermissionStatus,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GlassSpacing.ControlTarget)
            .clickable(onClick = onClick)
            .padding(vertical = GlassSpacing.Space8),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
    ) {
        Icon(
            if (permission.granted) Icons.Default.CheckCircle else Icons.Default.Info,
            contentDescription = null,
            tint = if (permission.granted) Glass.colors.accent else MaterialTheme.colorScheme.error
        )
        Text(
            stringResource(permission.label),
            modifier = Modifier.weight(1f),
            color = Glass.colors.textPrimary
        )
        Text(
            stringResource(if (permission.granted) R.string.permission_status_granted else R.string.permission_status_not_granted),
            style = MaterialTheme.typography.labelSmall,
            color = if (permission.granted) Glass.colors.accentAlt else MaterialTheme.colorScheme.error
        )
    }
    HorizontalDivider(color = Glass.colors.borderSubtle)
}

@Composable
private fun NotificationToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = GlassSpacing.ControlTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Glass.colors.textPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
