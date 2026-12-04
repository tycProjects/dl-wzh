package com.droidstore.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.Icons
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidstore.app.ui.tr
import com.droidstore.app.data.BADGE_HINTS
import com.droidstore.app.data.BADGE_LABELS

/** Бейдж с пояснением по нажатию. Бейджи выдаются только администраторами. */
@Composable
fun BadgeChip(badge: String) {
    var open by remember { mutableStateOf(false) }
    val pressScale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (open) 1.08f else 1f,
        animationSpec = com.droidstore.app.ui.motion.MotionSprings.pop(),
        label = "badgeScale",
    )
    // Редкость: чем выше, тем заметнее пульсация и обводка
    val rarity = badgeRarity(badge)
    val pulse by androidx.compose.animation.core.rememberInfiniteTransition(label = "badgePulse").animateFloat(
        initialValue = 1f,
        targetValue = when (rarity) {
            BadgeRarity.COMMON -> 1f
            BadgeRarity.RARE -> 1.03f
            BadgeRarity.EPIC -> 1.06f
            BadgeRarity.LEGENDARY -> 1.1f
        },
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(1400),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "badgePulseValue",
    )
    val badgeScale = pressScale * pulse
    val (icon, tint) = badgeIcon(badge)
    Column {
        Surface(
            shape = androidx.compose.foundation.shape.CircleShape,
            color = tint.copy(alpha = 0.18f),
            border = when (rarity) {
                BadgeRarity.COMMON -> null
                BadgeRarity.RARE -> androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                BadgeRarity.EPIC -> androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.tertiary)
                BadgeRarity.LEGENDARY -> androidx.compose.foundation.BorderStroke(2.dp, Color(0xFFFFD166))
            },
            modifier = Modifier
                .graphicsLayer { scaleX = badgeScale; scaleY = badgeScale }
                .clickable { open = !open },
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (badge.startsWith("verified") || badge == "official_app") {
                    Box(
                        Modifier.size(20.dp).clip(androidx.compose.foundation.shape.CircleShape).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(14.dp))
                    }
                } else {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
                }
                Text(BADGE_LABELS[badge] ?: badge, style = MaterialTheme.typography.labelLarge)
            }
        }
        if (open) {
            Text(
                text = BADGE_HINTS[badge].orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp, top = 4.dp),
            )
        }
    }
}

/** Значок и цвет для каждого бейджа. Только иконки Material, без эмодзи. */
@Composable
private fun badgeIcon(badge: String): Pair<androidx.compose.ui.graphics.vector.ImageVector, Color> {
    return when (badge) {
        "verified_developer" -> Icons.Filled.Check to Color(0xFFFF7AC6)
        "verified_studio" -> Icons.Filled.Check to Color(0xFF7DD3FC)
        "official_app" -> Icons.Filled.Done to Color(0xFFFFD166)
        "featured" -> Icons.Filled.Star to Color(0xFFFFB347)
        "security_checked" -> Icons.Filled.Lock to Color(0xFF6BCB77)
        "scam" -> Icons.Filled.Warning to Color(0xFFFF6B6B)
        "beta" -> Icons.Filled.Build to Color(0xFFB98BFF)
        "new_developer" -> Icons.Filled.Add to Color(0xFF7F9CFF)
        else -> Icons.Filled.Info to Color(0xFF9CA3AF)
    }
}

@Composable
fun Stars(value: Double?, count: Int? = null) {
    if (value == null) {
        Text(tr("Нет оценок"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
        Text(
            "%.1f".format(value) + (count?.let { " ($it)" } ?: ""),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** Выбор оценки звёздами с пружинной анимацией. */
@Composable
fun StarPicker(selected: Int, onSelect: (Int) -> Unit) {
    Row {
        for (i in 1..5) {
            val scale by animateFloatAsState(
                targetValue = if (i <= selected) 1.15f else 1f,
                animationSpec = spring(dampingRatio = 0.5f),
                label = "star$i",
            )
            Icon(
                Icons.Filled.Star,
                contentDescription = "$i",
                tint = if (i <= selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .scale(scale)
                    .clickable { onSelect(i) },
            )
        }
    }
}

@Composable
fun AppIcon(url: String?, size: Int) {
    Box(
        modifier = Modifier
            .size(size.dp)
            .clip(RoundedCornerShape((size / 4).dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        RemoteImage(url = url, modifier = Modifier.size(size.dp))
    }
}

/** Результат проверки. Без проверки показываем Unknown, без зелёной галочки. */
@Composable
fun SecurityNotice(status: String?, score: Int?, limitations: List<String>) {
    val title = when (status) {
        "checked" -> tr("Проверено автоматически: признаков риска мало")
        "high_risk" -> tr("Высокий риск по признакам в коде")
        "warning" -> tr("Обнаружены предупреждения")
        "needs_review" -> tr("Есть признаки, которые стоит проверить")
        "partial" -> tr("Проверка выполнена частично")
        else -> tr("Не проверялось")
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (score != null) Text("Оценка: $score из 100", style = MaterialTheme.typography.bodySmall)
            limitations.forEach { Text("• $it", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
fun ErrorText(message: String?) {
    if (!message.isNullOrBlank()) {
        Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(vertical = 4.dp))
    }
}


/** Редкость значка: обычный, редкий, эпический, легендарный. */
enum class BadgeRarity(val label: String) {
    COMMON("Обычный"), RARE("Редкий"), EPIC("Эпический"), LEGENDARY("Легендарный")
}

/** Редкость по виду значка. Важные отличия: официальные и избранные — выше. */
fun badgeRarity(badge: String): BadgeRarity = when (badge) {
    "featured" -> BadgeRarity.LEGENDARY
    "official_app" -> BadgeRarity.EPIC
    "verified_studio", "verified_developer" -> BadgeRarity.RARE
    "security_checked" -> BadgeRarity.RARE
    else -> BadgeRarity.COMMON
}
