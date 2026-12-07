package com.example.clamhustel.feature.focus

import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import com.example.clamhustel.feature.focus.domain.FocusSessionState
import com.example.clamhustel.feature.focus.domain.PomodoroConfig
import com.example.clamhustel.feature.focus.domain.PomodoroPhase
import com.example.clamhustel.feature.focus.domain.shouldBlock
import org.junit.Assert.*
import org.junit.Test

class FocusSessionManagerTest {

    @Test
    fun `normal mode state transitions and pause work`() {
        val manager = FocusSessionManager("normal", 25)
        assertEquals(FocusSessionState.IDLE, manager.getState().state)

        manager.start()
        assertEquals(FocusSessionState.RUNNING, manager.getState().state)

        manager.pause()
        assertEquals(FocusSessionState.PAUSED, manager.getState().state)

        manager.resume()
        assertEquals(FocusSessionState.RUNNING, manager.getState().state)

        val ended = manager.requestEndEarly()
        assertTrue(ended)
        assertEquals(FocusSessionState.BROKEN, manager.getState().state)
    }

    @Test
    fun `strict mode prevents pause and requires confirmation phrase to end`() {
        val manager = FocusSessionManager("strict", 25)
        manager.start()
        assertEquals(FocusSessionState.RUNNING, manager.getState().state)

        // Pause should be ignored in strict mode
        manager.pause()
        assertEquals(FocusSessionState.RUNNING, manager.getState().state)

        // Requesting end early should require cooldown / confirmation phrase
        val ended = manager.requestEndEarly()
        assertFalse(ended)
        assertTrue(manager.getState().requiresCooldown)

        // Wrong phrase fails
        val wrongConfirm = manager.confirmStrictEnd("WRONG")
        assertFalse(wrongConfirm)
        assertEquals(FocusSessionState.RUNNING, manager.getState().state)

        // Correct phrase succeeds
        val rightConfirm = manager.confirmStrictEnd("I AM FOCUSED")
        assertTrue(rightConfirm)
        assertEquals(FocusSessionState.BROKEN, manager.getState().state)
    }

    @Test
    fun `shouldBlock table logic`() {
        val allowlist = listOf("com.example.clamhustel", "com.android.settings")
        val blockedList = listOf("com.instagram.android", "com.tiktok.app")

        assertFalse(shouldBlock("com.example.clamhustel", blockedList, allowlist))
        assertFalse(shouldBlock("com.android.settings", blockedList, allowlist))
        assertTrue(shouldBlock("com.instagram.android", blockedList, allowlist))
        assertTrue(shouldBlock("com.tiktok.app", blockedList, allowlist))
        assertFalse(shouldBlock("com.whatsapp", blockedList, allowlist))
    }

    @Test
    fun `shouldBlock with custom allowlist and blocked list`() {
        val manager = FocusSessionManager("normal", 25)
        val customAllowlist = listOf("com.example.clamhustel", "com.android.systemui")
        val customBlocked = listOf("com.instagram.android")

        assertFalse(manager.shouldBlock("com.example.clamhustel", customBlocked, customAllowlist))
        assertFalse(manager.shouldBlock("com.android.systemui", customBlocked, customAllowlist))
        assertTrue(manager.shouldBlock("com.instagram.android", customBlocked, customAllowlist))
        assertFalse(manager.shouldBlock("com.unknown.app", customBlocked, customAllowlist))
    }

    @Test
    fun `remaining time calculation from startedAt and plannedMin`() {
        val now = System.currentTimeMillis()
        val plannedMin = 10
        val manager = FocusSessionManager("normal", plannedMin)
        manager.start(startedAt = now, plannedMin = plannedMin)

        val state = manager.getState()
        assertEquals(now, state.startedAt)
        assertEquals(plannedMin, state.plannedMin)
        assertEquals(plannedMin * 60, state.timeLeftSec)
    }

