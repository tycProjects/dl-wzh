package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AiCoreStatus
import com.example.ui.theme.LocalJarvisColors

@Composable
fun EmergencyStopBar(
    status: AiCoreStatus,
    onEmergencyStop: () -> Unit,
    onResumeSystem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jarvisColors = LocalJarvisColors.current
    val isStopped = status == AiCoreStatus.STOPPED
    val buttonColor = if (isStopped) jarvisColors.onlineGreen else jarvisColors.emergencyRed
    val containerColor = if (isStopped) {
        jarvisColors.onlineGreen.copy(alpha = 0.16f)
    } else {
        jarvisColors.emergencyContainer
    }

    OutlinedButton(
        onClick = { if (isStopped) onResumeSystem() else onEmergencyStop() },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(if (isStopped) "resume_system_button" else "emergency_stop_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = containerColor,
            contentColor = buttonColor,
        ),
        border = BorderStroke(1.5.dp, buttonColor.copy(alpha = 0.85f)),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (isStopped) Icons.Filled.PlayArrow else Icons.Filled.PowerSettingsNew,
                contentDescription = if (isStopped) {
                    stringResource(R.string.action_resume_system)
                } else {
                    stringResource(R.string.action_emergency_stop)
                },
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isStopped) {
                    stringResource(R.string.action_resume_system)
                } else {
                    stringResource(R.string.action_emergency_stop)
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}
