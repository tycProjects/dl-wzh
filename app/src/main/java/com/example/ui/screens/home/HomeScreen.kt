package com.example.ui.screens.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddTask
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ExtensionOff
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsApplications
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AiCoreStatus
import com.example.domain.model.AppShortcutItem
import com.example.domain.model.DeviceTelemetry
import com.example.domain.model.IntegrationConnector
import com.example.domain.model.JarvisTask
import com.example.domain.model.ShortcutIconType
import com.example.domain.model.TaskExecutionState
import com.example.ui.components.AiCoreOrb
import com.example.ui.components.EmergencyStopBar
import com.example.ui.components.GlassHudCard
import com.example.ui.components.JarvisHeaderBar
import com.example.ui.components.StatusChipsRow
import com.example.ui.components.VoiceCommandSheet
import com.example.ui.theme.LocalJarvisColors
import java.util.Locale

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    onSelectAiStatus: (AiCoreStatus) -> Unit,
    onOpenVoiceCommand: () -> Unit,
    onDismissVoiceSheet: () -> Unit,
    onSubmitVoiceCommand: (String) -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToScreenAssistant: () -> Unit,
    onNavigateToAgent: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
    onEmergencyStop: () -> Unit,
    onResumeSystem: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jarvisColors = LocalJarvisColors.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("home_screen"),
    ) {
        val isWideLayout = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("home_lazy_column"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item(key = "header") {
                JarvisHeaderBar(
                    networkStatus = uiState.telemetry.network,
                    dateLabel = uiState.dateLabel,
                    timeLabel = uiState.timeLabel,
                    onSettingsClick = onNavigateToSettings,
                )
            }

            if (isWideLayout) {
                item(key = "wide_command_deck") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            CoreCommandSection(
                                uiState = uiState,
                                onSelectAiStatus = onSelectAiStatus,
                                onOpenVoiceCommand = onOpenVoiceCommand,
                                onNavigateToChat = onNavigateToChat,
                                onNavigateToScreenAssistant = onNavigateToScreenAssistant,
                                onNavigateToSettings = onNavigateToSettings,
                            )
                            EmergencyStopBar(
                                status = uiState.aiStatus,
                                onEmergencyStop = onEmergencyStop,
                                onResumeSystem = onResumeSystem,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            AppLauncherCard(
                                shortcuts = uiState.shortcuts,
                                onLaunchShortcut = onLaunchShortcut,
                            )
                            ActiveTasksCard(
                                tasks = uiState.activeTasks,
                                onOpenAgent = onNavigateToAgent,
                            )
                            DeviceStatusCard(telemetry = uiState.telemetry)
                            ConnectedAppsCard(
                                connectors = uiState.connectors,
                                apiConfig = uiState.apiConfig,
                                onOpenSettings = onNavigateToSettings,
                            )
                        }
                    }
                }
            } else {
                item(key = "core_command_section") {
                    CoreCommandSection(
                        uiState = uiState,
                        onSelectAiStatus = onSelectAiStatus,
                        onOpenVoiceCommand = onOpenVoiceCommand,
                        onNavigateToChat = onNavigateToChat,
                        onNavigateToScreenAssistant = onNavigateToScreenAssistant,
                        onNavigateToSettings = onNavigateToSettings,
                    )
                }

                item(key = "emergency_stop") {
                    EmergencyStopBar(
                        status = uiState.aiStatus,
                        onEmergencyStop = onEmergencyStop,
                        onResumeSystem = onResumeSystem,
                    )
                }

                item(key = "app_launcher") {
                    AppLauncherCard(
                        shortcuts = uiState.shortcuts,
                        onLaunchShortcut = onLaunchShortcut,
                    )
                }

                item(key = "active_tasks") {
                    ActiveTasksCard(
                        tasks = uiState.activeTasks,
                        onOpenAgent = onNavigateToAgent,
                    )
                }

                item(key = "device_status") {
                    DeviceStatusCard(telemetry = uiState.telemetry)
                }

                item(key = "connected_apps") {
                    ConnectedAppsCard(
                        connectors = uiState.connectors,
                        apiConfig = uiState.apiConfig,
                        onOpenSettings = onNavigateToSettings,
                    )
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    if (uiState.isVoiceSheetOpen) {
        VoiceCommandSheet(
            aiStatus = uiState.aiStatus,
            onDismiss = onDismissVoiceSheet,
            onSetStatus = { status, reason -> onSelectAiStatus(status) },
            onSubmitCommand = onSubmitVoiceCommand,
        )
    }
}

@Composable
private fun CoreCommandSection(
    uiState: HomeUiState,
    onSelectAiStatus: (AiCoreStatus) -> Unit,
    onOpenVoiceCommand: () -> Unit,
    onNavigateToChat: () -> Unit,
    onNavigateToScreenAssistant: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    val jarvisColors = LocalJarvisColors.current

    GlassHudCard(
        title = stringResource(R.string.section_ai_state),
        trailingHeader = {
            AnimatedContent(targetState = uiState.aiStatus, label = "coreBadge") { status ->
                Text(
                    text = status.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = jarvisColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AiCoreOrb(
                status = uiState.aiStatus,
                animationsEnabled = uiState.hudAnimationsEnabled,
                onClick = onOpenVoiceCommand,
                orbSize = 212.dp,
            )

            StatusChipsRow(
                currentStatus = uiState.aiStatus,
                onSelectStatus = onSelectAiStatus,
            )

            // Primary Voice Command button
            Button(
                onClick = onOpenVoiceCommand,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 480.dp)
                    .heightIn(min = 52.dp)
                    .testTag("voice_command_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = jarvisColors.electricAccent,
                    contentColor = jarvisColors.backgroundStart,
                ),
            ) {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_voice_command).uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            // Quick Shortcuts: AI Chat, Screen Assistant, Settings
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                QuickShortcutTile(
                    label = stringResource(R.string.action_ai_chat),
                    icon = Icons.AutoMirrored.Filled.Chat,
                    onClick = onNavigateToChat,
                    testTag = "shortcut_ai_chat",
                    modifier = Modifier.weight(1f),
                )
                QuickShortcutTile(
                    label = stringResource(R.string.action_screen_assistant),
                    icon = Icons.Filled.CenterFocusStrong,
                    onClick = onNavigateToScreenAssistant,
                    testTag = "shortcut_screen_assistant",
                    modifier = Modifier.weight(1f),
                )
                QuickShortcutTile(
                    label = stringResource(R.string.action_settings),
                    icon = Icons.Filled.Settings,
                    onClick = onNavigateToSettings,
                    testTag = "shortcut_settings",
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun QuickShortcutTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val jarvisColors = LocalJarvisColors.current

    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 56.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
        border = BorderStroke(1.dp, jarvisColors.glassBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = jarvisColors.glassSurfaceElevated.copy(alpha = 0.65f),
            contentColor = jarvisColors.textPrimary,
        ),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = jarvisColors.electricAccent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = jarvisColors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppLauncherCard(
    shortcuts: List<AppShortcutItem>,
    onLaunchShortcut: (AppShortcutItem) -> Unit,
) {
    val jarvisColors = LocalJarvisColors.current

    GlassHudCard(
        title = stringResource(R.string.section_app_launcher),
        trailingHeader = {
            Text(
                text = "${shortcuts.count { it.isAvailable }}/${shortcuts.size} READY",
                style = MaterialTheme.typography.labelSmall,
                color = jarvisColors.textSecondary,
            )
        },
        modifier = Modifier.testTag("app_launcher_card"),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            shortcuts.forEach { item ->
                val icon = when (item.iconType) {
                    ShortcutIconType.BROWSER -> Icons.Filled.Public
                    ShortcutIconType.PHONE -> Icons.Filled.Phone
                    ShortcutIconType.CAMERA -> Icons.Filled.CameraAlt
                    ShortcutIconType.EMAIL -> Icons.Filled.Email
                    ShortcutIconType.SETTINGS -> Icons.Filled.SettingsApplications
                }

                Surface(
                    onClick = { onLaunchShortcut(item) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("app_shortcut_${item.id}"),
                    shape = RoundedCornerShape(12.dp),
                    color = jarvisColors.glassSurfaceElevated.copy(alpha = if (item.isAvailable) 0.75f else 0.35f),
                    border = BorderStroke(
                        1.dp,
                        if (item.isAvailable) jarvisColors.glassBorder else jarvisColors.glassBorder.copy(alpha = 0.3f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = item.label,
                            tint = if (item.isAvailable) jarvisColors.electricAccent else jarvisColors.textSecondary,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (item.isAvailable) jarvisColors.textPrimary else jarvisColors.textSecondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveTasksCard(
    tasks: List<JarvisTask>,
    onOpenAgent: () -> Unit,
) {
    val jarvisColors = LocalJarvisColors.current
    val activeCount = tasks.count {
        it.state == TaskExecutionState.QUEUED || it.state == TaskExecutionState.RUNNING
    }

    GlassHudCard(
        title = stringResource(R.string.section_active_tasks),
        trailingHeader = {
            Text(
                text = "$activeCount ACTIVE",
                style = MaterialTheme.typography.labelSmall,
                color = if (activeCount > 0) jarvisColors.onlineGreen else jarvisColors.textSecondary,
            )
            TextButton(
                onClick = onOpenAgent,
                modifier = Modifier.testTag("active_tasks_open_agent_button"),
            ) {
                Text("Manage", style = MaterialTheme.typography.labelSmall)
            }
        },
        modifier = Modifier.testTag("active_tasks_card"),
    ) {
        if (tasks.isEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "No active tasks queued",
                        style = MaterialTheme.typography.titleMedium,
                        color = jarvisColors.textPrimary,
                    )
                    Text(
                        text = "Create or monitor local tasks in the Agent workspace.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = jarvisColors.textSecondary,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                OutlinedButton(
                    onClick = onOpenAgent,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, jarvisColors.electricAccent),
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddTask,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Queue", style = MaterialTheme.typography.labelMedium)
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                tasks.take(3).forEach { task ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = jarvisColors.glassSurfaceElevated.copy(alpha = 0.6f),
                        border = BorderStroke(1.dp, jarvisColors.glassBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = jarvisColors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${task.createdAtLabel} • ${task.description}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = jarvisColors.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = task.state.label.uppercase(Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall,
                                color = when (task.state) {
                                    TaskExecutionState.RUNNING -> jarvisColors.onlineGreen
                                    TaskExecutionState.QUEUED -> jarvisColors.electricAccent
                                    TaskExecutionState.COMPLETED -> jarvisColors.textSecondary
                                    TaskExecutionState.CANCELLED -> jarvisColors.emergencyRed
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceStatusCard(
    telemetry: DeviceTelemetry,
) {
    val jarvisColors = LocalJarvisColors.current

    GlassHudCard(
        title = stringResource(R.string.section_device_status),
        trailingHeader = {
            Text(
                text = telemetry.androidVersion.ifEmpty { "LIVE TELEMETRY" },
                style = MaterialTheme.typography.labelSmall,
                color = jarvisColors.textSecondary,
            )
        },
        modifier = Modifier.testTag("device_status_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (telemetry.deviceModel.isNotEmpty()) {
                Text(
                    text = telemetry.deviceModel,
                    style = MaterialTheme.typography.bodySmall,
                    color = jarvisColors.textSecondary,
                )
            }

            TelemetryMeterRow(
                icon = if (telemetry.battery.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                label = "Battery",
                valueText = telemetry.battery.levelPercent?.let { pct ->
                    if (telemetry.battery.isCharging) "$pct% • Charging" else "$pct%"
                } ?: "Unavailable",
                progress = (telemetry.battery.levelPercent ?: 0) / 100f,
            )

            TelemetryMeterRow(
                icon = Icons.Filled.Memory,
                label = "RAM",
                valueText = if (telemetry.memory.totalMb > 0L) {
                    "${telemetry.memory.usedMb} / ${telemetry.memory.totalMb} MB (${telemetry.memory.usedPercent}%)"
                } else {
                    "Unavailable"
                },
                progress = telemetry.memory.usedPercent / 100f,
            )

            TelemetryMeterRow(
                icon = Icons.Filled.Storage,
                label = "Storage",
                valueText = if (telemetry.storage.totalGb > 0f) {
                    String.format(
                        Locale.US,
                        "%.1f / %.1f GB (%d%%)",
                        telemetry.storage.usedGb,
                        telemetry.storage.totalGb,
                        telemetry.storage.usedPercent,
                    )
                } else {
                    "Unavailable"
                },
                progress = telemetry.storage.usedPercent / 100f,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Wifi,
                        contentDescription = null,
                        tint = jarvisColors.electricAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (telemetry.network.isOnline) {
                            "Network: ${telemetry.network.transport.label}"
                        } else {
                            "Network: Offline"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = jarvisColors.textPrimary,
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = jarvisColors.electricAccent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Uptime: ${telemetry.uptimeFormatted}",
                        style = MaterialTheme.typography.bodySmall,
                        color = jarvisColors.textPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryMeterRow(
    icon: ImageVector,
    label: String,
    valueText: String,
    progress: Float,
) {
    val jarvisColors = LocalJarvisColors.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = jarvisColors.electricAccent,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = jarvisColors.textPrimary,
                )
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodySmall,
                color = jarvisColors.textSecondary,
            )
        }
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp),
            color = jarvisColors.electricAccent,
            trackColor = jarvisColors.glassBorder.copy(alpha = 0.35f),
        )
    }
}

@Composable
private fun ConnectedAppsCard(
    connectors: List<IntegrationConnector>,
    apiConfig: com.example.domain.model.ApiConfig,
    onOpenSettings: () -> Unit,
) {
    val jarvisColors = LocalJarvisColors.current
    val activeApis = listOf(apiConfig.isGeminiConfigured, apiConfig.isElevenLabsConfigured).count { it }

    GlassHudCard(
        title = stringResource(R.string.section_connected_apps),
        trailingHeader = {
            Text(
                text = "$activeApis LINKED",
                style = MaterialTheme.typography.labelSmall,
                color = if (activeApis > 0) jarvisColors.onlineGreen else jarvisColors.textSecondary,
            )
        },
        modifier = Modifier.testTag("connected_apps_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.ExtensionOff,
                    contentDescription = null,
                    tint = if (activeApis > 0) jarvisColors.onlineGreen else jarvisColors.orbitalAmber,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (activeApis > 0) {
                        "$activeApis AI/Voice API service(s) configured."
                    } else {
                        "No API keys or integrations configured yet."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = jarvisColors.textPrimary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Gemini AI (${apiConfig.geminiModel})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = jarvisColors.textSecondary,
                )
                Text(
                    text = if (apiConfig.isGeminiConfigured) "CONFIGURED" else "NOT SET",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (apiConfig.isGeminiConfigured) jarvisColors.onlineGreen else jarvisColors.orbitalAmber,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ElevenLabs Voice",
                    style = MaterialTheme.typography.bodyMedium,
                    color = jarvisColors.textSecondary,
                )
                Text(
                    text = if (apiConfig.isElevenLabsConfigured) "CONFIGURED" else "NOT SET",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (apiConfig.isElevenLabsConfigured) jarvisColors.onlineGreen else jarvisColors.orbitalAmber,
                )
            }

            connectors.filter { it.id != "cloud_ai" }.forEach { connector ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = connector.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = jarvisColors.textSecondary,
                    )
                    Text(
                        text = connector.status.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = jarvisColors.textSecondary.copy(alpha = 0.8f),
                    )
                }
            }

            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("connected_apps_configure_button"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, jarvisColors.glassBorder),
            ) {
                Text(
                    text = "Configure Gemini & ElevenLabs APIs",
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}
