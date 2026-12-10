package com.example.clamhustel.core.network

import kotlinx.serialization.Serializable
import retrofit2.Response
import retrofit2.http.*

@Serializable
data class UserProfileDto(
    val _id: String,
    val name: String,
    val email: String,
    val timezone: String
)

@Serializable
data class UserProfileResponse(val user: UserProfileDto)

@Serializable
data class UpdateUserRequest(val name: String? = null, val timezone: String? = null)

@Serializable
data class DailyGoalDto(
    val _id: String,
    val userId: String,
    val date: String,
    val targetMin: Int,
    val achievedMin: Int,
    val metEmitted: Boolean? = false
)

@Serializable
data class UpdateDailyGoalRequest(val targetMin: Int)

@Serializable
data class SubjectDto(
    val _id: String,
    val name: String,
    val color: String? = null,
    val difficulty: Int? = null,
    val examDate: String? = null
)

@Serializable
data class SubjectsResponse(val subjects: List<SubjectDto>)

@Serializable
data class SubjectRequest(
    val name: String,
    val color: String? = null,
    val difficulty: Int? = null,
    val examDate: String? = null
)

@Serializable
data class StudySessionDto(
    val _id: String,
    val subjectId: String? = null,
    val taskId: String? = null,
    val planId: String? = null,
    val title: String? = null,
    val date: String,
    val startTime: String? = null,
    val endTime: String? = null,
    val startMin: Int? = null,
    val durationMin: Int,
    val goal: String? = null,
    val priority: String? = null,
    val source: String? = null,
    val status: String? = null,
    val timezone: String? = null,
    val scheduledStartAt: String? = null,
    val scheduledEndAt: String? = null,
    val actualStartedAt: String? = null,
    val completedAt: String? = null,
    val missedAt: String? = null,
    val cancelledAt: String? = null,
    val lateStartMinutes: Int = 0,
    val prospectiveLateStartMinutes: Int = 0,
    val xpEarned: Int = 0,
    val xpAwarded: Boolean = false,
    val potentialXp: Int = 20,
    val baseXp: Int = 20,
    val requiresAttention: Boolean = false,
    val rescheduledCount: Int = 0,
    val focusSessionId: String? = null,
    val originalDate: String? = null,
    val originalStartMin: Int? = null,
    val originalDurationMin: Int? = null,
    val extensionMinutes: Int = 0,
    val extensionCount: Int = 0,
    val adjustmentReason: String? = null,
    val done: Boolean? = null,
    val completed: Boolean? = null
)

@Serializable
data class SessionsResponse(val sessions: List<StudySessionDto>)

@Serializable
data class SessionRequest(
    val subjectId: String,
    val taskId: String? = null,
    val date: String,
    val startMin: Int,
    val durationMin: Int,
    val goal: String? = null,
    val done: Boolean? = null,
    val title: String? = null,
    val priority: String? = null,
    val sessionType: String? = null
)

@Serializable
data class AvailabilityDto(
    val day: Int,
    val startMin: Int,
    val endMin: Int
)

@Serializable
data class GenerateScheduleRequest(
    val horizonDays: Int = 7,
    val availability: List<AvailabilityDto>,
    val startDate: String? = null,
    val targetExamDate: String? = null,
    val subjectIds: List<String>? = null,
    val subjectExamDates: Map<String, String>? = null,
    val subjectPriorities: Map<String, Int>? = null,
    val taskIds: List<String>? = null,
    val maxDailyMinutes: Int? = null,
    val preferredStudyPeriod: String? = null,
    val breakMinutes: Int? = null,
    val preferredSessionMinutes: Int? = null,
    val requirements: String? = null,
    val includeExistingTasks: Boolean = true,
    val taskSelectionMode: String? = null,
    val useLearningProfile: Boolean = true,
    val includeMoodContext: Boolean = false,
    val parentPlanId: String? = null
)

