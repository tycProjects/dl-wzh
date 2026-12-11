package com.liquidglass.controlcenter.ui.theme

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.intellij.lang.annotations.Language

object GlassColors {
    val AccentBlue = Color(0xFF0A84FF)
    val AccentGreen = Color(0xFF30D158)
    val AccentOrange = Color(0xFFFF9F0A)
    val AccentPurple = Color(0xFFBF5AF2)
    val AccentRed = Color(0xFFFF453A)
    val AccentTeal = Color(0xFF64D2FF)
}

private val DarkGlassColorScheme = darkColorScheme(
    primary = GlassColors.AccentBlue,
    secondary = GlassColors.AccentTeal,
    tertiary = GlassColors.AccentPurple,
    background = Color(0xFF0B0F17),
    surface = Color(0xFF131A26),
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun LiquidGlassTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkGlassColorScheme,
        content = content
    )
}

@Language("AGSL")
private const val LIQUID_GLASS_REFRACTION_AGSL = """
    uniform shader content;
    uniform float2 size;
    uniform float cornerRadius;
    uniform float bezelWidth;
    uniform float refractionStrength;

    float sdRoundRect(float2 p, float2 b, float r) {
        float2 q = abs(p) - b + r;
        return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - r;
    }

    float2 calcNormal(float2 p, float2 b, float r) {
        float eps = 1.5;
        float dx = sdRoundRect(p + float2(eps, 0.0), b, r) - sdRoundRect(p - float2(eps, 0.0), b, r);
        float dy = sdRoundRect(p + float2(0.0, eps), b, r) - sdRoundRect(p - float2(0.0, eps), b, r);
        float2 g = float2(dx, dy);
        float len = max(length(g), 0.0001);
        return g / len;
    }

    half4 main(float2 fragCoord) {
        float2 halfSize = size * 0.5;
        float2 centered = fragCoord - halfSize;
        float r = min(cornerRadius, min(halfSize.x, halfSize.y));
        float dist = sdRoundRect(centered, halfSize, r);

        if (dist > 0.0) {
            return content.eval(fragCoord);
        }

        // Edge refraction zone: warps strongest near the rim, flat in center
        float edgeDepth = clamp((-dist) / max(bezelWidth, 1.0), 0.0, 1.0);
        float lensCurve = pow(1.0 - edgeDepth, 2.2);
        float2 normal = calcNormal(centered, halfSize, r);

        float2 offset = normal * (refractionStrength * lensCurve);
        float2 sampleCoord = clamp(fragCoord - offset, float2(0.0), size - float2(1.0));

        // Subtle chromatic dispersion along the curved bezel
        float2 disp = normal * (refractionStrength * 0.16 * lensCurve);
        half4 colR = content.eval(clamp(sampleCoord - disp, float2(0.0), size - float2(1.0)));
        half4 colG = content.eval(sampleCoord);
        half4 colB = content.eval(clamp(sampleCoord + disp, float2(0.0), size - float2(1.0)));

        half4 refracted = half4(colR.r, colG.g, colB.b, colG.a);

        // Specular Fresnel rim highlight
        float rimGlow = pow(1.0 - edgeDepth, 5.0) * 0.28;
        refracted.rgb += half3(rimGlow);
        return refracted;
    }
"""

private val SpecularRimBrush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.72f),
        Color.White.copy(alpha = 0.20f),
        Color(0xFF93C5FD).copy(alpha = 0.26f),
        Color.White.copy(alpha = 0.52f)
    ),
    start = Offset.Zero,
    end = Offset(450f, 450f)
)

private val FlatRimBrush = Brush.linearGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.22f),
        Color.White.copy(alpha = 0.10f)
    )
)

private val InnerSheenBrush = Brush.verticalGradient(
    colors = listOf(
        Color.White.copy(alpha = 0.18f),
        Color.Transparent
    ),
    startY = 0f,
    endY = 180f
)

fun Modifier.liquidGlass(
    shape: Shape,
    tintColor: Color = Color.White,
    opacity: Float = 0.20f,
    specularHighlight: Boolean = true,
    borderWidth: Dp = 1.dp,
    activeGlow: Color? = null,
    refractionStrength: Float = 26f
): Modifier = composed {
    var boxSize by remember { mutableStateOf(IntSize.Zero) }

    val baseFill = remember(tintColor, opacity, activeGlow) {
        if (activeGlow != null) {
            Brush.verticalGradient(
                colors = listOf(
                    activeGlow.copy(alpha = (opacity + 0.50f).coerceAtMost(0.92f)),
                    activeGlow.copy(alpha = (opacity + 0.34f).coerceAtMost(0.80f))
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    tintColor.copy(alpha = (opacity + 0.08f).coerceAtMost(0.65f)),
                    tintColor.copy(alpha = opacity.coerceAtLeast(0.06f)),
                    tintColor.copy(alpha = (opacity + 0.04f).coerceAtMost(0.55f))
                ),
                start = Offset.Zero,
                end = Offset(600f, 600f)
            )
        }
    }

    val rimBrush = if (specularHighlight) SpecularRimBrush else FlatRimBrush

    val agslModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && refractionStrength > 0.5f) {
        val shader = remember { RuntimeShader(LIQUID_GLASS_REFRACTION_AGSL) }
        Modifier
            .onSizeChanged { boxSize = it }
            .graphicsLayer {
                if (boxSize.width > 0 && boxSize.height > 0) {
                    shader.setFloatUniform("size", boxSize.width.toFloat(), boxSize.height.toFloat())
                    shader.setFloatUniform("cornerRadius", 26.dp.toPx())
                    shader.setFloatUniform("bezelWidth", 22.dp.toPx())
                    shader.setFloatUniform("refractionStrength", refractionStrength)
                    renderEffect = RenderEffect
                        .createRuntimeShaderEffect(shader, "content")
                        .asComposeRenderEffect()
                }
            }
    } else {
        Modifier
    }

    this
        .clip(shape)
        .then(agslModifier)
        .background(brush = baseFill, shape = shape)
        .border(width = borderWidth, brush = rimBrush, shape = shape)
        .drawBehind {
            if (specularHighlight) {
                val radiusPx = 24.dp.toPx()
                drawRoundRect(
                    brush = InnerSheenBrush,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(width = 0.5.dp.toPx())
                )
            }
        }
}
