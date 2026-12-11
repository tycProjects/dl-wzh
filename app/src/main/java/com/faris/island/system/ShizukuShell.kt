package com.faris.island.system

import android.content.ComponentName
import android.content.ServiceConnection
import android.os.IBinder
import android.os.Looper
import android.os.RemoteException
import com.faris.island.BuildConfig
import rikka.shizuku.Shizuku
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** Executes one policy-validated Android shell command through Shizuku. */
object ShizukuShell {
    data class CommandResult(
        val stdout: String,
        val stderr: String,
        val exitCode: Int?,
        val timedOut: Boolean,
        /** True when the process produced more output than was kept. The kept part is incomplete. */
        val truncated: Boolean = false,
        /** True when the caller cancelled the command before it completed. */
        val cancelled: Boolean = false
    ) {
        val succeeded: Boolean get() = !timedOut && !cancelled && exitCode == 0
        fun asText(limit: Int = 8_000): String = buildString {
            appendLine("Status: ${when { cancelled -> "dibatalkan"; timedOut -> "timeout"; exitCode == 0 -> "berhasil"; else -> "gagal" }}")
            appendLine("Exit code: ${exitCode ?: "tidak tersedia"}")
            if (truncated) appendLine("PERINGATAN: output dipotong karena terlalu panjang. Bagian di bawah tidak lengkap; jangan menyimpulkan apa pun dari bagian yang hilang.")
            if (stdout.isNotBlank()) { appendLine("STDOUT:"); appendLine(stdout.trim()) }
            if (stderr.isNotBlank()) { appendLine("STDERR:"); appendLine(stderr.trim()) }
            if (stdout.isBlank() && stderr.isBlank()) appendLine("(perintah selesai tanpa output)")
            if (timedOut) appendLine("Proses dihentikan karena melewati batas waktu.")
            if (cancelled) appendLine("Proses dihentikan karena permintaan dibatalkan.")
        }.trim().take(limit)
    }

