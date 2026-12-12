package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.AiProviderMode
import com.example.model.ConnectionHealth
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaSectionHeader
import com.example.ui.components.NovaStatusPill
import com.example.ui.components.copyToClipboard
import com.example.ui.theme.NovaAmber
import com.example.ui.theme.NovaEmerald
import com.example.ui.theme.NovaRose
import com.example.viewmodel.StudioUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ApiManagerScreen(
    ui: StudioUiState,
    onSelectProvider: (AiProviderMode) -> Unit,
    onCustomKeyChange: (String) -> Unit,
    onRemoveKey: () -> Unit,
    onTestConnection: () -> Unit,
    onRefreshModels: () -> Unit,
    onSelectModel: (String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var showKey by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "API Manager",
            subtitle = "Configure AI provider, connection health & secret boundaries",
            icon = Icons.Filled.Api
        )

        NovaGlassCard(
            accentBorder = when (ui.connectionHealth) {
                ConnectionHealth.CONNECTED, ConnectionHealth.READY -> NovaEmerald.copy(alpha = 0.5f)
                ConnectionHealth.CHECKING -> NovaAmber.copy(alpha = 0.5f)
                ConnectionHealth.ERROR -> NovaRose.copy(alpha = 0.6f)
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Connection Status", style = MaterialTheme.typography.titleMedium)
                NovaStatusPill(
                    text = ui.connectionHealth.label,
                    color = when (ui.connectionHealth) {
                        ConnectionHealth.CONNECTED, ConnectionHealth.READY -> NovaEmerald
                        ConnectionHealth.CHECKING -> NovaAmber
                        ConnectionHealth.ERROR -> NovaRose
                    }
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = ui.connectionStatusDetail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onTestConnection,
                    enabled = ui.connectionHealth != ConnectionHealth.CHECKING,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("test_connection_button")
                ) {
                    if (ui.connectionHealth == ConnectionHealth.CHECKING) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Test Connection")
                }
                OutlinedButton(
                    onClick = onRefreshModels,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("refresh_models_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh Available Models")
                }
            }
        }

        NovaGlassCard {
            Text("AI Provider", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            AiProviderMode.entries.forEach { mode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = ui.providerMode == mode,
                        onClick = { onSelectProvider(mode) }
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(mode.label, style = MaterialTheme.typography.titleSmall)
                        Text(mode.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (ui.providerMode == AiProviderMode.CUSTOM_GEMINI_KEY) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = ui.customApiKey,
                    onValueChange = onCustomKeyChange,
                    label = { Text("Gemini API Key (Local-Only Session Memory)") },
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (showKey) "Hide API Key" else "Show API Key"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("custom_api_key_input")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onMessage("API key applied to active session memory.")
                            onTestConnection()
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Save & Verify")
                    }
                    OutlinedButton(
                        onClick = onRemoveKey,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Remove Key")
                    }
                }
            }
        }

        NovaGlassCard {
            Text("Active Model (${ui.selectedModelId})", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            ui.availableModels.forEach { m ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = ui.selectedModelId == m.id,
                        onClick = { onSelectModel(m.id) }
                    )
                    Column {
                        Text(m.displayName, style = MaterialTheme.typography.titleSmall)
                        Text(m.id, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        if (ui.lastApiError != null) {
            val err = ui.lastApiError
            NovaGlassCard(accentBorder = NovaRose) {
                Text("Latest API Error: ${err.title}", style = MaterialTheme.typography.titleSmall, color = NovaRose)
                Spacer(Modifier.height(4.dp))
                Text(err.explanation, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { copyToClipboard(context, "API Error", err.formatFullReport(), onMessage) },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Copy Full Error Report")
                }
            }
        }

        NovaGlassCard(accentBorder = MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Secret & Security Architecture", style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Managed Firebase AI Logic requires zero client API keys and authenticates via Firebase App Check. Custom local-only keys are kept strictly in RAM, never saved to exported ZIPs, and never written to project files. Production web apps must proxy external API calls through a server backend.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ModelManagerScreen(
    ui: StudioUiState,
    onSelectModel: (String) -> Unit,
    onManualModelChange: (String) -> Unit,
    onRefreshModels: () -> Unit,
    onTestModel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        NovaSectionHeader(
            title = "Model Manager",
            subtitle = "Verified Gemini models, compatibility checks & manual override",
            icon = Icons.Filled.Memory,
            trailing = {
                OutlinedButton(onClick = onRefreshModels, modifier = Modifier.heightIn(min = 48.dp)) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh Models", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh")
                }
            }
        )

        NovaGlassCard(accentBorder = NovaAmber.copy(alpha = 0.5f)) {
            Text(
                text = "Model Compatibility Policy",
                style = MaterialTheme.typography.titleSmall,
                color = NovaAmber
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Legacy models such as models/gemini-2.5-pro and gemini-1.5-* are retired and blocked automatically so generation never silently fails on deprecated endpoints. Active default: gemini-4-hydrogen with automatic failover to gemini-3.5-flash-lite.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        ui.availableModels.forEach { model ->
            val selected = ui.selectedModelId == model.id
            NovaGlassCard(
                accentBorder = if (selected) MaterialTheme.colorScheme.primary else null
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(model.displayName, style = MaterialTheme.typography.titleMedium)
                        Text(model.id, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (selected) {
                        NovaStatusPill(text = "Active", color = NovaEmerald)
                    } else {
                        Button(
                            onClick = { onSelectModel(model.id) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Select")
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(model.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Streaming: ${if (model.supportsStreaming) "Yes" else "No"} • JSON Schema: ${if (model.supportsStructuredJson) "Yes" else "No"} • Thinking: ${model.recommendedThinking} • Source: ${model.verifiedSource}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        NovaGlassCard {
            Text("Manual Model Validation", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = ui.manualModelInput,
                onValueChange = onManualModelChange,
                label = { Text("Enter model ID (e.g. gemini-3.8-flash)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (ui.manualModelInput.isNotBlank()) {
                            onSelectModel(ui.manualModelInput)
                            onTestModel()
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Apply & Validate")
                }
            }
        }
    }
}
