package com.faris.island.util

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.Date
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * In-app diagnostic recorder. Off by default. When off, [record] is a single volatile read.
 *
 * When on, it stays cheap: no per-call list copy (the old version copied up to 1800 lines on
 * EVERY record, many times a second during animations), compact date formatting, and the UI
 * snapshot is published at most every [PUBLISH_MS].
 */
object IslandDiagnostics {
    // Full history is append-only on disk; only a small tail is kept in RAM for the settings UI.
    private const val RAM_TAIL = 200
    /** Disk cap: when the log grows past this, it rolls to internal.log.1 (one generation kept). */
    private const val MAX_FILE_BYTES = 2L * 1024 * 1024
    private const val PUBLISH_MS = 500L
    private val lock = Any()
    private val entries = ArrayDeque<String>(RAM_TAIL)
    private val main = Handler(Looper.getMainLooper())

    /**
     * - ThreadPoolExecutor 1 thread dengan allowCoreThreadTimeOut(true): thread ditulis
     *   hanya saat ada pekerjaan dan mati setelah WRITER_IDLE_SECONDS idle.
     * - Antrean dibatasi QUEUE_CAP; saat penuh, tulisan TERLAMA dibuang (kebijakan
     *   shutdown jelas: log diagnostik boleh hilang, RAM/CPU tidak boleh membengkak).
     */
    private const val QUEUE_CAP = 64
    private const val WRITER_IDLE_SECONDS = 15L
    private val diskWriter = java.util.concurrent.ThreadPoolExecutor(
        1, 1,
        WRITER_IDLE_SECONDS, TimeUnit.SECONDS,
        java.util.concurrent.LinkedBlockingQueue<Runnable>(QUEUE_CAP),
        { r -> Thread(r, "IslandDiagnosticsWriter").apply { isDaemon = true } },
        java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy()
    ).apply { allowCoreThreadTimeOut(true) }
    @Volatile private var recordingEnabled: Boolean = false
    // Lines are collected in memory and written to disk in one batch every FLUSH_MS, instead of one
    // disk append (plus date formatting) per event. Nothing wakes up when no event is recorded.
    private const val FLUSH_MS = 2_000L
    private val pendingDisk = StringBuilder()
    private val flushRunnable = Runnable { flushDisk() }
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
    @Volatile private var publishScheduled = false
    @Volatile private var logFile: java.io.File? = null
    @Volatile private var historyLoaded = false
    private val _snapshot = MutableStateFlow<List<String>>(emptyList())
    val snapshot = _snapshot.asStateFlow()

    private val publishRunnable = Runnable {
        publishScheduled = false
        if (recordingEnabled) _snapshot.value = synchronized(lock) { entries.toList() }
    }

    fun init(context: android.content.Context) {
        // Initialization is deliberately inert. Do not create/read the log file, publish a
        // snapshot, or start disk work until the user enables Diagnostics in Settings.
        logFile = java.io.File(context.applicationContext.filesDir, "diagnostics/internal.log")
    }

    @Synchronized
    /** True while the user-enabled diagnostics log is on. Callers skip building snapshots otherwise. */
    fun isRecording(): Boolean = recordingEnabled

    fun setEnabled(enabled: Boolean) {
        if (recordingEnabled == enabled) return
        recordingEnabled = enabled
        if (!enabled) {
            publishScheduled = false
            main.removeCallbacks(publishRunnable)
            main.removeCallbacks(flushRunnable)
            flushScheduled = false
            synchronized(lock) { pendingDisk.setLength(0) }
            // setelah Diagnostics dimatikan (guard recordingEnabled di dalam runnable tetap ada).
            diskWriter.queue.clear()
            return
        }
        val file = logFile
        if (!historyLoaded && file != null) {
            historyLoaded = true
            runCatching {
                if (file.exists()) {
                    val tail = file.useLines { lines ->
                        // Stream the file and keep only the last lines: the whole log is never held in memory.
                        val keep = java.util.ArrayDeque<String>(RAM_TAIL)
                        for (line in lines) { if (keep.size >= RAM_TAIL) keep.removeFirst(); keep.addLast(line) }
                        keep.toList()
                    }
                    synchronized(lock) { entries.clear(); tail.forEach(entries::addLast) }
                }
            }
            main.post(publishRunnable)
        }
        record("DIAGNOSTICS_READY", "fileBacked=true history=append_only ramTail=$RAM_TAIL")
        record("DIAGNOSTICS_RECORDING", "verbose=true")
    }

    fun isEnabled(): Boolean = recordingEnabled

    inline fun recordLazy(event: String, detail: () -> String) {
        if (isEnabled()) record(event, detail())
    }

    /** Failures are recorded only while the user-enabled Diagnostics feature is active. */
    fun recordError(component: String, stage: String, error: Throwable, context: String = "") {
        if (!recordingEnabled) return
        val stack = error.stackTraceToString().take(12_000)
        val detail = buildString {
            append("component=").append(component)
            append(" stage=").append(stage)
            if (context.isNotBlank()) append(" context=").append(sanitize(context))
            append(" exception=").append(error.javaClass.name)
            append(" message=").append(sanitize(error.message ?: "(no message)"))
            append(" stack=").append(sanitize(stack))
        }
        writeLine("ERROR", detail)
    }

    fun record(event: String, detail: String = "") {
        if (!recordingEnabled) return
        writeLine(event, detail)
    }

    /**
     * Catatan yang hanya ditulis ke disk. Tidak masuk tail RAM atau snapshot UI, sehingga nilainya
     * (mis. angka PSS) tidak menetap di memori proses setelah ditulis.
     */
    /** Sama dengan [recordDiskOnly], tetapi string detail hanya dibangun saat diagnostik aktif. */
    inline fun recordDiskOnlyLazy(event: String, detail: () -> String) {
        if (isEnabled()) recordDiskOnly(event, detail())
    }

