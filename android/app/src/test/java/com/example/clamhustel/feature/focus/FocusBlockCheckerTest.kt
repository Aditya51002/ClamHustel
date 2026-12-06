package com.example.clamhustel.feature.focus

import com.example.clamhustel.feature.focus.domain.shouldBlock
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusBlockCheckerTest {

    private val defaultAllowlist = listOf(
        "com.example.clamhustel",
        "com.android.launcher3",
        "com.google.android.dialer",
        "com.google.android.apps.messaging"
    )

    @Test
    fun `allowlist packages are never blocked`() {
        val blocked = listOf("com.instagram.android", "com.facebook.katana")
        assertFalse(shouldBlock("com.example.clamhustel", blocked, defaultAllowlist))
        assertFalse(shouldBlock("com.android.launcher3", blocked, defaultAllowlist))
    }

    @Test
    fun `packages in blocked list are blocked`() {
        val blocked = listOf("com.instagram.android", "com.facebook.katana")
        assertTrue(shouldBlock("com.instagram.android", blocked, defaultAllowlist))
    }

    @Test
    fun `packages not in blocked list are not blocked`() {
        val blocked = listOf("com.instagram.android")
        assertFalse(shouldBlock("com.whatsapp", blocked, defaultAllowlist))
    }
}
