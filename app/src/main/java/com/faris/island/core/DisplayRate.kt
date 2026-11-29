package com.faris.island.core

import android.view.WindowManager

/**
 * Memilih mode display 60 Hz untuk window overlay island.
 *
 * Hanya mode dengan resolusi fisik sama dengan mode aktif yang dipertimbangkan,
 * agar tidak memicu ganti resolusi. Dipilih refresh tertinggi yang <= 60 Hz,
 * sehingga panel 90 atau 120 Hz diminta turun ke 60 Hz saat animasi. Mengembalikan 0 (biarkan
 * sistem memilih) bila tidak ada kandidat.
 */
object DisplayRate {
    const val MIN_HZ = 59.5f
    const val MAX_HZ = 60.5f

    @Suppress("DEPRECATION")
    fun preferredModeId(wm: WindowManager): Int {
        val display = wm.defaultDisplay ?: return 0
        val current = display.mode
        return display.supportedModes
            .filter {
                it.physicalWidth == current.physicalWidth &&
                    it.physicalHeight == current.physicalHeight &&
                    it.refreshRate in MIN_HZ..MAX_HZ
            }
            .maxByOrNull { it.refreshRate }
            ?.modeId ?: 0
    }
}