    @Test
    fun `isSessionActive is true when running while isBlockingActive requires Deep Focus and FOCUS phase`() {
        val manager = FocusSessionManager("normal", 25)
        assertFalse(manager.isSessionActive())
        assertFalse(manager.isBlockingActive())

        // Pomodoro running must NOT activate Deep Focus app blocking
        manager.start(startedAt = 1_000L, plannedMin = 25, focusKind = "Pomodoro", elapsedNowMs = 10_000L)
        assertTrue(manager.isSessionActive())
        assertFalse(manager.isBlockingActive())

        // Break phase must not trigger app blocking even while running
        manager.advancePomodoroPhase(elapsedNowMs = 200_000L, wallNowMs = 200_000L)
        assertEquals(PomodoroPhase.SHORT_BREAK, manager.getState().pomodoroPhase)
        assertTrue(manager.isSessionActive())
        assertFalse(manager.isBlockingActive())

        // Deep Focus running + FOCUS phase activates blocking, paused disables blocking
        manager.start(startedAt = 300_000L, plannedMin = 45, focusKind = "Deep Focus", elapsedNowMs = 300_000L)
        assertTrue(manager.isSessionActive())
        assertTrue(manager.isBlockingActive())

        manager.pause(elapsedNowMs = 360_000L)
        assertFalse(manager.isSessionActive())
        assertFalse(manager.isBlockingActive())

        manager.resume(elapsedNowMs = 420_000L)
        assertTrue(manager.isSessionActive())
        assertTrue(manager.isBlockingActive())
    }

    @Test
    fun `syncMonotonic subtracts pause duration accurately and completes when elapsed`() {
        val manager = FocusSessionManager("normal", 1)
        manager.start(
            startedAt = 5_000_000L,
            plannedMin = 1,
            pomodoroConfig = PomodoroConfig(focusMin = 1),
            elapsedNowMs = 10_000L
        )

        // 20s active elapsed -> 40s left
        val after20s = manager.syncMonotonic(elapsedNowMs = 30_000L)
        assertEquals(40, after20s.timeLeftSec)
        assertEquals(20, after20s.elapsedSec)

        // Pause for 50s monotonic; should remain at 40s left upon resume
        manager.pause(elapsedNowMs = 30_000L)
        manager.resume(elapsedNowMs = 80_000L)
        val rightAfterResume = manager.syncMonotonic(elapsedNowMs = 80_000L)
        assertEquals(40, rightAfterResume.timeLeftSec)

        // Another 40s active -> completes at elapsedNowMs = 120_000L
        val completed = manager.syncMonotonic(elapsedNowMs = 120_000L)
        assertEquals(FocusSessionState.COMPLETED, completed.state)
        assertEquals(0, completed.timeLeftSec)
    }

    @Test
    fun `non-blocking cached check respects runtime allowlist and pause state`() {
        val manager = FocusSessionManager("normal", 25)
        manager.updateBlockedAppsCache(setOf("com.instagram.android", "com.android.settings"))
        manager.start(focusKind = "Deep Focus", elapsedNowMs = 1_000L)

        assertTrue(manager.isBlockingActive() && manager.shouldBlock("com.instagram.android"))
        // System settings is allowlisted safely even if mistakenly added to blocked cache
        assertFalse(manager.shouldBlock("com.android.settings"))
        assertFalse(manager.shouldBlock("com.android.systemui"))

        manager.pause(elapsedNowMs = 2_000L)
        assertFalse(manager.isBlockingActive())
    }

    @Test
    fun `deep focus blocks all selected apps until timer completes then returns to normal`() {
        val manager = FocusSessionManager("strict", 1)
        val selected = setOf("com.instagram.android", "com.zhiliaoapp.musically", "com.google.android.youtube")
        manager.updateBlockedAppsCache(selected)

        manager.start(
            startedAt = 10_000L,
            plannedMin = 1,
            focusKind = "Deep Focus",
            mode = "strict",
            elapsedNowMs = 1_000L
        )
        selected.forEach { pkg ->
            assertTrue("Expected $pkg blocked while timer active", manager.isBlockingActive() && manager.shouldBlock(pkg))
        }

        // Complete the timer -> blocking immediately turns off so apps return to normal
        val finished = manager.syncMonotonic(elapsedNowMs = 61_000L)
        assertEquals(FocusSessionState.COMPLETED, finished.state)
        assertFalse(manager.isBlockingActive())
        manager.resetToIdle()
        assertEquals(FocusSessionState.IDLE, manager.getState().state)
        assertFalse(manager.isBlockingActive())
    }
}
