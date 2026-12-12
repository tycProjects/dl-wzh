package com.example.data.remote

import com.example.domain.model.AppError
import java.io.IOException
import kotlinx.serialization.json.Json
import retrofit2.HttpException

object GitHubErrorMapper {
  private val json = Json { ignoreUnknownKeys = true }

  fun map(throwable: Throwable): AppError {
    if (throwable is AppErrorException) return throwable.appError
    return when (throwable) {
      is IOException -> AppError.NetworkUnavailable(causeThrowable = throwable)
      is HttpException -> mapHttpException(throwable)
      else ->
        AppError.UnknownError(
          userMessage = throwable.message ?: "Unexpected error occurred.",
          causeThrowable = throwable,
        )
    }
  }

  private fun mapHttpException(ex: HttpException): AppError {
    val code = ex.code()
    val response = ex.response()
    val rawBody = runCatching { response?.errorBody()?.string() }.getOrNull()
    val parsedApiError =
      rawBody?.let { runCatching { json.decodeFromString<GitHubApiErrorDto>(it) }.getOrNull() }
    val parsedBackendError =
      rawBody?.let { runCatching { json.decodeFromString<BackendErrorDto>(it) }.getOrNull() }

    val message =
      parsedApiError?.message
        ?: parsedBackendError?.message
        ?: parsedBackendError?.error
        ?: ex.message()

    return when (code) {
      401 -> AppError.Unauthorized()
      403 -> {
        val remaining = response?.headers()?.get("X-RateLimit-Remaining")
        val resetEpoch = response?.headers()?.get("X-RateLimit-Reset")?.toLongOrNull()
        if (remaining == "0" || message.contains("rate limit", ignoreCase = true)) {
          AppError.RateLimited(resetEpoch)
        } else {
          AppError.InsufficientPermissions(
            userMessage = message.ifBlank { "Insufficient GitHub permissions for this action." }
          )
        }
      }
      409 -> {
        if (message.contains("already exists", ignoreCase = true)) {
          AppError.RepositoryConflict()
        } else {
          AppError.GitHubApiFailure(code, message.ifBlank { "Repository conflict (409)." })
        }
      }
      422 -> {
        val hasAlreadyExists =
          parsedApiError?.errors?.any {
            it.message?.contains("already exists", ignoreCase = true) == true ||
              it.code == "custom"
          } == true || message.contains("already exists", ignoreCase = true)
        if (hasAlreadyExists) {
          AppError.RepositoryConflict()
        } else {
          AppError.GitHubApiFailure(code, message.ifBlank { "Validation failed (422)." })
        }
      }
      429 -> {
        val resetEpoch = response?.headers()?.get("X-RateLimit-Reset")?.toLongOrNull()
        AppError.RateLimited(resetEpoch)
      }
      in 500..599 -> AppError.BackendError("Server error ($code): $message")
      else -> AppError.GitHubApiFailure(code, message.ifBlank { "GitHub API error ($code)." })
    }
  }
}

class AppErrorException(val appError: AppError) : Exception(appError.userMessage, appError.causeThrowable)
