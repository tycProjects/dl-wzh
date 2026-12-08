package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import java.io.ByteArrayOutputStream

/**
 * Renders crisp PNG app icons from user-picked images or dynamically generated monogram badges.
 */
object IconRenderer {

    fun loadOrGenerateIconPng(
        context: Context,
        iconUri: Uri?,
        appName: String,
        accentColorArgb: Int,
        sizePx: Int = 192
    ): ByteArray {
        val bitmap = if (iconUri != null) {
            decodeAndScaleUri(context, iconUri, sizePx)
                ?: generateMonogramBitmap(appName, accentColorArgb, sizePx)
        } else {
            generateMonogramBitmap(appName, accentColorArgb, sizePx)
        }
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        bitmap.recycle()
        return out.toByteArray()
    }

    fun resizePng(pngBytes: ByteArray, sizePx: Int): ByteArray {
        val src = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size) ?: return pngBytes
        val scaled = Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
        if (scaled !== src) src.recycle()
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
        scaled.recycle()
        return out.toByteArray()
    }

    private fun decodeAndScaleUri(context: Context, uri: Uri, targetSize: Int): Bitmap? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val decoded = BitmapFactory.decodeStream(stream) ?: return@use null
                // Center-crop square
                val side = minOf(decoded.width, decoded.height)
                val x = (decoded.width - side) / 2
                val y = (decoded.height - side) / 2
                val square = Bitmap.createBitmap(decoded, x, y, side, side)
                val scaled = Bitmap.createScaledBitmap(square, targetSize, targetSize, true)
                if (square !== decoded) square.recycle()
                decoded.recycle()
                scaled
            }
        }.getOrNull()
    }

    private fun generateMonogramBitmap(appName: String, accentColorArgb: Int, sizePx: Int): Bitmap {
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val darkShade = blendColor(accentColorArgb, Color.BLACK, 0.55f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, sizePx.toFloat(), sizePx.toFloat(),
                accentColorArgb, darkShade, Shader.TileMode.CLAMP
            )
        }
        val radius = sizePx * 0.22f
        canvas.drawRoundRect(
            RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat()),
            radius, radius, bgPaint
        )

        // Subtle inner border ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = sizePx * 0.03f
            color = Color.argb(65, 255, 255, 255)
        }
        val inset = sizePx * 0.07f
        canvas.drawRoundRect(
            RectF(inset, inset, sizePx - inset, sizePx - inset),
            radius * 0.78f, radius * 0.78f, ringPaint
        )

        val initials = appName.trim()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .ifEmpty { "FA" }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = if (initials.length > 1) sizePx * 0.40f else sizePx * 0.48f
        }
        val fm = textPaint.fontMetrics
        val baseline = sizePx / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(initials, sizePx / 2f, baseline, textPaint)

        return bmp
    }

    private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt()
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt()
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt()
        return Color.rgb(r, g, b)
    }
}
