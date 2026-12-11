package com.jm2k.ultimate.v22.error

import kotlinx.coroutines.CancellationException

object AppErrorHandler {

    fun formatThrowable(contextLabel: String, throwable: Throwable): String {
        if (throwable is CancellationException) {
            return "$contextLabel cancelled."
        }
        val msg = throwable.message?.takeIf { it.isNotBlank() } ?: throwable::class.java.simpleName
        return "$contextLabel failed: $msg"
    }
}
