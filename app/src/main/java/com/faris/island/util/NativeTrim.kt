package com.faris.island.util

import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import com.faris.island.core.IslandMotionController
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pembersihan memori Island. Tidak ada polling periodik dan tidak ada timer berulang. Satu-satunya
 * pengecekan ulang adalah saat pembersihan ditunda karena animasi, dan itu berhenti setelah MAX_DEFER_MS.
 *
 * Pemicu:
 *  - SONG   : lagu berganti (dengan jeda cooldown pendek).
 *  - IDLE   : kapsul tenang setelah buka/tutup overlay atau musik dijeda, selama [IDLE_MS].
 *  - SYSTEM : sistem meminta memori. Langsung, tanpa menunggu animasi. Setelah pembersihan mandiri,
 *             ditambah GC dan pelepasan artwork saat layar mati (GC dilewati bila morph sedang berjalan).
 *  - UNLOCK : layar terbuka kunci (sekali, setelah jeda singkat).
 *
 * Aturan utama: pembersihan TIDAK pernah jalan di tengah animasi morph. Melepas cache ikon dan
 * memanggil trimMemory GPU saat pegas masih bergerak memaksa semua layer dibangun ulang dan membuat
 * animasi tersendat. Bila animasi sedang berjalan, pembersihan ditunda dan dicek ulang tiap
 * [DEFER_STEP_MS]; begitu animasi selesai, pembersihan penuh tetap dijalankan. Batas tunggu
 * [MAX_DEFER_MS] memastikan pembersihan tidak pernah tertunda selamanya.
 *
 * Satu pass sekaligus. Permintaan yang datang saat pass lain masih berjalan dilewati.
 */
object NativeTrim {
    private class Lane(val cooldownMs: Long) {
        var lastAt: Long = Long.MIN_VALUE
    }

    /** Kapsul dianggap tenang setelah sekian lama tanpa buka/tutup. */
    private const val IDLE_MS = 3_500L

    /** Jeda cek ulang saat pembersihan ditunda karena animasi. */
    private const val DEFER_STEP_MS = 400L

    /** Batas tunggu: setelah ini pembersihan tetap jalan walau animasi masih berlangsung. */
    private const val MAX_DEFER_MS = 12_000L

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

    private var pendingLane: Lane? = null
    private var pendingReason = ""
    private var pendingSince = Long.MIN_VALUE
    private val retryRunnable = Runnable { retryDeferred() }

    /** Lagu berganti: pembersihan penuh (jalur SONG). */
    fun onSongChanged() = pass(songLane, "song")

    /** Overlay dibuka: hanya menyetel ulang timer idle. */
    fun onOverlayOpened() = restartIdleTimer()

    /** Overlay ditutup: hanya menyetel ulang timer idle. */
    fun onOverlayClosed() = restartIdleTimer()

    /** Musik dijeda: jalur idle, sehingga pembersihan juga ditunda bila morph masih berjalan. */
    fun onPlaybackPaused() = restartIdleTimer()

    private val idleRunnable = Runnable { pass(idleLane, "idle") }

    /** Setiap buka/tutup membatalkan timer lama; pembersihan hanya jalan bila tidak ada lagi buka/tutup selama IDLE_MS. */
    private fun restartIdleTimer() {
        if (hopToMain { restartIdleTimer() }) return
        main.removeCallbacks(idleRunnable)
        main.postDelayed(idleRunnable, IDLE_MS)
    }

    /** Sistem meminta memori: langsung, tanpa menunda (jalur SYSTEM). */
    fun onSystemTrim() = pass(systemLane, "system", forced = true)

    /** Layar terbuka kunci: pembersihan penuh, ditunda sebentar (jalur UNLOCK). */
    fun onUnlocked() {
        if (hopToMain { onUnlocked() }) return
        main.postDelayed({ pass(unlockLane, "unlock") }, UNLOCK_DELAY_MS)
    }

