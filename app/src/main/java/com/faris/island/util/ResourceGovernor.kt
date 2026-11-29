package com.faris.island.util

import android.content.ComponentCallbacks2
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Pusat kebijakan sumber daya. Komponen mendaftar satu callback, dan governor memanggilnya HANYA saat
 * tier berubah. Tidak ada polling, tidak ada timer, tidak ada loop.
 *
 *  - ACTIVE      : layar menyala, kapsul/kartu bisa tampil. Semua subsistem berjalan normal.
 *  - IDLE        : layar menyala, overlay tidak tampil lagi (sudah lewat masa tenggang). Cache kecil dilepas.
 *  - SCREEN_OFF  : layar mati. Semua cache sekunder dilepas.
 *  - PRESSURE    : sistem meminta memori (onTrimMemory >= RUNNING_LOW). Semua cache dilepas.
 *
 * Tier PRESSURE dan SCREEN_OFF tidak ditimpa oleh IDLE. Kembali ke ACTIVE hanya saat layar menyala
 * atau overlay kembali tampil.
 */
object ResourceGovernor {
    enum class Tier { ACTIVE, IDLE, SCREEN_OFF, PRESSURE }

    private class Subscriber(val name: String, val onTier: (Tier) -> Unit)

    private val subscribers = CopyOnWriteArrayList<Subscriber>()
    private val lock = Any()

    @Volatile
    var tier: Tier = Tier.ACTIVE
        private set

    /** Daftarkan subsistem. Callback dipanggil di thread yang memanggil [set] (biasanya main thread). */
    fun register(name: String, onTier: (Tier) -> Unit) {
        subscribers.add(Subscriber(name, onTier))
    }

    fun set(next: Tier) {
        synchronized(lock) {
            if (tier == next) return
            tier = next
        }
        for (s in subscribers) {
            runCatching { s.onTier(next) }.onFailure {
                IslandDiagnostics.recordError("ResourceGovernor", s.name, it)
            }
        }
        IslandDiagnostics.recordLazy("RESOURCE_TIER") { "tier=$next subscribers=${subscribers.size}" }
    }

    fun onScreen(on: Boolean) {
        set(if (on) Tier.ACTIVE else Tier.SCREEN_OFF)
    }

    /** Overlay berpindah antara tampil dan idle. Tidak mengubah tier yang lebih mendesak (SCREEN_OFF/PRESSURE). */
    fun onOverlayIdle(idle: Boolean) {
        val current = tier
        if (current == Tier.SCREEN_OFF || current == Tier.PRESSURE) return
        set(if (idle) Tier.IDLE else Tier.ACTIVE)
    }

    fun onTrimMemory(level: Int) {
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) set(Tier.PRESSURE)
    }
}
