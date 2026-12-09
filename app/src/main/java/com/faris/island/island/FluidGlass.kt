package com.faris.island.island


import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale

/** Bounded artwork/avatar source shared by the expanded card and notification banner. [key] is an instance key for diagnostics. */
@Immutable
class ArtBackdrop(val bitmap: Bitmap, val key: Long)

/** Returns the already-bounded source directly; it does not create another bitmap. */
@Composable
fun rememberArtBackdrop(
    source: Bitmap?,
    enabled: Boolean = true
): ArtBackdrop? = remember(source, enabled) {
    if (!enabled || source == null || source.isRecycled) null
    else ArtBackdrop(
        source,
        key = (System.identityHashCode(source).toLong() shl 32) xor source.width.toLong() xor source.height.toLong()
    )
}


/** Backdrop artwork is drawn directly into the existing GPU-backed Compose layer. */
@Composable
fun FluidGlassBackdrop(
    art: ArtBackdrop?,
    photoAlpha: Float,
    modifier: Modifier = Modifier,
    /** Artwork opacity (0..1), independent from glass fill. */
    opacity: Float = 1f,
    /** Shared capsule-collapse alpha for the complete backdrop. */
    morphAlpha: (() -> Float)? = null
) {
    val surfaceModifier = if (morphAlpha == null) modifier else modifier.graphicsLayer {
        alpha = morphAlpha().coerceIn(0f, 1f)
        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
    }
    StaticGlassBackdrop(art, photoAlpha, opacity.coerceIn(0f, 1f), surfaceModifier)
}



/**
 * Low-End backdrop: draw the activity's already-bounded source bitmap directly under one flat dark scrim.
 * No second bitmap, LRU entry, reflection strokes, gradients, blur, shader, or ambient animation.
 */
@Composable
private fun StaticGlassBackdrop(
    art: ArtBackdrop?,
    photoAlpha: Float,
    artworkAlpha: Float,
    modifier: Modifier
) {
    val artBitmap = art?.bitmap?.takeIf { !it.isRecycled }
    val scrimAlpha = ((1f - photoAlpha).coerceIn(0f, 1f) * 0.42f).coerceIn(0f, 0.55f)
    Box(modifier.background(Color(0xFF17191D))) {
        artBitmap?.let { bmp ->
            Image(
                painter = rememberSafeBitmapPainter(bmp, FilterQuality.Low),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alpha = artworkAlpha.coerceIn(0f, 1f)
            )
        }
        if (scrimAlpha > 0.001f) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrimAlpha)))
        }
    }
}

/**
 * Colour stops that fade [color] from [peak] alpha to nothing along a smoothstep curve.
 * A plain two-stop gradient has a visible corner where it starts and ends; eight eased stops
 * make the falloff read as one soft glow with no rings or edges.
 */
internal fun easedStops(color: Color, peak: Float, steps: Int = 8): Array<Pair<Float, Color>> =
    Array(steps + 1) { i ->
        val t = i / steps.toFloat()
        val k = 1f - t
        val eased = k * k * (3f - 2f * k)
        t to color.copy(alpha = peak * eased)
    }
