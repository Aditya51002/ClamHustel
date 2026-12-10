package com.example.clamhustel.core.network

import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(
    val error: ErrorDetail? = null
)

@Serializable
data class ErrorDetail(
    val code: String? = null,
    val message: String? = null
)
