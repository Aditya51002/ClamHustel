package com.example.clamhustel.feature.focus.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.clamhustel.feature.focus.data.ActiveFocusSessionStore
import com.example.clamhustel.feature.focus.data.FocusRecoveryEvaluator
import com.example.clamhustel.feature.focus.data.FocusRepository
import com.example.clamhustel.feature.focus.data.RecoveryOutcome
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class BootCompletedReceiver : BroadcastReceiver() {

    @Inject
    lateinit var activeFocusSessionStore: ActiveFocusSessionStore

    @Inject
    lateinit var focusRepository: FocusRepository

    private companion object {
        const val TAG = "FocusBootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val persisted = activeFocusSessionStore.load()
                val recovery = FocusRecoveryEvaluator.evaluate(persisted, afterReboot = true)
                when (recovery.outcome) {
                    RecoveryOutcome.NONE -> Unit
                    RecoveryOutcome.CLEARED_INVALID -> activeFocusSessionStore.clear()
                    RecoveryOutcome.COMPLETED_WHILE_AWAY -> {
                        val session = recovery.session
                        val sid = session?.sessionId
                        if (session != null && !sid.isNullOrBlank() && !sid.startsWith("local_")) {
                            runCatching {
                                focusRepository.endSession(sid, completed = true, actualMin = session.plannedMin)
                            }.onFailure { Log.w(TAG, "Failed to finalize elapsed session after reboot", it) }
                        }
                        if (session != null) {
                            activeFocusSessionStore.save(session)
                        }
                    }
                    RecoveryOutcome.INTERRUPTED_REBOOT_STRICT -> {
                        val session = recovery.session
                        val sid = session?.sessionId
                        if (session != null && !sid.isNullOrBlank() && !sid.startsWith("local_")) {
                            runCatching {
                                focusRepository.endSession(
                                    sid,
                                    completed = false,
                                    actualMin = (session.elapsedSec / 60).coerceAtLeast(0)
                                )
                            }.onFailure { Log.w(TAG, "Failed to mark interrupted strict session after reboot", it) }
                        }
                        if (session != null) {
                            activeFocusSessionStore.save(session)
                        }
                    }
                    RecoveryOutcome.RESTORED_PAUSED,
                    RecoveryOutcome.RESUMED_RUNNING -> {
                        // Persist paused recovery state safely without auto-starting restricted foreground services at boot.
                        recovery.session?.let { activeFocusSessionStore.save(it) }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Focus boot recovery check failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
