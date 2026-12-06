package com.example.clamhustel.feature.focus.service

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.clamhustel.R
import com.example.clamhustel.MainActivity
import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import com.example.clamhustel.feature.focus.domain.PermissionHelper
import com.example.clamhustel.feature.focus.ui.BlockActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.*
import javax.inject.Inject
import kotlin.math.max

@AndroidEntryPoint
class FocusForegroundService : Service() {

    @Inject
    lateinit var focusSessionManager: FocusSessionManager

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Default + serviceJob)

    private var startedAt: Long = 0L
    private var plannedMin: Int = 25
    private var taskName: String = "Focus Session"
    private var pausedAt: Long? = null
    private var totalPausedMs: Long = 0L

    companion object {
        const val CHANNEL_ID = "focus_channel"
        const val NOTIFICATION_ID = 1001
        const val ACTION_PAUSE = "com.example.clamhustel.focus.PAUSE"
        const val ACTION_RESUME = "com.example.clamhustel.focus.RESUME"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PAUSE -> {
                if (pausedAt == null) {
                    pausedAt = System.currentTimeMillis()
                    focusSessionManager.pause()
                }
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                pausedAt?.let { pauseStartedAt ->
                    totalPausedMs += System.currentTimeMillis() - pauseStartedAt
                    pausedAt = null
                    focusSessionManager.resume()
                }
                return START_NOT_STICKY
            }
        }

        startedAt = intent?.getLongExtra("STARTED_AT", System.currentTimeMillis()) ?: System.currentTimeMillis()
        plannedMin = intent?.getIntExtra("PLANNED_MIN", 25)
            .takeIf { it != null && it > 0 } ?: 25
        taskName = intent?.getStringExtra("TASK_NAME") ?: getString(R.string.app_name)

        if (!focusSessionManager.isSessionActive()) {
            focusSessionManager.start(startedAt, plannedMin)
        }

        val initialSec = max(0L, (startedAt + plannedMin * 60 * 1000L - System.currentTimeMillis()) / 1000).toInt()
        val notification = createNotification(initialSec)
        startForeground(NOTIFICATION_ID, notification)

        startTimerAndFallbackLoop()

        return START_NOT_STICKY
    }

    private fun startTimerAndFallbackLoop() {
        serviceScope.launch {
            var lastUsageCheckTime = System.currentTimeMillis()
            var lastBlockedPkg: String? = null
            var lastBlockTime = 0L
            val debounceWindowMs = 2000L

            while (isActive) {
                val now = System.currentTimeMillis()
                val timerNow = pausedAt ?: now
                val remainingSec = max(
                    0L,
                    (startedAt + plannedMin * 60 * 1000L + totalPausedMs - timerNow) / 1000
                ).toInt()

                val notification = createNotification(remainingSec)
                val manager = getSystemService(NotificationManager::class.java)
                manager.notify(NOTIFICATION_ID, notification)

                if (remainingSec <= 0) {
                    focusSessionManager.completeManually()
                    stopSelf()
                    break
                }

                if (!PermissionHelper.isAccessibilityEnabled(this@FocusForegroundService)) {
                    if (now - lastUsageCheckTime >= 1500L) {
                        lastUsageCheckTime = now
                        checkUsageStatsFallback(lastBlockedPkg, lastBlockTime, debounceWindowMs)?.let { pkg ->
                            lastBlockedPkg = pkg
                            lastBlockTime = System.currentTimeMillis()
                        }
                    }
                }

                delay(1000L)
            }
        }
    }

    @SuppressLint("WrongConstant")
    private fun checkUsageStatsFallback(lastBlocked: String?, lastTime: Long, debounce: Long): String? {
        try {
            val usageStatsManager = getSystemService(USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
            val endTime = System.currentTimeMillis()
            val startTime = endTime - 3000L
            val events = usageStatsManager.queryEvents(startTime, endTime) ?: return null
            val event = UsageEvents.Event()
            var latestPkg: String? = null

            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                    latestPkg = event.packageName
                }
            }

            if (latestPkg != null && focusSessionManager.shouldBlock(latestPkg)) {
                val now = System.currentTimeMillis()
                if (latestPkg == lastBlocked && (now - lastTime) < debounce) {
                    return null
                }

                val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(homeIntent)

                val intent = Intent(this, BlockActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra("BLOCKED_PACKAGE", latestPkg)
                }
                startActivity(intent)
                return latestPkg
            }
        } catch (_: Exception) {}
        return null
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Focus Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Active focus session timer"
        }
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(channel)
    }

    private fun createNotification(seconds: Int): android.app.Notification {
        val min = seconds / 60
        val sec = seconds % 60
        val timeStr = String.format("%02d:%02d", min, sec)

        val title = getString(R.string.focus_notification_title, taskName)
        val text = getString(R.string.focus_notification_text, timeStr)

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        serviceJob.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
