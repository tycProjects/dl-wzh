package com.droidstore.app.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Шаги процесса в стиле референса: пройденные шаги зелёные с галочкой,
 * текущий белый с номером, будущие тёмные. Линия заполняется пружиной до текущего шага.
 * Кнопки Назад и Далее внизу. Цвета задаются параметрами.
 */
@Composable
fun StepProgress(
    steps: List<String>,
    current: Int,
    onBack: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    backLabel: String = "Back",
    nextLabel: String = "Next",
    doneColor: Color = Color(0xFF34D27B),
    activeColor: Color = Color.White,
    upcomingColor: Color = Color(0xFF2C2C2C),
    trackColor: Color = Color(0xFF333333),
    showButtons: Boolean = true,
) {
    val last = steps.lastIndex.coerceAtLeast(1)
    val target = current.coerceIn(0, steps.lastIndex.coerceAtLeast(0)).toFloat() / last
    val fill = remember { Animatable(0f) }
    LaunchedEffect(target) { fill.animateTo(target, MotionSprings.house()) }

    Column(modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth()) {
                // Линии между шагами: серая дорожка и зелёный заполненный участок
                Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                    val n = steps.size
                    val centerY = size.height / 2
                    val stroke = 4.dp.toPx()
                    fun cx(i: Int) = (i + 0.5f) * size.width / n
                    if (n > 1) {
                        drawLine(trackColor, Offset(cx(0), centerY), Offset(cx(n - 1), centerY), strokeWidth = stroke, cap = StrokeCap.Round)
                        val filledEnd = cx(0) + (cx(n - 1) - cx(0)) * fill.value
                        drawLine(doneColor, Offset(cx(0), centerY), Offset(filledEnd, centerY), strokeWidth = stroke, cap = StrokeCap.Round)
                    }
                }
                Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                    steps.forEachIndexed { i, _ ->
                        val done = i < current
                        val active = i == current
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            done -> doneColor
                                            active -> activeColor
                                            else -> upcomingColor
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    when {
                                        done -> "OK"
                                        else -> "${i + 1}"
                                    },
                                    color = when {
                                        done -> Color(0xFF0B0B0B)
                                        active -> Color(0xFF0B0B0B)
                                        else -> Color(0xFF9A9A9A)
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 16.sp,
                                )
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                steps.forEachIndexed { i, label ->
                    Text(
                        label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        color = if (i <= current) Color.White else Color(0xFF8A8A8A),
                        fontSize = 14.sp,
                        fontWeight = if (i == current) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }

        if (showButtons) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val backSource = remember { MutableInteractionSource() }
            val nextSource = remember { MutableInteractionSource() }
            val canBack = current > 0
            val canNext = current < steps.lastIndex
            Box(
                Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (canBack) upcomingColor else upcomingColor.copy(alpha = 0.4f))
                    .clickable(interactionSource = backSource, indication = null, enabled = canBack, onClick = onBack),
                contentAlignment = Alignment.Center,
            ) { Text(backLabel, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
            Box(
                Modifier
                    .weight(1f)
                    .height(56.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (canNext) activeColor else activeColor.copy(alpha = 0.4f))
                    .clickable(interactionSource = nextSource, indication = null, enabled = canNext, onClick = onNext),
                contentAlignment = Alignment.Center,
            ) { Text(nextLabel, color = Color(0xFF0B0B0B), fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
        }
        }
    }
}
