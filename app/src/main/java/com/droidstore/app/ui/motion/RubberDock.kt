package com.droidstore.app.ui.motion

import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

data class DockItem(val label: String, val icon: ImageVector)

/**
 * Резиновая панель. Два края индикатора движутся с разными пружинами из токенов:
 * ведущий край (--dock-lead) быстрый, отстающий (--dock-trail) медленный.
 * Между ними индикатор растягивается, как резина.
 */
@Composable
fun RubberDock(items: List<DockItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val glass = com.droidstore.app.ui.theme.ThemeSettings.glass
    val rim = androidx.compose.ui.graphics.Brush.verticalGradient(
        listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), androidx.compose.ui.graphics.Color.White.copy(alpha = 0.06f)),
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = if (glass) androidx.compose.ui.graphics.Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = if (glass) 0.dp else 3.dp,
        border = if (glass) androidx.compose.foundation.BorderStroke(1.dp, rim) else null,
    ) {
        if (glass) {
            com.droidstore.app.ui.components.GlassBackdrop(Modifier.fillMaxWidth().height(60.dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(6.dp)) {
            val slot = maxWidth.value / items.size
            val left = remember { Animatable(slot * selected) }
            val right = remember { Animatable(slot * (selected + 1)) }
            val previous = remember { mutableStateOf(selected) }
            LaunchedEffect(selected, slot) {
                val movingRight = selected >= previous.value
                previous.value = selected
                // Движение вправо: правый край ведёт, левый отстаёт. Влево — наоборот.
                if (movingRight) {
                    right.animateTo(slot * (selected + 1), MotionSprings.lead())
                    left.animateTo(slot * selected, MotionSprings.trail())
                } else {
                    left.animateTo(slot * selected, MotionSprings.lead())
                    right.animateTo(slot * (selected + 1), MotionSprings.trail())
                }
            }
            Box(
                Modifier
                    .offset(x = left.value.dp)
                    .width((right.value - left.value).dp)
                    .height(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
            )
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                items.forEachIndexed { i, item ->
                    val source = remember { MutableInteractionSource() }
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clickable(interactionSource = source, indication = null) { onSelect(i) },
                        contentAlignment = Alignment.Center,
                    ) {
                        val iconScale by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (i == selected) 1.2f else 1f,
                            animationSpec = MotionSprings.pop(),
                            label = "navIconScale$i",
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Icon(
                                item.icon,
                                contentDescription = item.label,
                                tint = if (i == selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                            )
                            if (i == selected) {
                                Text(item.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
