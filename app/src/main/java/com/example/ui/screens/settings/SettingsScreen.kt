package com.example.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.model.ApiConfig
import com.example.domain.model.ApiConnectionTestResult
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.LocalJarvisColors

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onGeminiKeyChange: (String) -> Unit,
    onGeminiModelChange: (String) -> Unit,
    onSaveGeminiConfig: () -> Unit,
    onTestGeminiConnection: () -> Unit,
    onClearGeminiConfig: () -> Unit,
    onElevenLabsKeyChange: (String) -> Unit,
    onElevenLabsVoiceIdChange: (String) -> Unit,
    onSaveElevenLabsConfig: () -> Unit,
    onTestElevenLabsConnection: () -> Unit,
    onTestElevenLabsSpeak: () -> Unit,
    onClearElevenLabsConfig: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleVoiceFeedback: (Boolean) -> Unit,
    onToggleHudAnimations: (Boolean) -> Unit,
    onToggleConfirmBeforeActions: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val jarvisColors = LocalJarvisColors.current
    var showGeminiKey by remember { mutableStateOf(false) }
    var showElevenLabsKey by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "gemini_api_config") {
            GlassHudCard(
                title = "GEMINI AI API CONFIGURATION",
                trailingHeader = {
                    ApiStatusPill(configured = uiState.apiConfig.isGeminiConfigured)
                },
                modifier = Modifier.testTag("gemini_api_config_card"),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your Google Gemini API key to enable live AI reasoning in Chat and Voice Commands. Stored encrypted on-device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = jarvisColors.textSecondary,
                    )

                    OutlinedTextField(
                        value = uiState.geminiKeyDraft,
                        onValueChange = onGeminiKeyChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gemini_api_key_input"),
                        label = { Text("Gemini API Key") },
                        placeholder = { Text("AIza...") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = null,
                                tint = jarvisColors.electricAccent,
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showGeminiKey = !showGeminiKey },
                                modifier = Modifier.testTag("toggle_gemini_key_visibility"),
                            ) {
                                Icon(
                                    imageVector = if (showGeminiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showGeminiKey) "Hide Gemini key" else "Show Gemini key",
                                    tint = jarvisColors.textSecondary,
                                )
                            }
                        },
                        visualTransformation = if (showGeminiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = jarvisColors.electricAccent,
                            unfocusedBorderColor = jarvisColors.glassBorder,
                        ),
                    )

                    Text(
                        text = "Model",
                        style = MaterialTheme.typography.labelMedium,
                        color = jarvisColors.textSecondary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ApiConfig.GEMINI_MODEL_OPTIONS.forEach { modelOption ->
                            FilterChip(
                                selected = uiState.geminiModelDraft == modelOption,
                                onClick = { onGeminiModelChange(modelOption) },
                                label = { Text(modelOption, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = jarvisColors.electricAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = jarvisColors.electricAccent,
                                ),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onSaveGeminiConfig,
                            enabled = uiState.geminiKeyDraft.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_gemini_key_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = jarvisColors.electricAccent,
                                contentColor = jarvisColors.backgroundStart,
                            ),
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = onTestGeminiConnection,
                            enabled = uiState.geminiKeyDraft.isNotBlank() &&
                                uiState.geminiTestResult !is ApiConnectionTestResult.Testing,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("test_gemini_key_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, jarvisColors.electricAccent),
                        ) {
                            Icon(Icons.Filled.WifiTethering, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = onClearGeminiConfig,
                            enabled = uiState.apiConfig.isGeminiConfigured || uiState.geminiKeyDraft.isNotBlank(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clear_gemini_key_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, jarvisColors.emergencyRed.copy(alpha = 0.65f)),
                        ) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Clear Gemini key",
                                tint = jarvisColors.emergencyRed,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    ConnectionTestBanner(result = uiState.geminiTestResult)
                }
            }
        }

        item(key = "elevenlabs_api_config") {
            GlassHudCard(
                title = "ELEVENLABS VOICE API CONFIGURATION",
                trailingHeader = {
                    ApiStatusPill(configured = uiState.apiConfig.isElevenLabsConfigured)
                },
                modifier = Modifier.testTag("elevenlabs_api_config_card"),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Enter your ElevenLabs API key and Voice ID for neural voice synthesis. Stored encrypted on-device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = jarvisColors.textSecondary,
                    )

                    OutlinedTextField(
                        value = uiState.elevenLabsKeyDraft,
                        onValueChange = onElevenLabsKeyChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("elevenlabs_api_key_input"),
                        label = { Text("ElevenLabs API Key") },
                        placeholder = { Text("sk_...") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.RecordVoiceOver,
                                contentDescription = null,
                                tint = jarvisColors.electricAccent,
                            )
                        },
                        trailingIcon = {
                            IconButton(
                                onClick = { showElevenLabsKey = !showElevenLabsKey },
                                modifier = Modifier.testTag("toggle_elevenlabs_key_visibility"),
                            ) {
                                Icon(
                                    imageVector = if (showElevenLabsKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showElevenLabsKey) "Hide ElevenLabs key" else "Show ElevenLabs key",
                                    tint = jarvisColors.textSecondary,
                                )
                            }
                        },
                        visualTransformation = if (showElevenLabsKey) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = jarvisColors.electricAccent,
                            unfocusedBorderColor = jarvisColors.glassBorder,
                        ),
                    )

                    OutlinedTextField(
                        value = uiState.elevenLabsVoiceIdDraft,
                        onValueChange = onElevenLabsVoiceIdChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("elevenlabs_voice_id_input"),
                        label = { Text("Voice ID") },
                        placeholder = { Text(ApiConfig.DEFAULT_ELEVENLABS_VOICE_ID) },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = jarvisColors.electricAccent,
                            unfocusedBorderColor = jarvisColors.glassBorder,
                        ),
                    )

                    Text(
                        text = "Preset / Account Voices",
                        style = MaterialTheme.typography.labelMedium,
                        color = jarvisColors.textSecondary,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        uiState.availableElevenLabsVoices.take(12).forEach { voice ->
                            FilterChip(
                                selected = uiState.elevenLabsVoiceIdDraft == voice.id,
                                onClick = { onElevenLabsVoiceIdChange(voice.id) },
                                label = { Text(voice.name, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = jarvisColors.electricAccent.copy(alpha = 0.2f),
                                    selectedLabelColor = jarvisColors.electricAccent,
                                ),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onSaveElevenLabsConfig,
                            enabled = uiState.elevenLabsKeyDraft.isNotBlank(),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_elevenlabs_key_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = jarvisColors.electricAccent,
                                contentColor = jarvisColors.backgroundStart,
                            ),
                        ) {
                            Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = onTestElevenLabsConnection,
                            enabled = uiState.elevenLabsKeyDraft.isNotBlank() &&
                                uiState.elevenLabsTestResult !is ApiConnectionTestResult.Testing,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("test_elevenlabs_key_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, jarvisColors.electricAccent),
                        ) {
                            Text("Verify", style = MaterialTheme.typography.labelMedium)
                        }

                        OutlinedButton(
                            onClick = onTestElevenLabsSpeak,
                            enabled = uiState.elevenLabsKeyDraft.isNotBlank() &&
                                uiState.elevenLabsTestResult !is ApiConnectionTestResult.Testing,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("test_elevenlabs_speak_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, jarvisColors.onlineGreen),
                        ) {
                            Text("Speak", style = MaterialTheme.typography.labelMedium, color = jarvisColors.onlineGreen)
                        }

                        OutlinedButton(
                            onClick = onClearElevenLabsConfig,
                            enabled = uiState.apiConfig.isElevenLabsConfigured || uiState.elevenLabsKeyDraft.isNotBlank(),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("clear_elevenlabs_key_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, jarvisColors.emergencyRed.copy(alpha = 0.65f)),
                        ) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Clear ElevenLabs key",
                                tint = jarvisColors.emergencyRed,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    ConnectionTestBanner(result = uiState.elevenLabsTestResult)
                }
            }
        }

        item(key = "hud_preferences") {
            GlassHudCard(title = "HUD & SYSTEM PREFERENCES") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingSwitchRow(
                        title = "Dark Command Center HUD",
                        subtitle = "Deep navy obsidian theme with electric cyan accents",
                        checked = uiState.settings.darkThemeEnabled,
                        onCheckedChange = onToggleDarkTheme,
                        testTag = "setting_dark_theme_switch",
                    )
                    SettingSwitchRow(
                        title = "HUD Orb Animations",
                        subtitle = "Animated rotating core rings and pulse glow",
                        checked = uiState.settings.hudAnimationsEnabled,
                        onCheckedChange = onToggleHudAnimations,
                        testTag = "setting_animations_switch",
                    )
                    SettingSwitchRow(
                        title = "Auto-Speak AI Replies",
                        subtitle = "Speak Gemini replies automatically via ElevenLabs when configured",
                        checked = uiState.settings.voiceFeedbackEnabled,
                        onCheckedChange = onToggleVoiceFeedback,
                        testTag = "setting_voice_switch",
                    )
                    SettingSwitchRow(
                        title = "Confirm Critical Actions",
                        subtitle = "Require explicit confirmation before device automation",
                        checked = uiState.settings.confirmBeforeActions,
                        onCheckedChange = onToggleConfirmBeforeActions,
                        testTag = "setting_confirm_switch",
                    )
                }
            }
        }

        item(key = "integration_readiness") {
            GlassHudCard(
                title = "INTEGRATION CONNECTORS",
                trailingHeader = {
                    val linkedCount = listOf(
                        uiState.apiConfig.isGeminiConfigured,
                        uiState.apiConfig.isElevenLabsConfigured,
                    ).count { it }
                    Text(
                        text = "$linkedCount ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (linkedCount > 0) jarvisColors.onlineGreen else jarvisColors.orbitalAmber,
                    )
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ConnectorStatusRow(
                        name = "Gemini AI",
                        detail = "Model: ${uiState.apiConfig.geminiModel}",
                        statusText = if (uiState.apiConfig.isGeminiConfigured) "CONFIGURED" else "NOT SET",
                        isActive = uiState.apiConfig.isGeminiConfigured,
                    )
                    ConnectorStatusRow(
                        name = "ElevenLabs Voice",
                        detail = "Voice ID: ${uiState.apiConfig.elevenLabsVoiceId}",
                        statusText = if (uiState.apiConfig.isElevenLabsConfigured) "CONFIGURED" else "NOT SET",
                        isActive = uiState.apiConfig.isElevenLabsConfigured,
                    )
                    uiState.connectors
                        .filter { it.id != "cloud_ai" }
                        .forEach { connector ->
                            ConnectorStatusRow(
                                name = connector.name,
                                detail = connector.capability,
                                statusText = connector.status.label,
                                isActive = false,
                            )
                        }
                }
            }
        }

        item(key = "device_diagnostics") {
            GlassHudCard(title = "DEVICE DIAGNOSTICS") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DiagnosticRow("Device Model", uiState.telemetry.deviceModel.ifEmpty { "Unknown" })
                    DiagnosticRow("Operating System", uiState.telemetry.androidVersion.ifEmpty { "Android" })
                    DiagnosticRow(
                        "Network",
                        if (uiState.telemetry.network.isOnline) {
                            "Online (${uiState.telemetry.network.transport.label})"
                        } else {
                            "Offline"
                        },
                    )
                    DiagnosticRow("System Uptime", uiState.telemetry.uptimeFormatted)
                }
            }
        }

        item(key = "settings_bottom_spacer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ApiStatusPill(configured: Boolean) {
    val jarvisColors = LocalJarvisColors.current
    val color = if (configured) jarvisColors.onlineGreen else jarvisColors.orbitalAmber
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f)),
    ) {
        Text(
            text = if (configured) "CONFIGURED" else "NOT SET",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
private fun ConnectionTestBanner(result: ApiConnectionTestResult) {
    val jarvisColors = LocalJarvisColors.current
    when (result) {
        ApiConnectionTestResult.Idle -> Unit
        ApiConnectionTestResult.Testing -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = jarvisColors.electricAccent,
                )
                Text(
                    text = "Verifying API connection...",
                    style = MaterialTheme.typography.bodySmall,
                    color = jarvisColors.electricAccent,
                )
            }
        }
        is ApiConnectionTestResult.Success -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = jarvisColors.onlineGreen,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = jarvisColors.onlineGreen,
                )
            }
        }
        is ApiConnectionTestResult.Error -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = jarvisColors.emergencyRed,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = result.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = jarvisColors.emergencyRed,
                )
            }
        }
    }
}

@Composable
private fun ConnectorStatusRow(
    name: String,
    detail: String,
    statusText: String,
    isActive: Boolean,
) {
    val jarvisColors = LocalJarvisColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.titleMedium,
                color = jarvisColors.textPrimary,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = jarvisColors.textSecondary,
            )
        }
        Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            color = if (isActive) jarvisColors.onlineGreen else jarvisColors.textSecondary,
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    val jarvisColors = LocalJarvisColors.current

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = jarvisColors.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = jarvisColors.textSecondary,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = jarvisColors.backgroundStart,
                checkedTrackColor = jarvisColors.electricAccent,
                uncheckedBorderColor = jarvisColors.glassBorder,
            ),
        )
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    val jarvisColors = LocalJarvisColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = jarvisColors.textSecondary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = jarvisColors.textPrimary,
        )
    }
}
