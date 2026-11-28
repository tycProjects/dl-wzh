package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.AiCoreStatus
import com.example.ui.theme.LocalJarvisColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusChipsRow(
    currentStatus: AiCoreStatus,
    onSelectStatus: (AiCoreStatus) -> Unit,
    modifier: Modifier = Modifier,
) {
    val jarvisColors = LocalJarvisColors.current
    val operationalStates = listOf(
        AiCoreStatus.IDLE,
        AiCoreStatus.LISTENING,
        AiCoreStatus.THINKING,
        AiCoreStatus.EXECUTING,
    )

    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ai_status_chips_row"),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        operationalStates.forEach { state ->
            val isSelected = currentStatus == state
            val accent = statusAccentColor(state)
            val icon = when (state) {
                AiCoreStatus.IDLE -> Icons.Filled.PauseCircle
                AiCoreStatus.LISTENING -> Icons.Filled.GraphicEq
                AiCoreStatus.THINKING -> Icons.Filled.Psychology
                AiCoreStatus.EXECUTING -> Icons.Filled.Bolt
                AiCoreStatus.STOPPED -> Icons.Filled.ReportProblem
            }

            Surface(
                onClick = { onSelectStatus(state) },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("status_chip_${state.name.lowercase()}"),
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) accent.copy(alpha = 0.22f) else jarvisColors.glassSurface,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) accent else jarvisColors.glassBorder,
                ),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) accent else jarvisColors.textSecondary,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = state.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) jarvisColors.textPrimary else jarvisColors.textSecondary,
                    )
                }
            }
        }

        if (currentStatus == AiCoreStatus.STOPPED) {
            Surface(
                modifier = Modifier.testTag("status_chip_stopped"),
                shape = RoundedCornerShape(12.dp),
                color = jarvisColors.emergencyContainer,
                border = BorderStroke(1.5.dp, jarvisColors.emergencyRed),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.ReportProblem,
                        contentDescription = null,
                        tint = jarvisColors.emergencyRed,
                        modifier = Modifier.size(15.dp),
                    )
                    Text(
                        text = AiCoreStatus.STOPPED.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = jarvisColors.emergencyRed,
                    )
                }
            }
        }
    }
}

@Composable
fun statusAccentColor(status: AiCoreStatus): Color {
    val jarvisColors = LocalJarvisColors.current
    return when (status) {
        AiCoreStatus.IDLE -> jarvisColors.electricAccent
        AiCoreStatus.LISTENING -> jarvisColors.onlineGreen
        AiCoreStatus.THINKING -> jarvisColors.orbitalAmber
        AiCoreStatus.EXECUTING -> jarvisColors.secondaryGlow
        AiCoreStatus.STOPPED -> jarvisColors.emergencyRed
    }
}
