package com.example.clamhustel.feature.auth.domain

import com.example.clamhustel.core.network.Result

interface AuthRepository {
    suspend fun login(email: String, password: String): Result<Unit>
    suspend fun register(name: String, email: String, password: String): Result<Unit>
    suspend fun logout()
    fun isLoggedIn(): Boolean
}
