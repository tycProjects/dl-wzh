package com.emoncamera.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Penjahit panorama berbasis gambar (tanpa sensor): tiap bingkai baru dicocokkan dengan bingkai acuan
 * untuk mencari seberapa jauh kamera bergeser (SAD pada gambar abu-abu kecil). Bingkai yang sudah bergeser
 * cukup jauh disimpan sebagai "kunci", lalu semua kunci disambung dengan transisi halus di area tumpang tindih.
 * Semua fungsi dipanggil dari satu thread kerja.
 */
class PanoramaStitcher {
    companion object {
        const val MAX_KEYS = 18
        private const val WORK_H = 1280
        private const val SMALL_W = 96
        private const val MIN_MOVE = 0.30f      // geser minimal (dari lebar) agar jadi bingkai kunci
        private const val MAX_SCORE = 38f       // selisih rata-rata maksimum agar kecocokan dianggap valid
    }

    private class Key(val bmp: Bitmap, val x: Int, val y: Int)

    private val keys = ArrayList<Key>()
    private var refGray: IntArray? = null
    private var smallW = 0
    private var smallH = 0
    private var refX = 0
    private var refY = 0
    private var scale = 1f

    @Volatile var direction = 0; private set
    val keyCount: Int get() = synchronized(this) { keys.size }

    /** true bila bingkai diterima sebagai bingkai kunci baru. [src] tidak didaur ulang di sini. */
    @Synchronized
    fun add(src: Bitmap): Boolean {
        if (keys.size >= MAX_KEYS) return false
        val wh = min(WORK_H, src.height)
        val ww = max(16, (src.width * wh / src.height.toFloat()).roundToInt())
        var work = Bitmap.createScaledBitmap(src, ww, wh, true)
        if (work === src) work = src.copy(Bitmap.Config.ARGB_8888, false)
        val sw = SMALL_W
        val sh = max(16, (sw * wh / ww.toFloat()).roundToInt())
        val small = Bitmap.createScaledBitmap(work, sw, sh, true)
        val gray = toGray(small, sw, sh)
        if (small !== work) small.recycle()

        val ref = refGray
        if (ref == null) {
            keys += Key(work, 0, 0)
            refGray = gray
            smallW = sw
            smallH = sh
            scale = ww / sw.toFloat()
            return true
        }

        val r = register(ref, gray, smallW, smallH)
        val sx = r[0]
        val sy = r[1]
        val score = r[2]
        val sign = if (sx > 0) 1 else -1
        val ok = score <= MAX_SCORE &&
            abs(sx) >= smallW * MIN_MOVE &&
            (direction == 0 || direction == sign)
        if (!ok) {
            work.recycle()
            return false
        }
        if (direction == 0) direction = sign
        val nx = refX + (sx * scale).roundToInt()
        val ny = refY + (sy * scale).roundToInt()
        keys += Key(work, nx, ny)
        refGray = gray
        refX = nx
        refY = ny
        return true
    }

    private fun toGray(b: Bitmap, w: Int, h: Int): IntArray {
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        for (i in px.indices) {
            val c = px[i]
            px[i] = (((c shr 16) and 0xFF) * 77 + ((c shr 8) and 0xFF) * 150 + (c and 0xFF) * 29) shr 8
        }
        return px
    }

    /** Cari geseran (sx, sy) terbaik: cur(x,y) ~ ref(x+sx, y+sy). Hasil: [sx, sy, skor]. */
    private fun register(ref: IntArray, cur: IntArray, w: Int, h: Int): FloatArray {
        val maxSx = (w * 0.8f).toInt()
        val maxSy = 6
        val y0 = max((h * 0.12f).toInt(), maxSy)
        val y1 = min((h * 0.88f).toInt(), h - 1 - maxSy)
        var best = Float.MAX_VALUE
        var bx = 0
        var by = 0
        for (sx in -maxSx..maxSx) {
            val xs = max(0, -sx)
            val xe = min(w, w - sx)
            if (xe - xs < w * 0.2f) continue
            for (sy in -maxSy..maxSy) {
                var sum = 0L
                var n = 0
                var y = y0
                while (y < y1) {
                    val rc = y * w
                    val rr = (y + sy) * w + sx
                    var x = xs
                    while (x < xe) {
                        sum += abs(cur[rc + x] - ref[rr + x])
                        n++
                        x += 2
                    }
                    y += 2
                }
                if (n > 0) {
                    val sc = sum.toFloat() / n
                    if (sc < best) { best = sc; bx = sx; by = sy }
                }
            }
        }
        return floatArrayOf(bx.toFloat(), by.toFloat(), best)
    }

    /** Jahit semua bingkai kunci menjadi satu gambar lebar. null bila bingkai kurang. */
    @Synchronized
    fun build(): Bitmap? {
        if (keys.size < 2) return null
        val fw = keys[0].bmp.width
        val fh = keys[0].bmp.height
        val sorted = keys.sortedBy { it.x }
        val minX = sorted.first().x
        val maxX = sorted.last().x
        val minY = keys.minOf { it.y }
        val maxY = keys.maxOf { it.y }
        val totalW = maxX - minX + fw
        val totalH = fh + (maxY - minY)
        val out = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.BLACK)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)

        var prevRight = 0
        for ((i, k) in sorted.withIndex()) {
            val dx = k.x - minX
            val dy = k.y - minY
            if (i == 0) {
                canvas.drawBitmap(k.bmp, dx.toFloat(), dy.toFloat(), null)
                prevRight = dx + fw
                continue
            }
            val ow = (min(prevRight, dx + fw) - dx).coerceAtLeast(0)
            // area tumpang tindih: transisi halus kiri -> kanan
            for (c in 0 until ow) {
                paint.alpha = (255f * (c + 1) / (ow + 1)).toInt()
                canvas.drawBitmap(k.bmp, Rect(c, 0, c + 1, fh), Rect(dx + c, dy, dx + c + 1, dy + fh), paint)
            }
            // bagian baru di kanan area tumpang tindih
            if (ow < fw) {
                paint.alpha = 255
                canvas.drawBitmap(k.bmp, Rect(ow, 0, fw, fh), Rect(dx + ow, dy, dx + fw, dy + fh), paint)
            }
            prevRight = max(prevRight, dx + fw)
        }

        // buang pinggir hitam akibat goyang naik-turun: sisakan area vertikal yang terisi semua bingkai
        val cropTop = maxY - minY
        val cropH = fh - cropTop
        val result = if (cropTop > 0 && cropH > fh / 2) {
            Bitmap.createBitmap(out, 0, cropTop, totalW, cropH)
        } else out
        if (result !== out) out.recycle()
        return result
    }

    @Synchronized
    fun release() {
        for (k in keys) if (!k.bmp.isRecycled) k.bmp.recycle()
        keys.clear()
        refGray = null
    }
}
