package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.NovaTemplates
import com.example.model.GenerationStage
import com.example.model.NovaSection
import com.example.model.SampleTemplate
import com.example.model.SavedPrompt
import com.example.ui.components.NovaGlassCard
import com.example.ui.components.NovaSectionHeader
import com.example.ui.components.NovaStatusPill
import com.example.ui.theme.NovaEmerald
import com.example.viewmodel.StudioUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppBuilderScreen(
    ui: StudioUiState,
    savedPrompts: List<SavedPrompt>,
    recentPrompts: List<String>,
    onPromptChange: (String) -> Unit,
    onAnalyzeAndGenerate: () -> Unit,
    onCancelGeneration: () -> Unit,
    onClearPrompt: () -> Unit,
    onLoadSampleBrief: () -> Unit,
    onSavePrompt: () -> Unit,
    onSelectTemplate: (SampleTemplate, Boolean) -> Unit,
    onSendAssistantMessage: (String) -> Unit,
    onApplyChatProposal: (String) -> Unit,
    onNavigate: (NovaSection) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) }
    var assistantInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        NovaSectionHeader(
            title = "AI App Builder",
            subtitle = "Autonomous 8-stage generation & contextual AI engineering assistant",
            icon = Icons.Filled.AutoAwesome
        )

        TabRow(selectedTabIndex = activeTab) {
            Tab(
                selected = activeTab == 0,
                onClick = { activeTab = 0 },
                text = { Text("Build & Templates") }
            )
            Tab(
                selected = activeTab == 1,
                onClick = { activeTab = 1 },
                text = {
                    val count = ui.activeProject?.chatHistory?.size ?: 0
                    Text("AI Assistant ($count)")
                }
            )
        }

        if (activeTab == 0) {
            // Prompt Input Card
            NovaGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Application Specification",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    NovaStatusPill(text = ui.selectedModelId, color = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(10.dp))

                OutlinedTextField(
                    value = ui.promptDraft,
                    onValueChange = onPromptChange,
                    placeholder = { Text(stringResource(R.string.prompt_placeholder)) },
                    minLines = 5,
                    maxLines = 9,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_builder_prompt_input")
                )
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (ui.isGenerating) {
                        OutlinedButton(
                            onClick = onCancelGeneration,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("cancel_generation_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel Generation")
                        }
                    } else {
                        Button(
                            onClick = onAnalyzeAndGenerate,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("analyze_generate_button")
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.analyze_and_generate), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onLoadSampleBrief, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Load Sample Brief")
                    }
                    OutlinedButton(onClick = onSavePrompt, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Prompt")
                    }
                    OutlinedButton(onClick = onClearPrompt, modifier = Modifier.heightIn(min = 48.dp)) {
                        Icon(Icons.Filled.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear")
                    }
                }
            }

            // Genuine 8-Stage Generation Pipeline
            if (ui.isGenerating || ui.completedStages.isNotEmpty() || ui.stageDetail.isNotBlank()) {
                NovaGlassCard(
                    accentBorder = if (ui.isGenerating) MaterialTheme.colorScheme.primary else NovaEmerald.copy(alpha = 0.5f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Generation Workflow",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (ui.isGenerating) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    }
                    if (ui.isGenerating) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (ui.stageDetail.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = ui.stageDetail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    GenerationStage.entries.forEach { stage ->
                        val done = stage in ui.completedStages
                        val active = ui.isGenerating && ui.activeStage == stage
                        Row(
                            modifier = Modifier.padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = when {
                                    done -> NovaEmerald
                                    active -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "${stage.stepCode} — ${stage.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (done || active) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (!ui.isGenerating && ui.activeProject != null) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onNavigate(NovaSection.LIVE_PREVIEW) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Live Preview")
                            }
                            OutlinedButton(
                                onClick = { onNavigate(NovaSection.CODE_STUDIO) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Inspect Code")
                            }
                        }
                    }
                }
            }

            // Recent & Saved Prompts
            if (recentPrompts.isNotEmpty() || savedPrompts.isNotEmpty()) {
                NovaGlassCard {
                    Text(
                        text = "Recent & Saved Prompts",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        savedPrompts.forEach { sp ->
                            AssistChip(
                                onClick = { onPromptChange(sp.promptText) },
                                label = { Text(sp.title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                        recentPrompts.forEach { rp ->
                            AssistChip(
                                onClick = { onPromptChange(rp) },
                                label = { Text(rp.take(36), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }
            }

            // 12 Example Templates
            Text(
                text = "12 Instant Example Templates",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            NovaTemplates.allTemplates.chunked(2).forEach { rowTemplates ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowTemplates.forEach { tpl ->
                        Card(
                            modifier = Modifier.weight(1f),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = tpl.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = tpl.tagline,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { onPromptChange(tpl.prompt) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Use Prompt", style = MaterialTheme.typography.labelMedium)
                                    }
                                    Button(
                                        onClick = { onSelectTemplate(tpl, true) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Load", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                    if (rowTemplates.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        } else {
            // AI Conversation Assistant Tab
            NovaGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.SmartToy, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = ui.activeProject?.let { "Context: ${it.name} (${it.files.size} files)" }
                            ?: "No active project selected",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "Add a login page",
                        "Add dark mode toggle",
                        "Improve mobile responsiveness",
                        "Add a search feature",
                        "Explain this file"
                    ).forEach { suggestion ->
                        AssistChip(
                            onClick = { assistantInput = suggestion },
                            label = { Text(suggestion) }
                        )
                    }
                }
            }

            val history = ui.activeProject?.chatHistory.orEmpty()
            if (history.isEmpty()) {
                NovaGlassCard {
                    Text(
                        text = "Ask NOVA to modify, debug, or explain your active project. Proposed file edits appear inline with a one-tap Apply button.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                history.forEach { msg ->
                    val isUser = msg.role == "user"
                    NovaGlassCard(
                        accentBorder = if (isUser) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            NovaStatusPill(
                                text = if (isUser) "You" else "NOVA (${msg.intentType})",
                                color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = msg.timestampLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (!msg.proposedFilePath.isNullOrBlank() && !msg.proposedContent.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = { onApplyChatProposal(msg.id) },
                                enabled = !msg.applied,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(if (msg.applied) "Applied to ${msg.proposedFilePath}" else "Apply Change to ${msg.proposedFilePath}")
                            }
                        }
                    }
                }
            }

            NovaGlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = assistantInput,
                        onValueChange = { assistantInput = it },
                        placeholder = { Text("Ask NOVA to add features, fix bugs, or explain code...") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("assistant_chat_input"),
                        maxLines = 4
                    )
                    Button(
                        onClick = {
                            val text = assistantInput
                            assistantInput = ""
                            onSendAssistantMessage(text)
                        },
                        enabled = !ui.isAssistantThinking && assistantInput.isNotBlank(),
                        modifier = Modifier
                            .heightIn(min = 50.dp)
                            .testTag("assistant_send_button")
                    ) {
                        if (ui.isAssistantThinking) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Send, contentDescription = "Send")
                        }
                    }
                }
            }
        }
    }
}
