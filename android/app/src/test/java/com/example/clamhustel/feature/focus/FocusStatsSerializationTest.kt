package com.example.clamhustel.feature.focus

import com.example.clamhustel.core.network.FocusDailyStatDto
import com.example.clamhustel.core.network.FocusStatsDto
import com.example.clamhustel.core.network.NetworkModule
import com.example.clamhustel.core.network.ProgressOverviewDto
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FocusStatsSerializationTest {

    private val json = NetworkModule.provideJson()

    @Test
    fun `focus stats endpoint json with totalMin deserializes cleanly`() {
        val payload = """
            {
              "totalMinutes": 75,
              "completionRate": 67,
              "totalSessions": 3,
              "completedSessions": 2,
              "totalDistractions": 4,
              "topDistractingApps": [
                { "_id": "com.instagram.android", "label": "Instagram", "count": 4 }
              ],
              "dailyMinutes": [
                { "date": "2026-12-06", "totalMin": 30, "sessions": 1 },
                { "date": "2026-12-07", "totalMin": 45, "sessions": 2 }
              ]
            }
        """.trimIndent()

        val dto = json.decodeFromString<FocusStatsDto>(payload)

        assertEquals(75, dto.totalMinutes)
        assertEquals(2, dto.dailyMinutes.size)
        assertEquals(FocusDailyStatDto(date = "2026-12-06", totalMin = 30, sessions = 1), dto.dailyMinutes[0])
        assertEquals(FocusDailyStatDto(date = "2026-12-07", totalMin = 45, sessions = 2), dto.dailyMinutes[1])
    }

    @Test
    fun `progress overview nested focusStats dailyMinutes deserializes cleanly`() {
        val payload = """
            {
              "days": 7,
              "xp": 320,
              "level": 4,
              "xpIntoLevel": 120,
              "xpForNext": 200,
              "streaks": [],
              "activeChallenges": [],
              "completedChallengeCount": 1,
              "weeklyStudyMinutes": [],
              "dailyStudyMinutes": [],
              "totalCompletedStudyMinutes": 0,
              "completedStudySessions": 0,
              "scheduledStudySessions": 0,
              "focusMinutes": 40,
              "focusStats": {
                "totalMinutes": 40,
                "completionRate": 100,
                "totalSessions": 1,
                "completedSessions": 1,
                "totalDistractions": 1,
                "topDistractingApps": [],
                "dailyMinutes": [
                  { "date": "2026-12-07", "totalMin": 40, "sessions": 1 }
                ]
              },
              "quizAverage": 0,
              "quizAttemptCount": 0,
              "recentQuizScores": [],
              "moodAverage": 0.0,
              "moodEntryCount": 0,
              "moodTrend": null
            }
        """.trimIndent()

        val overview = json.decodeFromString<ProgressOverviewDto>(payload)

        assertEquals(1, overview.focusStats?.dailyMinutes?.size)
        assertEquals(40, overview.focusStats?.dailyMinutes?.first()?.totalMin)
        assertEquals(1, overview.focusStats?.dailyMinutes?.first()?.sessions)
    }

    @Test
    fun `legacy minutes key without totalMin fails strict dto contract decoding`() {
        val brokenPayload = """
            {
              "totalMinutes": 25,
              "completionRate": 100,
              "totalSessions": 1,
              "dailyMinutes": [
                { "date": "2026-12-07", "minutes": 25, "sessions": 1 }
              ]
            }
        """.trimIndent()

        assertThrows(SerializationException::class.java) {
            json.decodeFromString<FocusStatsDto>(brokenPayload)
        }
    }
}
