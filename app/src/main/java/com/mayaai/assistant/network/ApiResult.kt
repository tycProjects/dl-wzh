package com.mayaai.assistant.network

/** Result of a real network operation. Failures always carry a [MayaError]; nothing is simulated. */
sealed interface ApiResult<out T> {
    data class Success<T>(val value: T) : ApiResult<T>
    data class Failure(val error: MayaError) : ApiResult<Nothing>
}

inline fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Success<T>)?.value
