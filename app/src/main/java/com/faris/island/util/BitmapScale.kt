package com.faris.island.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect

/** One worker-thread scratch set; safe for concurrent artwork/avatar decodes. */
private class BitmapScaleScratch {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    val source = Rect()
    val destination = Rect()
}

private val scaleScratch = ThreadLocal.withInitial { BitmapScaleScratch() }

/**
 * Downscale a source bitmap into its final bounded software bitmap.
 * Opaque art uses RGB_565; transparent art keeps ARGB_8888. Android software Canvas cannot draw a
 * hardware bitmap directly, so a temporary software source is created and immediately recycled.
 */
internal fun drawScaled(src: Bitmap, width: Int, height: Int): Bitmap {
    require(!src.isRecycled) { "Cannot scale a recycled bitmap" }
    val w = width.coerceAtLeast(1)
    val h = height.coerceAtLeast(1)
    val outputConfig = if (!src.hasAlpha()) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888
    val out = Bitmap.createBitmap(w, h, outputConfig)
    var temporary: Bitmap? = null
    try {
        if (outputConfig == Bitmap.Config.ARGB_8888) out.eraseColor(android.graphics.Color.TRANSPARENT)
        val scratch = scaleScratch.get()
        scratch.destination.set(0, 0, w, h)
        val canvas = Canvas(out)
        val drawableSource = if (src.config == Bitmap.Config.HARDWARE) {
            // Preserve alpha for transparent covers; opaque sources use the smaller RGB_565 format.
            src.copy(if (!src.hasAlpha()) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888, false)
                ?.also { temporary = it }
                ?: throw IllegalStateException("Unable to create a bounded software copy of hardware artwork")
        } else src
        scratch.source.set(0, 0, drawableSource.width, drawableSource.height)
        canvas.drawBitmap(drawableSource, scratch.source, scratch.destination, scratch.paint)
        return out
    } catch (error: Throwable) {
        if (!out.isRecycled) out.recycle()
        throw error
    } finally {
        temporary?.takeUnless { it.isRecycled }?.recycle()
    }
}
