package com.faris.island.system

import androidx.compose.ui.geometry.Offset
import com.faris.island.core.ScreenState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Posisi jari di seluruh layar, dibaca dari `getevent` lewat Shizuku. Hanya jalan saat dipakai
 * (mata idle aktif), layar menyala, dan Shizuku siap. Tanpa itu [isLive] tetap false dan mata
 * kembali ke sentuhan lokal di capsule.
 *
 * Hemat CPU: sampel dibatasi ~30 Hz, sampel yang geser kurang dari [MIN_MOVE_PX] dibuang, parsing
 * tanpa regex/split per baris, dan info perangkat disimpan agar tidak dibaca ulang.
 * shortcut: sumbu diasumsikan sejajar layar (potret); perangkat tanpa ABS_MT_POSITION_X/Y tidak didukung.
 */
object TouchStream {
    private const val TAG = "IslandTouch"

    private class Device(val path: String, val maxX: Float, val maxY: Float)

    /** Jarak minimum (px) sebelum posisi dikirim ulang. Di bawah ini tidak terlihat di mata. */
    private const val MIN_MOVE_PX = 6f
    /** Interval minimum antar kiriman posisi (ms), sekitar 30 Hz. */
    private const val MIN_INTERVAL_MS = 33L

    private val _target = MutableStateFlow<Offset?>(null)
    /** Posisi jari dalam piksel layar; null saat tidak ada jari di layar. */
    val target: StateFlow<Offset?> = _target.asStateFlow()

    /** True saat pembacaan sentuh seluruh layar sedang berjalan. */
    @Volatile
    var isLive: Boolean = false
        private set

    private var users = 0
    private var screenW = 1f
    private var screenH = 1f
    private var process: Process? = null
    private var scope: CoroutineScope? = null
    private var watchJob: Job? = null
    private var cachedDevice: Device? = null
    private var lastSent: Offset? = null
    private var lastSentAtMs = 0L

    /** Dipanggil saat mata idle tampil. Pemakai banyak dihitung; stream hanya satu. */
    @Synchronized
    fun acquire(screenWidthPx: Float, screenHeightPx: Float) {
        users++
        screenW = screenWidthPx.coerceAtLeast(1f)
        screenH = screenHeightPx.coerceAtLeast(1f)
        if (users == 1) {
            val s = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            scope = s
            watchJob = s.launch {
                // Layar mati: hentikan proses. Layar nyala lagi: mulai lagi (jika masih dipakai).
                ScreenState.interactive.collect { on -> if (on) startIfNeeded() else stop() }
            }
        }
    }

    @Synchronized
    fun release() {
        users = (users - 1).coerceAtLeast(0)
        if (users == 0) {
            watchJob?.cancel()
            watchJob = null
            scope?.cancel()
            scope = null
            stop()
        }
    }

    private fun startIfNeeded() {
        val s = scope ?: return
        if (process != null) return
        s.launch {
            val dev = cachedDevice ?: findTouchDevice()?.also { cachedDevice = it }
            if (dev == null) { Log.w(TAG, "tidak ada perangkat sentuh (getevent -p gagal atau Shizuku belum aktif)"); return@launch }
            val p = ShizukuShell.openStream("getevent -l ${dev.path}")
            if (p == null) { Log.w(TAG, "Shizuku tidak bisa membuka proses getevent"); return@launch }
            val accepted = synchronized(this@TouchStream) {
                if (users == 0 || !ScreenState.interactive.value || process != null) false
                else { process = p; true }
            }
            if (!accepted) {
                ShizukuShell.closeStream(p)
                return@launch
            }
            isLive = true
            read(p, dev)
        }
    }

    private fun read(p: Process, dev: Device) {
        var x = -1f
        var y = -1f
        var down = false
        try {
            BufferedReader(InputStreamReader(p.inputStream), 512).forEachLine { raw ->
                // Format `getevent -l`: "/dev/input/eventN: EV_ABS ABS_MT_POSITION_X 00000a4c".
                // Ambil dua token terakhir tanpa regex dan tanpa split (lebih sedikit objek).
                val line = raw.trimEnd()
                val lastSp = line.lastIndexOf(' ')
                if (lastSp <= 0) return@forEachLine
                val prevSp = line.lastIndexOf(' ', lastSp - 1)
                if (prevSp < 0) return@forEachLine
                val code = line.substring(prevSp + 1, lastSp)
                val value = line.substring(lastSp + 1)
                when (code) {
                    "ABS_MT_POSITION_X" -> value.toLongOrNull(16)?.let { x = it.toFloat() }
                    "ABS_MT_POSITION_Y" -> value.toLongOrNull(16)?.let { y = it.toFloat() }
                    "BTN_TOUCH" -> down = value == "DOWN"
                    "SYN_REPORT" -> publish(dev, x, y, down)
                }
            }
        } catch (t: Throwable) {
            // Proses dihentikan (layar mati, mata dimatikan, atau Shizuku putus).
            Log.d(TAG, "stream berhenti: ${t.message}")
        } finally {
            synchronized(this) {
                if (process === p) process = null
                isLive = false
                lastSent = null
                _target.value = null
            }
        }
    }

    /** Dipanggil tiap SYN_REPORT. Kebanyakan dibuang di sini agar UI tidak bekerja tiap sampel. */
    private fun publish(dev: Device, x: Float, y: Float, down: Boolean) {
        if (!down || x < 0f || y < 0f) {
            if (lastSent != null) {
                lastSent = null
                _target.value = null
            }
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastSentAtMs < MIN_INTERVAL_MS) return
        val next = Offset(x / dev.maxX * screenW, y / dev.maxY * screenH)
        val prev = lastSent
        if (prev != null && kotlin.math.abs(next.x - prev.x) < MIN_MOVE_PX && kotlin.math.abs(next.y - prev.y) < MIN_MOVE_PX) return
        lastSent = next
        lastSentAtMs = now
        _target.value = next
    }

    @Synchronized
    fun stop() {
        process?.let { ShizukuShell.closeStream(it) }
        process = null
        isLive = false
        lastSent = null
        _target.value = null
    }

    /** Cari perangkat layar sentuh dan batas sumbu X/Y-nya dari `getevent -p`. Hasilnya di-cache. */
    private fun findTouchDevice(): Device? {
        val out = ShizukuShell.captureResult("getevent -p", maxChars = 40_000, timeoutSeconds = 5).stdout
        var path: String? = null
        var mx = 0f
        var my = 0f
        for (raw in out.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("add device")) {
                path = line.substringAfter(": ", "").trim().ifEmpty { null }
                mx = 0f
                my = 0f
                continue
            }
            if (line.startsWith("ABS_MT_POSITION_X")) mx = maxOf(mx, maxValue(line))
            if (line.startsWith("ABS_MT_POSITION_Y")) my = maxOf(my, maxValue(line))
            val p = path
            if (p != null && mx > 0f && my > 0f) return Device(p, mx, my)
        }
        return null
    }

    private fun maxValue(line: String): Float {
        val i = line.indexOf("max ")
        if (i < 0) return 0f
        var end = i + 4
        while (end < line.length && line[end].isDigit()) end++
        return line.substring(i + 4, end).toFloatOrNull() ?: 0f
    }
}
