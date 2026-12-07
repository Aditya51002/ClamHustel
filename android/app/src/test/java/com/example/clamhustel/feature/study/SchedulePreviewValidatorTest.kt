package com.example.clamhustel.feature.study

import com.example.clamhustel.core.network.AvailabilityDto
import com.example.clamhustel.core.network.SessionRequest
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.domain.SchedulePreviewValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SchedulePreviewValidatorTest {

    private val monToFriAvailability = (1..5).map { day ->
        AvailabilityDto(day = day, startMin = 540, endMin = 1020)
    }

    @Test
    fun `valid dates within planning period are preserved`() {
        val start = LocalDate.of(2026, 12, 7) // Monday
        val input = listOf(
            SessionRequest("s1", null, "2026-12-07", 540, 60, "Math", false),
            SessionRequest("s1", null, "2026-12-09", 660, 45, "Physics", false)
        )

        val result = SchedulePreviewValidator.normalizeAndValidate(input, start, 7, monToFriAvailability)

        assertEquals(listOf("2026-12-07", "2026-12-09"), result.map { it.date })
        assertEquals(listOf(540, 660), result.map { it.startMin })
    }

    @Test
    fun `stale 2023 dates are mapped across available days in planning period`() {
        val start = LocalDate.of(2026, 12, 7) // Monday
        val input = listOf(
            SessionRequest("s1", null, "2023-10-01", 540, 60, "Day 1", false),
            SessionRequest("s1", null, "2023-10-02", 600, 60, "Day 2", false),
            SessionRequest("s1", null, "2023-10-03", 720, 60, "Day 3", false)
        )

        val result = SchedulePreviewValidator.normalizeAndValidate(input, start, 7, monToFriAvailability)

        assertEquals(listOf("2026-12-07", "2026-12-08", "2026-12-09"), result.map { it.date })
        assertTrue(result.all { LocalDate.parse(it.date).dayOfWeek.value in 1..5 })
    }

    @Test
    fun `weekend start skips unavailable days to Monday through Friday`() {
        val saturdayStart = LocalDate.of(2026, 12, 12) // Saturday
        val input = listOf(
            SessionRequest("s1", null, "2023-10-01", 540, 60, "Session 1", false),
            SessionRequest("s1", null, "2023-10-02", 600, 60, "Session 2", false)
        )

        val result = SchedulePreviewValidator.normalizeAndValidate(input, saturdayStart, 7, monToFriAvailability)

        assertEquals(listOf("2026-12-14", "2026-12-15"), result.map { it.date })
    }

    @Test
    fun `invalid durations, malformed dates, and out-of-window times are handled`() {
        val start = LocalDate.of(2026, 12, 7)
        val input = listOf(
            SessionRequest("s1", null, "not-a-date", 540, 60, "Bad date", false),
            SessionRequest("s1", null, "2026-12-07", 540, 0, "Zero duration", false),
            SessionRequest("s1", null, "2026-12-07", 300, 60, "Clamped start", false)
        )

        val result = SchedulePreviewValidator.normalizeAndValidate(input, start, 7, monToFriAvailability)

        assertEquals(1, result.size)
        assertEquals("2026-12-07", result[0].date)
        assertEquals(540, result[0].startMin)
    }

    @Test
    fun `validateDraftPlan detects internal overlap, existing overlap, exam date cutoff, and daily limit`() {
        val today = LocalDate.of(2026, 12, 7)
        val availability = listOf(
            AvailabilityDto(day = 1, startMin = 1020, endMin = 1260), // Mon 17:00-21:00
            AvailabilityDto(day = 2, startMin = 1020, endMin = 1260)  // Tue 17:00-21:00
        )
        val existing = listOf(
            StudySessionEntity(
                localId = 1,
                subjectId = "s1",
                taskId = null,
                date = "2026-12-08",
                startMin = 1020,
                durationMin = 60,
                goal = "Saved",
                source = "manual",
                done = false
            )
        )
        val draftSessions = listOf(
            SessionRequest("s1", null, "2026-12-07", 1020, 60, "Mon 1"),
            SessionRequest("s1", null, "2026-12-07", 1050, 60, "Mon overlaps 1"),
            SessionRequest("s1", null, "2026-12-08", 1030, 60, "Overlaps existing"),
            SessionRequest("s1", null, "2026-12-09", 1020, 60, "Unavailable Wed + after exam")
        )

        val validation = SchedulePreviewValidator.validateDraftPlan(
            sessions = draftSessions,
            today = today,
            startDate = today,
            horizonDays = 5,
            availability = availability,
            maxDailyMinutes = 90,
            subjectExamDates = mapOf("s1" to LocalDate.of(2026, 12, 8)),
            validSubjectIds = setOf("s1"),
            existingSessions = existing
        )

        assertFalse(validation.isValid)
        assertEquals(setOf(0, 1, 2, 3), validation.conflictingIndices)
        assertTrue(validation.errors.any { it.contains("Overlapping") })
        assertTrue(validation.errors.any { it.contains("already saved session") })
        assertTrue(validation.errors.any { it.contains("after exam date") })
    }

    @Test
    fun `validateDraftPlan passes when edited draft satisfies all rules`() {
        val today = LocalDate.of(2026, 12, 7)
        val availability = listOf(
            AvailabilityDto(day = 1, startMin = 1020, endMin = 1200),
            AvailabilityDto(day = 2, startMin = 1020, endMin = 1200)
        )
        val draftSessions = listOf(
            SessionRequest("s1", null, "2026-12-07", 1020, 60, "Linear Algebra"),
            SessionRequest("s2", null, "2026-12-08", 1080, 60, "Organic Chem")
        )

        val validation = SchedulePreviewValidator.validateDraftPlan(
            sessions = draftSessions,
            today = today,
            startDate = today,
            horizonDays = 5,
            availability = availability,
            maxDailyMinutes = 120,
            validSubjectIds = setOf("s1", "s2")
        )

        assertTrue(validation.isValid)
        assertTrue(validation.errors.isEmpty())
        assertTrue(validation.conflictingIndices.isEmpty())
    }
}
