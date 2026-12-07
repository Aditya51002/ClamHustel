package com.example.clamhustel.feature.focus

import com.example.clamhustel.feature.focus.domain.PomodoroConfig
import com.example.clamhustel.feature.focus.domain.PomodoroEngine
import com.example.clamhustel.feature.focus.domain.PomodoroPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PomodoroEngineTest {

    @Test
    fun `initial state is focus phase`() {
        val engine = PomodoroEngine(PomodoroConfig(focusMin = 25))
        assertEquals(PomodoroPhase.FOCUS, engine.getState().phase)
        assertEquals(25 * 60, engine.getState().timeLeftSec)
    }

    @Test
    fun `tick decrements time when running`() {
        val engine = PomodoroEngine(PomodoroConfig(focusMin = 25))
        engine.start()
        val state = engine.tick(10)
        assertEquals(25 * 60 - 10, state.timeLeftSec)
        assertTrue(state.isRunning)
    }

    @Test
    fun `timer transitions to short break when focus ends`() {
        val engine = PomodoroEngine(PomodoroConfig(focusMin = 1, shortBreakMin = 5))
        engine.start()
        val state = engine.tick(60) // complete 1 minute focus
        assertEquals(PomodoroPhase.SHORT_BREAK, state.phase)
        assertEquals(5 * 60, state.timeLeftSec)
    }

    @Test
    fun `skip transitions immediately to next phase`() {
        val engine = PomodoroEngine(PomodoroConfig(focusMin = 25, shortBreakMin = 5))
        val state = engine.skip()
        assertEquals(PomodoroPhase.SHORT_BREAK, state.phase)
        assertTrue(state.phase.isBreak)
    }

    @Test
    fun `full 4-cycle progression triggers long break then resets cycle count`() {
        val engine = PomodoroEngine(
            PomodoroConfig(focusMin = 1, shortBreakMin = 2, longBreakMin = 5, cyclesBeforeLongBreak = 4)
        )
        engine.start()

        // Cycles 1, 2, 3 -> SHORT_BREAK
        repeat(3) { cycleIdx ->
            assertEquals(PomodoroPhase.FOCUS, engine.getState().phase)
            assertFalse(engine.getState().phase.isBreak)
            val breakState = engine.tick(60)
            assertEquals(PomodoroPhase.SHORT_BREAK, breakState.phase)
            assertEquals(cycleIdx + 1, breakState.cycleCount)
            assertEquals(2 * 60, breakState.timeLeftSec)

            val backToFocus = engine.tick(2 * 60)
            assertEquals(PomodoroPhase.FOCUS, backToFocus.phase)
        }

        // Cycle 4 -> LONG_BREAK
        val longBreak = engine.tick(60)
        assertEquals(PomodoroPhase.LONG_BREAK, longBreak.phase)
        assertEquals(5 * 60, longBreak.timeLeftSec)
        assertEquals(4, longBreak.cycleCount)

        // Long break finishes -> new cycle 0 FOCUS
        val restartedFocus = engine.tick(5 * 60)
        assertEquals(PomodoroPhase.FOCUS, restartedFocus.phase)
        assertEquals(0, restartedFocus.cycleCount)
    }

    @Test
    fun `restore and reset work deterministically with custom cycle threshold`() {
        val engine = PomodoroEngine(PomodoroConfig(focusMin = 30, shortBreakMin = 5, longBreakMin = 15, cyclesBeforeLongBreak = 2))
        engine.restore(PomodoroPhase.FOCUS, timeLeftSec = 10, isRunning = true, cycleCount = 1)
        val next = engine.tick(10)
        assertEquals(PomodoroPhase.LONG_BREAK, next.phase)

        val reset = engine.reset()
        assertEquals(PomodoroPhase.FOCUS, reset.phase)
        assertEquals(30 * 60, reset.timeLeftSec)
        assertEquals(0, reset.cycleCount)
        assertFalse(reset.isRunning)
    }
}
