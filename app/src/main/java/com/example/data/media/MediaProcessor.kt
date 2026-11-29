package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import com.example.data.model.CropAspect
import com.example.data.model.MediaFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

object MediaProcessor {

    private val bitmapCache = object : LruCache<Int, Bitmap>(48) {}

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        val key = base64.hashCode()
        bitmapCache.get(key)?.let { return it }
        return try {
            val clean = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) {
                bitmapCache.put(key, bmp)
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }

    fun composeColorMatrix(filter: MediaFilter): ComposeColorMatrix? = when (filter) {
        MediaFilter.ORIGINAL -> null
        MediaFilter.OCEANIC -> ComposeColorMatrix(
            floatArrayOf(
                0.88f, 0f, 0f, 0f, 0f,
                0f, 1.05f, 0f, 0f, 8f,
                0f, 0.05f, 1.18f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        MediaFilter.MINT -> ComposeColorMatrix(
            floatArrayOf(
                0.90f, 0f, 0f, 0f, 4f,
                0f, 1.12f, 0f, 0f, 12f,
                0f, 0.04f, 1.02f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        MediaFilter.WARM -> ComposeColorMatrix(
            floatArrayOf(
                1.14f, 0f, 0f, 0f, 12f,
                0f, 1.03f, 0f, 0f, 4f,
                0f, 0f, 0.88f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        MediaFilter.NOIR -> ComposeColorMatrix().apply { setToSaturation(0f) }
    }

    private fun androidColorMatrix(filter: MediaFilter): ColorMatrix? = when (filter) {
        MediaFilter.ORIGINAL -> null
        MediaFilter.OCEANIC -> ColorMatrix(
            floatArrayOf(
                0.88f, 0f, 0f, 0f, 0f,
                0f, 1.05f, 0f, 0f, 8f,
                0f, 0.05f, 1.18f, 0f, 14f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        MediaFilter.MINT -> ColorMatrix(
            floatArrayOf(
                0.90f, 0f, 0f, 0f, 4f,
                0f, 1.12f, 0f, 0f, 12f,
                0f, 0.04f, 1.02f, 0f, 6f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        MediaFilter.WARM -> ColorMatrix(
            floatArrayOf(
                1.14f, 0f, 0f, 0f, 12f,
                0f, 1.03f, 0f, 0f, 4f,
                0f, 0f, 0.88f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        MediaFilter.NOIR -> ColorMatrix().apply { setSaturation(0f) }
    }

    suspend fun processImageToBase64(
        context: Context,
        uri: Uri,
        filter: MediaFilter = MediaFilter.ORIGINAL,
        rotationDegrees: Int = 0,
        cropAspect: CropAspect = CropAspect.ORIGINAL,
        maxDimension: Int = 720,
        maxBytes: Int = 140_000
    ): String? = withContext(Dispatchers.Default) {
        try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > maxDimension * 2 ||
                boundsOpts.outHeight / sampleSize > maxDimension * 2
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext null

            val rotated = if (rotationDegrees % 360 != 0) {
                val matrix = Matrix().apply { postRotate((rotationDegrees % 360).toFloat()) }
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                    .also { if (it != rawBitmap) rawBitmap.recycle() }
            } else {
                rawBitmap
            }

            val cropped = applyAspectCrop(rotated, cropAspect)
            if (cropped != rotated) rotated.recycle()

            val scaled = scaleBitmap(cropped, maxDimension)
            if (scaled != cropped) cropped.recycle()

            val filtered = applyFilter(scaled, filter)
            if (filtered != scaled) scaled.recycle()

            val encoded = compressToBudget(filtered, maxBytes)
            filtered.recycle()
            encoded
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun extractVideoThumbnailBase64(
        context: Context,
        uri: Uri,
        trimStartFraction: Float = 0f,
        maxDimension: Int = 640,
        maxBytes: Int = 110_000
    ): String? = withContext(Dispatchers.Default) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val timeUs = (durationMs * trimStartFraction.coerceIn(0f, 0.95f) * 1000f).toLong()
            val frame = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return@withContext null
            val scaled = scaleBitmap(frame, maxDimension)
            if (scaled != frame) frame.recycle()
            val encoded = compressToBudget(scaled, maxBytes)
            scaled.recycle()
            encoded
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }

    private fun applyAspectCrop(bitmap: Bitmap, aspect: CropAspect): Bitmap {
        val targetRatio = aspect.ratio ?: return bitmap
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return bitmap
        val currentRatio = w.toFloat() / h.toFloat()
        return if (currentRatio > targetRatio) {
            val newW = (h * targetRatio).roundToInt().coerceIn(1, w)
            val x = ((w - newW) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(bitmap, x, 0, newW, h)
        } else {
            val newH = (w / targetRatio).roundToInt().coerceIn(1, h)
            val y = ((h - newH) / 2).coerceAtLeast(0)
            Bitmap.createBitmap(bitmap, 0, y, w, newH)
        }
    }

    private fun scaleBitmap(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val scale = min(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val newW = (w * scale).roundToInt().coerceAtLeast(1)
        val newH = (h * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun applyFilter(bitmap: Bitmap, filter: MediaFilter): Bitmap {
        val cm = androidColorMatrix(filter) ?: return bitmap
        val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return out
    }

    private fun compressToBudget(bitmap: Bitmap, maxBytes: Int): String {
        var quality = 82
        val baos = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        while (baos.size() > maxBytes && quality > 35) {
            baos.reset()
            quality -= 12
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
        }
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
    }

    data class OriginalPhotoPayload(
        val mimeType: String,
        val byteSize: Long,
        val base64Chunks: List<String>
    )

    suspend fun prepareOriginalPhotoPayload(
        context: Context,
        uri: Uri,
        filter: MediaFilter = MediaFilter.ORIGINAL,
        rotationDegrees: Int = 0,
        cropAspect: CropAspect = CropAspect.ORIGINAL,
        maxBytes: Int = 14 * 1024 * 1024,
        rawChunkBytes: Int = 450_000
    ): OriginalPhotoPayload? = withContext(Dispatchers.IO) {
        try {
            val isUnedited = filter == MediaFilter.ORIGINAL &&
                rotationDegrees % 360 == 0 &&
                cropAspect == CropAspect.ORIGINAL

            val rawBytes: ByteArray
            val mimeType: String
            if (isUnedited) {
                val readBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    val buffer = ByteArrayOutputStream()
                    val tmp = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val read = input.read(tmp)
                        if (read <= 0) break
                        total += read
                        if (total > maxBytes) return@withContext null
                        buffer.write(tmp, 0, read)
                    }
                    buffer.toByteArray()
                } ?: return@withContext null
                if (readBytes.isEmpty()) return@withContext null
                rawBytes = readBytes
                mimeType = context.contentResolver.getType(uri)?.take(60) ?: "image/jpeg"
            } else {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }
                var sampleSize = 1
                while (boundsOpts.outWidth / sampleSize > 4096 || boundsOpts.outHeight / sampleSize > 4096) {
                    sampleSize *= 2
                }
                val rawBitmap = try {
                    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    }
                } catch (_: OutOfMemoryError) {
                    val fallbackOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize * 2 }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, fallbackOpts)
                    }
                } ?: return@withContext null

                val rotated = if (rotationDegrees % 360 != 0) {
                    val matrix = Matrix().apply { postRotate((rotationDegrees % 360).toFloat()) }
                    Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
                        .also { if (it != rawBitmap) rawBitmap.recycle() }
                } else {
                    rawBitmap
                }

                val cropped = applyAspectCrop(rotated, cropAspect)
                if (cropped != rotated) rotated.recycle()

                val filtered = applyFilter(cropped, filter)
                if (filtered != cropped) cropped.recycle()

                val baos = ByteArrayOutputStream()
                filtered.compress(Bitmap.CompressFormat.PNG, 100, baos)
                var outBytes = baos.toByteArray()
                var outMime = "image/png"
                if (outBytes.size > maxBytes) {
                    baos.reset()
                    filtered.compress(Bitmap.CompressFormat.JPEG, 96, baos)
                    outBytes = baos.toByteArray()
                    outMime = "image/jpeg"
                }
                filtered.recycle()
                if (outBytes.isEmpty() || outBytes.size > maxBytes) return@withContext null
                rawBytes = outBytes
                mimeType = outMime
            }

            val chunks = mutableListOf<String>()
            var offset = 0
            while (offset < rawBytes.size) {
                val end = min(offset + rawChunkBytes, rawBytes.size)
                val slice = rawBytes.copyOfRange(offset, end)
                chunks.add(Base64.encodeToString(slice, Base64.NO_WRAP))
                offset = end
            }
            if (chunks.isEmpty() || chunks.size > 45) return@withContext null

            OriginalPhotoPayload(
                mimeType = mimeType,
                byteSize = rawBytes.size.toLong(),
                base64Chunks = chunks
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null
        }
    }

    data class Mp3UploadPayload(
        val title: String,
        val artist: String,
        val durationMs: Long,
        val fileSizeBytes: Long,
        val base64Chunks: List<String>
    )

    sealed interface Mp3ReadResult {
        data class Ready(val payload: Mp3UploadPayload) : Mp3ReadResult
        data object TooLarge : Mp3ReadResult
        data object Invalid : Mp3ReadResult
    }

    suspend fun readMp3MetadataAndChunks(
        context: Context,
        uri: Uri,
        maxBytes: Int = 8 * 1024 * 1024,
        rawChunkBytes: Int = 450_000
    ): Mp3ReadResult = withContext(Dispatchers.IO) {
        try {
            val allBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArrayOutputStream()
                val tmp = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(tmp)
                    if (read <= 0) break
                    total += read
                    if (total > maxBytes) {
                        return@withContext Mp3ReadResult.TooLarge
                    }
                    buffer.write(tmp, 0, read)
                }
                buffer.toByteArray()
            } ?: return@withContext Mp3ReadResult.Invalid

            if (allBytes.isEmpty()) return@withContext Mp3ReadResult.Invalid

            var fallbackName = "Audio Track"
            try {
                context.contentResolver.query(
                    uri,
                    arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) {
                                fallbackName = name.substringBeforeLast('.')
                            }
                        }
                    }
                }
            } catch (_: Exception) {
            }

            var durationMs = 0L
            var metaTitle = ""
            var metaArtist = ""
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                metaTitle = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim().orEmpty()
                metaArtist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim().orEmpty()
            } catch (_: Exception) {
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }

            val chunks = mutableListOf<String>()
            var offset = 0
            while (offset < allBytes.size) {
                val end = min(offset + rawChunkBytes, allBytes.size)
                val slice = allBytes.copyOfRange(offset, end)
                chunks.add(Base64.encodeToString(slice, Base64.NO_WRAP))
                offset = end
            }

            Mp3ReadResult.Ready(
                Mp3UploadPayload(
                    title = metaTitle.ifBlank { fallbackName }.take(80),
                    artist = metaArtist.take(60),
                    durationMs = durationMs.coerceAtLeast(0L),
                    fileSizeBytes = allBytes.size.toLong(),
                    base64Chunks = chunks
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            Mp3ReadResult.Invalid
        }
    }
}
