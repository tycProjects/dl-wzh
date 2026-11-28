package com.example.ui.screens.chat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.domain.model.ChatMessage
import com.example.domain.model.ChatSender
import com.example.ui.components.GlassHudCard
import com.example.ui.theme.LocalJarvisColors

@Composable
fun ChatScreen(
    uiState: ChatUiState,
    onInputChange: (String) -> Unit,
    onSendMessage: () -> Unit,
    onQuickPrompt: (String) -> Unit,
    onSpeakMessage: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onOpenApiSettings: () -> Unit,
    onClearChat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val jarvisColors = LocalJarvisColors.current
    val quickPrompts = listOf(
        "Brief me on system status",
        "Summarize my active tasks",
        "Explain your current capabilities",
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("chat_screen"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassHudCard(
            title = "AI COMMAND TERMINAL",
            trailingHeader = {
                Text(
                    text = uiState.aiStatus.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = jarvisColors.electricAccent,
                )
                IconButton(
                    onClick = onClearChat,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("chat_clear_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteSweep,
                        contentDescription = "Clear terminal",
                        tint = jarvisColors.textSecondary,
                    )
                }
            },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Terminal,
                        contentDescription = null,
                        tint = jarvisColors.electricAccent,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = buildString {
                            append("Gemini: ")
                            append(
                                if (uiState.apiConfig.isGeminiConfigured) {
                                    uiState.apiConfig.geminiModel
                                } else {
                                    "Not Set"
                                },
                            )
                            append(" • ElevenLabs: ")
                            append(if (uiState.apiConfig.isElevenLabsConfigured) "Ready" else "Not Set")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = jarvisColors.textSecondary,
                    )
                }

                if (!uiState.apiConfig.isGeminiConfigured || !uiState.apiConfig.isElevenLabsConfigured) {
                    OutlinedButton(
                        onClick = onOpenApiSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("chat_configure_apis_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, jarvisColors.electricAccent),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Configure Gemini & ElevenLabs APIs",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }

                if (uiState.isGenerating) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        color = jarvisColors.electricAccent,
                        trackColor = jarvisColors.glassBorder.copy(alpha = 0.3f),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(items = uiState.messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    canSpeak = uiState.apiConfig.isElevenLabsConfigured &&
                        msg.sender == ChatSender.JARVIS,
                    isSpeaking = uiState.isSpeaking,
                    onSpeak = { onSpeakMessage(msg.text) },
                    onStopSpeaking = onStopSpeaking,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            quickPrompts.forEach { prompt ->
                SuggestionChip(
                    onClick = { onQuickPrompt(prompt) },
                    label = {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    colors = SuggestionChipDefaults.suggestionChipColors(
                        containerColor = jarvisColors.glassSurface,
                        labelColor = jarvisColors.electricAccent,
                    ),
                    border = BorderStroke(1.dp, jarvisColors.glassBorder),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = uiState.inputText,
                onValueChange = onInputChange,
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_field"),
                placeholder = { Text("Enter command for J.A.R.V.I.S...") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = jarvisColors.electricAccent,
                    unfocusedBorderColor = jarvisColors.glassBorder,
                ),
            )
            Button(
                onClick = onSendMessage,
                enabled = uiState.inputText.isNotBlank() && !uiState.isGenerating,
                modifier = Modifier
                    .heightIn(min = 52.dp)
                    .testTag("chat_send_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = jarvisColors.electricAccent,
                    contentColor = jarvisColors.backgroundStart,
                ),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send command",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Send", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessage,
    canSpeak: Boolean,
    isSpeaking: Boolean,
    onSpeak: () -> Unit,
    onStopSpeaking: () -> Unit,
) {
    val jarvisColors = LocalJarvisColors.current
    val isUser = message.sender == ChatSender.USER
    val isJarvis = message.sender == ChatSender.JARVIS

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 520.dp),
            shape = RoundedCornerShape(16.dp),
            color = when {
                message.isError -> jarvisColors.emergencyContainer
                isUser -> jarvisColors.electricAccent.copy(alpha = 0.16f)
                else -> jarvisColors.glassSurfaceElevated
            },
            border = BorderStroke(
                1.dp,
                when {
                    message.isError -> jarvisColors.emergencyRed.copy(alpha = 0.7f)
                    isUser -> jarvisColors.electricAccent.copy(alpha = 0.65f)
                    isJarvis -> jarvisColors.onlineGreen.copy(alpha = 0.55f)
                    else -> jarvisColors.glassBorder
                },
            ),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when (message.sender) {
                                ChatSender.USER -> "COMMANDER"
                                ChatSender.JARVIS -> "J.A.R.V.I.S."
                                ChatSender.SYSTEM -> "SYSTEM"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                message.isError -> jarvisColors.emergencyRed
                                isUser -> jarvisColors.electricAccent
                                isJarvis -> jarvisColors.onlineGreen
                                else -> jarvisColors.orbitalAmber
                            },
                        )
                        Text(
                            text = message.timestampLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = jarvisColors.textSecondary,
                        )
                    }

                    if (canSpeak) {
                        IconButton(
                            onClick = { if (isSpeaking) onStopSpeaking() else onSpeak() },
                            modifier = Modifier.minimumInteractiveComponentSize(),
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isSpeaking) "Stop speech" else "Speak with ElevenLabs",
                                tint = jarvisColors.electricAccent,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = jarvisColors.textPrimary,
                )
            }
        }
    }
}
