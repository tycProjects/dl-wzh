package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalJarvisColors

@Composable
fun GlassHudCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    trailingHeader: (@Composable RowScope.() -> Unit)? = null,
    accentColor: Color? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val jarvisColors = LocalJarvisColors.current
    val resolvedAccent = accentColor ?: jarvisColors.electricAccent
    val borderColor = accentColor?.copy(alpha = 0.55f) ?: jarvisColors.glassBorder

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = jarvisColors.glassSurface,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            resolvedAccent.copy(alpha = if (jarvisColors.isDark) 0.08f else 0.05f),
                            Color.Transparent,
                        ),
                    ),
                )
                .drawWithContent {
                    drawContent()
                    // Subtle futuristic corner bracket ticks
                    val tick = 10.dp.toPx()
                    val stroke = 2.dp.toPx()
                    val bracketColor = resolvedAccent.copy(alpha = 0.85f)
                    // Top-left
                    drawLine(bracketColor, Offset(0f, 0f), Offset(tick, 0f), stroke)
                    drawLine(bracketColor, Offset(0f, 0f), Offset(0f, tick), stroke)
                    // Top-right
                    drawLine(bracketColor, Offset(size.width - tick, 0f), Offset(size.width, 0f), stroke)
                    drawLine(bracketColor, Offset(size.width, 0f), Offset(size.width, tick), stroke)
                    // Bottom-left
                    drawLine(bracketColor, Offset(0f, size.height), Offset(tick, size.height), stroke)
                    drawLine(bracketColor, Offset(0f, size.height - tick), Offset(0f, size.height), stroke)
                    // Bottom-right
                    drawLine(bracketColor, Offset(size.width - tick, size.height), Offset(size.width, size.height), stroke)
                    drawLine(bracketColor, Offset(size.width, size.height - tick), Offset(size.width, size.height), stroke)
                }
                .padding(16.dp),
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (title != null || trailingHeader != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (title != null) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                color = resolvedAccent,
                            )
                        }
                        if (trailingHeader != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                content = trailingHeader,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
                content()
            }
        }
    }
}
