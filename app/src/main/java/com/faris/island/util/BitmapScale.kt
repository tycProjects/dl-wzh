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
 * One shared way to shrink a bitmap (including HARDWARE ones, which cannot be copied or scaled
 * with createScaledBitmap) straight into its final small ARGB_8888 size.
 *
 * If the hardware-to-software copy fails, throw instead of silently returning an empty bitmap.
 * Callers already own a fallback/error path; a blank image would otherwise be cached as valid art.
 */
internal fun drawScaled(src: Bitmap, width: Int, height: Int): Bitmap {
    require(!src.isRecycled) { "Cannot scale a recycled bitmap" }
    val out = BitmapPool.obtain(width.coerceAtLeast(1), height.coerceAtLeast(1))
    var temporary: Bitmap? = null
    try {
        // Pool returns a reused buffer: clear the old pixels so transparent source pixels stay transparent.
        out.eraseColor(android.graphics.Color.TRANSPARENT)
        val scratch = scaleScratch.get()
        scratch.destination.set(0, 0, out.width, out.height)
        val canvas = Canvas(out)
        scratch.source.set(0, 0, src.width, src.height)
        try {
            canvas.drawBitmap(src, scratch.source, scratch.destination, scratch.paint)
        } catch (hardwareError: IllegalArgumentException) {
            // Software Canvas rejects HARDWARE bitmaps on supported Android versions.
            val software = src.copy(Bitmap.Config.ARGB_8888, false)
                ?: throw IllegalStateException("Unable to copy hardware artwork to software bitmap", hardwareError)
            temporary = software
            scratch.source.set(0, 0, software.width, software.height)
            canvas.drawBitmap(software, scratch.source, scratch.destination, scratch.paint)
        }
        return out
    } catch (error: Throwable) {
        if (!out.isRecycled) out.recycle()
        throw error
    } finally {
        temporary?.takeUnless { it.isRecycled }?.recycle()
    }
}
