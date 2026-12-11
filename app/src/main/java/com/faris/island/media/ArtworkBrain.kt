package com.faris.island.media

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.faris.island.core.DeviceProfile
import com.faris.island.core.IslandBus
import com.faris.island.engine.art.ArtworkPolicy
import com.faris.island.service.WhatsAppNotificationListener

/**
 * Kotlin hanya menjalankan keputusan ArtworkPolicy (Java). Di sini tidak ada aturan waktu.
 *
 * Alur:
 *  - layar mati: satu penjadwal sekali, sesuai jeda yang diberikan ArtworkPolicy;
 *  - saat penjadwal berbunyi: Java memutuskan KEEP, RECHECK (jadwal satu kali lagi), atau RELEASE;
 *  - layar hidup: penjadwal dibatalkan; bila artwork sempat dilepas, lagu aktif didekode ulang.
 * Tidak ada polling dan tidak ada loop.
 */
object ArtworkBrain {
    private val main = Handler(Looper.getMainLooper())
    private var screenOffSinceMs = 0L
    private var released = false
    private val tick = Runnable { onTick() }

    fun onScreenChanged(on: Boolean) {
        main.removeCallbacks(tick)
        if (on) {
            if (released) {
                released = false
                WhatsAppNotificationListener.restoreIdleArtwork()
            }
            return
        }
        // Layar mati/terkunci: tidak ada pelepasan artwork (itu pembersihan). Hanya catat waktunya.
        screenOffSinceMs = SystemClock.elapsedRealtime()
    }

    /**
     * Tekanan sistem saat layar mati: lepas artwork yang tidak sedang dipakai. Tidak dilakukan saat
     * layar hidup atau dekode berjalan, dan artwork dipulihkan lagi saat layar menyala.
     */
    fun releaseForSystemPressure() {
        if (com.faris.island.core.ScreenState.interactive.value) return
        if (WhatsAppNotificationListener.artworkBusy() || !ArtStore.hasArt()) return
        WhatsAppNotificationListener.releaseIdleArtwork()
        released = true
    }

    private fun schedule(delayMs: Long) {
        main.postDelayed(tick, delayMs.coerceAtLeast(500L))
    }

    private fun onTick() {
        val now = SystemClock.elapsedRealtime()
        // Argumen posisi: named argument tidak diizinkan untuk pemanggilan fungsi Java.
        // Urutan: screenOn, hasArt, decodeInFlight, screenOffMs, artAgeMs, lowEnd, playing.
        val decision = ArtworkPolicy.decide(
            false,
            ArtStore.hasArt(),
            WhatsAppNotificationListener.artworkBusy(),
            now - screenOffSinceMs,
            now - ArtStore.storedAtMs,
            DeviceProfile.lowEndRender,
            IslandBus.mediaPlaying()
        )
        when (decision.action) {
            ArtworkPolicy.RELEASE -> {
                WhatsAppNotificationListener.releaseIdleArtwork()
                released = true
                com.faris.island.util.IslandDiagnostics.recordLazy("ARTWORK_IDLE_RELEASED") { "lowEnd=${DeviceProfile.lowEndRender}" }
            }
            ArtworkPolicy.RECHECK -> schedule(decision.delayMs)
            else -> Unit
        }
    }
}
