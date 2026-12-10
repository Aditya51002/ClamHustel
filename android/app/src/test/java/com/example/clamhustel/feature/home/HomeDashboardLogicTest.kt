package com.example.clamhustel.feature.home

import com.example.clamhustel.core.network.ChallengeDto
import com.example.clamhustel.core.network.DailyGoalDto
import com.example.clamhustel.core.network.ProgressOverviewDto
import com.example.clamhustel.core.network.StudySessionDto
import com.example.clamhustel.core.network.TaskDto
import com.example.clamhustel.core.network.WeeklyStudyMinuteDto
import com.example.clamhustel.feature.home.ui.ScheduleTasksData
import com.example.clamhustel.feature.home.ui.buildHomeTodayScheduleItems
import com.example.clamhustel.feature.home.ui.computeHomeStudyMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class HomeDashboardLogicTest {

    @Test
    fun `computeHomeStudyMetrics calculates goal percent, weekly sum, completed today, and active challenges`() {
        val overview = ProgressOverviewDto(
            xp = 420,
            level = 3,
            xpIntoLevel = 120,
            xpForNext = 200,
            streaks = emptyList(),
            activeChallenges = listOf(
                ChallengeDto("c1", progress = 2, periodStart = "2026-12-01", completedAt = null),
                ChallengeDto("c2", progress = 5, periodStart = "2026-12-01", completedAt = "2026-12-05")
            ),
            weeklyStudyMinutes = listOf(
                WeeklyStudyMinuteDto("math", totalMin = 90),
                WeeklyStudyMinuteDto("bio", totalMin = 45)
            ),
            focusMinutes = 75,
            quizAverage = 88,
            moodAverage = 4.2
        )
        val goal = DailyGoalDto(
            _id = "g1",
            userId = "u1",
            date = "2026-12-07",
            targetMin = 60,
            achievedMin = 45
        )
        val scheduleTasks = ScheduleTasksData(
            schedules = listOf(
                StudySessionDto(_id = "s1", date = "2026-12-07", startMin = 540, durationMin = 30, done = true),
                StudySessionDto(_id = "s2", date = "2026-12-07", startMin = 660, durationMin = 45, done = false)
            ),
            tasks = emptyList()
        )

        val metrics = computeHomeStudyMetrics(overview, goal, scheduleTasks)

        assertEquals(45, metrics.todayMinutes)
        assertEquals(60, metrics.dailyTargetMinutes)
        assertEquals(75, metrics.goalPercent)
        assertEquals(135, metrics.weeklyMinutes)
        assertEquals(75, metrics.focusMinutes)
        assertEquals(1, metrics.completedTodayCount)
        assertEquals(3, metrics.level)
        assertEquals(420, metrics.xp)
        assertEquals(88, metrics.quizAverage)
        assertEquals(1, metrics.activeChallengesCount)
    }

    @Test
    fun `computeHomeStudyMetrics caps goalPercent at 100 and handles zero target`() {
        val overview = ProgressOverviewDto(
            xp = 50,
            level = 1,
            xpIntoLevel = 50,
            xpForNext = 100,
            focusMinutes = 0,
            quizAverage = 0,
            moodAverage = 0.0
        )
        val zeroGoal = DailyGoalDto("g0", "u1", "2026-12-07", targetMin = 0, achievedMin = 20)
        val zeroMetrics = computeHomeStudyMetrics(overview, zeroGoal, null)
        assertEquals(0, zeroMetrics.goalPercent)

        val exceededGoal = DailyGoalDto("g2", "u1", "2026-12-07", targetMin = 30, achievedMin = 90)
        val exceededMetrics = computeHomeStudyMetrics(overview, exceededGoal, null)
        assertEquals(100, exceededMetrics.goalPercent)
    }

    @Test
    fun `buildHomeTodayScheduleItems prioritizes sorted sessions and caps list at limit`() {
        val today = LocalDate.of(2026, 12, 7)
        val todayMillis = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val tomorrowMillis = today.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        val sessions = listOf(
            StudySessionDto(_id = "s2", title = "Biology", date = "2026-12-07", startMin = 720, durationMin = 45, done = false),
            StudySessionDto(_id = "s1", title = "Math", date = "2026-12-07", startMin = 540, durationMin = 30, done = true)
        )
        val tasks = listOf(
            TaskDto(_id = "t1", title = "Read Chapter 4", status = "todo", priority = "high", estimatedMin = 25, dueAt = todayMillis),
            TaskDto(_id = "t2", title = "Lab report", status = "todo", priority = "med", estimatedMin = 40, dueAt = todayMillis),
            TaskDto(_id = "t3", title = "Tomorrow task", status = "todo", priority = "low", estimatedMin = 15, dueAt = tomorrowMillis)
        )

        val (items, totalCount) = buildHomeTodayScheduleItems(sessions, tasks, today, limit = 3)

        assertEquals(3, items.size)
        assertEquals(4, totalCount)
        assertEquals("Math", items[0].title)
        assertTrue(items[0].isDone)
        assertEquals("09:00 · 30 min", items[0].subtitle)
        assertEquals("Biology", items[1].title)
        assertFalse(items[1].isDone)
        assertEquals("Read Chapter 4", items[2].title)
    }
}
