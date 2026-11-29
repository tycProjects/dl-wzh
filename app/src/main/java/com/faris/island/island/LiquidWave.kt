package com.faris.island.island

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.PI
import kotlin.math.sin

/**
 * One-shot light bloom for the open / close morph: a soft accent glow that grows out of the
 * capsule position (top centre) as the card unfolds, peaks half-way and is gone at both ends.
 * [progress] is read in the draw-cache phase: the brush exists only during the morph and is
 * discarded when the animation settles at either endpoint.
 */
fun Modifier.openBloom(accent: Color, progress: () -> Float): Modifier {
    // Low-End must not construct even a static radial-gradient shader for the transition.
    if (com.faris.island.core.DeviceProfile.staticGlass) return this
    return this.drawWithCache {
        // Read the animation state in the cache phase. While the morph is moving, Compose
        // invalidates this cache; once it settles at 0 or 1, no bloom brush is retained.
        val p = progress().coerceIn(0f, 1f)
        val active = p > 0.02f && p < 0.98f
        val r = size.width * 0.85f
        val center = Offset(size.width / 2f, 0f)
        val brush = if (active) Brush.radialGradient(
            colorStops = bloomStops(accent),
            center = center,
            radius = r
        ) else null
        onDrawWithContent {
            drawContent()
            val e = sin(PI.toFloat() * p)
            val cachedBrush = brush
            if (cachedBrush != null && e > 0.02f) {
                scale(scale = 0.35f + 0.65f * p, pivot = center) {
                    drawCircle(brush = cachedBrush, radius = r, center = center, alpha = e * 0.85f)
                }
            }
        }
    }
}

/** Eased white-to-accent-to-clear falloff for [openBloom]; many small steps, no banding rings. */
private fun bloomStops(accent: Color): Array<Pair<Float, Color>> {
    val n = 10
    return Array(n + 1) { i ->
        val t = i / n.toFloat()
        val k = 1f - t
        val fade = k * k * (3f - 2f * k)
        val mix = (t / 0.45f).coerceIn(0f, 1f)
        val base = Color(
            red = 1f + (accent.red - 1f) * mix,
            green = 1f + (accent.green - 1f) * mix,
            blue = 1f + (accent.blue - 1f) * mix
        )
        t to base.copy(alpha = 0.36f * fade)
    }
}