@Serializable
data class StudyPlanInputConfigDto(
    val startDate: String? = null,
    val horizonDays: Int? = null,
    val targetExamDate: String? = null,
    val subjectIds: List<String> = emptyList(),
    val taskIds: List<String> = emptyList(),
    val availability: List<AvailabilityDto> = emptyList(),
    val maxDailyMinutes: Int? = null,
    val preferredStudyPeriod: String? = null,
    val breakMinutes: Int? = null,
    val preferredSessionMinutes: Int? = null,
    val requirements: String? = null,
    val includeExistingTasks: Boolean = true,
    val taskSelectionMode: String? = null,
    val useLearningProfile: Boolean = true,
    val includeMoodContext: Boolean = false
)

@Serializable
data class StudyPlanDto(
    val _id: String,
    val title: String,
    val summary: String? = null,
    val status: String = "DRAFT",
    val generationId: String? = null,
    val parentPlanId: String? = null,
    val version: Int = 1,
    val inputConfig: StudyPlanInputConfigDto? = null,
    val proposedSessions: List<SessionRequest> = emptyList(),
    val warnings: List<String> = emptyList(),
    val createdAt: String? = null,
    val acceptedAt: String? = null,
    val rejectedAt: String? = null
)

@Serializable
data class SchedulePreviewResponse(
    val preview: List<SessionRequest> = emptyList(),
    val plan: StudyPlanDto? = null
)

@Serializable
data class StudyPlansResponse(val plans: List<StudyPlanDto> = emptyList())

@Serializable
data class StudyPlanResponse(val plan: StudyPlanDto)

@Serializable
data class UpdateDraftPlanRequest(
    val title: String? = null,
    val summary: String? = null,
    val proposedSessions: List<SessionRequest>
)

@Serializable
data class AcceptScheduleRequest(
    val sessions: List<SessionRequest> = emptyList()
)

@Serializable
data class AcceptPlanResponse(
    val plan: StudyPlanDto,
    val sessions: List<StudySessionDto> = emptyList()
)

@Serializable
data class StartStudySessionRequest(val focusSessionId: String? = null)

@Serializable
data class CompleteStudySessionRequest(val focusSessionId: String? = null)

@Serializable
data class RescheduleStudySessionRequest(
    val date: String,
    val startMin: Int,
    val durationMin: Int? = null
)

@Serializable
data class StudySessionActionResponse(val session: StudySessionDto)

@Serializable
data class ExtendStudySessionRequest(
    val extensionMin: Int,
    val autoAdjustUpcoming: Boolean = true,
    val clientEventId: String? = null
)

@Serializable
data class ScheduleConflictDto(
    val sessionId: String = "",
    val title: String = "",
    val currentStartMin: Int = 0,
    val desiredStartMin: Int = 0,
    val desiredEndMin: Int = 0,
    val reason: String = ""
)

@Serializable
data class ExtendStudySessionResponse(
    val session: StudySessionDto,
    val shiftedSessions: List<StudySessionDto> = emptyList(),
    val conflicts: List<ScheduleConflictDto> = emptyList(),
    val duplicate: Boolean = false
)

@Serializable
data class CompleteStudySessionResponse(
    val session: StudySessionDto,
    val xpEarned: Int = 0,
    val xpAwarded: Boolean = false,
    val duplicate: Boolean = false
)

@Serializable
data class StudySessionRewardResponse(
    val sessionId: String,
    val status: String,
    val baseXp: Int = 20,
    val intervals: Int = 4,
    val lateStartMinutes: Int = 0,
    val potentialXp: Int = 20,
    val xpEarned: Int = 0,
    val xpAwarded: Boolean = false
)

@Serializable
data class AccountabilitySummaryDto(
    val date: String,
    val timezone: String = "UTC",
    val upcomingSessions: List<StudySessionDto> = emptyList(),
    val activeSession: StudySessionDto? = null,
    val activeSessions: List<StudySessionDto> = emptyList(),
    val attentionSessions: List<StudySessionDto> = emptyList(),
    val completedSessions: List<StudySessionDto> = emptyList(),
    val missedSessions: List<StudySessionDto> = emptyList(),
    val xpEarnedToday: Int = 0,
    val potentialXpRemaining: Int = 0,
    val remainingPlannedMinutes: Int = 0,
    val nextSessionCountdownSeconds: Long? = null
)

