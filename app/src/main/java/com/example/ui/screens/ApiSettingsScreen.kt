package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.AiProviderType
import com.example.domain.model.ApiConfig
import com.example.domain.model.ConnectionStatus
import com.example.ui.components.AnimatedGradientBorderBox
import com.example.ui.components.AuroraAmbientBackground
import com.example.ui.components.PulsingStatusOrb
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.LocalIqEditColors
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PureBlack
import com.example.ui.theme.WarningAmber

@Composable
fun ApiSettingsScreen(
    apiConfig: ApiConfig,
    connectionStatus: ConnectionStatus,
    showDrawerButton: Boolean,
    onOpenDrawer: () -> Unit,
    onSaveConfig: (AiProviderType, String, String, String, String?) -> Unit,
    onTestConnection: (AiProviderType, String, String, String) -> Unit,
    onRemoveKey: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val extra = LocalIqEditColors.current

    var initialized by remember { mutableStateOf(false) }
    var selectedProvider by remember { mutableStateOf(apiConfig.provider) }
    var baseUrl by remember { mutableStateOf(apiConfig.baseUrl) }
    var chatModel by remember { mutableStateOf(apiConfig.chatModel) }
    var imageModel by remember { mutableStateOf(apiConfig.imageModel) }
    var apiKeyInput by remember { mutableStateOf("") }
    var showApiKey by remember { mutableStateOf(false) }
    var showInstructions by remember { mutableStateOf(false) }

    LaunchedEffect(apiConfig) {
        if (!initialized) {
            selectedProvider = if (apiConfig.provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE && !apiConfig.hasApiKey) {
                AiProviderType.GOOGLE_GEMINI
            } else {
                apiConfig.provider
            }
            val isGoogle = selectedProvider == AiProviderType.GOOGLE_GEMINI ||
                selectedProvider == AiProviderType.VERTEX_EXPRESS
            baseUrl = if (isGoogle && apiConfig.baseUrl.isBlank()) {
                selectedProvider.defaultBaseUrl
            } else {
                apiConfig.baseUrl
            }
            chatModel = if (isGoogle &&
                (apiConfig.chatModel.isBlank() || apiConfig.chatModel == "preview-placeholder" || apiConfig.chatModel == "gemini-3.8-flash")
            ) {
                selectedProvider.defaultChatModel
            } else {
                apiConfig.chatModel
            }
            imageModel = if (isGoogle && apiConfig.imageModel.isBlank()) {
                selectedProvider.defaultImageModel
            } else {
                apiConfig.imageModel
            }
            initialized = true
        }
    }

    AuroraAmbientBackground(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showDrawerButton) {
                    IconButton(onClick = onOpenDrawer, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Menu, contentDescription = stringResource(R.string.cd_open_drawer))
                    }
                }
                Column(modifier = Modifier.padding(start = 4.dp)) {
                    Text(
                        text = "API Settings",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Supports Google AI Studio (AIza...), Vertex Express (AQ....) & OpenAI",
                        style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ConnectionStatusCard(
                    status = connectionStatus,
                    hasSavedKey = apiConfig.hasApiKey,
                    maskedKey = apiConfig.maskedKeyPreview
                )

                Text(
                    text = "AI Provider",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiProviderType.entries.forEach { provider ->
                        val isSelected = selectedProvider == provider
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedProvider = provider
                                    baseUrl = provider.defaultBaseUrl
                                    chatModel = provider.defaultChatModel
                                    imageModel = provider.defaultImageModel
                                }
                                .testTag("provider_${provider.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) PrimaryGreen.copy(alpha = 0.14f) else extra.cardElevated,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (isSelected) PrimaryGreen else extra.subtleBorder
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isSelected) {
                                    PulsingStatusOrb(color = PrimaryGreen, size = 8.dp)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .padding(4.dp)
                                            .clip(CircleShape)
                                            .background(extra.mutedText.copy(alpha = 0.4f))
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = provider.displayName,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                    Text(
                                        text = if (provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE)
                                            "Offline placeholder preview without an API key"
                                        else
                                            provider.defaultBaseUrl,
                                        style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                                    )
                                }
                            }
                        }
                    }
                }

                if (selectedProvider != AiProviderType.IQ_EDIT_CLOUD_FIREBASE) {
                    OutlinedTextField(
                        value = apiKeyInput,
                        onValueChange = { typed ->
                            apiKeyInput = typed
                            val trimmed = typed.trim()
                            if (AiProviderType.isVertexExpressKey(trimmed) && selectedProvider != AiProviderType.VERTEX_EXPRESS) {
                                selectedProvider = AiProviderType.VERTEX_EXPRESS
                                baseUrl = AiProviderType.VERTEX_EXPRESS.defaultBaseUrl
                                chatModel = AiProviderType.VERTEX_EXPRESS.defaultChatModel
                                imageModel = AiProviderType.VERTEX_EXPRESS.defaultImageModel
                            } else if (trimmed.startsWith("AIza") && selectedProvider != AiProviderType.GOOGLE_GEMINI) {
                                selectedProvider = AiProviderType.GOOGLE_GEMINI
                                baseUrl = AiProviderType.GOOGLE_GEMINI.defaultBaseUrl
                                chatModel = AiProviderType.GOOGLE_GEMINI.defaultChatModel
                                imageModel = AiProviderType.GOOGLE_GEMINI.defaultImageModel
                            }
                        },
                        label = {
                            Text(
                                when {
                                    apiConfig.hasApiKey -> "API Key (leave blank to keep saved)"
                                    selectedProvider == AiProviderType.VERTEX_EXPRESS -> "Vertex Express / Google Key (AQ....)"
                                    selectedProvider == AiProviderType.GOOGLE_GEMINI -> "Google AI Key (AIza... or AQ....)"
                                    else -> "API Key"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                when {
                                    apiConfig.hasApiKey -> apiConfig.maskedKeyPreview
                                    selectedProvider == AiProviderType.VERTEX_EXPRESS -> "AQ.Ab8..."
                                    selectedProvider == AiProviderType.GOOGLE_GEMINI -> "AIzaSy... or AQ.Ab8..."
                                    else -> "sk-..."
                                }
                            )
                        },
                        singleLine = true,
                        visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                        leadingIcon = {
                            Icon(Icons.Outlined.Key, contentDescription = null, tint = PrimaryGreen)
                        },
                        trailingIcon = {
                            IconButton(onClick = { showApiKey = !showApiKey }) {
                                Icon(
                                    imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (showApiKey) "Hide API Key" else "Show API Key"
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrimaryGreen,
                            unfocusedBorderColor = extra.subtleBorder,
                            focusedContainerColor = extra.cardElevated,
                            unfocusedContainerColor = extra.cardElevated
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("api_key_input")
                    )

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("API Base URL") },
                    placeholder = { Text(selectedProvider.defaultBaseUrl) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryGreen,
                        unfocusedBorderColor = extra.subtleBorder,
                        focusedContainerColor = extra.cardElevated,
                        unfocusedContainerColor = extra.cardElevated
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_base_url_input")
                )

                Text(
                    text = "Chat Model",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectedProvider.suggestedModels.forEach { suggestion ->
                        FilterChip(
                            selected = chatModel == suggestion,
                            onClick = { chatModel = suggestion },
                            label = { Text(suggestion) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryGreen.copy(alpha = 0.2f),
                                selectedLabelColor = PrimaryGreen
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = chatModel,
                    onValueChange = { chatModel = it },
                    label = { Text("Custom Chat Model ID") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryGreen,
                        unfocusedBorderColor = extra.subtleBorder,
                        focusedContainerColor = extra.cardElevated,
                        unfocusedContainerColor = extra.cardElevated
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = imageModel,
                    onValueChange = { imageModel = it },
                    label = { Text("Image Model (e.g. imagen-3.0-generate-002 or dall-e-3)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryGreen,
                        unfocusedBorderColor = extra.subtleBorder,
                        focusedContainerColor = extra.cardElevated,
                        unfocusedContainerColor = extra.cardElevated
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        onSaveConfig(
                            selectedProvider,
                            baseUrl,
                            chatModel,
                            imageModel,
                            apiKeyInput.takeIf { it.isNotBlank() }
                        )
                        apiKeyInput = ""
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("save_api_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureBlack)
                ) {
                    Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save & Connect", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = {
                        onTestConnection(selectedProvider, baseUrl, chatModel, apiKeyInput)
                    },
                    enabled = connectionStatus !is ConnectionStatus.Testing,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("test_connection_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (connectionStatus is ConnectionStatus.Testing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Test")
                }
            }

            if (apiConfig.hasApiKey) {
                OutlinedButton(
                    onClick = onRemoveKey,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .testTag("remove_api_key_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorRed)
                ) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Remove Saved API Key")
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showInstructions = !showInstructions },
                shape = RoundedCornerShape(16.dp),
                color = extra.cardElevated,
                border = androidx.compose.foundation.BorderStroke(1.dp, extra.subtleBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Security, contentDescription = null, tint = PrimaryGreen, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "API Configuration & Security Guide",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (showInstructions) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null
                        )
                    }
                    AnimatedVisibility(visible = showInstructions) {
                        Column(
                            modifier = Modifier.padding(top = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "1. Google Keys (AIza... & AQ....): Paste your Google AI Studio (AIza...) or Vertex AI Express Mode (AQ....) key and tap 'Save & Connect'. Both endpoints and gemini-2.5-flash models are supported automatically.",
                                style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                            )
                            Text(
                                text = "2. OpenAI-Compatible: Supports OpenAI, OpenRouter, Groq, or any custom /v1 endpoint.",
                                style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                            )
                            Text(
                                text = "3. Hardware-Backed Encryption: Your API key is encrypted inside the Android Keystore on-device—never stored in plaintext or source code.",
                                style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
        }
    }
}

@Composable
private fun ConnectionStatusCard(
    status: ConnectionStatus,
    hasSavedKey: Boolean,
    maskedKey: String
) {
    val extra = LocalIqEditColors.current
    val (title, detail, accent) = when (status) {
        ConnectionStatus.RequiresFirebase -> Triple(
            "Preview Mode",
            "Select Google Vertex Express (AQ. Key) or Google AI Studio below, paste your key, and tap Save & Connect.",
            WarningAmber
        )
        ConnectionStatus.NotConfigured -> Triple(
            "Not Connected",
            "Enter your API key and tap Save & Connect.",
            extra.mutedText
        )
        ConnectionStatus.Testing -> Triple(
            "Testing Connection...",
            "Verifying endpoint and credentials...",
            CyanGlow
        )
        is ConnectionStatus.Connected -> Triple(
            "Connected",
            status.detail + if (hasSavedKey) " • Key: $maskedKey" else "",
            PrimaryGreen
        )
        is ConnectionStatus.Error -> Triple(
            "Connection Failed",
            status.message,
            ErrorRed
        )
    }

    AnimatedGradientBorderBox(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        borderWidth = 1.4.dp,
        containerColor = extra.cardElevated,
        colors = if (status is ConnectionStatus.Connected) {
            listOf(PrimaryGreen, CyanGlow, PrimaryGreen)
        } else if (status is ConnectionStatus.Error) {
            listOf(ErrorRed, WarningAmber, ErrorRed)
        } else {
            listOf(accent.copy(alpha = 0.7f), CyanGlow.copy(alpha = 0.5f), accent.copy(alpha = 0.7f))
        }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (status) {
                is ConnectionStatus.Connected -> PulsingStatusOrb(color = PrimaryGreen, size = 10.dp)
                is ConnectionStatus.Error -> Icon(Icons.Outlined.ErrorOutline, null, tint = accent)
                ConnectionStatus.Testing -> CircularProgressIndicator(modifier = Modifier.size(20.dp), color = accent, strokeWidth = 2.dp)
                else -> Icon(Icons.Outlined.Key, null, tint = accent)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(color = accent, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall.copy(color = extra.mutedText)
                )
            }
        }
    }
}
