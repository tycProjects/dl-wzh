package com.faris.island.util

import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import com.faris.island.core.IslandBus
import com.faris.island.core.IslandMotionController
import com.faris.island.core.IslandState
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Pembersihan memori Island. Tanpa pengecekan PSS dan tanpa pengecekan di latar belakang.
 *
 * Pemicu:
 *  - IDLE       : panel selesai tertutup dan tenang 3 dtk setelah animasi terakhir.
 *  - SONG       : lagu berganti.
 *  - PAUSE      : musik dijeda.
 *  - LONG_SCREEN_OFF : layar mati lebih lama dari [LONG_SCREEN_OFF_MS]. Satu timer sekali jalan,
 *                 dibatalkan saat layar menyala lagi.
 *  - SYSTEM     : sistem Android meminta memori (langsung).
 *
 * Pemicu IDLE dan PAUSE melepas cache yang mudah dibangun ulang dan menjalankan GC.
 * Pemicu SONG, LONG_SCREEN_OFF, dan SYSTEM juga melepas cache dalam dan menjalankan trim GPU penuh.
 * LONG_SCREEN_OFF hanya sekali per siklus mati layar: timer dijadwalkan saat layar mati, dibatalkan
 * saat layar menyala, dan tidak dijadwalkan ulang setelah berjalan.
 *
 * Tidak ada pembersihan saat morph berjalan. Pemicu yang datang saat morph ditunda, dan dijalankan
 * tepat saat [onMorphSettled] dipanggil (event dari IslandRoot, tanpa polling dan tanpa timer cadangan).
 * Satu pass sekaligus; permintaan yang bertabrakan dengan pass yang sedang berjalan dilewati.
 */
object NativeTrim {
    private class Lane(val cooldownMs: Long, val deep: Boolean) {
        var lastAt: Long = Long.MIN_VALUE
    }

    /** Layar mati selama ini sebelum pembersihan dalam dijalankan. */
    const val LONG_SCREEN_OFF_MS = 120_000L

    private const val TEXT_CACHE_METHOD = "freeTextLayoutCaches"

    /** ComponentCallbacks2 level untuk HardwareRenderer.trimMemory: COMPLETE = semua buffer GPU. */
    private const val GPU_TRIM_COMPLETE = 80

    private val idleLane = Lane(cooldownMs = 0L, deep = false)
    private val songLane = Lane(cooldownMs = 3_000L, deep = true)
    private val pauseLane = Lane(cooldownMs = 0L, deep = false)
    private val longScreenOffLane = Lane(cooldownMs = 0L, deep = true)
    private val systemLane = Lane(cooldownMs = 5_000L, deep = true)

    private val main = Handler(Looper.getMainLooper())
    private val busy = AtomicBoolean(false)
    private var worker: Handler? = null
    private val workerLock = Any()

    /** Pemicu yang menunggu morph berhenti. Hanya satu: yang terbaru menggantikan yang lama. */
    private var pendingLane: Lane? = null
    private var pendingReason = ""

    /** Pemicu idle menunggu morph berhenti; dibangunkan oleh [onMorphSettled], bukan oleh timer. */
    private var idleAwaitingMorph = false

    private var idleLastBusyAt = 0L
    private val idleRunnable = Runnable { idleCheck() }

    private val longScreenOffRunnable = Runnable { pass(longScreenOffLane, "long_screen_off") }

    fun onSongChanged() = pass(songLane, "song")

    fun onPlaybackPaused() = pass(pauseLane, "pause")

    /** Panel dibuka: batalkan pemicu idle yang sedang menunggu. */
    fun onOverlayOpened() {
        if (hopToMain { onOverlayOpened() }) return
        main.removeCallbacks(idleRunnable)
        idleAwaitingMorph = false
    }

    /** Panel selesai tertutup: mulai hitung jeda tenang 3 dtk setelah morph berhenti. */
    fun onOverlayClosed() {
        if (hopToMain { onOverlayClosed() }) return
        idleLastBusyAt = SystemClock.elapsedRealtime()
        main.removeCallbacks(idleRunnable)
        main.postDelayed(idleRunnable, IdleQuietGate.QUIET_MS)
    }

    /**
     * Event dari IslandRoot saat morph berhenti. Membangunkan pemicu yang menunggu, tanpa polling.
     * Pemicu idle dihitung ulang 3 dtk dari sini; pemicu lain (lagu, pause) langsung dijalankan.
     */
    fun onMorphSettled() {
        if (hopToMain { onMorphSettled() }) return
        if (idleAwaitingMorph) {
            idleAwaitingMorph = false
            idleLastBusyAt = SystemClock.elapsedRealtime()
            main.removeCallbacks(idleRunnable)
            main.postDelayed(idleRunnable, IdleQuietGate.QUIET_MS)
        }
        val lane = pendingLane
        if (lane != null) {
            val reason = pendingReason
            pendingLane = null
            pendingReason = ""
            runPass(lane, reason)
        }
    }

