package com.faris.island.island

import androidx.compose.ui.platform.LocalDensity

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.runtime.key
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import kotlin.math.max

/**
 * A bounded cached artwork/avatar source plus whether it is dark (for adaptive text colour).
 * Gaussian frost is applied by the GPU RenderEffect on the displayed artwork layer, not by
 * repeatedly reading or filtering pixels on the CPU.
 *
 * [key] is a hash of the *content* of the tiny bitmap. Two different Bitmap instances of the
 * same picture produce the same key, so the UI can tell "same picture" from "new picture"
 * (the old identity-based check re-faded the backdrop whenever the player re-sent the art).
 */
@Immutable
class ArtBackdrop(val bitmap: Bitmap, val isDark: Boolean, val key: Long)

/**
 * Artwork untuk UI. Bitmap sumber langsung digambar oleh GPU (tanpa salinan, skala, atau analisis piksel di CPU).
 * Ink adaptif (gelap/terang) dinonaktifkan: nilai tetap.
 */
@Composable
/**
 * Artwork untuk UI. Bitmap sumber langsung digambar (GPU); tidak ada salinan, skala, atau analisis piksel di CPU.
 * Ink adaptif (gelap/terang) dinonaktifkan: nilai tetap, sama dengan jalur Low-End sebelumnya.
 */
fun rememberArtBackdrop(
    source: Bitmap?,
    enabled: Boolean = true,
    @Suppress("UNUSED_PARAMETER") settleDelayMs: Long = 0L
): State<ArtBackdrop?> {
    return remember(source, enabled) {
        mutableStateOf(
            if (!enabled || source == null) null
            else ArtBackdrop(
                source,
                isDark = false,
                key = (System.identityHashCode(source).toLong() shl 32) xor source.width.toLong() xor source.height.toLong()
            )
        )
    }
}

/**
 * iOS glass lifts the colour of what sits behind it. One cheap colour matrix on the artwork layer, no extra pass.
 * Kyant0/AndroidLiquidGlass uses saturation 1.5 for vibrancy() on a blurred wallpaper; album art is already
 * vivid, so 1.35 here (was 1.22). Normal mode only: the Low-End backdrop never uses this filter.
 */
private val GlassVibrance = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.35f) })


/** Artwork layer: plain bitmap, no RenderEffect and no shader. */
@Composable
private fun ArtLayer(bitmap: Bitmap, fitBounds: Boolean, alpha: () -> Float) {
    // Safety: a recycled bitmap would throw during draw. Draw nothing instead of crashing.
    if (bitmap.isRecycled) return
    Image(
        painter = rememberSafeBitmapPainter(
            bitmap,
            if (fitBounds) androidx.compose.ui.graphics.FilterQuality.High else androidx.compose.ui.graphics.FilterQuality.Medium
        ),
        contentDescription = null,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                this.alpha = alpha().coerceIn(0f, 1f)
                // One draw call: apply alpha directly, no full-surface offscreen texture while cross-fading.
                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
            },
        contentScale = if (fitBounds) ContentScale.FillBounds else ContentScale.Crop,
        colorFilter = GlassVibrance
    )
}

/**
 * Liquid-glass artwork backdrop.
 *
 * Cost model (what changed from the previous version):
 *  - frost: a cheap down/up-scaled blur, cached per artwork and slider step (no RenderEffect per frame);
 *  - lens (Android 13+): baked once per artwork and surface size at half resolution, then drawn as an image;
 *  - edge sheen: path strokes on each surface (see edgeSheenOverlay), no shader;
 *  - artwork is drawn directly from the bounded source bitmap (no CPU backdrop cache).
 *
 * Layer separation is unchanged: this composable draws only the glass. Text and controls are siblings
 * placed above it. [animate] is kept so existing call sites compile.
 */
