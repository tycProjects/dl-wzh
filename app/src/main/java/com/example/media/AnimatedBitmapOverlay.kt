package com.example.media

import android.graphics.Bitmap
import androidx.annotation.OptIn
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.StaticOverlaySettings
import com.example.model.OverlayAnimation
import com.example.model.OverlayItem
import kotlin.math.PI
import kotlin.math.sin

@OptIn(UnstableApi::class)
class AnimatedBitmapOverlay(
    private val bitmap: Bitmap,
    private val item: OverlayItem,
    private val frameWidth: Int
) : BitmapOverlay() {

    override fun getBitmap(presentationTimeUs: Long): Bitmap = bitmap

    override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
        val startUs = item.startTimeMs * 1000L
        val endUs = item.endTimeMs * 1000L
        if (presentationTimeUs < startUs || presentationTimeUs > endUs) {
            return StaticOverlaySettings.Builder()
                .setAlphaScale(0f)
                .build()
        }

        val elapsedMs = ((presentationTimeUs - startUs) / 1000f)
        val remainingMs = ((endUs - presentationTimeUs) / 1000f)
        val animDurationMs = 550f

        // Base scale so bitmap has natural proportion relative to output width
        val naturalScale = ((bitmap.width.toFloat() / frameWidth.coerceAtLeast(360).toFloat()) * 1.15f)
            .coerceIn(0.15f, 1.4f)
        // Actually StaticOverlaySettings.setScale scales relative to bitmap's pixel ratio in the frame:
        // scale 1.0 renders bitmap at its native pixel ratio on the frame! So we use item.scale directly
        // multiplied by a gentle DPR normalization factor so overlays look crisp on 1080p frames.
        val baseScale = item.scale * (frameWidth / 1080f).coerceAtLeast(0.5f) * (1.0f + 0f * naturalScale)

        // Convert UI normalized [0..1] to Media3 OpenGL NDC [-1..1] (Y is inverted: 0=top -> +1, 1=bottom -> -1)
        val baseX = (item.centerX * 2f - 1f).coerceIn(-1f, 1f)
        val baseY = (1f - item.centerY * 2f).coerceIn(-1f, 1f)

        var x = baseX
        var y = baseY
        var scale = baseScale
        var rotation = -item.rotationDegrees
        var alpha = item.opacity.coerceIn(0f, 1f)

        when (item.animation) {
            OverlayAnimation.NONE -> Unit
            OverlayAnimation.FADE -> {
                val fadeIn = (elapsedMs / 400f).coerceIn(0f, 1f)
                val fadeOut = (remainingMs / 400f).coerceIn(0f, 1f)
                alpha *= minOf(fadeIn, fadeOut)
            }
            OverlayAnimation.SLIDE_UP -> {
                val t = easeOutCubic((elapsedMs / animDurationMs).coerceIn(0f, 1f))
                y = baseY - (1f - t) * 0.45f
                alpha *= (elapsedMs / 260f).coerceIn(0f, 1f)
            }
            OverlayAnimation.SLIDE_LEFT -> {
                val t = easeOutCubic((elapsedMs / animDurationMs).coerceIn(0f, 1f))
                x = baseX - (1f - t) * 0.65f
                alpha *= (elapsedMs / 260f).coerceIn(0f, 1f)
            }
            OverlayAnimation.POP_BOUNCE -> {
                val t = (elapsedMs / 500f).coerceIn(0f, 1f)
                val overshoot = easeOutBack(t)
                scale = baseScale * overshoot.coerceAtLeast(0.05f)
                alpha *= (elapsedMs / 160f).coerceIn(0f, 1f)
            }
            OverlayAnimation.PULSE -> {
                val wave = sin(elapsedMs * 0.006f * PI.toFloat())
                scale = baseScale * (1f + 0.08f * wave)
            }
            OverlayAnimation.FLOAT_TILT -> {
                val wave = sin(elapsedMs * 0.004f * PI.toFloat())
                y = baseY + 0.03f * wave
                rotation = -item.rotationDegrees + 4f * sin(elapsedMs * 0.003f * PI.toFloat())
            }
            OverlayAnimation.SPIN -> {
                rotation = -item.rotationDegrees + (elapsedMs / 1000f) * 180f
            }
        }

        return StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(x, y)
            .setOverlayFrameAnchor(0f, 0f)
            .setScale(scale, scale)
            .setRotationDegrees(rotation)
            .setAlphaScale(alpha.coerceIn(0f, 1f))
            .build()
    }

    private fun easeOutCubic(t: Float): Float {
        val inv = 1f - t
        return 1f - inv * inv * inv
    }

    private fun easeOutBack(t: Float): Float {
        val c1 = 1.70158f
        val c3 = c1 + 1f
        val tm1 = t - 1f
        return 1f + c3 * tm1 * tm1 * tm1 + c1 * tm1 * tm1
    }
}
