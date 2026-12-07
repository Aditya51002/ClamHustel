package com.example.clamhustel.feature.study

import android.content.Context
import android.content.SharedPreferences
import com.example.clamhustel.core.gamification.LevelUnlockCatalog
import com.example.clamhustel.core.notifications.AppNotificationChannels
import com.example.clamhustel.feature.focus.domain.FocusSessionManager
import com.example.clamhustel.feature.focus.domain.FocusSessionState
import com.example.clamhustel.feature.focus.domain.PomodoroConfig
import com.example.clamhustel.feature.focus.service.FocusForegroundService
import com.example.clamhustel.feature.study.data.StudyRepository
import com.example.clamhustel.feature.study.data.local.StudySessionEntity
import com.example.clamhustel.feature.study.data.local.StudySessionStatus
import com.example.clamhustel.feature.study.domain.AvailabilityWindow
import com.example.clamhustel.feature.study.domain.SmartFocusContinuityEngine
import com.example.clamhustel.feature.study.notifications.StudyNotificationTracker
import com.example.clamhustel.feature.study.notifications.StudyReminderScheduler
import com.example.clamhustel.feature.study.notifications.StudyReminderType
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class SmartContinuityAndNotificationOverhaulTest {

    private fun epochAt(date: String, hour: Int, minute: Int, zoneId: String = "UTC"): Long {
        val zone = ZoneId.of(zoneId)
        return ZonedDateTime.of(LocalDate.parse(date), LocalTime.of(hour, minute), zone)
            .toInstant()
            .toEpochMilli()
    }

    private fun sampleSession(
        localId: Long,
        date: String = "2026-12-08",
        startMin: Int,
        durationMin: Int,
        status: String = StudySessionStatus.SCHEDULED
    ): StudySessionEntity {
        val startMs = epochAt(date, startMin / 60, startMin % 60)
        return StudySessionEntity(
            localId = localId,
            remoteId = "remote_$localId",
            subjectId = "subj_1",
            taskId = null,
            title = "Study Block $localId",
            date = date,
            startMin = startMin,
            durationMin = durationMin,
            goal = "Finish chapter",
            source = "manual",
            done = false,
            status = status,
            timezone = "UTC",
            scheduledStartAt = startMs,
            scheduledEndAt = startMs + durationMin * 60_000L
        )
    }

    private fun inMemoryTracker(): StudyNotificationTracker {
        val map = mutableMapOf<String, Boolean>()
        val editor = mockk<SharedPreferences.Editor>(relaxed = true)
        every { editor.putBoolean(any(), any()) } answers {
            map[firstArg()] = secondArg()
            editor
        }
        every { editor.remove(any()) } answers {
            map.remove(firstArg())
            editor
        }
        every { editor.commit() } returns true
        val prefs = mockk<SharedPreferences>(relaxed = true)
        every { prefs.getBoolean(any(), any()) } answers { map[firstArg()] ?: secondArg() }
        every { prefs.all } answers { map.toMap() }
        every { prefs.edit() } returns editor
        val ctx = mockk<Context>(relaxed = true)
        every { ctx.getSharedPreferences(any(), any()) } returns prefs
        return StudyNotificationTracker(ctx)
    }

    @Test
    fun adaptiveFocusDurationAdaptsToRemainingScheduledTimeAndPomodoroPrefsWhenLevel10Unlocked() {
        val session = sampleSession(1L, startMin = 14 * 60, durationMin = 120)
        val startedAt220Pm = epochAt("2026-12-08", 14, 20)

        val deepFocusPlan = SmartFocusContinuityEngine.computeAdaptiveFocusPlan(
            session = session,
            nowMs = startedAt220Pm,
            pomodoroConfig = PomodoroConfig(focusMin = 25, shortBreakMin = 5, longBreakMin = 15, cyclesBeforeLongBreak = 4),
            isPomodoroMode = false,
            smartContinuityUnlocked = true,
            smartContinuityEnabled = true,
            userDefaultFocusMin = 25
        )
        assertTrue(deepFocusPlan.isAdaptive)
        assertEquals(100, deepFocusPlan.durationMin)
        assertEquals(100, deepFocusPlan.focusBlockMin)

        val pomodoroPlan = SmartFocusContinuityEngine.computeAdaptiveFocusPlan(
            session = session,
            nowMs = startedAt220Pm,
            pomodoroConfig = PomodoroConfig(focusMin = 25, shortBreakMin = 5, longBreakMin = 15, cyclesBeforeLongBreak = 4),
            isPomodoroMode = true,
            smartContinuityUnlocked = true,
            smartContinuityEnabled = true,
            userDefaultFocusMin = 25
        )
        assertTrue(pomodoroPlan.isAdaptive)
        assertEquals(100, pomodoroPlan.remainingScheduledMin)
        assertTrue(pomodoroPlan.totalCycles >= 3)
        assertEquals(5, pomodoroPlan.shortBreakMin)

        val lockedPlan = SmartFocusContinuityEngine.computeAdaptiveFocusPlan(
            session = session,
            nowMs = startedAt220Pm,
            pomodoroConfig = PomodoroConfig(),
            isPomodoroMode = false,
            smartContinuityUnlocked = false,
            smartContinuityEnabled = true,
            userDefaultFocusMin = 25
        )
        assertFalse(lockedPlan.isAdaptive)
        assertEquals(120, lockedPlan.durationMin)
    }

    @Test
    fun extendingSessionShiftsOverlappingUpcomingSessionAndPreservesOriginalsAndFairXp() {
        val sessionA = sampleSession(1L, startMin = 14 * 60, durationMin = 60, status = StudySessionStatus.IN_PROGRESS)
        val sessionB = sampleSession(2L, startMin = 15 * 60, durationMin = 60, status = StudySessionStatus.SCHEDULED)

        val result = SmartFocusContinuityEngine.computeScheduleShiftPlan(
            extendedSession = sessionA,
            extensionMin = 20,
            sameDaySessions = listOf(sessionA, sessionB)
        )

        assertEquals(80, result.extendedSession.durationMin)
        assertEquals(20, result.extendedSession.extensionMinutes)
        assertEquals(1, result.extendedSession.extensionCount)
        assertEquals(60, result.extendedSession.originalDurationMin)
        assertEquals(14 * 60, result.extendedSession.originalStartMin)

        assertEquals(1, result.shiftedSessions.size)
        val shiftedB = result.shiftedSessions.first()
        assertEquals(15 * 60 + 20, shiftedB.startMin)
        assertEquals(60, shiftedB.durationMin)
        assertEquals(15 * 60, shiftedB.originalStartMin)
        assertEquals("PREVIOUS_SESSION_EXTENDED", shiftedB.adjustmentReason)
        assertEquals(StudySessionStatus.SCHEDULED, shiftedB.status)
        assertTrue(result.conflicts.isEmpty())

        assertEquals(20, StudyRepository.computePotentialXp(shiftedB.durationMin, lateStartMinutes = 0))
    }

    @Test
    fun unresolvableShiftConflictRespectsAvailabilityAndEndOfDayWithoutMarkingMissed() {
        val sessionA = sampleSession(1L, startMin = 15 * 60, durationMin = 60, status = StudySessionStatus.IN_PROGRESS)
        val sessionB = sampleSession(2L, startMin = 16 * 60, durationMin = 60, status = StudySessionStatus.SCHEDULED)

        val result = SmartFocusContinuityEngine.computeScheduleShiftPlan(
            extendedSession = sessionA,
            extensionMin = 20,
            sameDaySessions = listOf(sessionA, sessionB),
            availabilityWindows = listOf(AvailabilityWindow(startMin = 14 * 60, endMin = 17 * 60))
        )

        assertTrue(result.shiftedSessions.isEmpty())
        assertEquals(1, result.conflicts.size)
        assertEquals(2L, result.conflicts.first().session.localId)
    }

    @Test
    fun levelUnlockCatalogUnlocksSmartContinuityAtLevel10AndPersistsPermanently() {
        assertFalse(LevelUnlockCatalog.isUnlocked(LevelUnlockCatalog.FEATURE_SMART_FOCUS_CONTINUITY, level = 9))
        assertTrue(LevelUnlockCatalog.isUnlocked(LevelUnlockCatalog.FEATURE_SMART_FOCUS_CONTINUITY, level = 10))
        assertTrue(LevelUnlockCatalog.isUnlocked(LevelUnlockCatalog.FEATURE_FOCUS_IDENTITY, level = 3))

        assertTrue(
            LevelUnlockCatalog.isUnlocked(
                LevelUnlockCatalog.FEATURE_SMART_FOCUS_CONTINUITY,
                level = 5,
                permanentUnlockedIds = setOf(LevelUnlockCatalog.FEATURE_SMART_FOCUS_CONTINUITY)
            )
        )

        val newlyUnlocked = LevelUnlockCatalog.newlyUnlockedBetween(9, 10)
        assertEquals(listOf(LevelUnlockCatalog.FEATURE_SMART_FOCUS_CONTINUITY), newlyUnlocked.map { it.id })
    }

    @Test
    fun notificationTrackerDeduplicatesSchedulerUsesLeadTimeAndInterruptedFocusDoesNotComplete() {
        val tracker = inMemoryTracker()
        val session = sampleSession(42L, startMin = 15 * 60, durationMin = 60)
        val key = StudyReminderScheduler.sessionKeyFor(session)

        assertTrue(tracker.markIfNotSent(key, StudyReminderType.REMINDER_START, session.scheduledStartAt!!))
        assertFalse(tracker.markIfNotSent(key, StudyReminderType.REMINDER_START, session.scheduledStartAt!!))
        assertTrue(tracker.markEventIfNotSent(key, "COMPLETED", 100L))
        assertFalse(tracker.markEventIfNotSent(key, "COMPLETED", 100L))

        val nowMs = epochAt("2026-12-08", 14, 0)
        val triggers = StudyReminderScheduler.computeReminderSchedulePlan(
            session = session,
            nowMs = nowMs,
            leadReminderMinutes = 15L
        )
        val upcoming = triggers.first { it.type == StudyReminderType.REMINDER_10_MIN }
        assertEquals(session.scheduledStartAt!! - 15 * 60_000L, upcoming.triggerAtMs)

        // Channels & interrupted focus transition
        assertEquals("focus_timer_silent_v2", FocusForegroundService.CHANNEL_ID)
        assertEquals("focus_completion_v2", FocusForegroundService.COMPLETION_CHANNEL_ID)
        assertEquals("study_reminders_v2", AppNotificationChannels.STUDY_REMINDERS_V2)
        assertEquals("progress_updates_v2", AppNotificationChannels.PROGRESS_UPDATES_V2)
        assertEquals("general_reminders_v2", AppNotificationChannels.GENERAL_REMINDERS_V2)

        val manager = FocusSessionManager("normal", 25)
        manager.start(plannedMin = 25)
        manager.requestEndEarly()
        val broken = manager.getState()
        assertEquals(FocusSessionState.BROKEN, broken.state)
        assertFalse(broken.timeLeftSec <= 0)
    }
}