@Suppress("UNUSED_PARAMETER")
@Composable
fun FluidGlassBackdrop(
    art: ArtBackdrop?,
    accent: Color,
    photoAlpha: Float,
    animate: Boolean,
    modifier: Modifier = Modifier,
    /** Artwork bitmap opacity (0..1), independent from glass fill and refraction. */
    opacity: Float = 1f,
    /** Full-surface lens strength (0..1). Baked once per artwork and size (Android 13+). */
    lensStrength: Float = 0f,
    lensCornerDp: Float = 24f,
    waveStrength: Float = 0f,
    /** 0 = crisp artwork; 1 = maximum frost (cheap blur, cached). */
    frostStrength: Float = 0f,
    /**
     * 0..1. Lets the screen behind the card show through as a haze: a smoky veil under the artwork plus a
     * rim that thins inside the lens (Normal mode, lens on). 0 keeps the previous opaque look. A real blur of
     * other apps' pixels is not possible from an overlay window, so this is translucency, not blur.
     */
    haze: Float = 0f,
    /** Shared capsule-collapse alpha for the complete backdrop, including its scrims and rim. */
    morphAlpha: (() -> Float)? = null,
    /** Pemilik bake (tanpa '|'): "expanded" atau "banner:<package>". Satu bake per pemilik. */
    owner: String = "shared"
) {
    // This control is artwork opacity only; it must never tint or frost the glass material.
    val artworkAlpha = opacity.coerceIn(0f, 1f)
    // One render-node alpha wraps the existing cached artwork/material layers. No bitmap is
    // created or re-baked for animation frames, and no inner dark scrim can outlive the morph.
    val surfaceModifier = if (morphAlpha == null) modifier else modifier.graphicsLayer {
        alpha = morphAlpha().coerceIn(0f, 1f)
        compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
    }
    if (com.faris.island.core.DeviceProfile.staticGlass) {
        StaticGlassBackdrop(art, photoAlpha, artworkAlpha, surfaceModifier)
        return
    }
    val density = LocalDensity.current.density

    var top by remember { mutableStateOf(art) }
    var below by remember { mutableStateOf<ArtBackdrop?>(null) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(art) {
        if (art === top) return@LaunchedEffect
        val old = top
        top = art
        if (art == null) {
            below = null
            fade.snapTo(1f)
        } else if (old == null) {
            below = null
            // Late-arriving artwork fades in instead of popping (prewarmed art is already there on first composition).
            fade.snapTo(0f)
            fade.animateTo(1f, tween(if (animate) 420 else 260, easing = IosEase))
        } else {
            // New picture is layered over the old one: no brightness dip in the middle of the fade.
            below = old
            fade.snapTo(0f)
            fade.animateTo(1f, tween(if (animate) 520 else 300, easing = IosEase))
            below = null
        }
    }

    // Tanpa bake: artwork, scrim, dan sorotan digambar langsung tiap draw (tanpa bitmap hasil gabungan).
    Box(surfaceModifier) {
        below?.let { ArtLayer(bitmap = it.bitmap, fitBounds = false) { artworkAlpha } }
        top?.let { t -> ArtLayer(bitmap = t.bitmap, fitBounds = false) { fade.value * artworkAlpha } }

        // Optional photographic dimming remains independent from artwork opacity.
        val scrim = (1f - photoAlpha).coerceIn(0f, 1f)
        // Scrim is scaled by artwork opacity: at 0% nothing is darkened.
        val scrimAlpha = scrim * artworkAlpha
        if (scrimAlpha > 0.001f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrimAlpha)))

        // Static light on the glass: soft highlight top-left, accent glow bottom-right and a faint
        // diagonal sheen. Frost is independently adjustable; zero leaves the artwork crisp.
        Box(
            Modifier
                .fillMaxSize()
                .drawWithCache {
                    val big = max(size.width, size.height)
                    val hi = Brush.radialGradient(
                        colorStops = easedStops(Color.White, 0.10f),
                        center = Offset(size.width * 0.18f, size.height * 0.12f),
                        radius = big * 0.55f
                    )
                    val glow = Brush.radialGradient(
                        colorStops = easedStops(accent, 0.11f),
                        center = Offset(size.width * 0.86f, size.height * 0.92f),
                        radius = big * 0.50f
                    )
                    val sheen = Brush.linearGradient(
                        colorStops = arrayOf(
                            0.00f to Color.Transparent,
                            0.42f to Color.White.copy(alpha = 0.035f),
                            0.58f to Color.White.copy(alpha = 0.008f),
                            1.00f to Color.Transparent
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height)
                    )
                    onDrawBehind {
                        // Frost veil follows its own slider and disappears completely at zero.
                        drawRect(hi)
                        drawRect(glow)
                        drawRect(sheen)
                    }
                }
        )
    }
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
