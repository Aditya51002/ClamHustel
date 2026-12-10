package com.example.clamhustel.feature.wellness.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class ChatRequest(val message: String)

@Serializable
data class ChatResponse(val reply: String?, val crisis: Boolean, val suggestedActions: List<String>?)

@Serializable
data class RecommendationDto(val type: String, val text: String)

@Serializable
data class InsightsResponse(val summary: String, val patterns: List<String>, val recommendations: List<RecommendationDto>)

@Serializable
data class SupportResourceDto(val country: String, val name: String, val phone: String?, val url: String?, val hours: String?, val type: String)

@Serializable
data class NearbySupportDto(val name: String, val address: String?, val phone: String?, val lat: Double, val lon: Double)
