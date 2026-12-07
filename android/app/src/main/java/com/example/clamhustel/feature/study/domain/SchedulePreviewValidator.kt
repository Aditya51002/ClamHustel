package com.example.clamhustel.feature.study.domain

import com.example.clamhustel.core.network.AvailabilityDto
import com.example.clamhustel.core.network.SessionRequest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object SchedulePreviewValidator {

    /**
     * Validates generated AI schedule sessions against the requested planning period and
     * availability windows. If the backend returns stale/out-of-window dates (e.g. from an
     * unanchored prompt), relative multi-day offsets are mapped onto valid availability dates
     * within [startDate, startDate + horizonDays - 1].
     */
    fun normalizeAndValidate(
        sessions: List<SessionRequest>,
        startDate: LocalDate,
        horizonDays: Int,
        availability: List<AvailabilityDto>
    ): List<SessionRequest> {
        if (sessions.isEmpty() || horizonDays <= 0) return emptyList()

        val endDate = startDate.plusDays((horizonDays - 1).toLong())
        val parsed = sessions.mapNotNull { session ->
            if (session.durationMin <= 0 || session.startMin < 0 || session.startMin >= 1440) {
                return@mapNotNull null
            }
            val parsedDate = runCatching {
                LocalDate.parse(session.date.take(10), DateTimeFormatter.ISO_LOCAL_DATE)
            }.getOrNull() ?: return@mapNotNull null
            session to parsedDate
        }
        if (parsed.isEmpty()) return emptyList()

        val availabilityByDay = availability.associateBy { normalizeDayOfWeek(it.day) }
        val availableDaysInWindow = (0 until horizonDays)
            .map { startDate.plusDays(it.toLong()) }
            .filter { date -> availabilityByDay.isEmpty() || date.dayOfWeek.value in availabilityByDay }
            .ifEmpty { (0 until horizonDays).map { startDate.plusDays(it.toLong()) } }

        val allWithinWindow = parsed.all { (_, date) -> !date.isBefore(startDate) && !date.isAfter(endDate) }
        if (allWithinWindow) {
            return parsed.map { (session, date) ->
                clampToAvailability(session, date, availabilityByDay[date.dayOfWeek.value])
            }
        }

        val distinctSortedDates = parsed.map { it.second }.distinct().sorted()
        val firstDate = distinctSortedDates.first()
        val mappedBySourceDate = distinctSortedDates.associateWith { sourceDate ->
            val offset = ChronoUnit.DAYS.between(firstDate, sourceDate).toInt().coerceAtLeast(0)
            availableDaysInWindow[offset.coerceAtMost(availableDaysInWindow.lastIndex)]
        }

        return parsed.map { (session, sourceDate) ->
            val targetDate = mappedBySourceDate[sourceDate] ?: availableDaysInWindow.first()
            clampToAvailability(session, targetDate, availabilityByDay[targetDate.dayOfWeek.value])
        }
    }

    private fun normalizeDayOfWeek(day: Int): Int = when (day) {
        0 -> 7 // 0 = Sunday -> ISO 7
        in 1..7 -> day
        else -> ((day % 7) + 7) % 7
    }

    private fun clampToAvailability(
        session: SessionRequest,
        targetDate: LocalDate,
        window: AvailabilityDto?
    ): SessionRequest {
        val clampedStart = if (window != null) {
            val maxStart = (window.endMin - session.durationMin).coerceAtLeast(window.startMin)
            session.startMin.coerceIn(window.startMin, maxStart)
        } else {
            session.startMin.coerceIn(0, (1440 - session.durationMin).coerceAtLeast(0))
        }
        return session.copy(
            date = targetDate.format(DateTimeFormatter.ISO_LOCAL_DATE),
            startMin = clampedStart
        )
    }
}
