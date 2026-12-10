package com.example.clamhustel.feature.focus.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.clamhustel.R
import com.example.clamhustel.core.designsystem.glass.GlassLevel
import com.example.clamhustel.core.designsystem.glass.glassOutlinedTextFieldColors
import com.example.clamhustel.core.designsystem.glass.glassSurface
import com.example.clamhustel.feature.focus.domain.BlockingCapability
import com.example.clamhustel.feature.focus.domain.FocusPermissionStatus
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.ui.theme.Glass
import com.example.clamhustel.ui.theme.GlassShapes
import com.example.clamhustel.ui.theme.GlassSpacing

private data class LaunchableAppItem(
    val packageName: String,
    val label: String,
    val iconBitmap: Bitmap?
)

private fun drawableToBitmap(drawable: Drawable): Bitmap? = try {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        drawable.bitmap
    } else {
        val w = drawable.intrinsicWidth.coerceIn(1, 96)
        val h = drawable.intrinsicHeight.coerceIn(1, 96)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bmp
    }
} catch (_: Exception) {
    null
}

private fun resolveBlockableApps(context: Context): List<LaunchableAppItem> {
    val pm = context.packageManager
    val selfPkg = context.packageName
    val allowlisted = buildSet {
        add(selfPkg)
        add("com.android.systemui")
        add("com.android.settings")
        runCatching {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName?.let(::add)
        }
    }

    val seen = LinkedHashMap<String, LaunchableAppItem>()
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    runCatching {
        pm.queryIntentActivities(launcherIntent, 0).forEach { resolveInfo ->
            val pkg = resolveInfo.activityInfo?.packageName ?: return@forEach
            if (pkg in allowlisted || seen.containsKey(pkg)) return@forEach
            val label = resolveInfo.loadLabel(pm).toString().ifBlank { pkg }
            val icon = runCatching { drawableToBitmap(resolveInfo.loadIcon(pm)) }.getOrNull()
            seen[pkg] = LaunchableAppItem(pkg, label, icon)
        }
    }

    // Fallback for any pre-installed user apps not returned via launcher query
    runCatching {
        pm.getInstalledApplications(0)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .forEach { app ->
                val pkg = app.packageName
                if (pkg in allowlisted || seen.containsKey(pkg)) return@forEach
                val label = app.loadLabel(pm).toString().ifBlank { pkg }
                val icon = runCatching { drawableToBitmap(pm.getApplicationIcon(app)) }.getOrNull()
                seen[pkg] = LaunchableAppItem(pkg, label, icon)
            }
    }

    return seen.values.sortedBy { it.label.lowercase() }
}

@Composable
fun FocusPermissionsDialog(
    status: FocusPermissionStatus,
    onRefreshPermissions: () -> Unit,
    onDismiss: () -> Unit,
    context: Context
) {
    var showAccessibilityDisclosure by rememberSaveable { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        onRefreshPermissions()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text("Focus Permissions & Capabilities") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag("focus_permissions_dialog"),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.ItemGap)
            ) {
                val capabilitySummary = when (status.blockingCapability) {
                    BlockingCapability.ACCESSIBILITY -> if (status.usageAccessGranted) {
                        "App blocking active via Accessibility (Usage Access not duplicated)."
                    } else {
                        "App blocking active via Accessibility."
                    }
                    BlockingCapability.USAGE_STATS_FALLBACK ->
                        "App blocking active via Usage Access fallback."
                    BlockingCapability.NONE ->
                        "Deep Focus blocking is off until Accessibility or Usage Access is enabled. Normal Pomodoro works anytime."
                }
                Text(
                    text = capabilitySummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.canBlockApps) Glass.colors.accentAlt else Glass.colors.textSecondary
                )

                Text(
                    text = "App Blocking (choose at least one)",
                    style = MaterialTheme.typography.labelLarge,
                    color = Glass.colors.textPrimary
                )

                PermissionStatusRow(
                    title = "Accessibility Service (Preferred)",
                    description = "Instant foreground detection for apps you choose to block during Focus.",
                    granted = status.accessibilityEnabled,
                    actionLabel = if (status.accessibilityEnabled) "Manage" else "Review & Enable",
                    onAction = { showAccessibilityDisclosure = true }
                )

                PermissionStatusRow(
                    title = "Usage Access (Alternative)",
                    description = "Periodic foreground check used only when Accessibility is disabled.",
                    granted = status.usageAccessGranted,
                    actionLabel = if (status.usageAccessGranted) "Manage" else "Grant Access",
                    onAction = { PermissionHelper.launchUsageAccessSettings(context) }
                )

                HorizontalDivider(color = Glass.colors.borderSubtle)

                Text(
                    text = "Recommended & Optional",
                    style = MaterialTheme.typography.labelLarge,
                    color = Glass.colors.textPrimary
                )

                PermissionStatusRow(
                    title = "Notifications (Recommended)",
                    description = "Shows active countdown and Pomodoro break updates while studying.",
                    granted = status.notificationGranted,
                    actionLabel = if (status.notificationGranted) "Enabled" else "Allow",
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !status.notificationGranted) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            PermissionHelper.launchNotificationSettings(context)
                        }
                    }
                )

                PermissionStatusRow(
                    title = "Battery Exemption (Optional)",
                    description = "Improves long-session reliability on some OEMs. Never required.",
                    granted = status.batteryOptimizationIgnored,
                    actionLabel = if (status.batteryOptimizationIgnored) "Enabled" else "Configure",
                    onAction = { PermissionHelper.launchBatteryOptimizationSettings(context) }
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onRefreshPermissions()
                onDismiss()
            }) {
                Text("Done")
            }
        },
        dismissButton = {
            TextButton(onClick = onRefreshPermissions) {
                Text("Recheck")
            }
        }
    )

    if (showAccessibilityDisclosure) {
        AccessibilityDisclosureDialog(
            onAcceptAndContinue = {
                showAccessibilityDisclosure = false
                PermissionHelper.launchAccessibilitySettings(context)
            },
            onCancel = { showAccessibilityDisclosure = false }
        )
    }
}

