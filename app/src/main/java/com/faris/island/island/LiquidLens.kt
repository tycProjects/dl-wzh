package com.faris.island.island

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/**
 * Live glass tuning from Settings. IslandRoot syncs it after every settings change.
 * Backed by Compose state, so composables that read a value recompose when it changes
 * (a plain field would leave skipped composables showing stale values).
 */
object GlassTuning {
    var sheenStrength: Float by mutableFloatStateOf(1f)
    var edgeHighlight: Float by mutableFloatStateOf(1f)
    var profileSheenExpanded: Float by mutableFloatStateOf(1f)
    var profileSheenBanner: Float by mutableFloatStateOf(1f)
    var lowEnd: Int by mutableIntStateOf(0)
    var glassSurfaceOpacity: Float by mutableFloatStateOf(1f)
}

/**
 * Artwork-local liquid lens for Android 13+.
 *
 * The normal-mode lens bends artwork toward the rim with a convex magnifier profile: the rounded
 * edge samples pixels from farther toward the centre, creating the mirrored, magnified edge band.
 * It only refracts the pixels it is given (album art / avatar), never inventing colour. Low-End
 * bypasses this GPU path entirely; normal mode retains the cached convex lens effect.
 */

/**
 * Bakes the full-surface lens for [art] into a HALF-resolution bitmap (API 33+).
 *
 * The lens is static (no time input), so its output for a given artwork, size and strength never
 * changes. Computing it once and drawing the bitmap is cheaper than running the shader every frame.
 * The shader runs in half-resolution coordinates with every pixel-based parameter halved, so the
 * geometry matches the full-resolution lens. The bitmap is scaled back up when drawn.
 */


/**
 * Liquid edge sheen on the glass, tuned to the look of iOS glass: light does not wrap the card evenly,
 * it catches on two opposite corners (top-left strong, bottom-right softer) and fades to a faint
 * line elsewhere. Drawn with plain path strokes and gradients, no shader, built once per size.
 *
 *  - Top gloss: one cached radial brush, clipped to the card.
 *  - Uneven rim: one cached sweep brush and one rounded path.
 *  No per-frame bitmap, blur pass, or temporary offscreen surface is created here.
 */

fun Modifier.edgeSheenOverlay(strength: Float, cornerRadiusDp: Float = 24f): Modifier {
    // The Low-End renderer must not draw decorative rim strokes or allocate gradient brushes.
    if (com.faris.island.core.DeviceProfile.staticGlass) return this
    val s = strength.coerceIn(0f, 1f)
    if (s <= 0.01f) return this
    // Anti-aliased rounded clip (RenderNode outline). canvas clipPath is not anti-aliased on many GPUs,
    // which is what made the glass edge look stair-stepped / boxy.
    return this.clip(RoundedCornerShape(cornerRadiusDp.dp)).drawWithCache {
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@drawWithCache onDrawWithContent { drawContent() }
        val shortSide = min(w, h)
        val radius = (cornerRadiusDp * density).coerceIn(0f, shortSide * 0.5f)
        val center = Offset(w / 2f, h / 2f)
        // Angles run clockwise from 3 o'clock: 0.125 = bottom-right, 0.625 = top-left.
        // Edge: no outline and no white line. Only soft light from the top and shade toward the
        // bottom edge, so the card reads as a raised (embossed) surface.
        val gloss = Brush.radialGradient(
            colorStops = easedStops(Color.White, 0.17f * s),
            center = Offset(w * 0.5f, -h * 0.12f),
            radius = max(w * 0.62f, h * 0.9f)
        )
        // Uneven rim (Apple Liquid Glass): brightest upper-left, a secondary catch lower-right,
        // faint along the sides. Thin and low-alpha, so it reads as a bevel catching light,
        // not as a uniform white outline.
        val rimPath = roundRectPath(w, h, radius, inset = 0.6f * density)
        val rimStroke = Stroke(width = 1.2f * density)
        val rimSweep = Brush.sweepGradient(
            colorStops = arrayOf(
                0.000f to Color.White.copy(alpha = 0.08f * s),
                0.125f to Color.White.copy(alpha = 0.30f * s),   // bottom-right catch
                0.375f to Color.White.copy(alpha = 0.10f * s),   // bottom-left
                0.500f to Color.White.copy(alpha = 0.08f * s),   // left side
                0.625f to Color.White.copy(alpha = 0.42f * s),   // top-left: main light
                0.875f to Color.White.copy(alpha = 0.14f * s),   // top-right
                1.000f to Color.White.copy(alpha = 0.08f * s)
            ),
            center = center
        )
        onDrawWithContent {
            drawContent()
            drawRect(brush = gloss, size = Size(w, h * 0.62f))
            drawPath(rimPath, brush = rimSweep, style = rimStroke)
        }
    }
}

/** Rounded path used by the cached glass rim. */
private fun roundRectPath(w: Float, h: Float, radius: Float, inset: Float): Path =
    Path().apply {
        addRoundRect(
            RoundRect(
                left = inset,
                top = inset,
                right = w - inset,
                bottom = h - inset,
                cornerRadius = CornerRadius(max(0f, radius - inset))
            )
        )
    }