    fun recordDiskOnly(event: String, detail: String = "") {
        if (!recordingEnabled) return
        writeLine(event, detail, ram = false)
    }

    private fun sanitize(value: String): String = value
        .replace(Regex("(?i)(api[_-]?key|authorization|bearer)\\s*[:=]\\s*[^\\s,;]+"), "\$1=<redacted>")
        .replace(Regex("(?i)(key=)[^&\\s]+"), "\$1<redacted>")
        .take(12_000)

    private fun writeLine(event: String, detail: String, ram: Boolean = true) {
        if (!recordingEnabled) return
        val up = SystemClock.uptimeMillis()
        // Wall-clock date/time is recorded on every line so a log can be correlated with
        // the user's report. Uptime remains alongside it for measuring in-process intervals.
        val wall = System.currentTimeMillis()
        val line: String
        synchronized(lock) {
            val timestamp = dateFormat.format(Date(wall))
            line = StringBuilder(timestamp.length + event.length + detail.length + 24)
                .append(timestamp).append(" +").append(up).append("ms | ").append(event)
                .apply { if (detail.isNotEmpty()) append(" | ").append(detail) }
                .toString()
            if (com.faris.island.BuildConfig.DEBUG) Log.d("AndroidIsland", line)
            if (ram) {
                if (entries.size >= RAM_TAIL) entries.removeFirst()
                entries.addLast(line)
            }
            if (logFile != null) {
                pendingDisk.append(line).append('\n')
                if (pendingDisk.length > MAX_PENDING_CHARS) flushDiskLocked()
            }
        }
        if (ram && !publishScheduled) {
            publishScheduled = true
            main.postDelayed(publishRunnable, PUBLISH_MS)
        }
        if (logFile != null && !flushScheduled) {
            flushScheduled = true
            main.postDelayed(flushRunnable, FLUSH_MS)
        }
    }

    @Volatile private var flushScheduled = false
    private const val MAX_PENDING_CHARS = 64 * 1024

    private fun flushDisk() {
        synchronized(lock) { flushScheduled = false; flushDiskLocked() }
    }

    /** Hands the batched lines to the writer thread. Caller holds [lock]. */
    private fun flushDiskLocked() {
        if (pendingDisk.isEmpty()) return
        val target = logFile ?: return
        val batch = pendingDisk.toString()
        pendingDisk.setLength(0)
        diskWriter.execute {
            // A batch queued before the user switched Diagnostics off must not be written afterward.
            if (recordingEnabled) runCatching {
                target.parentFile?.mkdirs()
                if (target.length() > MAX_FILE_BYTES) {
                    val rolled = java.io.File(target.parentFile, target.name + ".1")
                    rolled.delete()
                    target.renameTo(rolled)
                }
                target.appendText(batch, Charsets.UTF_8)
            }.onFailure { if (recordingEnabled) Log.e("AndroidIsland", "Could not persist diagnostic log", it) }
        }
    }

    /**
     * Lightweight on-demand memory/CPU sample for field diagnostics. This is deliberately
     * event-driven (mode switch / notification), never sampled on every animation frame.
     * Native PSS is reported separately; GPU composition still requires gfxinfo/Perfetto.
     */
    fun recordResourceSnapshot(reason: String) {
        if (!recordingEnabled) return
        val runtime = Runtime.getRuntime()
        val javaUsedKb = (runtime.totalMemory() - runtime.freeMemory()) / 1024L
        val javaMaxKb = runtime.maxMemory() / 1024L
        val info = android.os.Debug.MemoryInfo()
        android.os.Debug.getMemoryInfo(info)
        val cpuMs = android.os.Process.getElapsedCpuTime()
        // Disk saja: angka PSS dan native heap tidak ditahan di RAM tail atau snapshot.
        recordDiskOnly(
            "RESOURCE_SNAPSHOT",
            "reason=$reason javaUsedKb=$javaUsedKb javaMaxKb=$javaMaxKb " +
                "dalvikPssKb=${info.dalvikPss} nativePssKb=${info.nativePss} " +
                "otherPssKb=${info.otherPss} totalPssKb=${info.totalPss} processCpuMs=$cpuMs " +
                "nativeAllocKb=${android.os.Debug.getNativeHeapAllocatedSize() / 1024L} " +
                "nativeSizeKb=${android.os.Debug.getNativeHeapSize() / 1024L} " +
                "nativeFreeKb=${android.os.Debug.getNativeHeapFreeSize() / 1024L}"
        )
    }

    /** Flushes queued writes before reading the file, preventing the copy action from racing
     * the append-only writer and silently copying an empty or incomplete log. */
    suspend fun exportTextAsync(): String = withContext(Dispatchers.IO) {
        if (!recordingEnabled) return@withContext ""
        runCatching { diskWriter.submit(Runnable { }).get(3, TimeUnit.SECONDS) }
        val target = logFile
        if (target != null && target.exists()) {
            runCatching { target.readText(Charsets.UTF_8) }
                .getOrElse { synchronized(lock) { entries.joinToString("\n") } }
        } else synchronized(lock) { entries.joinToString("\n") }
    }

    fun clear() {
        synchronized(lock) { entries.clear() }
        // When disabled, clear only in-memory state: no background disk operation is allowed.
        if (recordingEnabled) {
            logFile?.let { file -> diskWriter.execute {
                if (recordingEnabled) runCatching { file.writeText("", Charsets.UTF_8) }
            } }
        }
        _snapshot.value = emptyList()
    }
}
