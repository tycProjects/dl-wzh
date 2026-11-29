package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AiProviderType
import com.example.domain.model.AiToolType
import com.example.domain.model.ApiConfig
import com.example.ui.components.AnimatedGradientBorderBox
import com.example.ui.components.AuroraAmbientBackground
import com.example.ui.components.MarkdownText
import com.example.ui.components.NeuralWaveformIndicator
import com.example.ui.components.OrbitalEnergySpinner
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.LocalIqEditColors
import com.example.ui.theme.PrimaryGreen
import com.example.ui.theme.PrimaryGreenGlow
import com.example.ui.theme.PureBlack
import com.example.ui.theme.VioletAccent

@Composable
fun ToolWorkspaceScreen(
    tool: AiToolType,
    outputText: String,
    isPlaceholder: Boolean,
    isGenerating: Boolean,
    errorMessage: String?,
    apiConfig: ApiConfig,
    onBack: () -> Unit,
    onRunTool: (selectedOption: String, input: String) -> Unit,
    onContinueInChat: (prompt: String, output: String, isPlaceholder: Boolean) -> Unit,
    onCopyFeedback: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)
    val extra = LocalIqEditColors.current
    val clipboard = LocalClipboardManager.current

    var selectedOption by remember(tool) { mutableStateOf(tool.defaultOption) }
    var inputText by remember(tool) { mutableStateOf("") }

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
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to AI Tools")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tool.title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = tool.subtitle,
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
                if (apiConfig.provider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = extra.warningBannerBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, extra.warningBannerText.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Info, contentDescription = null, tint = extra.warningBannerText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Preview Mode active. Configure your Google AI Studio (AIza...), Vertex Express (AQ.), or OpenAI key in API Settings for live tool results.",
                                style = MaterialTheme.typography.bodySmall.copy(color = extra.warningBannerText)
                            )
                        }
                    }
                }

                // Mode Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tool.options.forEach { option ->
                        val selected = selectedOption == option
                        FilterChip(
                            selected = selected,
                            onClick = { selectedOption = option },
                            label = { Text(option) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryGreen.copy(alpha = 0.2f),
                                selectedLabelColor = PrimaryGreen
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(tool.placeholderHint, color = extra.mutedText) },
                    minLines = 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryGreen,
                        unfocusedBorderColor = extra.subtleBorder,
                        focusedContainerColor = extra.cardElevated,
                        unfocusedContainerColor = extra.cardElevated
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tool_input_field")
                )

                Button(
                    onClick = { onRunTool(selectedOption, inputText) },
                    enabled = !isGenerating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("run_tool_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureBlack)
                ) {
                    if (isGenerating) {
                        OrbitalEnergySpinner(size = 24.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Generating...", fontWeight = FontWeight.Bold)
                    } else {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate with IQ Edit", fontWeight = FontWeight.Bold)
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onErrorContainer),
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }

                if (isGenerating && outputText.isBlank()) {
                    AnimatedGradientBorderBox(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        borderWidth = 1.5.dp,
                        containerColor = extra.assistantBubble
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NeuralWaveformIndicator()
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "IQ Edit is crafting your ${tool.title.lowercase()} output...",
                                style = MaterialTheme.typography.bodyMedium.copy(color = CyanGlow)
                            )
                        }
                    }
                }

                if (outputText.isNotBlank()) {
                    AnimatedGradientBorderBox(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        borderWidth = if (isGenerating) 1.7.dp else 1.2.dp,
                        containerColor = extra.assistantBubble,
                        colors = listOf(PrimaryGreen, CyanGlow, VioletAccent, PrimaryGreenGlow, PrimaryGreen)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isPlaceholder) "Output (Preview Mode)" else "IQ Edit Output",
                                    style = MaterialTheme.typography.titleSmall.copy(color = PrimaryGreen, fontWeight = FontWeight.Bold)
                                )
                                if (isGenerating) {
                                    NeuralWaveformIndicator()
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            MarkdownText(markdown = outputText, onCopiedCode = onCopyFeedback)
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(outputText))
                                        onCopyFeedback("Output copied to clipboard")
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy")
                                }
                                Button(
                                    onClick = { onContinueInChat(inputText, outputText, isPlaceholder) },
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureBlack)
                                ) {
                                    Icon(Icons.AutoMirrored.Outlined.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Open in Chat")
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