    // Primary route: a Shizuku UserService (own process, shell identity). Binder calls replace reflection.
    private const val BIND_TIMEOUT_SECONDS = 5L
    private val serviceLock = Any()
    @Volatile private var shellService: com.faris.island.system.IIslandShellService? = null
    @Volatile private var bindLatch: CountDownLatch? = null
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            synchronized(serviceLock) {
                shellService = binder?.let { com.faris.island.system.IIslandShellService.Stub.asInterface(it) }
                bindLatch?.countDown()
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            shellService = null
        }
    }

    /** Returns a live UserService binder, binding once if needed. Null when unavailable (caller falls back). */
    private fun boundService(): com.faris.island.system.IIslandShellService? {
        shellService?.takeIf { it.asBinder().isBinderAlive }?.let {
            // Ada perintah sah berjalan: jangan biarkan unbind idle memutus layanan sekarang.
            cancelScheduledUnbind()
            return it
        }
        // Blocking wait for the bind callback: never on the main thread (callbacks arrive there).
        if (Looper.myLooper() == Looper.getMainLooper()) return null
        val context = ShizukuState.applicationContext() ?: return null
        synchronized(serviceLock) {
            shellService?.takeIf { it.asBinder().isBinderAlive }?.let { return it }
            val latch = CountDownLatch(1)
            bindLatch = latch
            val bound = runCatching { Shizuku.bindUserService(userServiceArgs(context), serviceConnection) }.isSuccess
            if (!bound) return null
            if (!latch.await(BIND_TIMEOUT_SECONDS, java.util.concurrent.TimeUnit.SECONDS)) return null
            return shellService?.takeIf { it.asBinder().isBinderAlive }
        }
    }

    private val activeProcesses = java.util.concurrent.ConcurrentHashMap.newKeySet<Process>()
    private val cancellationEpoch = java.util.concurrent.atomic.AtomicLong(0L)

    // + koneksi binder hidup sepanjang proses app. Kini: setelah tidak ada perintah aktif
    // selama IDLE_UNBIND_DELAY_MS, UserService di-unbind, referensi binder dilepas, dan
    // state sementara dibersihkan. Perintah berikutnya melakukan binding ulang otomatis.
    private const val IDLE_UNBIND_DELAY_MS = 60_000L
    private val mainHandler = android.os.Handler(Looper.getMainLooper())
    private val idleUnbindRunnable = Runnable { idleUnbindIfIdle() }

    private fun userServiceArgs(context: android.content.Context): Shizuku.UserServiceArgs {
        return Shizuku.UserServiceArgs(
            ComponentName(context.packageName, com.faris.island.system.IslandShellUserService::class.java.name)
        )
            .daemon(false)
            .processNameSuffix("island_shell")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    private fun scheduleIdleUnbind() {
        mainHandler.removeCallbacks(idleUnbindRunnable)
        mainHandler.postDelayed(idleUnbindRunnable, IDLE_UNBIND_DELAY_MS)
    }

    private fun cancelScheduledUnbind() {
        mainHandler.removeCallbacks(idleUnbindRunnable)
    }

    /** Unbind hanya bila benar-benar idle: tidak ada proses shell yang berjalan. */
    private fun idleUnbindIfIdle() {
        synchronized(serviceLock) {
            if (activeProcesses.isNotEmpty()) return
            val service = shellService ?: return
            val context = ShizukuState.applicationContext() ?: return
            runCatching {
                Shizuku.unbindUserService(userServiceArgs(context), serviceConnection, true)
            }
            shellService = null
            bindLatch = null
            com.faris.island.util.IslandDiagnostics.recordLazy("SHIZUKU_UNBIND_IDLE") { "service released" }
        }
    }

    /** Immediately terminates shell processes when the user stops a request or clears its chat. */
    fun cancelActiveCommands() {
        cancellationEpoch.incrementAndGet()
        activeProcesses.toList().forEach(::terminate)
        // Oneway: safe from any thread, the service kills its own running commands.
        runCatching { shellService?.cancelAll() }
    }

    private fun terminate(process: Process) {
        runCatching { process.destroy() }
        runCatching { process.destroyForcibly() }
        runCatching { process.outputStream.close() }
        runCatching { process.inputStream.close() }
        runCatching { process.errorStream.close() }
    }

    /** Proses panjang untuk streaming (mis. getevent). Pemanggil wajib memanggil [closeStream]. */
    fun openStream(command: String): Process? {
        if (!available()) return null
        return try {
            val process = newProcess.invoke(null, arrayOf("sh", "-c", command), null, null) as? Process ?: return null
            runCatching { process.outputStream.close() }
            activeProcesses.add(process)
            process
        } catch (_: Throwable) {
            null
        }
    }

    fun closeStream(process: Process) {
        activeProcesses.remove(process)
        terminate(process)
    }

    private val newProcess by lazy(LazyThreadSafetyMode.NONE) {
        Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java).apply { isAccessible = true }
    }

    fun available(): Boolean {
        ShizukuState.refresh()
        return ShizukuState.status.value == ShizukuStatus.READY
    }

    /**
     * Executes a short device action and reports success only after exit code 0 is observed.
     * Call from Dispatchers.IO; never treat process creation as command success.
     */
    fun exec(command: String): Boolean = captureResult(
        command = command,
        maxChars = 512,
        timeoutSeconds = 20
    ).succeeded

    /**
     * Captures stdout, stderr and exit status. Always invoke from Dispatchers.IO.
     * Streams are read to the end before the exit status is requested, so output is not cut off.
     */
    fun captureResult(command: String, maxChars: Int = 6000, timeoutSeconds: Long = 20): CommandResult {
        val requestEpoch = cancellationEpoch.get()
        if (!available()) return CommandResult("", "Gagal: Shizuku belum siap.", null, false)
        if (requestEpoch != cancellationEpoch.get()) return CommandResult("", "Perintah dibatalkan.", null, false, cancelled = true)
        viaUserService(command, maxChars, timeoutSeconds)?.let { return it }
        return legacyCaptureResult(command, maxChars, timeoutSeconds)
    }

    /**
     * Runs through the UserService. Returns null only when the service could not be bound, so the
     * caller may use the legacy route. Once a command has been sent it is never re-run on another route,
     * because a dropped binder would otherwise execute the same shell command twice.
     */
    private fun viaUserService(command: String, maxChars: Int, timeoutSeconds: Long): CommandResult? {
        val service = boundService() ?: return null
        // Perintah sah sedang berjalan: tunda unbind idle sampai selesai + masa idle terlewati.
        cancelScheduledUnbind()
        val bundle = try {
            service.execute(command, maxChars, timeoutSeconds.toInt())
        } catch (_: RemoteException) {
            shellService = null
            return CommandResult("", "Gagal: layanan shell terputus sebelum perintah selesai.", null, false)
        } catch (e: RuntimeException) {
            shellService = null
            return CommandResult("", "Gagal: ${e.javaClass.simpleName}: ${e.message ?: "tanpa pesan"}", null, false)
        } finally {
            scheduleIdleUnbind()
        }
        bundle.getString("error")?.let { return CommandResult("", "Gagal: $it", null, false) }
        return CommandResult(
            stdout = bundle.getString("stdout").orEmpty(),
            stderr = bundle.getString("stderr").orEmpty(),
            exitCode = if (bundle.getBoolean("hasExit")) bundle.getInt("exitCode") else null,
            timedOut = bundle.getBoolean("timedOut"),
            truncated = bundle.getBoolean("truncated"),
            cancelled = bundle.getBoolean("cancelled")
        )
    }

    /** Fallback only: reflective Shizuku.newProcess, used when the UserService cannot be bound. */
    private fun legacyCaptureResult(command: String, maxChars: Int, timeoutSeconds: Long): CommandResult {
        val requestEpoch = cancellationEpoch.get()
        return runCatching {
            val process = newProcess.invoke(null, arrayOf("sh", "-c", command), null, null) as? Process
                ?: return CommandResult("", "Gagal: Shizuku tidak membuka proses shell.", null, false)
            activeProcesses.add(process)
            var resultReturned = false
            try {
            // Close stdin: shell actions never accept interactive input and should not wait for EOF.
            runCatching { process.outputStream.close() }
            if (requestEpoch != cancellationEpoch.get()) {
                terminate(process)
                return CommandResult("", "Perintah dibatalkan.", null, false, cancelled = true)
            }
            var stdout = ""; var stderr = ""
            val cut = AtomicBoolean(false)
            val outThread = Thread({
                val (text, over) = readBounded(process.inputStream, maxChars); stdout = text; if (over) cut.set(true)
            }, "island-shell-stdout")
            val errThread = Thread({
                val (text, over) = readBounded(process.errorStream, maxChars); stderr = text; if (over) cut.set(true)
            }, "island-shell-stderr")
            outThread.isDaemon = true; errThread.isDaemon = true
            outThread.start(); errThread.start()

            // Do not rely on remote Process.waitFor(timeout): some Shizuku Process wrappers
            // report completion before exitValue() is actually readable. Poll exitValue directly.
            val exit = awaitExitCode(process, timeoutSeconds, requestEpoch)
            val cancelled = requestEpoch != cancellationEpoch.get()
            val timedOut = exit == null && !cancelled
            if (timedOut || cancelled) terminate(process)
            outThread.join(1_500); errThread.join(1_500)
            if (outThread.isAlive || errThread.isAlive) {
                cut.set(true)
                terminate(process)
            }
            val result = CommandResult(stdout.take(maxChars), stderr.take(maxChars), exit, timedOut, cut.get(), cancelled)
            resultReturned = true
            result
            } finally {
                if (!resultReturned) terminate(process)
                activeProcesses.remove(process)
            }
        }.getOrElse { e ->
            val detail = e.message ?: "tanpa pesan"
            CommandResult("", "Gagal: ${e.javaClass.simpleName}: $detail", null, false)
        }
    }

    /** Drain the complete stream to avoid blocking the remote process, but retain bounded output. */
    private fun readBounded(stream: java.io.InputStream, maxChars: Int): Pair<String, Boolean> = runCatching {
        val limit = maxChars.coerceAtLeast(0)
        val out = StringBuilder(minOf(limit, 8192))
        var over = false
        val buffer = CharArray(2048)
        stream.bufferedReader().use { reader ->
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                val remaining = limit - out.length
                if (remaining > 0) out.append(buffer, 0, minOf(count, remaining))
                if (count > remaining) over = true
            }
        }
        out.toString() to over
    }.getOrDefault("" to false)

    /**
     * Returns null only when the command genuinely fails to exit before the deadline.
     * Do NOT use Process.waitFor(timeout) here: Shizuku's remote Process wrappers do not support it reliably
     * exitValue() is polled, with a growing pause: fast commands
     * are noticed within ~10 ms, long ones are checked at most four times a second.
     */
    private fun awaitExitCode(process: Process, timeoutSeconds: Long, requestEpoch: Long? = null): Int? {
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds.coerceAtLeast(1))
        var pauseMs = 10L
        while (System.nanoTime() < deadline) {
            if (requestEpoch != null && requestEpoch != cancellationEpoch.get()) return null
            val code = try {
                process.exitValue()
            } catch (_: IllegalThreadStateException) {
                null
            } catch (_: RuntimeException) {
                null
            }
            if (code != null) return code
            try { Thread.sleep(pauseMs) } catch (_: InterruptedException) { Thread.currentThread().interrupt(); return null }
            pauseMs = (pauseMs * 2).coerceAtMost(250L)
        }
        // One final read handles the race where the process exits exactly at the deadline.
        if (requestEpoch != null && requestEpoch != cancellationEpoch.get()) return null
        return try { process.exitValue() } catch (_: Exception) { null }
    }

    /** Sends one fixed Android key event, e.g. 66 = ENTER. Internal use only, never from model text. */
    fun pressKey(keycode: Int): Boolean {
        if (keycode !in 1..300) return false
        return captureResult("input keyevent $keycode", maxChars = 200, timeoutSeconds = 5).succeeded
    }

    /** A finger-like tap (jittered point, real hold time) injected as a genuine touch event. Integers only. */
    fun humanTap(x: Int, y: Int, width: Int, height: Int): Boolean {
        val tap = com.faris.island.ai.HumanInput.tap(x, y, width, height)
        return captureResult(com.faris.island.ai.HumanInput.tapCommand(tap), maxChars = 200, timeoutSeconds = 5).succeeded
    }

    /** Finger-like swipe in LEFT, RIGHT, UP or DOWN through Shizuku. */
    fun humanSwipe(direction: String, width: Int, height: Int): Boolean {
        val s = com.faris.island.ai.HumanInput.gesture(direction, width, height)
        return captureResult(com.faris.island.ai.HumanInput.swipeCommand(s), maxChars = 200, timeoutSeconds = 5).succeeded
    }

    /** Long press at a point through Shizuku: the finger stays down for about 700 ms. */
    fun humanHold(x: Int, y: Int, width: Int, height: Int): Boolean {
        val t = com.faris.island.ai.HumanInput.tap(x, y, width, height)
        return captureResult(com.faris.island.ai.HumanInput.holdCommand(t.x, t.y, 700), maxChars = 200, timeoutSeconds = 5).succeeded
    }

    /** Drag from one point to another through Shizuku, slow enough to read as a drag. */
    fun humanDrag(x1: Int, y1: Int, x2: Int, y2: Int): Boolean {
        val cmd = com.faris.island.ai.HumanInput.swipeCommand(com.faris.island.ai.HumanInput.Swipe(x1, y1, x2, y2, 650))
        return captureResult(cmd, maxChars = 200, timeoutSeconds = 5).succeeded
    }

    fun humanScroll(down: Boolean, width: Int, height: Int): Boolean {
        val swipe = com.faris.island.ai.HumanInput.scroll(down, width, height)
        return captureResult(com.faris.island.ai.HumanInput.swipeCommand(swipe), maxChars = 200, timeoutSeconds = 5).succeeded
    }

    /** Legacy diagnostic output: keeps stdout/stderr text free of metadata for existing parsers. */
    fun capture(command: String, maxChars: Int = 3000): String {
        val result = captureResult(command, maxChars)
        if (result.stderr.startsWith("Gagal:")) return result.stderr
        if (result.cancelled) return "Gagal: perintah dibatalkan."
        if (result.timedOut) return "Gagal: perintah melewati batas waktu."
        val output = listOf(result.stdout.trim(), result.stderr.trim()).filter { it.isNotBlank() }
            .joinToString("\n").take(maxChars)
        if (output.isNotBlank()) return output
        return if (result.exitCode == 0) "(perintah selesai tanpa output)" else "Gagal: exit code ${result.exitCode ?: "tidak tersedia"}."
    }

    private fun drainToEnd(stream: java.io.InputStream) {
        runCatching {
            stream.use {
                val buffer = ByteArray(4096)
                while (it.read(buffer) >= 0) { /* discard without allocating a growing buffer */ }
            }
        }
    }

    fun drain(process: Process) {
        // Used only for the detached restart wrapper. Drain stdout and stderr concurrently;
        // reading them sequentially can deadlock if the other pipe fills.
        runCatching { process.outputStream.close() }
        val stdout = Thread({ drainToEnd(process.inputStream) }, "shizuku-drain-out")
        val stderr = Thread({ drainToEnd(process.errorStream) }, "shizuku-drain-err")
        stdout.isDaemon = true
        stderr.isDaemon = true
        stdout.start()
        stderr.start()
        Thread({
            val exit = awaitExitCode(process, 15)
            if (exit == null) terminate(process)
            runCatching { stdout.join(1_500) }
            runCatching { stderr.join(1_500) }
            if (stdout.isAlive || stderr.isAlive) terminate(process)
        }, "shizuku-drain-wait").apply { isDaemon = true; start() }
    }
}
