package com.example.clamhustel.feature.focus.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.clamhustel.R
import com.example.clamhustel.MainActivity

class FocusForegroundService : Service() {

    companion object {
        const val CHANNEL_ID = "focus_channel"
        const val NOTIFICATION_ID = 1001
        var timeLeftSec: Int = 0
        var taskName: String = "Focus Session"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        timeLeftSec = intent?.getIntExtra("TIME_LEFT", 25 * 60) ?: (25 * 60)
        taskName = intent?.getStringExtra("TASK_NAME") ?: "Focus Session"

        val notification = createNotification(timeLeftSec)
        startForeground(NOTIFICATION_ID, notification)
        return START_NOT_STICKY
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

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Focus: $taskName")
            .setContentText("Remaining time: $timeStr")
            .setSmallIcon(R.drawable.ic_logo)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
