package com.faris.island.core

import android.app.ActivityOptions
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import org.lsposed.hiddenapibypass.HiddenApiBypass

/** Persegi panjang jendela dalam piksel layar. Murni (tanpa API Android) agar bisa diuji di JVM. */
data class FloatRect(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * Jendela melayang (freeform) untuk membuka chat dari banner. Ukuran dihitung dari layar, lalu
 * jendela diletakkan berpusat di titik tempat jari melepas, dijepit agar tetap di dalam layar.
 */
object FloatingWindow {
    /** WindowConfiguration.WINDOWING_MODE_FREEFORM. Konstanta ini tidak publik. */
    const val WINDOWING_MODE_FREEFORM = 5

    private const val WIDTH_FRACTION = 0.56f
    private const val HEIGHT_FRACTION = 0.42f

    fun boundsAround(displayW: Int, displayH: Int, dropX: Int, dropY: Int): FloatRect {
        val w = (displayW * WIDTH_FRACTION).toInt().coerceIn(1, displayW.coerceAtLeast(1))
        val h = (displayH * HEIGHT_FRACTION).toInt().coerceIn(1, displayH.coerceAtLeast(1))
        val left = (dropX - w / 2).coerceIn(0, (displayW - w).coerceAtLeast(0))
        val top = (dropY - h / 2).coerceIn(0, (displayH - h).coerceAtLeast(0))
        return FloatRect(left, top, left + w, top + h)
    }

    /**
     * Opsi peluncuran: freeform dengan batas di titik lepas. Pada Android 14+ pengirim notifikasi
     * boleh memulai aktivitas dari latar, sama seperti jalur chat biasa di Controls.openChat.
     */
    fun options(bounds: FloatRect, backgroundStartAllowed: Boolean): Bundle {
        val opts = ActivityOptions.makeBasic()
        opts.setLaunchBounds(Rect(bounds.left, bounds.top, bounds.right, bounds.bottom))
        // Tidak publik; perangkat yang tidak mendukung freeform cukup mengabaikannya (Android membuka layar penuh).
        runCatching {
            HiddenApiBypass.invoke(ActivityOptions::class.java, opts, "setLaunchWindowingMode", WINDOWING_MODE_FREEFORM)
        }
        if (backgroundStartAllowed && Build.VERSION.SDK_INT >= 34) {
            opts.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
        }
        return opts.toBundle()
    }
}
