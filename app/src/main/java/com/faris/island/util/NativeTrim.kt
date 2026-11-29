package com.faris.island.util

import android.content.ComponentCallbacks2
import android.os.SystemClock
import org.lsposed.hiddenapibypass.HiddenApiBypass
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * The overlay is always "visible" to Android, so the system never sends the UI-hidden trim that normally
 * empties the hardware renderer's caches (GPU resource cache, glyph/font caches). This asks for that trim
 * ourselves whenever the island goes quiet (capsule only, hidden, or screen off). Nothing is lost: the caches
 * are rebuilt on the next draw. It is event-driven and rate limited; it never runs in a loop.
 */
object NativeTrim {
    private const val MIN_TRIM_GAP_MS = 3_000L
    private val trimLock = Any()
    private var lastTrimAt = 0L

    // A zero-core, single-max worker is created only when a trim is actually requested and
    // expires after 10 seconds idle. This avoids creating a fresh Thread for every trim while
    // also avoiding a permanently resident executor thread in the background.
    private val trimExecutor = ThreadPoolExecutor(
        0, 1, 10L, TimeUnit.SECONDS, LinkedBlockingQueue(1),
        { task -> Thread(task, "island-trim").apply { isDaemon = true; priority = Thread.MIN_PRIORITY } },
        ThreadPoolExecutor.AbortPolicy()
    )

    fun trimWhenIdle(reason: String) {
        // Hanya saat layar mati / tekanan memori sistem. Trim saat capsule diam (idle) membuang cache GPU, heap, dan artwork
        // yang langsung dibangun ulang saat state berikutnya masuk. Akibatnya terjadi siklus
        // buang-bangun terus-menerus: major fault naik (file mmap dibaca ulang dari disk) dan CPU
        // ikut naik saat idle. Di layar mati tidak ada yang terlihat, jadi biaya rebuild tidak terasa.
        // Diizinkan: layar mati, permintaan sistem (trim_memory_*), dan pelepasan OCR sekali setelah idle.
        if (reason != "screen_off" && !reason.startsWith("trim_memory_") && reason != "ocr_release") return
        val now = SystemClock.elapsedRealtime()
        synchronized(trimLock) {
            if (now - lastTrimAt < MIN_TRIM_GAP_MS) return
            lastTrimAt = now
        }
        // HardwareRenderer.trimMemory is a static API only from Android 10 (API 29); older ROMs skip it.
        // Renderer and heap trimming are serialized off the caller (often main) thread. No
        // explicit GC is requested; only platform/runtime caches and already-free heap pages
        // are offered back to the OS. Rejected duplicate work is safe to drop.
        runCatching {
            trimExecutor.execute {
            val rendererTrimmed = android.os.Build.VERSION.SDK_INT >= 29 && runCatching {
                HiddenApiBypass.invoke(
                    Class.forName("android.graphics.HardwareRenderer"), null, "trimMemory",
                    ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN
                )
            }.isSuccess
            runCatching {
                val vm = Class.forName("dalvik.system.VMRuntime")
                HiddenApiBypass.invoke(vm, HiddenApiBypass.invoke(vm, null, "getRuntime"), "trimHeap")
            }
            IslandDiagnostics.recordLazy("IDLE_TRIM_NATIVE") { "reason=$reason renderer=$rendererTrimmed" }
            }
        }.onFailure { IslandDiagnostics.record("TRIM_QUEUE_REJECTED", "kind=idle reason=${it.javaClass.simpleName}") }
        val gc = false
        // Drop small caches that refill on demand (layar mati saja, lihat guard di atas).
        com.faris.island.ai.NoozraNews.trimCache()
        com.faris.island.island.clearAppIconCache()
        BitmapPool.clear()
        IslandDiagnostics.recordLazy("IDLE_TRIM") { "reason=$reason renderer=scheduled gc=$gc" }
    }
}
