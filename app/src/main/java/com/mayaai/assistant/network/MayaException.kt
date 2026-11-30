package com.mayaai.assistant.network

import java.io.InterruptedIOException
import java.net.UnknownHostException

/** Carries a [MayaError] through `Result.failure` / suspend functions that cannot return an [ApiResult]. */
class MayaException(val error: MayaError, cause: Throwable? = null) : Exception(error.uiMessage, cause)

/** Converts any throwable to a user-presentable [MayaError]. Callers must rethrow CancellationException first. */
fun Throwable.toMayaError(): MayaError = when (this) {
    is MayaException -> error
    is UnknownHostException -> MayaError.Offline()
    is InterruptedIOException -> MayaError.Timeout()
    is SecurityException -> MayaError.Unknown("permission denied by the system")
    else -> MayaError.Unknown(javaClass.simpleName)
}
