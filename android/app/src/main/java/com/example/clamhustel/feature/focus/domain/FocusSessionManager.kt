package com.example.clamhustel.feature.focus.domain

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import android.telecom.TelecomManager
import com.example.clamhustel.core.datastore.UserPreferencesManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

enum class FocusSessionState {
    IDLE, RUNNING, PAUSED, COMPLETED, BROKEN
}

data class FocusSessionSessionState(
    val state: FocusSessionState = FocusSessionState.IDLE,
    val mode: String = "normal",
    val plannedMin: Int = 25,
    val timeLeftSec: Int = 25 * 60,
    val elapsedSec: Int = 0,
    val distractionCount: Int = 0,
    val requiresCooldown: Boolean = false,
    val startedAt: Long = 0L
)

@Singleton
class FocusSessionManager @Inject constructor(
    @ApplicationContext private val context: Context?,
    private val userPreferencesManager: UserPreferencesManager?
) {
    constructor(initialMode: String = "normal", initialPlannedMin: Int = 25) : this(null, null) {
        sessionState = sessionState.copy(
            mode = initialMode,
            plannedMin = initialPlannedMin,
            timeLeftSec = initialPlannedMin * 60
        )
    }

    private var sessionState = FocusSessionSessionState()

    fun getState(): FocusSessionSessionState = sessionState

    fun isSessionActive(): Boolean {
        if (sessionState.state == FocusSessionState.RUNNING) return true
        if (sessionState.startedAt > 0 && sessionState.plannedMin > 0) {
            val endTime = sessionState.startedAt + sessionState.plannedMin * 60 * 1000L
            return System.currentTimeMillis() < endTime && sessionState.state != FocusSessionState.COMPLETED && sessionState.state != FocusSessionState.BROKEN
        }
        return false
    }

    fun start(startedAt: Long = System.currentTimeMillis(), plannedMin: Int = sessionState.plannedMin) {
        sessionState = sessionState.copy(
            state = FocusSessionState.RUNNING,
            startedAt = startedAt,
            plannedMin = plannedMin,
            timeLeftSec = plannedMin * 60
        )
    }

    fun pause() {
        if (sessionState.mode == "strict") return
        if (sessionState.state == FocusSessionState.RUNNING) {
            sessionState = sessionState.copy(state = FocusSessionState.PAUSED)
        }
    }

    fun resume() {
        if (sessionState.state == FocusSessionState.PAUSED) {
            sessionState = sessionState.copy(state = FocusSessionState.RUNNING)
        }
    }

    fun tick(sec: Int = 1): FocusSessionSessionState {
        if (sessionState.state != FocusSessionState.RUNNING) return sessionState
        val newTime = sessionState.timeLeftSec - sec
        val newElapsed = sessionState.elapsedSec + sec
        if (newTime <= 0) {
            sessionState = sessionState.copy(
                timeLeftSec = 0,
                elapsedSec = newElapsed,
                state = FocusSessionState.COMPLETED
            )
        } else {
            sessionState = sessionState.copy(
                timeLeftSec = newTime,
                elapsedSec = newElapsed
            )
        }
        return sessionState
    }

    fun addDistraction(count: Int = 1) {
        sessionState = sessionState.copy(distractionCount = sessionState.distractionCount + count)
    }

    fun requestEndEarly(): Boolean {
        if (sessionState.mode == "strict") {
            sessionState = sessionState.copy(requiresCooldown = true)
            return false
        } else {
            sessionState = sessionState.copy(state = FocusSessionState.BROKEN)
            return true
        }
    }

    fun confirmStrictEnd(phrase: String): Boolean {
        if (phrase.trim().uppercase() == "I AM FOCUSED") {
            sessionState = sessionState.copy(state = FocusSessionState.BROKEN, requiresCooldown = false)
            return true
        }
        return false
    }

    fun completeManually() {
        sessionState = sessionState.copy(state = FocusSessionState.COMPLETED)
    }

    fun shouldBlock(pkg: String, customBlocked: List<String>? = null, customAllowlist: List<String>? = null): Boolean {
        val allowlist = customAllowlist ?: buildRuntimeAllowlist()
        val blocked = customBlocked ?: runBlocking {
            try {
                userPreferencesManager?.blockedAppsFlow?.first()?.toList() ?: listOf(
                    "com.instagram.android",
                    "com.facebook.katana",
                    "com.twitter.android",
                    "com.zhiliaoapp.musically"
                )
            } catch (_: Exception) {
                emptyList()
            }
        }
        if (allowlist.contains(pkg)) return false
        return blocked.contains(pkg)
    }

    private fun buildRuntimeAllowlist(): List<String> {
        val list = mutableListOf<String>()
        context?.let { ctx ->
            list.add(ctx.packageName)
            try {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                val resolveInfo = ctx.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
                resolveInfo?.activityInfo?.packageName?.let { list.add(it) }
            } catch (_: Exception) {}

            try {
                val telecomManager = ctx.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
                telecomManager?.defaultDialerPackage?.let { list.add(it) }
            } catch (_: Exception) {}

            try {
                Telephony.Sms.getDefaultSmsPackage(ctx)?.let { list.add(it) }
            } catch (_: Exception) {}
        }
        list.add("com.android.systemui")
        return list
    }
}
