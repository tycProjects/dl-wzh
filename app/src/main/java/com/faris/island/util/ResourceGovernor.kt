package com.faris.island.util

import android.content.ComponentCallbacks2

/**
 * Status sumber daya yang dibaca overlay (mis. jeda pembacaan posisi). Tidak ada subscriber, tidak ada
 * polling, tidak ada timer. Pembersihan memori ada di [NativeTrim] dan hanya berjalan saat kejadian tertentu.
 *
 *  - ACTIVE      : layar menyala, overlay tampil.
 *  - IDLE        : layar menyala, overlay tidak tampil lagi.
 *  - SCREEN_OFF  : layar mati.
 *  - PRESSURE    : sistem meminta memori (onTrimMemory >= RUNNING_LOW, kecuali UI_HIDDEN).
 */
object ResourceGovernor {
    enum class Tier { ACTIVE, IDLE, SCREEN_OFF, PRESSURE }

    @Volatile
    var tier: Tier = Tier.ACTIVE
        private set

    @Synchronized
    fun set(next: Tier) {
        tier = next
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
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW &&
            level != ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN) {
            set(Tier.PRESSURE)
        }
    }
}
