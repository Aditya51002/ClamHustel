package com.example.clamhustel.feature.study.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.clamhustel.feature.study.data.StudyRepository
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class StudyBootAndTimeReceiver : BroadcastReceiver() {

    @Inject
    lateinit var studyRepository: StudyRepository

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action !in setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_DATE_CHANGED
            )
        ) {
            return
        }

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                runCatching { studyRepository.syncWithServer() }
                studyRepository.reconcileLocalSessionsAndReschedule()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
