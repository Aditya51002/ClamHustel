package com.example.clamhustel.feature.focus

import com.example.clamhustel.feature.focus.domain.PomodoroConfig
import com.example.clamhustel.feature.focus.domain.PomodoroEngine
import com.example.clamhustel.feature.focus.domain.PomodoroPhase
import org.junit.Assert.assertEquals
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
    }
}