    /** Layar mati: satu timer sekali jalan. Tidak ada pengecekan berulang. */
    fun onScreenOff() {
        if (hopToMain { onScreenOff() }) return
        main.removeCallbacks(longScreenOffRunnable)
        main.postDelayed(longScreenOffRunnable, LONG_SCREEN_OFF_MS)
    }

    /** Layar menyala: batalkan timer layar mati lama. */
    fun onScreenOn() {
        if (hopToMain { onScreenOn() }) return
        main.removeCallbacks(longScreenOffRunnable)
    }

    fun onSystemTrim() = pass(systemLane, "system", forced = true)

    /** Timer idle berbunyi. Tidak menjadwalkan ulang saat morph; menunggu [onMorphSettled]. */
    private fun idleCheck() {
        val morphing = IslandMotionController.morphing.value
        val expanded = IslandBus.state.value.islandState == IslandState.EXPANDED
        val wait = IdleQuietGate.nextWaitMs(morphing, expanded, idleLastBusyAt, SystemClock.elapsedRealtime())
        when (wait) {
            IdleQuietGate.CANCEL -> Unit
            IdleQuietGate.MORPHING -> idleAwaitingMorph = true
            IdleQuietGate.RUN_NOW -> pass(idleLane, "idle")
            else -> main.postDelayed(idleRunnable, wait)
        }
    }

    private fun pass(lane: Lane, reason: String, forced: Boolean = false) {
        if (hopToMain { pass(lane, reason, forced) }) return
        if (!forced && IslandMotionController.morphing.value) {
            // Ditunda sampai morph berhenti. Tidak ada timer cadangan: pembersihan tidak pernah jalan saat animasi.
            pendingLane = lane
            pendingReason = reason
            return
        }
        runPass(lane, reason)
    }

    private fun runPass(lane: Lane, reason: String) {
        val now = SystemClock.elapsedRealtime()
        if (lane.lastAt != Long.MIN_VALUE && now - lane.lastAt < lane.cooldownMs) return
        if (!busy.compareAndSet(false, true)) return
        val h = ensureWorker() ?: return release()
        lane.lastAt = now
        releaseOnMain(lane.deep)
        h.post {
            try {
                hidden("android.graphics.Canvas", TEXT_CACHE_METHOD)
                if (lane.deep) trimGpuRaw(GPU_TRIM_COMPLETE)
                if (!IslandMotionController.morphing.value) runCatching { System.gc() }
                IslandDiagnostics.recordDiskOnlyLazy("NATIVE_TRIM") { "reason=$reason deep=${lane.deep}" }
            } catch (t: Throwable) {
                IslandDiagnostics.recordError("NativeTrim", reason, t)
            } finally {
                finish(h)
            }
        }
    }

    /** Selesai satu pass. Worker dihentikan di sini, di dalam thread worker itu sendiri. */
    private fun finish(h: Handler) {
        synchronized(workerLock) { if (worker === h) worker = null }
        release()
        h.looper.quitSafely()
    }

    /**
     * Di main thread. Selalu melepas bitmap yang tidak dimiliki siapa pun (owner-aware di BitmapRelease).
     * Cache yang mudah dibangun ulang dilepas di semua pemicu. Cache ikon, genre, dan artwork hanya
     * untuk pemicu dalam. NotificationDigest tidak pernah dilepas: data yang dipakai AI, sudah dibatasi 30.
     */
    private fun releaseOnMain(deep: Boolean) {
        runCatching {
            com.faris.island.util.BitmapRelease.onMemoryPressure()
            com.faris.island.ai.NoozraNews.trimCache()
            com.faris.island.ai.AppSkills.trimCache()
            com.faris.island.service.WhatsAppNotificationListener.onTrimMemory()
            if (deep) {
                com.faris.island.island.clearAppIconCache()
                com.faris.island.island.LikedTracks.release()
                com.faris.island.island.ItunesGenre.trimCache()
                com.faris.island.media.ArtworkBrain.releaseForSystemPressure()
            }
        }
    }

    private fun release() {
        busy.set(false)
    }

    private fun ensureWorker(): Handler? = try {
        synchronized(workerLock) {
            worker ?: run {
                val t = HandlerThread("island-clean", Process.THREAD_PRIORITY_BACKGROUND)
                t.start()
                val h = Handler(t.looper)
                worker = h
                h
            }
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

    private fun hopToMain(action: () -> Unit): Boolean {
        if (Looper.myLooper() == Looper.getMainLooper()) return false
        main.post(action)
        return true
    }
}
