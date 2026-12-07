package com.example.clamhustel.feature.gamification

import com.example.clamhustel.core.designsystem.state.UiState
import com.example.clamhustel.core.network.AchievementsResponse
import com.example.clamhustel.core.network.GamificationProfileDto
import com.example.clamhustel.core.network.MainApiService
import com.example.clamhustel.core.network.QuestDto
import com.example.clamhustel.core.network.QuestsResponse
import com.example.clamhustel.core.network.Result
import com.example.clamhustel.core.network.StreakDto
import com.example.clamhustel.core.network.XpHistoryResponse
import com.example.clamhustel.feature.progress.ui.ChallengesUiState
import com.example.clamhustel.feature.progress.ui.ChallengesViewModel
import com.example.clamhustel.feature.wellness.data.remote.CompleteExerciseResponse
import com.example.clamhustel.feature.wellness.data.remote.StressAssessmentResponse
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import com.example.clamhustel.feature.wellness.ui.relaxation.BreathingSessionState
import com.example.clamhustel.feature.wellness.ui.relaxation.RelaxationViewModel
import com.example.clamhustel.feature.wellness.ui.relaxation.computeBreathingCircleScale
import com.example.clamhustel.feature.wellness.ui.relaxation.computeRemainingPhaseSeconds
import com.example.clamhustel.feature.wellness.ui.stress.StressUiContent
import com.example.clamhustel.feature.wellness.ui.stress.StressViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GamificationAndWellnessUiLogicTest {

    private val testDispatcher = StandardTestDispatcher()
    private val json = Json { ignoreUnknownKeys = true }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun breathingScaleAndCountdownFollowBox4444Phases() {
        assertEquals(0.56f, computeBreathingCircleScale(0, "Inhale", 0f, BreathingSessionState.RUNNING), 0.01f)
        assertEquals(1.0f, computeBreathingCircleScale(0, "Inhale", 1f, BreathingSessionState.RUNNING), 0.01f)
        assertEquals(1.0f, computeBreathingCircleScale(1, "Hold", 0.5f, BreathingSessionState.RUNNING), 0.01f)
        assertEquals(0.78f, computeBreathingCircleScale(2, "Exhale", 0.5f, BreathingSessionState.RUNNING), 0.02f)
        assertEquals(0.56f, computeBreathingCircleScale(3, "Hold", 0.5f, BreathingSessionState.RUNNING), 0.01f)

        assertEquals(4, computeRemainingPhaseSeconds(4, 0L))
        assertEquals(3, computeRemainingPhaseSeconds(4, 1200L))
        assertEquals(1, computeRemainingPhaseSeconds(4, 3900L))
    }

    @Test
    fun stressViewModelPreservesAnswersOnPreviousNextAndConfirmsSubmit() = runTest {
        val repo = mockk<WellnessRepository>(relaxed = true)
        coEvery { repo.submitStressAssessment(any()) } returns Result.Success(
            StressAssessmentResponse(score = 18, band = "moderate")
        )
        val vm = StressViewModel(repo)
        val collector = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.selectAnswer(2)
        vm.nextQuestionOrConfirm()
        vm.selectAnswer(4)
        vm.previousQuestion()
        advanceUntilIdle()

        val backState = (vm.uiState.value as UiState.Content<StressUiContent>).data
        assertEquals(0, backState.currentQuestionIndex)
        assertEquals(2, backState.answers[0])
        assertEquals(4, backState.answers[1])

        // Fill all 10 and submit via confirm dialog
        for (i in 0 until 10) {
            vm.selectAnswer(1)
            vm.nextQuestionOrConfirm()
        }
        advanceUntilIdle()
        val confirmState = (vm.uiState.value as UiState.Content<StressUiContent>).data
        assertTrue(confirmState.showSubmitConfirm)
        coVerify(exactly = 0) { repo.submitStressAssessment(any()) }

        vm.confirmSubmit()
        advanceUntilIdle()
        coVerify(exactly = 1) { repo.submitStressAssessment(any()) }
        collector.cancel()
    }

    @Test
    fun relaxationViewModelSkipsRewardOnIncompleteSessionAndRecordsCompleted() = runTest {
        val repo = mockk<WellnessRepository>(relaxed = true)
        coEvery {
            repo.completeRelaxationExercise(any(), any(), any(), any(), true, any())
        } returns Result.Success(CompleteExerciseResponse(xpAwarded = 10, duplicate = false))

        val vm = RelaxationViewModel(repo)
        var incompleteXp = -1
        vm.recordCompletion(type = "breathing", completed = false) { incompleteXp = it }
        advanceUntilIdle()
        assertEquals(0, incompleteXp)
        coVerify(exactly = 0) { repo.completeRelaxationExercise(any(), any(), any(), any(), any(), any()) }

        var completedXp = 0
        vm.recordCompletion(type = "breathing", pattern = "box_4_4_4_4", cyclesCompleted = 4, durationSec = 64, completed = true) {
            completedXp = it
        }
        advanceUntilIdle()
        assertEquals(10, completedXp)
        coVerify(exactly = 1) { repo.completeRelaxationExercise("breathing", "box_4_4_4_4", 4, 64, true, any()) }
    }

    @Test
    fun challengesViewModelLoadsDailyWeeklySpecialQuests() = runTest {
        val api = mockk<MainApiService>(relaxed = true)
        coEvery { api.getQuests() } returns QuestsResponse(
            quests = listOf(
                QuestDto(id = "daily_complete_task", title = "Complete a Task Today", window = "daily", category = "academic", target = 1, progress = 1, xpReward = 25, completed = true, completedAt = "2026-12-07T12:00:00Z"),
                QuestDto(id = "study_3_days", title = "Study 3 Days in a Week", window = "weekly", category = "academic", target = 3, progress = 1, xpReward = 200)
            )
        )
        val vm = ChallengesViewModel(api)
        advanceUntilIdle()
        val state = vm.uiState.value as ChallengesUiState.Success
        assertEquals(2, state.challenges.size)
        assertEquals("Daily", state.challenges[0].period)
    }

    @Test
    fun gamificationDtosDeserializeActualBackendPayloads() {
        val profileJson = """
            {"level":3,"totalXp":420,"academicXp":350,"wellbeingXp":70,"xpIntoLevel":37,"xpForNext":520,"progressPercent":7,
            "streaks":[{"key":"study","activity":"study","current":4,"currentStreak":4,"longest":7,"longestStreak":7,"lastDate":"2026-12-07","lastLoggedDate":"2026-12-07"}],
            "activeQuestsCount":4,"completedQuestsCount":2,"unlockedAchievementsCount":3,"totalAchievementsCount":12,"recentAchievements":[]}
        """.trimIndent()
        val profile = json.decodeFromString<GamificationProfileDto>(profileJson)
        assertEquals(3, profile.level)
        assertEquals(350, profile.academicXp)
        assertEquals(70, profile.wellbeingXp)
        assertEquals(4, profile.streaks.first().currentStreak)

        val achievementsJson = """{"achievements":[{"id":"first_task","title":"First Step","description":"Complete first task","badgeName":"Starter","category":"academic","tier":"bronze","metric":"TASK_COMPLETED","target":1,"progress":1,"unlocked":true,"unlockedAt":"2026-12-07T09:00:00.000Z"}]}"""
        val achievements = json.decodeFromString<AchievementsResponse>(achievementsJson)
        assertTrue(achievements.achievements.first().unlocked)

        val historyJson = """{"items":[{"id":"xp-1","eventType":"JOURNAL_WRITTEN","sourceId":"j-1","amount":15,"category":"wellbeing","description":"Saved journal reflection","createdAt":"2026-12-07T10:00:00.000Z"}],"page":1,"limit":20,"total":1,"hasMore":false}"""
        val history = json.decodeFromString<XpHistoryResponse>(historyJson)
        assertEquals(15, history.items.first().amount)
        assertFalse(history.hasMore)

        val streak = json.decodeFromString<StreakDto>("""{"key":"study","activity":"study","current":5,"currentStreak":5,"longest":9,"longestStreak":9}""")
        assertEquals("study", streak.activity)
        assertEquals(5, streak.currentStreak)
    }
}
