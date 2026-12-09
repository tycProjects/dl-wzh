package com.faris.island.util

import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pembersihan memori Island. Tidak ada polling, tidak ada timer periodik, tidak ada tahap bertingkat.
 *
 * Tiga jalur:
 *  - SONG   : lagu berganti. Langsung, dengan jeda pendek karena lagu bisa dilewati berkali-kali.
 *  - IDLE   : buka/tutup overlay. Tidak langsung: timer dimulai ulang setiap buka/tutup, dan
 *             pembersihan hanya jalan setelah kapsul tenang selama [IDLE_MS]. Selama pengguna
 *             masih bolak-balik buka/tutup, tidak ada pembersihan sama sekali (CPU tidak naik).
 *  - SYSTEM : sistem meminta memori (langsung).
 *  - UNLOCK : layar terbuka kunci (sekali, setelah jeda singkat agar frame pertama selesai dulu).
 *             Saat layar mati atau terkunci tidak ada pembersihan sama sekali.
 *
 * Setiap jalur, sekali jalan, langsung melakukan pembersihan penuh: cache app, bitmap yang sudah pensiun,
 * cache teks, dan buffer GPU ke level tertinggi. Tidak ada percobaan ulang dan tidak ada pengecekan PSS di
 * jalur ini. Membaca PSS menyentuh statistik proses, dan hasilnya tidak mengubah apa pun yang dibersihkan.
 *
 * Satu pass sekaligus. Permintaan yang datang saat pass lain masih berjalan dilewati, tidak diantre.
 */
object NativeTrim {
    private class Lane(val cooldownMs: Long) {
        var lastAt: Long = Long.MIN_VALUE
    }

    /** Kapsul dianggap tenang setelah sekian lama tanpa buka/tutup. */
    private const val IDLE_MS = 3_500L

    private val songLane = Lane(cooldownMs = 3_000L)
    private val idleLane = Lane(cooldownMs = 0L)
    private val systemLane = Lane(cooldownMs = 5_000L)
    private val unlockLane = Lane(cooldownMs = 4_000L)

    /** Jeda sebelum pembersihan unlock: frame pertama setelah layar menyala harus selesai dulu. */
    private const val UNLOCK_DELAY_MS = 1_200L

    private const val TEXT_CACHE_METHOD = "freeTextLayoutCaches"

    /** ComponentCallbacks2.TRIM_MEMORY_COMPLETE: level tertinggi untuk buffer render. */
    private const val GPU_TRIM_COMPLETE = 80

    private val main = Handler(Looper.getMainLooper())
    private val busy = AtomicBoolean(false)
    private var worker: Handler? = null

    /** Lagu berganti: pembersihan penuh (jalur SONG). */
    fun onSongChanged() = pass(songLane, "song")

    /** Overlay dibuka: hanya menyetel ulang timer idle, pembersihan ditunda. */
    fun onOverlayOpened() = restartIdleTimer()

    /** Overlay ditutup: hanya menyetel ulang timer idle, pembersihan ditunda. */
    fun onOverlayClosed() = restartIdleTimer()

    private val idleRunnable = Runnable { pass(idleLane, "idle") }

    /** Setiap buka/tutup membatalkan timer lama; pembersihan hanya jalan bila tidak ada lagi buka/tutup selama IDLE_MS. */
    private fun restartIdleTimer() {
        if (hopToMain { restartIdleTimer() }) return
        main.removeCallbacks(idleRunnable)
        main.postDelayed(idleRunnable, IDLE_MS)
    }

    /** Sistem meminta memori: pembersihan penuh (jalur SYSTEM). */
    fun onSystemTrim() = pass(systemLane, "system")

    /** Layar terbuka kunci: pembersihan penuh, ditunda sebentar (jalur UNLOCK). */
    fun onUnlocked() {
        if (hopToMain { onUnlocked() }) return
        main.postDelayed({ pass(unlockLane, "unlock") }, UNLOCK_DELAY_MS)
    }

    private fun pass(lane: Lane, reason: String) {
        if (hopToMain { pass(lane, reason) }) return
        val now = SystemClock.elapsedRealtime()
        if (lane.lastAt != Long.MIN_VALUE && now - lane.lastAt < lane.cooldownMs) return
        if (!busy.compareAndSet(false, true)) return
        val h = ensureWorker() ?: return release()
        lane.lastAt = now
        // Di main thread: lepas semua cache yang bisa dibangun ulang sekaligus.
        releaseAllOnMain()
        h.post {
            try {
                hidden("android.graphics.Canvas", TEXT_CACHE_METHOD)
                val gpuOk = trimGpuRaw(GPU_TRIM_COMPLETE)
                IslandDiagnostics.recordDiskOnly("NATIVE_TRIM", "reason=$reason gpu_ok=$gpuOk")
            } catch (t: Throwable) {
                IslandDiagnostics.recordError("NativeTrim", reason, t)
            } finally {
                release()
                // Hentikan thread setelah tugas selesai; pass berikutnya membuat yang baru di main thread.
                main.post {
                    if (worker === h) worker = null
                    h.looper.quitSafely()
                }
            }
        }
    }

    /** Di main thread: lepas semua cache yang bisa dibangun ulang, sekaligus. */
    private fun releaseAllOnMain() {
        runCatching {
            com.faris.island.ai.NoozraNews.trimCache()
            com.faris.island.ai.NotificationDigest.clear()
            com.faris.island.island.clearAppIconCache()
            com.faris.island.island.LikedTracks.release()
            com.faris.island.util.BitmapRelease.onMemoryPressure()
        }
    }

    private fun release() {
        busy.set(false)
    }

    private fun ensureWorker(): Handler? = try {
        worker ?: run {
            val t = HandlerThread("island-clean", Process.THREAD_PRIORITY_BACKGROUND)
            t.start()
            val h = Handler(t.looper)
            worker = h
            h
        }
    } catch (t: Throwable) {
        null
    }

    private fun trimGpuRaw(level: Int): Boolean = runCatching {
        val cls = Class.forName("android.graphics.HardwareRenderer")
        if (android.os.Build.VERSION.SDK_INT >= 28) {
            org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(cls, null, "trimMemory", level)
        } else {
            cls.getMethod("trimMemory", Int::class.javaPrimitiveType).invoke(null, level)
        }
    }.isSuccess

    private fun hidden(className: String, method: String, vararg args: Any) {
        runCatching {
            val cls = Class.forName(className)
            org.lsposed.hiddenapibypass.HiddenApiBypass.invoke(cls, null, method, *args)
        }
    }

    /** Keadaan (busy, worker, lane) hanya disentuh di main thread; panggilan dari thread lain dipindah ke sana. */
    private fun hopToMain(action: () -> Unit): Boolean {
        if (Looper.myLooper() == Looper.getMainLooper()) return false
        main.post(action)
        return true
    }
}
