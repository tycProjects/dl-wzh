package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.NetworkStatus
import com.example.ui.theme.LocalJarvisColors

@Composable
fun JarvisHeaderBar(
    networkStatus: NetworkStatus,
    dateLabel: String,
    timeLabel: String,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jarvisColors = LocalJarvisColors.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("jarvis_header_bar"),
        shape = RoundedCornerShape(18.dp),
        color = jarvisColors.glassSurfaceElevated,
        border = BorderStroke(1.dp, jarvisColors.glassBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    JarvisEmblem(
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.jarvis_brand_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = jarvisColors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.jarvis_brand_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = jarvisColors.electricAccent,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OnlineStatusPill(networkStatus = networkStatus)
                    IconButton(
                        onClick = onSettingsClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("header_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Open Settings",
                            tint = jarvisColors.electricAccent,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = jarvisColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("header_date_text"),
                )
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = jarvisColors.textPrimary,
                    maxLines = 1,
                    modifier = Modifier.testTag("header_time_text"),
                )
            }
        }
    }
}

@Composable
fun OnlineStatusPill(
    networkStatus: NetworkStatus,
    modifier: Modifier = Modifier,
) {
    val jarvisColors = LocalJarvisColors.current
    val statusColor = if (networkStatus.isOnline) {
        jarvisColors.onlineGreen
    } else {
        jarvisColors.orbitalAmber
    }
    val statusText = if (networkStatus.isOnline) {
        "ONLINE • ${networkStatus.transport.label}"
    } else {
        "OFFLINE"
    }

    Surface(
        modifier = modifier.testTag("online_status_indicator"),
        shape = RoundedCornerShape(999.dp),
        color = statusColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Surface(
                modifier = Modifier.size(7.dp),
                shape = CircleShape,
                color = statusColor,
            ) {}
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun JarvisEmblem(modifier: Modifier = Modifier) {
    val jarvisColors = LocalJarvisColors.current
    val primary = jarvisColors.electricAccent
    val amber = jarvisColors.orbitalAmber

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = size.minDimension * 0.44f
        drawCircle(
            color = primary.copy(alpha = 0.2f),
            radius = outerR,
            center = center,
        )
        drawCircle(
            color = primary,
            radius = outerR,
            center = center,
            style = Stroke(width = 2.2.dp.toPx()),
        )
        drawCircle(
            color = amber.copy(alpha = 0.85f),
            radius = outerR * 0.66f,
            center = center,
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
        )
        val r = outerR * 0.42f
        val triangle = Path().apply {
            moveTo(center.x, center.y - r)
            lineTo(center.x + r * 0.88f, center.y + r * 0.68f)
            lineTo(center.x - r * 0.88f, center.y + r * 0.68f)
            close()
        }
        drawPath(path = triangle, color = primary)
    }
}
