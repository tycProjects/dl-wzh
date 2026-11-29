package eu.kanade.presentation.components.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.isRenderEffectSupported
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule

/**
 * Design tokens for the Liquid Glass chrome in this fork.
 * See DESIGN_RULES.md at the repo root: glass is for app chrome only
 * (floating navigation bar, floating bars, sheets), never for content.
 */
object GlassTokens {
    val BarHeight: Dp = 64.dp
    val BarHorizontalMargin: Dp = 16.dp
    val BarBottomMargin: Dp = 12.dp
    val BarInnerPadding: Dp = 4.dp
    val IndicatorHeight: Dp = 56.dp
    val ItemIconSize: Dp = 24.dp
    val ItemSpacing: Dp = 2.dp
    val BlurRadius: Dp = 8.dp
    val LensHeight: Dp = 24.dp
    val LensAmount: Dp = 24.dp
    val IndicatorLensHeight: Dp = 10.dp
    val IndicatorLensAmount: Dp = 14.dp
    val ShadowRadius: Dp = 24.dp
    val InnerShadowRadius: Dp = 8.dp
    const val SurfaceAlpha: Float = 0.4f
    const val IndicatorAlpha: Float = 0.55f
    const val NavVisibilityDurationMillis: Int = 300
}

/**
 * A Liquid Glass surface backed by [backdrop] (Kyant0 Backdrop library):
 * vibrancy, blur and lens refraction over whatever the backdrop recorded,
 * plus highlight, shadow and inner shadow, following the effect order
 * vibrancy -> blur -> lens.
 *
 * Fallback: when [backdrop] is null or render effects are unsupported
 * (API < 31, where blur cannot run), this renders a plain Material 3
 * semi-transparent [Surface] instead, so minSdk 26 devices never crash
 * and never show an empty surface. Below API 33 the lens effect inside
 * the library is a no-op and the surface degrades to blur + tint.
 *
 * [shape] must be a capsule or a rounded-corner shape; the lens shader
 * reads corner radii from the shape.
 */
@Composable
fun GlassSurface(
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    shape: Shape = Capsule(),
    containerColor: Color = MaterialTheme.colorScheme.surface
        .copy(alpha = GlassTokens.SurfaceAlpha),
    content: @Composable BoxScope.() -> Unit = {},
) {
    if (backdrop == null || !isRenderEffectSupported()) {
        Surface(
            modifier = modifier,
            shape = shape,
            color = containerColor,
            shadowElevation = GlassTokens.ShadowRadius,
        ) {
            Box(content = content)
        }
        return
    }

    val density = LocalDensity.current
    val blurRadiusPx = with(density) { GlassTokens.BlurRadius.toPx() }
    val lensHeightPx = with(density) { GlassTokens.LensHeight.toPx() }
    val lensAmountPx = with(density) { GlassTokens.LensAmount.toPx() }

    Box(
        modifier = modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(blurRadiusPx)
                lens(
                    refractionHeight = lensHeightPx,
                    refractionAmount = lensAmountPx,
                    depthEffect = true,
                    chromaticAberration = true,
                )
            },
            highlight = { Highlight.Default },
            shadow = { Shadow(radius = GlassTokens.ShadowRadius) },
            innerShadow = { InnerShadow(radius = GlassTokens.InnerShadowRadius) },
            onDrawSurface = { drawRect(containerColor) },
        ),
        content = content,
    )
}
