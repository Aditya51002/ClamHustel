package com.example.clamhustel.feature.focus.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject
    lateinit var focusSessionManager: FocusSessionManager

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            if (focusSessionManager.isSessionActive()) {
                val state = focusSessionManager.getState()
                val serviceIntent = Intent(context, FocusForegroundService::class.java).apply {
                    putExtra("STARTED_AT", state.startedAt)
                    putExtra("PLANNED_MIN", state.plannedMin)
                }
                context.startForegroundService(serviceIntent)
            }
        }
    }
}
