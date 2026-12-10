package com.example.clamhustel.feature.wellness.data.remote

import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Query

@Serializable
data class MoodRequest(val score: Int, val tags: List<String>? = null, val note: String? = null)

@Serializable
data class MoodResponse(val score: Int, val tags: List<String>?, val note: String?, val loggedAt: String)

@Serializable
data class MoodSummaryResponse(val avg: Double, val trend: Double, val topTags: List<String>)

@Serializable
data class StressAssessmentRequest(val answers: List<Int>)

@Serializable
data class StressAssessmentResponse(val score: Int, val band: String)

@Serializable
data class JournalRequest(val title: String? = null, val body: String, val mood: String? = null)

@Serializable
data class JournalResponse(val _id: String, val title: String?, val body: String, val mood: String?, val sentiment: Double?, val themes: List<String>?, val crisis: Boolean, val createdAt: String)

@Serializable
data class CompleteExerciseRequest(
    val type: String,
    val pattern: String? = null,
    val cyclesCompleted: Int = 0,
    val durationSec: Int = 0,
    val completed: Boolean,
    val clientEventId: String? = null
)

@Serializable
data class CompleteExerciseResponse(
    val xpAwarded: Int = 0,
    val duplicate: Boolean = false
)

@Serializable
data class LearningProfileDto(val peakFocusPeriod: String? = null, val preferredSessionMin: Int? = null, val preferredBreakMin: Int? = null, val weeklyStudyHoursTarget: Int? = null, val hardestSubjectIds: List<String>? = null)

interface WellnessApiService {
    @POST("api/v1/mood")
    suspend fun createMood(@Body request: MoodRequest): MoodResponse

    @GET("api/v1/mood/summary")
    suspend fun getMoodSummary(@Query("days") days: Int): MoodSummaryResponse

    @POST("api/v1/stress/assessment")
    suspend fun submitStressAssessment(@Body request: StressAssessmentRequest): StressAssessmentResponse

    @POST("api/v1/journal")
    suspend fun createJournal(@Body request: JournalRequest): JournalResponse

    @GET("api/v1/learning-profile")
    suspend fun getLearningProfile(): LearningProfileDto

    @PUT("api/v1/learning-profile")
    suspend fun updateLearningProfile(@Body request: LearningProfileDto): LearningProfileDto

    @POST("api/v1/assistant/chat")
    suspend fun chat(@Body request: ChatRequest): ChatResponse

    @GET("api/v1/insights")
    suspend fun getInsights(@Query("days") days: Int): InsightsResponse

    @GET("api/v1/support/helplines")
    suspend fun getHelplines(@Query("country") country: String): List<SupportResourceDto>

    @GET("api/v1/support/nearby")
    suspend fun getNearbySupport(@Query("lat") lat: Double, @Query("lng") lng: Double, @Query("radiusM") radiusM: Int = 5000): List<NearbySupportDto>

    @POST("api/v1/wellness/exercises/complete")
    suspend fun completeExercise(@Body request: CompleteExerciseRequest): CompleteExerciseResponse
}
