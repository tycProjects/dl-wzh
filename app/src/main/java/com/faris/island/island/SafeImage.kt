package com.faris.island.island

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.faris.island.util.BitmapRelease

/**
 * Painter untuk bitmap yang bisa di-recycle oleh BitmapRelease kapan saja.
 *
 * Pengecekan [Bitmap.isRecycled] dilakukan di draw phase, pada thread yang sama dengan recycle
 * (main thread). Jadi tidak ada jendela waktu antara cek dan gambar. Kalau bitmap sudah di-recycle,
 * painter tidak menggambar apa pun, sehingga draw tidak melempar error dan app tidak crash.
 */
class SafeBitmapPainter(private val bitmap: Bitmap, private val filterQuality: FilterQuality = FilterQuality.Low) : Painter() {
    private val image: ImageBitmap = bitmap.asImageBitmap()
    private var alphaValue = 1f
    private var colorFilterValue: ColorFilter? = null

    override val intrinsicSize: Size = Size(
        bitmap.width.toFloat().coerceAtLeast(1f),
        bitmap.height.toFloat().coerceAtLeast(1f),
    )

    // Alpha dan colorFilter dari Image wajib diteruskan, jika tidak opacity latar dan GlassVibrance hilang.
    override fun applyAlpha(alpha: Float): Boolean {
        alphaValue = alpha
        return true
    }

    override fun applyColorFilter(colorFilter: ColorFilter?): Boolean {
        colorFilterValue = colorFilter
        return true
    }

    override fun DrawScope.onDraw() {
        if (bitmap.isRecycled) return
        // Gambar ke ukuran area tujuan (size), bukan ukuran asli bitmap. Tanpa ini, yang tampil hanya pojok atas.
        drawImage(
            image,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            alpha = alphaValue,
            colorFilter = colorFilterValue,
            filterQuality = filterQuality,
        )
    }
}

/**
 * Painter yang diingat per bitmap. Selama composable ini ada di komposisi, bitmap ditandai "sedang di layar"
 * di BitmapRelease, sehingga tidak akan di-recycle walaupun cache atau store sudah melepasnya.
 * Pemakaian: `Image(painter = rememberSafeBitmapPainter(bmp), ...)`.
 */
@Composable
fun rememberSafeBitmapPainter(bitmap: Bitmap, filterQuality: FilterQuality = FilterQuality.Low): Painter {
    DisposableEffect(bitmap) {
        BitmapRelease.acquireForDraw(bitmap)
        onDispose { BitmapRelease.releaseForDraw(bitmap) }
    }
    return remember(bitmap, filterQuality) { SafeBitmapPainter(bitmap, filterQuality) }
}
