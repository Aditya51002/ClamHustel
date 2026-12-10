package com.example.clamhustel.feature.focus.domain

import android.Manifest
import android.app.AlarmManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.clamhustel.feature.focus.service.ClamHustleAccessibilityService

enum class BlockingCapability {
    ACCESSIBILITY,
    USAGE_STATS_FALLBACK,
    NONE
}

data class FocusPermissionStatus(
    val accessibilityEnabled: Boolean = false,
    val usageAccessGranted: Boolean = false,
    val notificationGranted: Boolean = false,
    val batteryOptimizationIgnored: Boolean = false,
    val exactAlarmGranted: Boolean = true
) {
    val canBlockApps: Boolean
        get() = accessibilityEnabled || usageAccessGranted

    val blockingCapability: BlockingCapability
        get() = when {
            accessibilityEnabled -> BlockingCapability.ACCESSIBILITY
            usageAccessGranted -> BlockingCapability.USAGE_STATS_FALLBACK
            else -> BlockingCapability.NONE
        }
}

object PermissionHelper {
    fun getStatus(context: Context): FocusPermissionStatus = FocusPermissionStatus(
        accessibilityEnabled = isAccessibilityEnabled(context),
        usageAccessGranted = isUsageAccessGranted(context),
        notificationGranted = isNotificationGranted(context),
        batteryOptimizationIgnored = isBatteryOptimizationIgnored(context),
        exactAlarmGranted = isExactAlarmGranted(context)
    )

    fun isAccessibilityEnabled(context: Context): Boolean {
        val expectedService = "${context.packageName}/${ClamHustleAccessibilityService::class.java.canonicalName}"
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val colonSplitter = android.text.TextUtils.SimpleStringSplitter(':')
        colonSplitter.setString(enabledServices)
        while (colonSplitter.hasNext()) {
            val componentName = colonSplitter.next()
            if (componentName.equals(expectedService, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun isUsageAccessGranted(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun isNotificationGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBatteryOptimizationIgnored(context: Context): Boolean {
        return try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        } catch (_: Exception) {
            false
        }
    }

    fun isExactAlarmGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                alarmManager?.canScheduleExactAlarms() ?: false
            }.getOrDefault(false)
        } else {
            true
        }
    }

    fun launchExactAlarmSettings(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
            }
            launchSafe(context, intent) || launchAppDetailsSettings(context)
        } else {
            false
        }
    }

    fun canStartBlocking(context: Context): Boolean {
        return isAccessibilityEnabled(context) || isUsageAccessGranted(context)
    }

    fun launchAccessibilitySettings(context: Context): Boolean =
        launchSafe(context, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    fun launchUsageAccessSettings(context: Context): Boolean =
        launchSafe(context, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))

    fun launchNotificationSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }
        return launchSafe(context, intent) || launchAppDetailsSettings(context)
    }

    fun launchBatteryOptimizationSettings(context: Context): Boolean {
        val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
        return launchSafe(context, direct) ||
            launchSafe(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) ||
            launchAppDetailsSettings(context)
    }

    private fun launchAppDetailsSettings(context: Context): Boolean = launchSafe(
        context,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }
    )

    private fun launchSafe(context: Context, intent: Intent): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(context.packageManager) != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