@Serializable
data class TaskDto(
    val _id: String,
    val subjectId: String? = null,
    val title: String,
    val status: String,
    val priority: String,
    val estimatedMin: Int,
    val dueAt: Long? = null
)

@Serializable
data class TasksResponse(val tasks: List<TaskDto>)

@Serializable
data class TaskRequest(
    val subjectId: String? = null,
    val title: String,
    val dueAt: String? = null,
    val priority: String? = null,
    val estimatedMin: Int? = null,
    val status: String? = null
)

@Serializable
data class GenerateQuizRequest(
    val subjectId: String,
    val subjectName: String,
    val topic: String,
    val difficulty: Int,
    val count: Int
)

@Serializable
data class QuestionDto(
    val _id: String? = null,
    val text: String,
    val options: List<String>,
    val correctIndex: Int? = null,
    val explanation: String? = null
)

@Serializable
data class QuizDto(
    val _id: String,
    val subjectId: String,
    val topic: String,
    val difficulty: Int? = null,
    val questions: List<QuestionDto> = emptyList(),
    val createdAt: String? = null
)

@Serializable
data class SubmitAttemptRequest(
    val answers: List<Int>,
    val durationSec: Int
)

@Serializable
data class QuizDetailResultDto(
    val text: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

@Serializable
data class QuizAttemptResultDto(
    val score: Int,
    val correctCount: Int,
    val total: Int,
    val attemptId: String,
    val questionsWithExplanations: List<QuizDetailResultDto> = emptyList()
)

@Serializable
data class StartFocusSessionRequest(
    val mode: String,
    val plannedMin: Int,
    val startedAt: String,
    val themeId: String? = null,
    val subjectId: String? = null,
    val taskName: String? = null,
    val plannedSessionId: String? = null
)

@Serializable
data class FocusSessionResponse(
    val _id: String,
    val userId: String,
    val mode: String,
    val plannedMin: Int,
    val startedAt: String,
    val endedAt: String? = null,
    val completed: Boolean,
    val actualMin: Int,
    val distractionCount: Int,
    val status: String? = null,
    val xpEarned: Int? = null,
    val subjectId: String? = null,
    val taskName: String? = null,
    val plannedSessionId: String? = null
)

@Serializable
data class EndFocusSessionRequest(
    val completed: Boolean,
    val actualMin: Int
)

@Serializable
data class DistractionItemDto(
    val packageName: String,
    val appLabel: String,
    val at: String,
    val eventId: String? = null
)

@Serializable
data class BatchDistractionsRequest(
    val attempts: List<DistractionItemDto>
)

@Serializable
data class BatchDistractionsResponse(
    val recorded: Int
)

@Serializable
data class FocusDailyStatDto(
    val date: String,
    val totalMin: Int,
    val sessions: Int = 0
)

@Serializable
data class FocusStatsDto(
    val totalMinutes: Int,
    val completionRate: Int,
    val totalSessions: Int,
    val completedSessions: Int = 0,
    val totalDistractions: Int = 0,
    val topDistractingApps: List<DistractingAppDto> = emptyList(),
    val dailyMinutes: List<FocusDailyStatDto> = emptyList()
)

@Serializable
data class DistractingAppDto(
    val _id: String? = null,
    val label: String? = null,
    val count: Int
)

@Serializable
data class DailyStudyMinuteDto(
    val date: String,
    val totalMin: Int,
    val sessionCount: Int = 0
)

@Serializable
data class RecentQuizScoreDto(
    val quizId: String,
    val score: Int,
    val attemptedAt: String? = null
)

@Serializable
data class ProgressOverviewDto(
    val xp: Int,
    val academicXp: Int = 0,
    val wellbeingXp: Int = 0,
    val level: Int,
    val xpIntoLevel: Int,
    val xpForNext: Int,
    val streaks: List<StreakDto> = emptyList(),
    val activeChallenges: List<ChallengeDto> = emptyList(),
    val completedChallengeCount: Int = 0,
    val weeklyStudyMinutes: List<WeeklyStudyMinuteDto> = emptyList(),
    val dailyStudyMinutes: List<DailyStudyMinuteDto> = emptyList(),
    val totalCompletedStudyMinutes: Int = 0,
    val completedStudySessions: Int = 0,
    val scheduledStudySessions: Int = 0,
    val focusMinutes: Int,
    val focusStats: FocusStatsDto? = null,
    val quizAverage: Int,
    val quizAttemptCount: Int = 0,
    val recentQuizScores: List<RecentQuizScoreDto> = emptyList(),
    val moodAverage: Double,
    val moodEntryCount: Int = 0,
    val moodTrend: Double? = null,
    val days: Int = 7
)

@Serializable
data class StreakDto(
    val activity: String,
    val currentStreak: Int,
    val longestStreak: Int,
    val lastLoggedDate: String? = null
)

@Serializable
data class ChallengeDto(
    val challengeId: String,
    val progress: Int,
    val periodStart: String,
    val completedAt: String? = null,
    val title: String? = null,
    val target: Int? = null,
    val xpReward: Int? = null,
    val window: String? = null
)

@Serializable
data class AchievementDto(
    val id: String,
    val title: String,
    val description: String = "",
    val badgeName: String = "",
    val category: String = "general",
    val tier: String = "bronze",
    val metric: String = "",
    val target: Int = 1,
    val progress: Int = 0,
    val unlocked: Boolean = false,
    val unlockedAt: String? = null
)

@Serializable
data class AchievementsResponse(val achievements: List<AchievementDto> = emptyList())

@Serializable
data class QuestDto(
    val id: String,
    val challengeId: String = "",
    val title: String,
    val description: String = "",
    val window: String = "weekly",
    val category: String = "general",
    val optional: Boolean = false,
    val target: Int = 1,
    val progress: Int = 0,
    val xpReward: Int = 25,
    val periodStart: String = "",
    val periodEnd: String? = null,
    val completed: Boolean = false,
    val completedAt: String? = null
)

@Serializable
data class QuestsResponse(
    val quests: List<QuestDto> = emptyList(),
    val daily: List<QuestDto> = emptyList(),
    val weekly: List<QuestDto> = emptyList(),
    val special: List<QuestDto> = emptyList()
)

@Serializable
data class XpHistoryItemDto(
    val id: String,
    val eventType: String,
    val sourceId: String = "",
    val amount: Int,
    val category: String = "general",
    val description: String = "",
    val createdAt: String? = null
)

@Serializable
data class XpHistoryResponse(
    val items: List<XpHistoryItemDto> = emptyList(),
    val page: Int = 1,
    val limit: Int = 20,
    val total: Int = 0,
    val hasMore: Boolean = false
)

@Serializable
data class FeatureUnlockDto(
    val id: String,
    val level: Int,
    val title: String,
    val description: String = "",
    val unlocked: Boolean = false
)

@Serializable
data class FeatureUnlocksResponse(
    val level: Int = 1,
    val unlocks: List<FeatureUnlockDto> = emptyList()
)

@Serializable
data class GamificationProfileDto(
    val level: Int = 1,
    val totalXp: Int = 0,
    val academicXp: Int = 0,
    val wellbeingXp: Int = 0,
    val xpIntoLevel: Int = 0,
    val xpForNext: Int = 100,
    val progressPercent: Int = 0,
    val streaks: List<StreakDto> = emptyList(),
    val activeQuestsCount: Int = 0,
    val completedQuestsCount: Int = 0,
    val unlockedAchievementsCount: Int = 0,
    val totalAchievementsCount: Int = 0,
    val recentAchievements: List<AchievementDto> = emptyList(),
    val featureUnlocks: List<FeatureUnlockDto> = emptyList(),
    val unlockedFeatureIds: List<String> = emptyList()
)

@Serializable
data class WeeklyStudyMinuteDto(
    val _id: String? = null,
    val totalMin: Int,
    val sessionCount: Int = 0
)

@Serializable
data class QuizResultResponse(
    val attempts: List<QuizAttemptDto> = emptyList(),
    val averageScore: Double = 0.0,
    val totalAttempts: Int? = null
)

@Serializable
data class QuizAttemptDto(
    val _id: String,
    val quizId: String,
    val score: Int,
    val totalQuestions: Int,
    val attemptedAt: String
)

interface MainApiService {
    @GET("api/v1/users/me")
    suspend fun getMe(): UserProfileResponse

    @PATCH("api/v1/users/me")
    suspend fun updateMe(@Body request: UpdateUserRequest): UserProfileResponse

    @DELETE("api/v1/users/me")
    suspend fun deleteMe(): Response<Unit>

    @GET("api/v1/daily-goals")
    suspend fun getTodayGoal(): DailyGoalDto

    @PATCH("api/v1/daily-goals")
    suspend fun updateDailyGoal(@Body request: UpdateDailyGoalRequest): DailyGoalDto

    // Subjects
    @GET("api/v1/subjects")
    suspend fun getSubjects(): SubjectsResponse

    @POST("api/v1/subjects")
    suspend fun createSubject(@Body request: SubjectRequest): SubjectDto

    @PATCH("api/v1/subjects/{id}")
    suspend fun updateSubject(@Path("id") id: String, @Body request: SubjectRequest): SubjectDto

    @DELETE("api/v1/subjects/{id}")
    suspend fun deleteSubject(@Path("id") id: String): Response<Unit>

    // Tasks
    @GET("api/v1/tasks")
    suspend fun getTasks(@Query("status") status: String? = null, @Query("subjectId") subjectId: String? = null): TasksResponse

    @POST("api/v1/tasks")
    suspend fun createTask(@Body request: TaskRequest): TaskDto

    @PATCH("api/v1/tasks/{id}")
    suspend fun updateTask(@Path("id") id: String, @Body request: TaskRequest): TaskDto

    @DELETE("api/v1/tasks/{id}")
    suspend fun deleteTask(@Path("id") id: String): Response<Unit>

    // Schedules / Sessions
    @GET("api/v1/schedules")
    suspend fun getSchedules(@Query("from") from: String? = null, @Query("to") to: String? = null): SessionsResponse

    @GET("api/v1/schedules/accountability/today")
    suspend fun getAccountabilitySummary(@Query("date") date: String? = null): AccountabilitySummaryDto

    @POST("api/v1/schedules")
    suspend fun createSession(@Body request: SessionRequest): StudySessionDto

    @PATCH("api/v1/schedules/{id}")
    suspend fun updateSession(@Path("id") id: String, @Body request: SessionRequest): StudySessionDto

    @DELETE("api/v1/schedules/{id}")
    suspend fun deleteSession(@Path("id") id: String): Response<Unit>

    @POST("api/v1/schedules/{id}/start")
    suspend fun startStudySession(
        @Path("id") id: String,
        @Body request: StartStudySessionRequest = StartStudySessionRequest()
    ): StudySessionActionResponse

    @POST("api/v1/schedules/{id}/complete")
    suspend fun completeStudySession(
        @Path("id") id: String,
        @Body request: CompleteStudySessionRequest = CompleteStudySessionRequest()
    ): CompleteStudySessionResponse

    @POST("api/v1/schedules/{id}/miss")
    suspend fun missStudySession(@Path("id") id: String): StudySessionActionResponse

    @POST("api/v1/schedules/{id}/cancel")
    suspend fun cancelStudySession(@Path("id") id: String): StudySessionActionResponse

    @POST("api/v1/schedules/{id}/reschedule")
    suspend fun rescheduleStudySession(
        @Path("id") id: String,
        @Body request: RescheduleStudySessionRequest
    ): StudySessionActionResponse

    @GET("api/v1/schedules/{id}/reward")
    suspend fun getStudySessionReward(@Path("id") id: String): StudySessionRewardResponse

    @POST("api/v1/schedules/generate")
    suspend fun generateSchedule(@Body request: GenerateScheduleRequest): SchedulePreviewResponse

    @POST("api/v1/schedules/accept")
    suspend fun acceptSchedule(@Body request: AcceptScheduleRequest): SessionsResponse

    @POST("api/v1/schedules/{id}/extend")
    suspend fun extendStudySession(
        @Path("id") id: String,
        @Body request: ExtendStudySessionRequest
    ): ExtendStudySessionResponse

    @GET("api/v1/schedules/plans")
    suspend fun getStudyPlans(): StudyPlansResponse

    @GET("api/v1/schedules/plans/{planId}")
    suspend fun getStudyPlan(@Path("planId") planId: String): StudyPlanResponse

    @PATCH("api/v1/schedules/plans/{planId}")
    suspend fun updateDraftPlan(
        @Path("planId") planId: String,
        @Body request: UpdateDraftPlanRequest
    ): StudyPlanResponse

    @POST("api/v1/schedules/plans/{planId}/accept")
    suspend fun acceptStudyPlan(
        @Path("planId") planId: String,
        @Body request: AcceptScheduleRequest
    ): AcceptPlanResponse

    @POST("api/v1/schedules/plans/{planId}/reject")
    suspend fun rejectStudyPlan(@Path("planId") planId: String): StudyPlanResponse

    // Quizzes
    @POST("api/v1/quizzes/generate")
    suspend fun generateQuiz(@Body request: GenerateQuizRequest): QuizDto

    @GET("api/v1/quizzes")
    suspend fun getQuizzes(@Query("subjectId") subjectId: String? = null): List<QuizDto>

    @GET("api/v1/quizzes/{id}")
    suspend fun getQuiz(@Path("id") id: String): QuizDto

    @POST("api/v1/quizzes/{id}/attempts")
    suspend fun submitQuizAttempt(@Path("id") id: String, @Body request: SubmitAttemptRequest): QuizAttemptResultDto

    @GET("api/v1/quizzes/results")
    suspend fun getQuizResults(@Query("subjectId") subjectId: String? = null): QuizResultResponse

    // Focus & Progress & Stats
    @POST("api/v1/focus/sessions")
    suspend fun startFocusSession(@Body request: StartFocusSessionRequest): FocusSessionResponse

    @PATCH("api/v1/focus/sessions/{id}/end")
    suspend fun endFocusSession(@Path("id") id: String, @Body request: EndFocusSessionRequest): FocusSessionResponse

    @POST("api/v1/focus/sessions/{id}/distractions")
    suspend fun submitDistractions(@Path("id") id: String, @Body request: BatchDistractionsRequest): BatchDistractionsResponse

    @GET("api/v1/focus/stats")
    suspend fun getFocusStats(@Query("days") days: Int = 7): FocusStatsDto

    @GET("api/v1/progress/overview")
    suspend fun getProgressOverview(@Query("days") days: Int = 7): ProgressOverviewDto

    // Gamification
    @GET("api/v1/gamification/profile")
    suspend fun getGamificationProfile(): GamificationProfileDto

    @GET("api/v1/gamification/history")
    suspend fun getGamificationHistory(
        @Query("page") page: Int = 1,
        @Query("limit") limit: Int = 20
    ): XpHistoryResponse

    @GET("api/v1/gamification/achievements")
    suspend fun getAchievements(): AchievementsResponse

    @GET("api/v1/gamification/quests")
    suspend fun getQuests(): QuestsResponse

    @GET("api/v1/gamification/unlocks")
    suspend fun getFeatureUnlocks(): FeatureUnlocksResponse
}
