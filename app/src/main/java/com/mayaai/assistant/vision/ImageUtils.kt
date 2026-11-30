package com.mayaai.assistant.vision

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.camera.core.ImageProxy
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.MayaException
import java.io.ByteArrayOutputStream

/** A bitmap prepared for display plus the JPEG bytes that are sent to Gemini. */
class PreparedImage(val bitmap: Bitmap, val jpeg: ByteArray)

object ImageUtils {
    private const val MAX_DIMENSION = 1280
    private const val JPEG_QUALITY = 85

    /** Decodes a picked image, applies EXIF rotation and downsizes it. Call from a background dispatcher. */
    fun fromUri(context: Context, uri: Uri): PreparedImage {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw MayaException(MayaError.Unknown("cannot open image"))
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw MayaException(MayaError.Unknown("not a readable image"))

        var sample = 1
        while (bounds.outWidth / sample > MAX_DIMENSION * 2 || bounds.outHeight / sample > MAX_DIMENSION * 2) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: throw MayaException(MayaError.Unknown("image decode failed"))

        val rotation = try {
            resolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        } catch (e: Exception) {
            0
        }
        return prepare(decoded, rotation)
    }

    /** Converts a CameraX frame (already upright via its rotation metadata) into a [PreparedImage]. Does not close the proxy. */
    fun fromProxy(image: ImageProxy): PreparedImage = prepare(image.toBitmap(), image.imageInfo.rotationDegrees)

    private fun prepare(source: Bitmap, rotationDegrees: Int): PreparedImage {
        val scale = minOf(1f, MAX_DIMENSION.toFloat() / maxOf(source.width, source.height))
        val matrix = Matrix().apply {
            if (rotationDegrees != 0) postRotate(rotationDegrees.toFloat())
            if (scale < 1f) postScale(scale, scale)
        }
        val bitmap = if (matrix.isIdentity) source else Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
        val out = ByteArrayOutputStream()
        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)) {
            throw MayaException(MayaError.Unknown("JPEG compression failed"))
        }
        return PreparedImage(bitmap, out.toByteArray())
    }
}
