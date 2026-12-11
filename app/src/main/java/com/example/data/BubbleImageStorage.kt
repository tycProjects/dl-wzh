package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

object BubbleImageStorage {
    private const val FILE_NAME = "bubble_custom_icon.png"
    private const val TARGET_SIZE_PX = 256

    suspend fun saveBubbleImageFromUri(context: Context, uri: Uri): String? =
        withContext(Dispatchers.IO) {
            try {
                val rawBitmap = decodeBitmapFromUri(context, uri) ?: return@withContext null
                val cropped = centerCropSquare(rawBitmap, TARGET_SIZE_PX)
                if (cropped !== rawBitmap && !rawBitmap.isRecycled) {
                    rawBitmap.recycle()
                }

                val targetFile = File(context.filesDir, FILE_NAME)
                FileOutputStream(targetFile).use { out ->
                    cropped.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (!cropped.isRecycled) {
                    cropped.recycle()
                }
                targetFile.absolutePath
            } catch (_: Exception) {
                null
            }
        }

    suspend fun clearBubbleImage(context: Context) = withContext(Dispatchers.IO) {
        try {
            val targetFile = File(context.filesDir, FILE_NAME)
            if (targetFile.exists()) {
                targetFile.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun decodeBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val minSide = min(info.size.width, info.size.height).coerceAtLeast(1)
                if (minSide > TARGET_SIZE_PX * 2) {
                    val scale = (TARGET_SIZE_PX * 2f) / minSide.toFloat()
                    decoder.setTargetSize(
                        (info.size.width * scale).toInt().coerceAtLeast(1),
                        (info.size.height * scale).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    }

    private fun centerCropSquare(source: Bitmap, targetSize: Int): Bitmap {
        val size = min(source.width, source.height).coerceAtLeast(1)
        val x = ((source.width - size) / 2).coerceAtLeast(0)
        val y = ((source.height - size) / 2).coerceAtLeast(0)
        val square = Bitmap.createBitmap(source, x, y, size, size)
        if (size == targetSize) {
            return square
        }
        val scaled = Bitmap.createScaledBitmap(square, targetSize, targetSize, true)
        if (scaled !== square && !square.isRecycled) {
            square.recycle()
        }
        return scaled
    }
}
