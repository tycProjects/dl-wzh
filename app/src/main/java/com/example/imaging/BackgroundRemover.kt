package com.example.imaging

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import com.example.model.BgRemovalMode
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object BackgroundRemover {

    fun loadScaledBitmap(context: Context, uri: Uri, maxDim: Int = 512): Bitmap? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var sampleSize = 1
        while (origW / sampleSize > maxDim * 2 || origH / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val scale = min(1f, maxDim.toFloat() / max(decoded.width, decoded.height))
        return if (scale < 1f) {
            val targetW = max(1, (decoded.width * scale).toInt())
            val targetH = max(1, (decoded.height * scale).toInt())
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true).also {
                if (it != decoded) decoded.recycle()
            }
        } else {
            decoded.copy(Bitmap.Config.ARGB_8888, false)
        }
    }

    fun removeBackground(
        source: Bitmap,
        mode: BgRemovalMode,
        threshold: Int = 48
    ): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return source

        if (mode == BgRemovalMode.NONE) {
            return centerAndPadBitmap(source.copy(Bitmap.Config.ARGB_8888, true))
        }

        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        val result = when (mode) {
            BgRemovalMode.SMART_AUTO -> processSmartAuto(pixels, w, h, threshold)
            BgRemovalMode.WHITE_BG -> processWhiteBackground(pixels, w, h, threshold)
            BgRemovalMode.BLACK_BG -> processBlackBackground(pixels, w, h, threshold)
            BgRemovalMode.NONE -> pixels
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(result, 0, w, 0, 0, w, h)
        return centerAndPadBitmap(out)
    }

    private fun processSmartAuto(
        pixels: IntArray,
        w: Int,
        h: Int,
        threshold: Int
    ): IntArray {
        val out = pixels.copyOf()
        // Sample border pixels and detect up to 2 dominant background tones
        // (supports solid white/black/colored backgrounds AND light/gray checkerboards).
        val borderSamples = ArrayList<Int>(w * 2 + h * 2)
        for (x in 0 until w) {
            borderSamples.add(pixels[x])
            borderSamples.add(pixels[(h - 1) * w + x])
        }
        for (y in 0 until h) {
            borderSamples.add(pixels[y * w])
            borderSamples.add(pixels[y * w + (w - 1)])
        }

        // If already mostly transparent around edges, keep existing alpha and just trim light fringes
        val transparentBorderCount = borderSamples.count { Color.alpha(it) < 30 }
        if (transparentBorderCount > borderSamples.size * 0.7f) {
            return out
        }

        val primaryBg = findDominantColor(borderSamples)
        val secondaryBg = findSecondaryCheckerColor(borderSamples, primaryBg)
        val distLimit = threshold.coerceIn(12, 140).toDouble()
        val featherRange = (distLimit * 0.45).coerceAtLeast(10.0)

        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>(w * 2 + h * 2)

        fun isBgColor(pixel: Int): Double {
            val a = Color.alpha(pixel)
            if (a < 25) return 0.0
            val d1 = colorDistance(pixel, primaryBg)
            val d2 = secondaryBg?.let { colorDistance(pixel, it) } ?: Double.MAX_VALUE
            return min(d1, d2)
        }

        // Seed flood-fill from all 4 borders
        for (x in 0 until w) {
            val top = x
            val bot = (h - 1) * w + x
            if (!visited[top] && isBgColor(pixels[top]) <= distLimit) {
                visited[top] = true
                queue.add(top)
            }
            if (!visited[bot] && isBgColor(pixels[bot]) <= distLimit) {
                visited[bot] = true
                queue.add(bot)
            }
        }
        for (y in 0 until h) {
            val left = y * w
            val right = y * w + (w - 1)
            if (!visited[left] && isBgColor(pixels[left]) <= distLimit) {
                visited[left] = true
                queue.add(left)
            }
            if (!visited[right] && isBgColor(pixels[right]) <= distLimit) {
                visited[right] = true
                queue.add(right)
            }
        }

        val dx = intArrayOf(1, -1, 0, 0)
        val dy = intArrayOf(0, 0, 1, -1)

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val d = isBgColor(pixels[idx])
            if (d <= distLimit - featherRange) {
                out[idx] = Color.TRANSPARENT
            } else {
                val factor = ((d - (distLimit - featherRange)) / featherRange).coerceIn(0.0, 1.0)
                val oldAlpha = Color.alpha(pixels[idx])
                val newAlpha = (oldAlpha * factor).toInt().coerceIn(0, 255)
                out[idx] = (pixels[idx] and 0x00FFFFFF) or (newAlpha shl 24)
            }

            val cx = idx % w
            val cy = idx / w
            for (k in 0 until 4) {
                val nx = cx + dx[k]
                val ny = cy + dy[k]
                if (nx in 0 until w && ny in 0 until h) {
                    val nIdx = ny * w + nx
                    if (!visited[nIdx] && isBgColor(pixels[nIdx]) <= distLimit) {
                        visited[nIdx] = true
                        queue.add(nIdx)
                    }
                }
            }
        }

        // Also clear interior holes that strongly match the detected background (e.g., center of a ring crosshair!)
        val innerThreshold = distLimit * 0.72
        for (i in pixels.indices) {
            if (!visited[i]) {
                val d = isBgColor(pixels[i])
                if (d <= innerThreshold) {
                    out[i] = Color.TRANSPARENT
                } else if (d <= distLimit) {
                    val factor = ((d - innerThreshold) / (distLimit - innerThreshold)).coerceIn(0.0, 1.0)
                    val oldAlpha = Color.alpha(pixels[i])
                    val newAlpha = (oldAlpha * factor).toInt().coerceIn(0, 255)
                    out[i] = (pixels[i] and 0x00FFFFFF) or (newAlpha shl 24)
                }
            }
        }

        return out
    }

    private fun processWhiteBackground(
        pixels: IntArray,
        w: Int,
        h: Int,
        threshold: Int
    ): IntArray {
        val out = IntArray(w * h)
        val cutDist = threshold.coerceIn(12, 160).toDouble()
        val feather = (cutDist * 0.45).coerceAtLeast(10.0)
        val white = Color.WHITE
        for (i in pixels.indices) {
            val p = pixels[i]
            val a = Color.alpha(p)
            if (a < 10) {
                out[i] = Color.TRANSPARENT
                continue
            }
            val d = colorDistance(p, white)
            out[i] = when {
                d <= cutDist - feather -> Color.TRANSPARENT
                d <= cutDist -> {
                    val factor = ((d - (cutDist - feather)) / feather).coerceIn(0.0, 1.0)
                    val na = (a * factor).toInt().coerceIn(0, 255)
                    (p and 0x00FFFFFF) or (na shl 24)
                }
                else -> p
            }
        }
        return out
    }

    private fun processBlackBackground(
        pixels: IntArray,
        w: Int,
        h: Int,
        threshold: Int
    ): IntArray {
        val out = IntArray(w * h)
        val cutDist = threshold.coerceIn(12, 160).toDouble()
        for (i in pixels.indices) {
            val p = pixels[i]
            val a = Color.alpha(p)
            if (a < 10) {
                out[i] = Color.TRANSPARENT
                continue
            }
            val r = Color.red(p)
            val g = Color.green(p)
            val b = Color.blue(p)
            val lum = max(r, max(g, b))
            if (lum <= cutDist * 0.6) {
                out[i] = Color.TRANSPARENT
            } else if (lum < cutDist * 1.4) {
                val factor = ((lum - cutDist * 0.6) / (cutDist * 0.8)).coerceIn(0.0, 1.0)
                val na = (a * factor).toInt().coerceIn(0, 255)
                out[i] = Color.argb(na, r, g, b)
            } else {
                out[i] = p
            }
        }
        return out
    }

    private fun findDominantColor(samples: List<Int>): Int {
        val buckets = HashMap<Int, MutableList<Int>>()
        for (c in samples) {
            if (Color.alpha(c) < 30) continue
            val key = ((Color.red(c) shr 4) shl 8) or ((Color.green(c) shr 4) shl 4) or (Color.blue(c) shr 4)
            buckets.getOrPut(key) { mutableListOf() }.add(c)
        }
        val topBucket = buckets.maxByOrNull { it.value.size }?.value ?: return Color.WHITE
        return averageColor(topBucket)
    }

    private fun findSecondaryCheckerColor(samples: List<Int>, primary: Int): Int? {
        val candidates = samples.filter { Color.alpha(it) >= 30 && colorDistance(it, primary) > 18.0 }
        if (candidates.size < samples.size * 0.15) return null
        val secondary = findDominantColor(candidates)
        // Checkerboard backgrounds are typically two low-saturation neutral grays/whites
        val sat1 = saturation(primary)
        val sat2 = saturation(secondary)
        return if (sat1 < 0.22f && sat2 < 0.22f && colorDistance(primary, secondary) < 110.0) {
            secondary
        } else null
    }

    private fun averageColor(colors: List<Int>): Int {
        var r = 0L
        var g = 0L
        var b = 0L
        for (c in colors) {
            r += Color.red(c)
            g += Color.green(c)
            b += Color.blue(c)
        }
        val n = colors.size.coerceAtLeast(1)
        return Color.rgb((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
    }

    private fun saturation(color: Int): Float {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        return if (mx == 0f) 0f else (mx - mn) / mx
    }

    private fun colorDistance(c1: Int, c2: Int): Double {
        val dr = (Color.red(c1) - Color.red(c2)).toDouble()
        val dg = (Color.green(c1) - Color.green(c2)).toDouble()
        val db = (Color.blue(c1) - Color.blue(c2)).toDouble()
        return sqrt(dr * dr + dg * dg + db * db)
    }

    private fun centerAndPadBitmap(bitmap: Bitmap): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var minX = w
        var maxX = -1
        var minY = h
        var maxY = -1
        for (y in 0 until h) {
            for (x in 0 until w) {
                if (Color.alpha(pixels[y * w + x]) > 16) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        if (maxX < minX || maxY < minY) {
            return bitmap
        }

        val cropW = maxX - minX + 1
        val cropH = maxY - minY + 1
        val side = (max(cropW, cropH) * 1.16f).toInt().coerceAtLeast(64)
        val squarePixels = IntArray(side * side)
        val offsetX = (side - cropW) / 2
        val offsetY = (side - cropH) / 2
        for (row in 0 until cropH) {
            val srcOffset = (minY + row) * w + minX
            val dstOffset = (offsetY + row) * side + offsetX
            System.arraycopy(pixels, srcOffset, squarePixels, dstOffset, cropW)
        }
        val square = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
        square.setPixels(squarePixels, 0, side, 0, 0, side, side)
        return square
    }
}
