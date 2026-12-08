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
        val (code, message) = e.parseError()
        Result.Error(code, message)
    } catch (e: IOException) {
        Result.Error("NETWORK_ERROR", "Please check your internet connection")
    } catch (e: Exception) {
        Result.Error("UNKNOWN_ERROR", e.message ?: "An unexpected error occurred")
    }
}

fun HttpException.parseError(): Pair<String, String> {
    val parsed = runCatching {
        Json { ignoreUnknownKeys = true }
            .decodeFromString<ErrorResponse>(response()?.errorBody()?.string().orEmpty()).error
    }.getOrNull()
    return (parsed?.code ?: "HTTP_ERROR") to (parsed?.message ?: "Something went wrong. Please try again.")
}

/** For callers that catch exceptions directly: the server's message instead of "HTTP 400". */
val Throwable.userMessage: String?
    get() = if (this is HttpException) parseError().second else localizedMessage
