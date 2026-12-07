package com.example.clamhustel.feature.home

import com.example.clamhustel.core.network.StudySessionDto
import com.example.clamhustel.core.network.TaskDto
import com.example.clamhustel.feature.home.ui.HomePrimaryFocus
import com.example.clamhustel.feature.home.ui.resolveHomePrimaryFocus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomePrimaryFocusTest {

    private fun session(
        id: String,
        startMin: Int?,
        durationMin: Int,
        done: Boolean = false
    ) = StudySessionDto(
        _id = id,
        date = "2026-12-07",
        startMin = startMin,
        durationMin = durationMin,
        done = done
    )

    private fun task(id: String, status: String = "todo") = TaskDto(
        _id = id,
        title = "Task $id",
        status = status,
        priority = "med",
        estimatedMin = 30
    )

    @Test
    fun `active session whose start passed and end not passed is prioritized`() {
        val active = session("s1", startMin = 600, durationMin = 60) // 10:00 - 11:00
        val upcoming = session("s2", startMin = 720, durationMin = 45) // 12:00 - 12:45

        val focus = resolveHomePrimaryFocus(
            schedules = listOf(upcoming, active),
            tasks = listOf(task("t1")),
            nowMinutes = 620 // 10:20
        )

        assertTrue(focus is HomePrimaryFocus.ActiveSession)
        assertEquals("s1", (focus as HomePrimaryFocus.ActiveSession).session._id)
    }

    @Test
    fun `upcoming session selected when no active session`() {
        val past = session("s_past", startMin = 500, durationMin = 30)
        val upcoming = session("s_next", startMin = 700, durationMin = 45)

        val focus = resolveHomePrimaryFocus(
            schedules = listOf(past, upcoming),
            tasks = listOf(task("t1")),
            nowMinutes = 620
        )

        assertTrue(focus is HomePrimaryFocus.UpcomingSession)
        assertEquals("s_next", (focus as HomePrimaryFocus.UpcomingSession).session._id)
    }

    @Test
    fun `pending task selected when all sessions done or past`() {
        val doneSession = session("s1", startMin = 600, durationMin = 60, done = true)

        val focus = resolveHomePrimaryFocus(
            schedules = listOf(doneSession),
            tasks = listOf(task("t1", status = "done"), task("t2", status = "todo")),
            nowMinutes = 620
        )

        assertTrue(focus is HomePrimaryFocus.PendingTask)
        assertEquals("t2", (focus as HomePrimaryFocus.PendingTask).task._id)
    }

    @Test
    fun `empty day selected when no active sessions or pending tasks`() {
        val focus = resolveHomePrimaryFocus(
            schedules = emptyList(),
            tasks = listOf(task("t1", status = "done")),
            nowMinutes = 620
        )

        assertEquals(HomePrimaryFocus.EmptyDay, focus)
    }
}
