package com.example.clamhustel.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import java.io.IOException

suspend fun <T> safeApiCall(
    apiCall: suspend () -> T
): Result<T> = withContext(Dispatchers.IO) {
    try {
        Result.Success(apiCall())
    } catch (e: HttpException) {
        val errorBody = e.response()?.errorBody()?.string()
        var code = "HTTP_ERROR"
        var message = "Something went wrong. Please try again."

        if (errorBody != null) {
            try {
                val json = Json { ignoreUnknownKeys = true }
                val parsedError = json.decodeFromString<ErrorResponse>(errorBody)
                parsedError.error?.let {
                    code = it.code ?: code
                    message = it.message ?: message
                }
            } catch (ex: Exception) {
                // Failed to parse, use defaults
            }
        }
        Result.Error(code, message)
    } catch (e: IOException) {
        Result.Error("NETWORK_ERROR", "Please check your internet connection")
    } catch (e: Exception) {
        Result.Error("UNKNOWN_ERROR", e.message ?: "An unexpected error occurred")
    }
}
