package com.example.clamhustel.feature.focus

import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import com.example.clamhustel.feature.focus.domain.FocusSessionState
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
}
