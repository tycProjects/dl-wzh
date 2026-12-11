package com.jm2k.ultimate.v22.worker

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LibraryAnalysisWorker(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    suspend fun <T> runBounded(block: suspend () -> T): T = withContext(ioDispatcher) {
        block()
    }
}