    private fun pass(lane: Lane, reason: String, forced: Boolean = false) {
        if (hopToMain { pass(lane, reason, forced) }) return
        if (!forced && IslandMotionController.morphing.value) {
            defer(lane, reason)
            return
        }
        runPass(lane, reason)
    }

    /** Simpan permintaan terbaru dan cek ulang setelah jeda singkat. */
    private fun defer(lane: Lane, reason: String) {
        if (pendingSince == Long.MIN_VALUE) pendingSince = SystemClock.elapsedRealtime()
        pendingLane = lane
        pendingReason = reason
        main.removeCallbacks(retryRunnable)
        main.postDelayed(retryRunnable, DEFER_STEP_MS)
    }

    private fun retryDeferred() {
        val lane = pendingLane ?: return
        val waited = SystemClock.elapsedRealtime() - pendingSince
        if (IslandMotionController.morphing.value && waited < MAX_DEFER_MS) {
            main.postDelayed(retryRunnable, DEFER_STEP_MS)
            return
        }
        val reason = pendingReason
        pendingLane = null
        pendingSince = Long.MIN_VALUE
        runPass(lane, reason)
    }

    private fun runPass(lane: Lane, reason: String) {
        val now = SystemClock.elapsedRealtime()
        if (lane.lastAt != Long.MIN_VALUE && now - lane.lastAt < lane.cooldownMs) return
        if (!busy.compareAndSet(false, true)) return
        val h = ensureWorker() ?: return release()
        lane.lastAt = now
        // Di main thread: lepas semua cache yang bisa dibangun ulang sekaligus (hanya saat animasi diam).
        // Jalur idle (buka/tutup) tetap memakai pembersihan dasar; jalur lain dibersihkan lebih agresif.
        releaseAllOnMain(aggressive = lane !== idleLane, system = lane === systemLane)
        h.post {
            try {
                hidden("android.graphics.Canvas", TEXT_CACHE_METHOD)
                val gpuOk = trimGpuRaw(GPU_TRIM_COMPLETE)
                // Tekanan sistem: setelah pembersihan mandiri selesai, kumpulkan heap Java yang tidak terpakai.
                // Dilewati bila animasi morph sedang berjalan agar tidak mengganggu gerak kapsul.
                if (lane === systemLane && !IslandMotionController.morphing.value) {
                    runCatching { System.gc() }
                }
                com.faris.island.util.IslandDiagnostics.recordDiskOnly("NATIVE_TRIM", "reason=$reason gpu_ok=$gpuOk")
            } catch (t: Throwable) {
                com.faris.island.util.IslandDiagnostics.recordError("NativeTrim", reason, t)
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

    /**
     * Di main thread: lepas semua cache yang bisa dibangun ulang, sekaligus.
     * [aggressive] menambah pelepasan cache catatan aplikasi (dibaca ulang dari aset saat dibutuhkan).
     */
    private fun releaseAllOnMain(aggressive: Boolean, system: Boolean) {
        runCatching {
            com.faris.island.ai.NoozraNews.trimCache()
            com.faris.island.ai.NotificationDigest.clear()
            com.faris.island.island.clearAppIconCache()
            com.faris.island.island.LikedTracks.release()
            com.faris.island.util.BitmapRelease.onMemoryPressure()
            if (aggressive) {
                com.faris.island.ai.AppSkills.trimCache()
                com.faris.island.island.ItunesGenre.trimCache()
            }
            if (system) {
                com.faris.island.media.ArtworkBrain.releaseForSystemPressure()
                com.faris.island.service.WhatsAppNotificationListener.onTrimMemory()
            }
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

    /** Keadaan (busy, worker, lane, pending) hanya disentuh di main thread; panggilan lain dipindah ke sana. */
    private fun hopToMain(action: () -> Unit): Boolean {
        if (Looper.myLooper() == Looper.getMainLooper()) return false
        main.post(action)
        return true
    }
}
