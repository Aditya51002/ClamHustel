package com.example.clamhustel.feature.wellness.domain

import com.example.clamhustel.core.network.Result
import com.example.clamhustel.feature.wellness.data.local.MoodEntity
import com.example.clamhustel.feature.wellness.data.local.JournalEntity
import com.example.clamhustel.feature.wellness.data.remote.MoodSummaryResponse
import com.example.clamhustel.feature.wellness.data.remote.StressAssessmentResponse
import com.example.clamhustel.feature.wellness.data.remote.LearningProfileDto
import com.example.clamhustel.feature.wellness.data.remote.ChatResponse
import com.example.clamhustel.feature.wellness.data.remote.InsightsResponse
import com.example.clamhustel.feature.wellness.data.remote.SupportResourceDto
import com.example.clamhustel.feature.wellness.data.remote.NearbySupportDto
import com.example.clamhustel.feature.wellness.data.remote.CompleteExerciseResponse
import kotlinx.coroutines.flow.Flow

interface WellnessRepository {
    // Mood
    fun getLocalMoods(): Flow<List<MoodEntity>>
    suspend fun logMood(score: Int, tags: List<String>?, note: String?): Result<Unit>
    suspend fun getMoodSummary(days: Int): Result<MoodSummaryResponse>

    // Stress
    suspend fun submitStressAssessment(answers: List<Int>): Result<StressAssessmentResponse>

    // Journal
    fun getLocalJournals(): Flow<List<JournalEntity>>
    suspend fun logJournal(title: String?, body: String, mood: String?): Result<Unit>

    // Profile
    suspend fun getLearningProfile(): Result<LearningProfileDto>
    suspend fun updateLearningProfile(profile: LearningProfileDto): Result<LearningProfileDto>

    // AI & Support
    suspend fun sendChatMessage(message: String): Result<ChatResponse>
    suspend fun getInsights(days: Int): Result<InsightsResponse>
    suspend fun getHelplines(country: String): Result<List<SupportResourceDto>>
    suspend fun getNearbySupport(lat: Double, lng: Double): Result<List<NearbySupportDto>>

    // Relaxation Exercises
    suspend fun completeRelaxationExercise(
        type: String,
        pattern: String? = null,
        cyclesCompleted: Int = 0,
        durationSec: Int = 0,
        completed: Boolean,
        clientEventId: String? = null
    ): Result<CompleteExerciseResponse> = Result.Success(CompleteExerciseResponse())

    // Offline Sync
    suspend fun syncUnsynced() {}
}
