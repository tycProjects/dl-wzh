package com.droidstore.app.ui.components

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp

/**
 * Шейдер «жидкого стекла»: картинка под стеклом сжимается к центру у краёв (как у выпуклой линзы),
 * по краю добавляется светлый блик. Работает на Android 13 и новее.
 */
private const val GLASS_SHADER = """
uniform shader content;
uniform float2 size;
half4 main(float2 coord) {
    float2 c = coord / size - 0.5;
    float r2 = dot(c, c);
    float2 p = (0.5 + c * (1.0 - 0.22 * r2)) * size;
    half4 col = content.eval(p);
    float edge = smoothstep(0.36, 0.5, max(abs(c.x), abs(c.y)));
    col.rgb += half3(0.22 * edge);
    return col;
}
"""

@RequiresApi(33)
private fun buildGlassEffect(width: Float, height: Float): RenderEffect {
    val shader = RuntimeShader(GLASS_SHADER)
    shader.setFloatUniform("size", width, height)
    return RenderEffect.createRuntimeShaderEffect(shader, "content")
}

/**
 * Картинка под стеклом. На Android 13+ изображение преломляется, на более старых версиях
 * показывается обычная картинка с тем же светлым бликом. Приложение не падает ни на одной версии.
 */
@Composable
fun LiquidGlassImage(url: String?, modifier: Modifier = Modifier, shape: Shape = RoundedCornerShape(28.dp)) {
    if (!com.droidstore.app.ui.theme.ThemeSettings.glass) {
        RemoteImage(url = url, modifier = modifier.clip(shape), contentScale = ContentScale.Crop)
        return
    }
    var width by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableFloatStateOf(0f) }
    val effect = remember(width, height) {
        if (Build.VERSION.SDK_INT >= 33 && width > 0f && height > 0f) {
            buildGlassEffect(width, height).asComposeRenderEffect()
        } else {
            null
        }
    }
    Box(
        modifier
            .clip(shape)
            .onSizeChanged {
                width = it.width.toFloat()
                height = it.height.toFloat()
            },
    ) {
        RemoteImage(
            url = url,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { renderEffect = effect },
            contentScale = ContentScale.Crop,
        )
        // Светлый блик сверху, как отражение на стекле
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.22f), Color.Transparent, Color.Black.copy(alpha = 0.06f)),
                    ),
                ),
        )
    }
}

/**
 * Размытый и преломлённый фон для стеклянных поверхностей (нижняя панель).
 * Android 13+: преломление шейдером + размытие. Android 12: размытие. Ниже: полупрозрачность без эффекта.
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, shape: Shape = androidx.compose.foundation.shape.CircleShape) {
    var width by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableFloatStateOf(0f) }
    val effect = remember(width, height) { glassBackdropEffect(width, height) }
    Box(
        modifier
            .clip(shape)
            .onSizeChanged {
                width = it.width.toFloat()
                height = it.height.toFloat()
            },
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize().graphicsLayer { renderEffect = effect }) {
            drawRect(Brush.linearGradient(listOf(Color(0xFF2A1F3D), Color(0xFF1B1A21))))
            drawCircle(
                Color(0xFFB98BFF).copy(alpha = 0.55f),
                radius = size.height * 1.1f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.12f, -size.height * 0.2f),
            )
            drawCircle(
                Color(0xFFFF7AC6).copy(alpha = 0.40f),
                radius = size.height * 0.9f,
                center = androidx.compose.ui.geometry.Offset(size.width * 0.92f, size.height * 1.1f),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent))),
        )
    }
}

private fun glassBackdropEffect(width: Float, height: Float): androidx.compose.ui.graphics.RenderEffect? {
    if (width <= 0f || height <= 0f || Build.VERSION.SDK_INT < 31) return null
    val blur = android.graphics.RenderEffect.createBlurEffect(18f, 18f, android.graphics.Shader.TileMode.CLAMP)
    if (Build.VERSION.SDK_INT >= 33) {
        val shader = RuntimeShader(GLASS_SHADER)
        shader.setFloatUniform("size", width, height)
        val refraction = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "content")
        return android.graphics.RenderEffect.createChainEffect(blur, refraction).asComposeRenderEffect()
    }
    return blur.asComposeRenderEffect()
}
