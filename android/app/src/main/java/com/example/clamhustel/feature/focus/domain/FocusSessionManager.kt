package com.example.clamhustel.feature.focus.domain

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
    val requiresCooldown: Boolean = false
)

class FocusSessionManager(
    initialMode: String = "normal",
    initialPlannedMin: Int = 25
) {
    private var sessionState = FocusSessionSessionState(
        mode = initialMode,
        plannedMin = initialPlannedMin,
        timeLeftSec = initialPlannedMin * 60
    )

    fun getState(): FocusSessionSessionState = sessionState

    fun start() {
        sessionState = sessionState.copy(state = FocusSessionState.RUNNING)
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
}
