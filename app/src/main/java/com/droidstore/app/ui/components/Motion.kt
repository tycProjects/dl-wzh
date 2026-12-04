package com.droidstore.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** Пружинное сжатие при нажатии. Используйте вместе с тем же MutableInteractionSource у clickable. */
fun Modifier.pressScale(source: MutableInteractionSource): Modifier = composed {
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "pressScale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Мерцающая заглушка на время загрузки. */
@Composable
fun ShimmerBox(modifier: Modifier, shape: Shape = RoundedCornerShape(20.dp)) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val x by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "shimmerX",
    )
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surface
    val shift = -600f + x * 1200f
    Box(
        modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(shift, 0f),
                    end = Offset(shift + 600f, 0f),
                ),
            ),
    )
}

/** Число, которое плавно считается до нового значения. */
@Composable
fun AnimatedCount(value: Int, style: TextStyle, color: Color) {
    val shown by animateIntAsState(
        targetValue = value,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "count",
    )
    Text(shown.toString(), style = style, color = color)
}

/** Заглушки каталога: несколько карточек с мерцанием. */
@Composable
fun CatalogSkeleton() {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
        WavyLoader()
        repeat(4) {
            ShimmerBox(Modifier.fillMaxWidth().height(96.dp))
        }
    }
}

/** Форма-«печенька» для аватарок: волнистый круг, как в Material 3 Expressive. */
class CookieShape(private val bumps: Int = 8, private val depth: Float = 0.08f, private val phase: Float = 0f) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = min(size.width, size.height) / 2f
        val path = Path()
        val steps = 160
        for (i in 0..steps) {
            val t = 2f * PI.toFloat() * i / steps
            val rr = r * (1f - depth + depth * cos(bumps * t + phase))
            val x = cx + rr * cos(t)
            val y = cy + rr * sin(t)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/** Волнистый индикатор загрузки вместо обычного кружка. */
@Composable
fun WavyLoader(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "wavy")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing)),
        label = "wavyPhase",
    )
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier.fillMaxWidth().height(16.dp)) {
        val path = Path()
        val amp = size.height / 2.6f
        val mid = size.height / 2f
        val steps = 120
        for (i in 0..steps) {
            val x: Float = size.width * i.toFloat() / steps.toFloat()
            val y: Float = mid + amp * sin(i.toFloat() * 0.22f + phase)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color, style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Треугольная форма для аватарок: в фирменном стиле робота DroidStore. */
class TriangleShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            moveTo(size.width / 2f, 0f)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        return Outline.Generic(path)
    }
}

/** Выбор формы аватарки пользователем. Значение: triangle, circle, square или cookie. */
object AvatarPrefs {
    var shape by mutableStateOf("triangle")
}

fun avatarShape(name: String, phase: Float = 0f): Shape = when (name) {
    "circle" -> CircleShape
    "square" -> RoundedCornerShape(36.dp)
    "cookie" -> CookieShape(phase = phase)
    else -> TriangleShape()
}
