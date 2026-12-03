package com.droidstore.app.ui.components

import androidx.compose.ui.draw.shadow
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

data class NavItem(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/**
 * Material You: плавающая капсула навигации. Иконка и подпись в каждом пункте,
 * активный пункт выделяется тональным овалом (primaryContainer), как в современных оболочках.
 */
@Composable
fun FloatingNavBar(items: List<NavItem>, modifier: Modifier = Modifier) {
    // Имитация стекла: полупрозрачная поверхность, светлая обводка и мягкая тень.
    // Настоящего размытия фона здесь нет.
    val rim = androidx.compose.ui.graphics.Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.6f), Color.White.copy(alpha = 0.08f)),
    )
    Surface(
        modifier = modifier.fillMaxWidth().shadow(elevation = 12.dp, shape = CircleShape),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
        border = androidx.compose.foundation.BorderStroke(1.dp, rim),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { item -> NavTab(item, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun NavTab(item: NavItem, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    val indicator by animateColorAsState(
        targetValue = if (item.selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        label = "navIndicator",
    )
    val tint by animateColorAsState(
        targetValue = if (item.selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "navTint",
    )
    Column(
        modifier
            .pressScale(source)
            .clickable(interactionSource = source, indication = null, onClick = item.onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.width(56.dp).height(32.dp).clip(CircleShape).background(indicator),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = item.label, tint = tint, modifier = Modifier.size(24.dp))
        }
        Text(
            item.label,
            color = tint,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** Сегментированные кнопки-капсулы (Material You): выбранный сегмент подсвечивается. */
@Composable
fun PillSegmented(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            Modifier.padding(4.dp).horizontalScroll(rememberScrollState()),
        ) {
            options.forEach { (key, label) ->
                val on = key == selected
                val bg by animateColorAsState(
                    targetValue = if (on) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    label = "segBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (on) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "segFg",
                )
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(bg)
                        .clickable { onSelect(key) }
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(label, color = fg, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