@Composable
fun AccessibilityDisclosureDialog(
    onAcceptAndContinue: () -> Unit,
    onCancel: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text("Accessibility Permission Disclosure") },
        text = {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .testTag("accessibility_disclosure_dialog"),
                verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space8)
            ) {
                Text(
                    text = "Why CalmWeek asks for Accessibility:",
                    style = MaterialTheme.typography.titleSmall,
                    color = Glass.colors.textPrimary
                )
                Text(
                    text = "• Detects foreground app switches during active Deep Focus sessions so ClamHustel can return you to your study timer if you open an app on your block list.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "• Only observes package-level window change events while blocking is active. ClamHustel does not read screen text, passwords, messages, or window contents.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "• Blocked distraction attempts (app name & timestamp) are saved to your session statistics.",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = "• Optional alternative: you can decline and use Usage Access fallback, or use Pomodoro mode without blocking.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Glass.colors.textSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAcceptAndContinue,
                modifier = Modifier.testTag("accessibility_disclosure_accept")
            ) {
                Text("I Understand, Open Settings")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) {
                Text("Not Now")
            }
        }
    )
}

@Composable
private fun PermissionStatusRow(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .glassSurface(GlassLevel.Quiet, GlassShapes.Button)
            .padding(GlassSpacing.Space10),
        verticalArrangement = Arrangement.spacedBy(GlassSpacing.Space4)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Glass.colors.textPrimary,
                modifier = Modifier.weight(1f)
            )
            Surface(color = Glass.colors.surfaceRaised, shape = GlassShapes.Pill) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (granted) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = Glass.colors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = if (granted) "Granted" else "Not granted",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (granted) Glass.colors.accent else Glass.colors.textSecondary
                    )
                }
            }
        }
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = Glass.colors.textSecondary
        )
        OutlinedButton(
            onClick = onAction,
            modifier = Modifier.heightIn(min = GlassSpacing.ControlTarget),
            shape = GlassShapes.Button
        ) {
            Text(actionLabel)
        }
    }
}

@Composable
fun AppPickerDialog(
    currentBlocked: Set<String>,
    onSave: (Set<String>) -> Unit,
    onDismiss: () -> Unit,
    context: Context
) {
    val installedApps = remember { resolveBlockableApps(context) }
    var selected by remember { mutableStateOf(currentBlocked) }
    var searchQuery by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, searchQuery) {
        if (searchQuery.isBlank()) {
            installedApps
        } else {
            installedApps.filter {
                it.label.contains(searchQuery, ignoreCase = true) ||
                    it.packageName.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        title = { Text(stringResource(R.string.select_apps_to_block)) },
        text = {
            Column(modifier = Modifier.height(GlassSpacing.Space400)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selected.size} selected",
                        style = MaterialTheme.typography.labelMedium,
                        color = Glass.colors.accentAlt
                    )
                    if (selected.isNotEmpty()) {
                        TextButton(onClick = { selected = emptySet() }) {
                            Text("Clear all")
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(stringResource(R.string.search_apps)) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = GlassShapes.Button,
                    colors = glassOutlinedTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(GlassSpacing.Space8))
                if (filteredApps.isEmpty()) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (installedApps.isEmpty()) {
                                "No eligible distraction apps found."
                            } else {
                                "No apps match \"$searchQuery\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Glass.colors.textSecondary
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.weight(1f)) {
                        items(filteredApps, key = { it.packageName }) { app ->
                            val isChecked = selected.contains(app.packageName)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selected = if (isChecked) selected - app.packageName else selected + app.packageName
                                    }
                                    .heightIn(min = GlassSpacing.ControlTarget)
                                    .padding(vertical = GlassSpacing.Space4),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        selected = if (checked) selected + app.packageName else selected - app.packageName
                                    }
                                )
                                if (app.iconBitmap != null) {
                                    Image(
                                        bitmap = app.iconBitmap.asImageBitmap(),
                                        contentDescription = null,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.width(GlassSpacing.Space8))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Glass.colors.textTertiary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(selected) }) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        }
    )
}
