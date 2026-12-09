package com.faris.island.system

import android.os.Bundle
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Runs inside Shizuku's UserService process, which Shizuku starts with shell (or root) identity.
 * This replaces the reflective Shizuku.newProcess route. Processes are created locally in this process,
 * so Process.waitFor(timeout) is reliable here (the remote wrappers it failed on are gone).
 *
 * Must stay a plain class with a public no-arg constructor: Shizuku instantiates it by name.
 * No Android Context is needed in this process.
 */
class IslandShellUserService : IIslandShellService.Stub() {
    private val active = ConcurrentHashMap.newKeySet<Process>()
    private val cancellationEpoch = AtomicLong(0L)

    override fun execute(command: String, maxChars: Int, timeoutSeconds: Int): Bundle {
        val out = Bundle()
        val limit = maxChars.coerceIn(0, MAX_CHARS)
        val timeout = timeoutSeconds.coerceIn(1, MAX_TIMEOUT_SECONDS).toLong()
        val requestEpoch = cancellationEpoch.get()
        val process = try {
            ProcessBuilder("sh", "-c", command).start()
        } catch (e: Exception) {
            out.putString("error", "${e.javaClass.simpleName}: ${e.message ?: "tanpa pesan"}")
            return out
        }
        active.add(process)
        try {
            // Shell actions never accept input; closing stdin stops commands that wait for EOF.
            runCatching { process.outputStream.close() }

            val stdoutBuf = StringBuilder()
            val stderrBuf = StringBuilder()
            val cut = AtomicBoolean(false)
            val outThread = drain(process.inputStream, limit, stdoutBuf, cut, "island-shell-out")
            val errThread = drain(process.errorStream, limit, stderrBuf, cut, "island-shell-err")

            val finished = process.waitFor(timeout, TimeUnit.SECONDS)
            val cancelled = requestEpoch != cancellationEpoch.get()
            val timedOut = !finished && !cancelled
            if (!finished) process.destroyForcibly()

            outThread.join(1_500)
            errThread.join(1_500)
            if (outThread.isAlive || errThread.isAlive) {
                // A grandchild that inherited stdout keeps the pipe open, so the reader would wait
                // forever. Close our ends so the reader threads finish instead of leaking.
                cut.set(true)
                process.destroyForcibly()
                runCatching { process.inputStream.close() }
                runCatching { process.errorStream.close() }
                outThread.join(500)
                errThread.join(500)
            }

            out.putString("stdout", stdoutBuf.toString())
            out.putString("stderr", stderrBuf.toString())
            out.putBoolean("hasExit", finished)
            out.putInt("exitCode", if (finished) process.exitValue() else 0)
            out.putBoolean("timedOut", timedOut)
            out.putBoolean("cancelled", cancelled)
            out.putBoolean("truncated", cut.get())
            return out
        } finally {
            active.remove(process)
        }
    }

    override fun cancelAll() {
        cancellationEpoch.incrementAndGet()
        active.toList().forEach { process -> runCatching { process.destroyForcibly() } }
    }

    /** Called by Shizuku when the client unbinds. Stops anything still running. */
    fun destroy() {
        cancelAll()
    }

    /** Reads to the end (so the child never blocks on a full pipe) but keeps at most [limit] chars. */
    private fun drain(
        stream: InputStream,
        limit: Int,
        sink: StringBuilder,
        cut: AtomicBoolean,
        name: String
    ): Thread = Thread({
        runCatching {
            stream.bufferedReader().use { reader ->
                val buffer = CharArray(2048)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    val remaining = limit - sink.length
                    if (remaining > 0) sink.append(buffer, 0, minOf(count, remaining))
                    if (count > remaining) cut.set(true)
                }
            }
        }
    }, name).apply { isDaemon = true; start() }

    private companion object {
        // Same ceiling as the largest caller (DeviceDiagnostics asks for 40 000); no bigger buffers than needed.
        const val MAX_CHARS = 40_000
        const val MAX_TIMEOUT_SECONDS = 120
    }
}
