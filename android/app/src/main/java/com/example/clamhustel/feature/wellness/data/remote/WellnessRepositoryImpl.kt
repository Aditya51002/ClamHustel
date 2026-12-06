package com.example.clamhustel.feature.wellness.data.remote

import com.example.clamhustel.core.network.Result
import com.example.clamhustel.core.network.safeApiCall
import com.example.clamhustel.feature.wellness.data.local.JournalDao
import com.example.clamhustel.feature.wellness.data.local.JournalEntity
import com.example.clamhustel.feature.wellness.data.local.MoodDao
import com.example.clamhustel.feature.wellness.data.local.MoodEntity
import com.example.clamhustel.feature.wellness.domain.WellnessRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WellnessRepositoryImpl @Inject constructor(
    private val api: WellnessApiService,
    private val moodDao: MoodDao,
    private val journalDao: JournalDao
) : WellnessRepository {

    override fun getLocalMoods(): Flow<List<MoodEntity>> = moodDao.getAllMoods()

    override suspend fun logMood(score: Int, tags: List<String>?, note: String?): Result<Unit> {
        val localId = moodDao.insertMood(MoodEntity(score = score, tags = tags?.joinToString(",") ?: "", note = note))
        return safeApiCall {
            val response = api.createMood(MoodRequest(score, tags, note))
            moodDao.markSynced(localId, response.loggedAt)
        }
    }

    override suspend fun getMoodSummary(days: Int): Result<MoodSummaryResponse> {
        return safeApiCall { api.getMoodSummary(days) }
    }

    override suspend fun submitStressAssessment(answers: List<Int>): Result<StressAssessmentResponse> {
        return safeApiCall { api.submitStressAssessment(StressAssessmentRequest(answers)) }
    }

    override fun getLocalJournals(): Flow<List<JournalEntity>> = journalDao.getAllJournals()

    override suspend fun logJournal(title: String?, body: String, mood: String?): Result<Unit> {
        val localId = journalDao.insertJournal(JournalEntity(title = title, body = body, mood = mood, sentiment = null, themes = null))
        return safeApiCall {
            val response = api.createJournal(JournalRequest(title, body, mood))
            journalDao.markSynced(localId, response._id)
        }
    }

    override suspend fun getLearningProfile(): Result<LearningProfileDto> {
        return safeApiCall { api.getLearningProfile() }
    }

    override suspend fun updateLearningProfile(profile: LearningProfileDto): Result<LearningProfileDto> {
        return safeApiCall { api.updateLearningProfile(profile) }
    }

    override suspend fun sendChatMessage(message: String): Result<ChatResponse> {
        return safeApiCall { api.chat(ChatRequest(message)) }
    }

    override suspend fun getInsights(days: Int): Result<InsightsResponse> {
        return safeApiCall { api.getInsights(days) }
    }

    override suspend fun getHelplines(country: String): Result<List<SupportResourceDto>> {
        return safeApiCall { api.getHelplines(country) }
    }

    override suspend fun getNearbySupport(lat: Double, lng: Double): Result<List<NearbySupportDto>> {
        return safeApiCall { api.getNearbySupport(lat, lng) }
    }
}
