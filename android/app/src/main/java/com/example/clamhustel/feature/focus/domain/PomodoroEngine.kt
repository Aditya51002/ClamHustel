package com.example.clamhustel.feature.focus.domain

enum class PomodoroPhase {
    FOCUS, SHORT_BREAK, LONG_BREAK;

    val isBreak: Boolean
        get() = this == SHORT_BREAK || this == LONG_BREAK
}

data class PomodoroState(
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val timeLeftSec: Int = 25 * 60,
    val isRunning: Boolean = false,
    val cycleCount: Int = 0
)

data class PomodoroConfig(
    val focusMin: Int = 25,
    val shortBreakMin: Int = 5,
    val longBreakMin: Int = 15,
    val cyclesBeforeLongBreak: Int = 4
)

class PomodoroEngine(
    private val config: PomodoroConfig = PomodoroConfig()
) {
    private var state = PomodoroState(timeLeftSec = config.focusMin * 60)

    fun getState(): PomodoroState = state

    fun restore(phase: PomodoroPhase, timeLeftSec: Int, isRunning: Boolean, cycleCount: Int): PomodoroState {
        state = PomodoroState(
            phase = phase,
            timeLeftSec = timeLeftSec.coerceAtLeast(0),
            isRunning = isRunning,
            cycleCount = cycleCount.coerceAtLeast(0)
        )
        return state
    }

    fun start(): PomodoroState {
        state = state.copy(isRunning = true)
        return state
    }

    fun pause(): PomodoroState {
        state = state.copy(isRunning = false)
        return state
    }

    fun reset(): PomodoroState {
        state = PomodoroState(
            phase = PomodoroPhase.FOCUS,
            timeLeftSec = config.focusMin * 60,
            isRunning = false,
            cycleCount = 0
        )
        return state
    }

    fun tick(elapsedSec: Int = 1): PomodoroState {
        if (!state.isRunning) return state

        val newTime = state.timeLeftSec - elapsedSec
        if (newTime > 0) {
            state = state.copy(timeLeftSec = newTime)
        } else {
            transitionToNextPhase()
        }
        return state
    }

    fun skip(): PomodoroState {
        transitionToNextPhase()
        return state
    }

    private fun transitionToNextPhase() {
        val cyclesTarget = config.cyclesBeforeLongBreak.coerceAtLeast(1)
        when (state.phase) {
            PomodoroPhase.FOCUS -> {
                val nextCycles = state.cycleCount + 1
                if (nextCycles >= cyclesTarget) {
                    state = state.copy(
                        phase = PomodoroPhase.LONG_BREAK,
                        timeLeftSec = config.longBreakMin * 60,
                        cycleCount = nextCycles
                    )
                } else {
                    state = state.copy(
                        phase = PomodoroPhase.SHORT_BREAK,
                        timeLeftSec = config.shortBreakMin * 60,
                        cycleCount = nextCycles
                    )
                }
            }
            PomodoroPhase.SHORT_BREAK, PomodoroPhase.LONG_BREAK -> {
                val resetCycles = if (state.phase == PomodoroPhase.LONG_BREAK) 0 else state.cycleCount
                state = state.copy(
                    phase = PomodoroPhase.FOCUS,
                    timeLeftSec = config.focusMin * 60,
                    cycleCount = resetCycles
                )
            }
        }
    }
}
