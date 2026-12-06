package com.example.clamhustel.feature.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import com.example.clamhustel.feature.focus.ui.BlockActivity
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class ClamHustleAccessibilityService : AccessibilityService() {

    @Inject
    lateinit var focusSessionManager: FocusSessionManager

    private var lastBlockedPkg: String? = null
    private var lastBlockTime: Long = 0L
    private val debounceWindowMs = 2000L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!focusSessionManager.isSessionActive()) return
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            if (focusSessionManager.shouldBlock(pkg)) {
                val now = System.currentTimeMillis()
                if (pkg == lastBlockedPkg && (now - lastBlockTime) < debounceWindowMs) {
                    return
                }
                lastBlockedPkg = pkg
                lastBlockTime = now

                performGlobalAction(GLOBAL_ACTION_HOME)

                val intent = Intent(this, BlockActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra("BLOCKED_PACKAGE", pkg)
                }
                startActivity(intent)
            }
        }
    }

    override fun onInterrupt() {}
}
