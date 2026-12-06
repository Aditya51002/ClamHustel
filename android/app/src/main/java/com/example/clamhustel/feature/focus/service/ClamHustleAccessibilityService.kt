package com.example.clamhustel.feature.focus.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import com.example.clamhustel.feature.focus.ui.BlockActivity

class ClamHustleAccessibilityService : AccessibilityService() {

    companion object {
        var isSessionActive: Boolean = false
        var blockedPackages: Set<String> = emptySet()
        var allowlist: List<String> = listOf(
            "com.example.clamhustel",
            "com.android.launcher3",
            "com.google.android.dialer",
            "com.google.android.apps.messaging"
        )
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!isSessionActive) return
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString() ?: return
            if (!allowlist.contains(pkg) && blockedPackages.contains(pkg)) {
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
