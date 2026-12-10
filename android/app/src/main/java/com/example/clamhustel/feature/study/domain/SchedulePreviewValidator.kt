package com.example.clamhustel.feature.study.domain

import com.example.clamhustel.core.network.AvailabilityDto
import com.example.clamhustel.core.network.SessionRequest
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.StudySessionStatus
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class DraftValidationResult(
    val isValid: Boolean,
    val errors: List<String> = emptyList(),
    val conflictingIndices: Set<Int> = emptySet()
)

object SchedulePreviewValidator {

    /**
     * Validates generated AI schedule sessions against the requested planning period and
     * availability windows. If the backend returns stale/out-of-window dates, relative
     * multi-day offsets are mapped onto valid availability dates within [startDate, endDate].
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
            val parsedDate = parseIsoDate(session.date) ?: return@mapNotNull null
            session to parsedDate
        }
        if (parsed.isEmpty()) return emptyList()

        val availabilityByDay = availability.groupBy { normalizeDayOfWeek(it.day) }
        val availableDaysInWindow = (0 until horizonDays)
            .map { startDate.plusDays(it.toLong()) }
            .filter { date -> availabilityByDay.isEmpty() || date.dayOfWeek.value in availabilityByDay }
            .ifEmpty { (0 until horizonDays).map { startDate.plusDays(it.toLong()) } }

        val allWithinWindow = parsed.all { (_, date) -> !date.isBefore(startDate) && !date.isAfter(endDate) }
        if (allWithinWindow) {
            return parsed.map { (session, date) ->
                clampToAvailability(session, date, availabilityByDay[date.dayOfWeek.value]?.firstOrNull())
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
            clampToAvailability(session, targetDate, availabilityByDay[targetDate.dayOfWeek.value]?.firstOrNull())
        }
    }

    /**
     * Validates an edited draft plan against time bounds, availability windows, daily study
     * caps (including existing active sessions), minimum breaks, exam dates, internal overlaps,
     * and already persisted study sessions.
     */
    fun validateDraftPlan(
        sessions: List<SessionRequest>,
        today: LocalDate = LocalDate.now(),
        startDate: LocalDate? = null,
        horizonDays: Int? = null,
        availability: List<AvailabilityDto> = emptyList(),
        maxDailyMinutes: Int? = null,
        breakMinutes: Int = 0,
        targetExamDate: LocalDate? = null,
        subjectExamDates: Map<String, LocalDate> = emptyMap(),
        validSubjectIds: Set<String>? = null,
        existingSessions: List<StudySessionEntity> = emptyList()
    ): DraftValidationResult {
        if (sessions.isEmpty()) {
            return DraftValidationResult(
                isValid = false,
                errors = listOf("Draft must contain at least one study session.")
            )
        }

        val errors = mutableListOf<String>()
        val conflictingIndices = mutableSetOf<Int>()
        val availabilityByDay = availability.groupBy { normalizeDayOfWeek(it.day) }
        val activeExistingByDate = existingSessions
            .filter { it.status !in setOf(StudySessionStatus.CANCELLED, StudySessionStatus.MISSED) }
            .groupBy { it.date }
        val horizonEnd = if (startDate != null && horizonDays != null && horizonDays > 0) {
            startDate.plusDays((horizonDays - 1).toLong())
        } else null

        val acceptedByDate = mutableMapOf<String, MutableList<Pair<Int, SessionRequest>>>()
        val dailyMinutes = mutableMapOf<String, Int>()
        activeExistingByDate.forEach { (dateKey, dayList) ->
            val existingSum = dayList.sumOf { it.durationMin }
            if (existingSum > 0) {
                dailyMinutes[dateKey] = existingSum
            }
        }

        val minBreak = breakMinutes.coerceAtLeast(0)
        val sortedIndexed = sessions.mapIndexed { idx, s -> idx to s }
            .sortedWith(compareBy<Pair<Int, SessionRequest>> { it.second.date }.thenBy { it.second.startMin })

        sortedIndexed.forEach { (index, session) ->
            if (validSubjectIds != null && session.subjectId !in validSubjectIds) {
                errors += "Session ${index + 1} references an unknown subject."
                conflictingIndices += index
                return@forEach
            }

            if (session.durationMin <= 0 || session.durationMin > 480) {
                errors += "Session '${session.title ?: session.goal ?: index + 1}' must be between 1 and 480 minutes."
                conflictingIndices += index
                return@forEach
            }

            val endMin = session.startMin + session.durationMin
            if (session.startMin < 0 || session.startMin >= 1440 || endMin > 1440) {
                errors += "Session '${session.title ?: session.goal ?: index + 1}' extends outside 00:00–24:00."
                conflictingIndices += index
                return@forEach
            }

            val parsedDate = parseIsoDate(session.date)
            if (parsedDate == null) {
                errors += "Session ${index + 1} has an invalid date (${session.date})."
                conflictingIndices += index
                return@forEach
            }

            if (parsedDate.isBefore(today)) {
                errors += "Session on ${session.date} cannot be scheduled in the past."
                conflictingIndices += index
            }

            if (startDate != null && parsedDate.isBefore(startDate)) {
                errors += "Session on ${session.date} is before start date $startDate."
                conflictingIndices += index
            }

            if (horizonEnd != null && parsedDate.isAfter(horizonEnd)) {
                errors += "Session on ${session.date} is after planning horizon end $horizonEnd."
                conflictingIndices += index
            }

            val examCutoff = listOfNotNull(subjectExamDates[session.subjectId], targetExamDate).minOrNull()
            if (examCutoff != null && parsedDate.isAfter(examCutoff)) {
                errors += "Session on ${session.date} falls after exam date $examCutoff."
                conflictingIndices += index
            }

            if (availabilityByDay.isNotEmpty()) {
                val dayWindows = availabilityByDay[parsedDate.dayOfWeek.value].orEmpty()
                if (dayWindows.isEmpty()) {
                    errors += "Session on ${session.date} is on an unavailable weekday."
                    conflictingIndices += index
                } else {
                    val fits = dayWindows.any { w -> w.startMin <= session.startMin && endMin <= w.endMin }
                    if (!fits) {
                        errors += "Session on ${session.date} (${formatMin(session.startMin)}–${formatMin(endMin)}) is outside availability."
                        conflictingIndices += index
                    }
                }
            }

            val isoDate = parsedDate.format(DateTimeFormatter.ISO_LOCAL_DATE)
            val persistedOnDate = activeExistingByDate[isoDate].orEmpty()
            val overlapsExisting = persistedOnDate.any { existing ->
                slotsOverlap(session.startMin, endMin, existing.startMin, existing.startMin + existing.durationMin)
            }
            if (overlapsExisting) {
                errors += "Session on $isoDate (${formatMin(session.startMin)}–${formatMin(endMin)}) overlaps an already saved session."
                conflictingIndices += index
            }

            val overlappingDraftPeers = acceptedByDate[isoDate].orEmpty().filter { (_, other) ->
                slotsOverlap(session.startMin, endMin, other.startMin, other.startMin + other.durationMin)
            }
            if (overlappingDraftPeers.isNotEmpty()) {
                errors += "Overlapping sessions in draft on $isoDate around ${formatMin(session.startMin)}."
                conflictingIndices += index
                overlappingDraftPeers.forEach { (peerIndex, _) -> conflictingIndices += peerIndex }
            }

            if (minBreak > 0) {
                val breaksExisting = persistedOnDate.any { existing ->
                    !slotsOverlap(session.startMin, endMin, existing.startMin, existing.startMin + existing.durationMin) &&
                        violatesBreakGap(session.startMin, endMin, existing.startMin, existing.startMin + existing.durationMin, minBreak)
                }
                if (breaksExisting) {
                    errors += "Session on $isoDate (${formatMin(session.startMin)}–${formatMin(endMin)}) needs at least $minBreak min break from an existing session."
                    conflictingIndices += index
                }

                val breakingDraftPeers = acceptedByDate[isoDate].orEmpty().filter { (_, other) ->
                    !slotsOverlap(session.startMin, endMin, other.startMin, other.startMin + other.durationMin) &&
                        violatesBreakGap(session.startMin, endMin, other.startMin, other.startMin + other.durationMin, minBreak)
                }
                if (breakingDraftPeers.isNotEmpty()) {
                    errors += "Session on $isoDate (${formatMin(session.startMin)}–${formatMin(endMin)}) leaves less than $minBreak min break between consecutive sessions."
                    conflictingIndices += index
                    breakingDraftPeers.forEach { (peerIndex, _) -> conflictingIndices += peerIndex }
                }
            }

            acceptedByDate.getOrPut(isoDate) { mutableListOf() }.add(index to session)

            if (maxDailyMinutes != null && maxDailyMinutes > 0) {
                val total = (dailyMinutes[isoDate] ?: 0) + session.durationMin
                dailyMinutes[isoDate] = total
                if (total > maxDailyMinutes) {
                    errors += "Daily total on $isoDate ($total min) exceeds max daily limit ($maxDailyMinutes min)."
                    conflictingIndices += index
                }
            }
        }

        val distinctErrors = errors.distinct()
        return DraftValidationResult(
            isValid = distinctErrors.isEmpty(),
            errors = distinctErrors,
            conflictingIndices = conflictingIndices
        )
    }

    private fun parseIsoDate(raw: String): LocalDate? = runCatching {
        LocalDate.parse(raw.take(10), DateTimeFormatter.ISO_LOCAL_DATE)
    }.getOrNull()

    private fun slotsOverlap(startA: Int, endA: Int, startB: Int, endB: Int): Boolean =
        startA < endB && endA > startB

    private fun violatesBreakGap(startA: Int, endA: Int, startB: Int, endB: Int, breakMin: Int): Boolean {
        if (breakMin <= 0) return false
        return when {
            endA <= startB -> (startB - endA) < breakMin
            endB <= startA -> (startA - endB) < breakMin
            else -> false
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

    private fun formatMin(totalMinutes: Int): String {
        val h = (totalMinutes / 60).coerceIn(0, 23)
        val m = (totalMinutes % 60).coerceIn(0, 59)
        return String.format("%02d:%02d", h, m)
    }
}
