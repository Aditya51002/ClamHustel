package com.example.clamhustel.feature.study.domain

import com.example.clamhustel.feature.focus.domain.PomodoroConfig
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.StudySessionStatus
import com.example.clamhustel.feature.study.notifications.StudyReminderScheduler
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

data class AdaptiveFocusPlan(
    val durationMin: Int,
    val focusBlockMin: Int,
    val shortBreakMin: Int,
    val longBreakMin: Int,
    val totalCycles: Int,
    val remainingScheduledMin: Int,
    val isAdaptive: Boolean
)

data class AvailabilityWindow(
    val startMin: Int,
    val endMin: Int
)

data class ScheduleShiftConflict(
    val session: StudySessionEntity,
    val desiredStartMin: Int,
    val desiredEndMin: Int,
    val reason: String
)

data class ScheduleShiftResult(
    val extendedSession: StudySessionEntity,
    val shiftedSessions: List<StudySessionEntity>,
    val conflicts: List<ScheduleShiftConflict>
)

object SmartFocusContinuityEngine {

    /**
     * Calculates an adaptive Focus / Pomodoro plan bounded by remaining scheduled window
     * when Smart Focus Continuity (Level 10+) is unlocked and enabled.
     * Never mutates the user's global Pomodoro or Focus duration defaults.
     */
    fun computeAdaptiveFocusPlan(
        session: StudySessionEntity,
        nowMs: Long,
        pomodoroConfig: PomodoroConfig,
        isPomodoroMode: Boolean,
        smartContinuityUnlocked: Boolean,
        smartContinuityEnabled: Boolean,
        userDefaultFocusMin: Int
    ): AdaptiveFocusPlan {
        val (startMs, endMs) = StudyReminderScheduler.resolveStartEndMillis(session)
        val remainingMin = when {
            nowMs < startMs -> session.durationMin.coerceAtLeast(1)
            nowMs < endMs -> (((endMs - nowMs) + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
            else -> session.durationMin.coerceAtMost(userDefaultFocusMin.coerceAtLeast(5)).coerceAtLeast(1)
        }

        if (!smartContinuityUnlocked || !smartContinuityEnabled) {
            return AdaptiveFocusPlan(
                durationMin = session.durationMin.coerceAtLeast(1),
                focusBlockMin = if (isPomodoroMode) pomodoroConfig.focusMin else session.durationMin.coerceAtLeast(1),
                shortBreakMin = pomodoroConfig.shortBreakMin,
                longBreakMin = pomodoroConfig.longBreakMin,
                totalCycles = pomodoroConfig.cyclesBeforeLongBreak,
                remainingScheduledMin = remainingMin,
                isAdaptive = false
            )
        }

        if (!isPomodoroMode) {
            return AdaptiveFocusPlan(
                durationMin = remainingMin,
                focusBlockMin = remainingMin,
                shortBreakMin = pomodoroConfig.shortBreakMin,
                longBreakMin = pomodoroConfig.longBreakMin,
                totalCycles = 1,
                remainingScheduledMin = remainingMin,
                isAdaptive = true
            )
        }

        val prefFocus = pomodoroConfig.focusMin.coerceAtLeast(5)
        val prefBreak = pomodoroConfig.shortBreakMin.coerceAtLeast(1)
        if (remainingMin <= prefFocus) {
            return AdaptiveFocusPlan(
                durationMin = remainingMin,
                focusBlockMin = remainingMin,
                shortBreakMin = prefBreak,
                longBreakMin = pomodoroConfig.longBreakMin,
                totalCycles = 1,
                remainingScheduledMin = remainingMin,
                isAdaptive = true
            )
        }

        val cycleLength = prefFocus + prefBreak
        val fullCycles = (remainingMin / cycleLength).coerceAtLeast(1)
        val leftover = remainingMin - (fullCycles * cycleLength)
        val cycles = if (leftover >= 10) fullCycles + 1 else fullCycles
        val breakTotal = (cycles - 1).coerceAtLeast(0) * prefBreak
        val focusPerCycle = ((remainingMin - breakTotal).coerceAtLeast(cycles) / cycles).coerceAtLeast(5)

        return AdaptiveFocusPlan(
            durationMin = remainingMin,
            focusBlockMin = focusPerCycle,
            shortBreakMin = prefBreak,
            longBreakMin = pomodoroConfig.longBreakMin.coerceAtMost((remainingMin / 4).coerceAtLeast(5)),
            totalCycles = cycles,
            remainingScheduledMin = remainingMin,
            isAdaptive = true
        )
    }

    /**
     * Extends [extendedSession] by [extensionMin] and shifts overlapping subsequent SCHEDULED
     * sessions on the same day forward without changing their durations or cascading past
     * [dayEndMin] / [availabilityWindows].
     */
    fun computeScheduleShiftPlan(
        extendedSession: StudySessionEntity,
        extensionMin: Int,
        sameDaySessions: List<StudySessionEntity>,
        availabilityWindows: List<AvailabilityWindow> = emptyList(),
        dayEndMin: Int = 23 * 60 + 59
    ): ScheduleShiftResult {
        val safeExtension = extensionMin.coerceAtLeast(1)
        val newDuration = extendedSession.durationMin.coerceAtLeast(1) + safeExtension
        val (extStartMs, _) = StudyReminderScheduler.resolveStartEndMillis(extendedSession)
        val newExtEndMs = extStartMs + newDuration * 60_000L

        val updatedExtended = extendedSession.copy(
            originalDate = extendedSession.originalDate ?: extendedSession.date,
            originalStartMin = extendedSession.originalStartMin ?: extendedSession.startMin,
            originalDurationMin = extendedSession.originalDurationMin ?: extendedSession.durationMin,
            durationMin = newDuration,
            scheduledStartAt = extStartMs,
            scheduledEndAt = newExtEndMs,
            extensionMinutes = extendedSession.extensionMinutes + safeExtension,
            extensionCount = extendedSession.extensionCount + 1,
            adjustmentReason = "SESSION_EXTENDED",
            isSynced = false
        )

        val candidates = sameDaySessions
            .filter {
                it.localId != extendedSession.localId &&
                    (extendedSession.remoteId == null || it.remoteId != extendedSession.remoteId) &&
                    it.date == extendedSession.date &&
                    !it.done &&
                    it.status == StudySessionStatus.SCHEDULED &&
                    it.startMin >= extendedSession.startMin
            }
            .sortedBy { it.startMin }

        val shifted = mutableListOf<StudySessionEntity>()
        val conflicts = mutableListOf<ScheduleShiftConflict>()
        var cursorEndMin = updatedExtended.startMin + updatedExtended.durationMin

        for (session in candidates) {
            if (session.startMin >= cursorEndMin) {
                cursorEndMin = session.startMin + session.durationMin
                continue
            }

            val desiredStart = cursorEndMin
            val desiredEnd = desiredStart + session.durationMin.coerceAtLeast(1)
            val fitsDay = desiredEnd <= dayEndMin
            val fitsAvailability = availabilityWindows.isEmpty() ||
                availabilityWindows.any { w -> desiredStart >= w.startMin && desiredEnd <= w.endMin }

            if (!fitsDay) {
                conflicts += ScheduleShiftConflict(
                    session = session,
                    desiredStartMin = desiredStart,
                    desiredEndMin = desiredEnd,
                    reason = "Shifting this session would extend past the end of the day."
                )
                continue
            }
            if (!fitsAvailability) {
                conflicts += ScheduleShiftConflict(
                    session = session,
                    desiredStartMin = desiredStart,
                    desiredEndMin = desiredEnd,
                    reason = "Shifting this session conflicts with your configured availability window."
                )
                continue
            }

            val (newStartMs, newEndMs) = computeMillisForDateAndMin(session.date, desiredStart, session.durationMin, session.timezone)
            shifted += session.copy(
                originalDate = session.originalDate ?: session.date,
                originalStartMin = session.originalStartMin ?: session.startMin,
                originalDurationMin = session.originalDurationMin ?: session.durationMin,
                startMin = desiredStart,
                scheduledStartAt = newStartMs,
                scheduledEndAt = newEndMs,
                adjustmentReason = "PREVIOUS_SESSION_EXTENDED",
                rescheduledCount = session.rescheduledCount + 1,
                requiresAttention = false,
                isSynced = false
            )
            cursorEndMin = desiredEnd
        }

        return ScheduleShiftResult(
            extendedSession = updatedExtended,
            shiftedSessions = shifted,
            conflicts = conflicts
        )
    }

    private fun computeMillisForDateAndMin(
        isoDate: String,
        startMin: Int,
        durationMin: Int,
        timezone: String
    ): Pair<Long, Long> {
        val zone = runCatching { ZoneId.of(timezone) }.getOrDefault(ZoneId.systemDefault())
        val date = runCatching { LocalDate.parse(isoDate.take(10)) }.getOrDefault(LocalDate.now(zone))
        val safeStartMin = startMin.coerceIn(0, 23 * 60 + 59)
        val time = LocalTime.of(safeStartMin / 60, safeStartMin % 60)
        val startMs = ZonedDateTime.of(date, time, zone).toInstant().toEpochMilli()
        val endMs = startMs + durationMin.coerceAtLeast(1) * 60_000L
        return startMs to endMs
    }
}
