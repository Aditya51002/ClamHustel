package com.example.clamhustel.feature.focus

import com.example.clamhustel.feature.focus.data.FocusRecoveryEvaluator
import com.example.clamhustel.feature.focus.data.PersistedFocusSession
import com.example.clamhustel.feature.focus.data.RecoveryOutcome
import com.example.clamhustel.feature.focus.domain.BlockingCapability
import com.example.clamhustel.feature.focus.domain.FocusPermissionStatus
import com.example.clamhustel.feature.focus.domain.FocusSessionState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusRecoveryAndPermissionsTest {

    @Test
    fun `evaluator clears invalid session and ignores idle or null`() {
        assertEquals(RecoveryOutcome.NONE, FocusRecoveryEvaluator.evaluate(null).outcome)
        assertEquals(
            RecoveryOutcome.NONE,
            FocusRecoveryEvaluator.evaluate(PersistedFocusSession(state = FocusSessionState.IDLE)).outcome
        )
        assertEquals(
            RecoveryOutcome.CLEARED_INVALID,
            FocusRecoveryEvaluator.evaluate(
                PersistedFocusSession(state = FocusSessionState.RUNNING, plannedMin = 0, phasePlannedSec = 0)
            ).outcome
        )
    }

    @Test
    fun `evaluator resumes active same-boot running session accurately`() {
        val persisted = PersistedFocusSession(
            sessionId = "sess_1",
            state = FocusSessionState.RUNNING,
            plannedMin = 25,
            phasePlannedSec = 25 * 60,
            timeLeftSec = 25 * 60,
            startedElapsedMs = 100_000L,
            startedWallMs = 1_700_000_000_000L
        )
        val result = FocusRecoveryEvaluator.evaluate(
            persisted = persisted,
            currentElapsedMs = 100_000L + 300_000L, // 5 min later same boot
            currentWallMs = 1_700_000_300_000L,
            afterReboot = false
        )
        assertEquals(RecoveryOutcome.RESUMED_RUNNING, result.outcome)
        assertEquals(20 * 60, result.session?.timeLeftSec)
        assertEquals(5 * 60, result.session?.elapsedSec)
    }

    @Test
    fun `evaluator completes running session if planned window elapsed while app died`() {
        val persisted = PersistedFocusSession(
            sessionId = "sess_done",
            state = FocusSessionState.RUNNING,
            plannedMin = 10,
            phasePlannedSec = 600,
            startedElapsedMs = 10_000L
        )
        val result = FocusRecoveryEvaluator.evaluate(
            persisted = persisted,
            currentElapsedMs = 700_000L,
            afterReboot = false
        )
        assertEquals(RecoveryOutcome.COMPLETED_WHILE_AWAY, result.outcome)
        assertEquals(FocusSessionState.COMPLETED, result.session?.state)
        assertEquals(0, result.session?.timeLeftSec)
    }

    @Test
    fun `evaluator marks strict mode broken after reboot instead of silent blocking resume`() {
        val persisted = PersistedFocusSession(
            sessionId = "sess_strict",
            state = FocusSessionState.RUNNING,
            focusKind = "Deep Focus",
            mode = "strict",
            plannedMin = 25,
            phasePlannedSec = 1500,
            timeLeftSec = 1200,
            startedElapsedMs = 500_000L,
            lastSavedWallMs = 1_000_000L
        )
        // Elapsed clock reset on reboot (currentElapsedMs < startedElapsedMs)
        val result = FocusRecoveryEvaluator.evaluate(
            persisted = persisted,
            currentElapsedMs = 15_000L,
            currentWallMs = 1_060_000L,
            afterReboot = true
        )
        assertEquals(RecoveryOutcome.INTERRUPTED_REBOOT_STRICT, result.outcome)
        assertEquals(FocusSessionState.BROKEN, result.session?.state)
    }

    @Test
    fun `evaluator restores non-strict session paused after reboot`() {
        val persisted = PersistedFocusSession(
            sessionId = "sess_normal",
            state = FocusSessionState.RUNNING,
            mode = "normal",
            plannedMin = 25,
            phasePlannedSec = 1500,
            timeLeftSec = 1000,
            startedElapsedMs = 500_000L,
            lastSavedWallMs = 2_000_000L
        )
        val result = FocusRecoveryEvaluator.evaluate(
            persisted = persisted,
            currentElapsedMs = 20_000L,
            currentWallMs = 2_100_000L, // 100s wall delta
            afterReboot = true
        )
        assertEquals(RecoveryOutcome.RESTORED_PAUSED, result.outcome)
        assertEquals(FocusSessionState.PAUSED, result.session?.state)
        assertEquals(900, result.session?.timeLeftSec)
        assertNull(FocusRecoveryEvaluator.evaluate(null).session)
    }

    @Test
    fun `permission capability matrix handles all six configurations`() {
        // 1. All denied -> NONE
        val none = FocusPermissionStatus()
        assertFalse(none.canBlockApps)
        assertEquals(BlockingCapability.NONE, none.blockingCapability)

        // 2. Accessibility only -> ACCESSIBILITY
        val a11yOnly = FocusPermissionStatus(accessibilityEnabled = true)
        assertTrue(a11yOnly.canBlockApps)
        assertEquals(BlockingCapability.ACCESSIBILITY, a11yOnly.blockingCapability)

        // 3. UsageStats only -> USAGE_STATS_FALLBACK
        val usageOnly = FocusPermissionStatus(usageAccessGranted = true)
        assertTrue(usageOnly.canBlockApps)
        assertEquals(BlockingCapability.USAGE_STATS_FALLBACK, usageOnly.blockingCapability)

        // 4. Both Accessibility & UsageStats -> prefers ACCESSIBILITY
        val both = FocusPermissionStatus(accessibilityEnabled = true, usageAccessGranted = true)
        assertTrue(both.canBlockApps)
        assertEquals(BlockingCapability.ACCESSIBILITY, both.blockingCapability)

        // 5. Notification denied does not disable blocking
        val noNotif = FocusPermissionStatus(accessibilityEnabled = true, notificationGranted = false)
        assertTrue(noNotif.canBlockApps)

        // 6. Battery exemption optional
        val noBattery = FocusPermissionStatus(usageAccessGranted = true, batteryOptimizationIgnored = false)
        assertTrue(noBattery.canBlockApps)
        assertEquals(BlockingCapability.USAGE_STATS_FALLBACK, noBattery.blockingCapability)
    }
}
