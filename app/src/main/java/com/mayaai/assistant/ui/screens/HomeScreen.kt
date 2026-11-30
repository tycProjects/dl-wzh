package com.mayaai.assistant.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mayaai.assistant.R
import com.mayaai.assistant.commands.PendingAction
import com.mayaai.assistant.ui.components.AiCore
import com.mayaai.assistant.ui.components.GlassCard
import com.mayaai.assistant.ui.components.NeonIconButton
import com.mayaai.assistant.ui.components.StatusMessage
import com.mayaai.assistant.ui.components.Waveform
import com.mayaai.assistant.ui.components.mayaFieldColors
import com.mayaai.assistant.ui.navigation.Routes
import com.mayaai.assistant.ui.theme.MayaBackground
import com.mayaai.assistant.ui.theme.MayaColors
import com.mayaai.assistant.voice.ChatMessage
import com.mayaai.assistant.voice.VoiceState
import com.mayaai.assistant.voice.VoiceViewModel

private fun VoiceState.label(paused: Boolean): String = when {
    paused -> "PAUSED"
    this == VoiceState.IDLE -> "IDLE – tap the mic to talk"
    this == VoiceState.LISTENING -> "LISTENING…"
    this == VoiceState.PROCESSING -> "PROCESSING"
    this == VoiceState.THINKING -> "THINKING (Gemini)"
    this == VoiceState.SPEAKING -> "SPEAKING"
    else -> "ERROR"
}

@Composable
fun HomeScreen(onNavigate: (String) -> Unit, vm: VoiceViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var typed by remember { mutableStateOf("") }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.start() else vm.onMicDenied()
    }
    val contactsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.onPermissionResult(granted)
    }
    // The engine asks the UI to request a runtime permission (contacts) when a command needs it.
    LaunchedEffect(ui.permissionRequest) {
        ui.permissionRequest?.let { contactsLauncher.launch(it) }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(ui.messages.size) {
        if (ui.messages.isNotEmpty()) listState.animateScrollToItem(ui.messages.lastIndex)
    }

    Box(Modifier.fillMaxSize().background(MayaBackground)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp)) {
            // ---- header: logo, history, settings ----
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.maya_avatar),
                    contentDescription = "MAYA AI logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(CircleShape)
                )
                Spacer(Modifier.size(10.dp))
                Text("MAYA AI", style = MaterialTheme.typography.headlineSmall, color = MayaColors.Cyan)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { onNavigate(Routes.HISTORY) }) {
                    Icon(Icons.Filled.History, "Conversation history", tint = MayaColors.Cyan)
                }
                IconButton(onClick = { onNavigate(Routes.SETTINGS) }) {
                    Icon(Icons.Filled.Settings, "Settings", tint = MayaColors.Cyan)
                }
            }

            // ---- AI core + status ----
            Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) {
                AiCore(state = ui.state, level = ui.level, modifier = Modifier.size(200.dp))
            }
            Text(
                ui.state.label(ui.paused),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                color = MayaColors.TextPrimary
            )
            Waveform(state = ui.state, level = ui.level, modifier = Modifier.fillMaxWidth().height(36.dp).padding(vertical = 4.dp))
            if (ui.partialText.isNotBlank()) {
                Text(
                    ui.partialText, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium, color = MayaColors.TextSecondary
                )
            }
            ui.error?.let { err ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        StatusMessage(err.uiMessage, isError = true)
                    }
                    OutlinedButton(onClick = vm::dismissError) { Text("OK") }
                }
            }
            ui.notice?.let { n ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { StatusMessage(n, isError = false) }
                    OutlinedButton(onClick = vm::dismissNotice) { Text("OK") }
                }
            }

            // ---- pending confirmation (call / WhatsApp / duplicate contacts) ----
            ui.pending?.let { PendingCard(it, vm) }

            // ---- conversation ----
            GlassCard(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp)) {
                if (ui.messages.isEmpty()) {
                    Text(
                        "Start a voice conversation or type below.\nTry: \"YouTube kholo\", \"Mummy ko call karo\".",
                        color = MayaColors.TextSecondary, style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(state = listState, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ui.messages, key = { it.id }) { MessageBubble(it) }
                    }
                }
            }

            // ---- text input ----
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Message MAYA AI") },
                    singleLine = true,
                    colors = mayaFieldColors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (typed.isNotBlank()) { vm.submitText(typed); typed = "" }
                    })
                )
                IconButton(
                    onClick = { if (typed.isNotBlank()) { vm.submitText(typed); typed = "" } },
                    enabled = typed.isNotBlank()
                ) { Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = MayaColors.Cyan) }
            }

            // ---- voice controls ----
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NeonIconButton(
                    icon = if (ui.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    contentDescription = if (ui.paused) "Resume" else "Pause",
                    onClick = { if (ui.paused) vm.resume() else vm.pause() },
                    enabled = ui.conversationActive
                )
                if (ui.conversationActive) {
                    NeonIconButton(
                        Icons.Filled.Stop, "Stop voice conversation", vm::stop,
                        size = 76.dp, accent = MayaColors.Danger, filled = true
                    )
                } else {
                    NeonIconButton(
                        Icons.Filled.Mic, "Start voice conversation",
                        onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        size = 76.dp, filled = true
                    )
                }
                NeonIconButton(
                    icon = Icons.Filled.Stop,
                    contentDescription = "Stop speaking",
                    onClick = vm::stopSpeaking,
                    enabled = ui.state == VoiceState.SPEAKING,
                    accent = MayaColors.Purple
                )
            }

            // ---- navigation chips ----
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NavChip("Memory", Icons.Filled.Memory, Modifier.weight(1f)) { onNavigate(Routes.MEMORY) }
                NavChip("Photo", Icons.Filled.Photo, Modifier.weight(1f)) { onNavigate(Routes.PHOTO) }
                NavChip("Camera", Icons.Filled.CameraAlt, Modifier.weight(1f)) { onNavigate(Routes.CAMERA) }
            }
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                NavChip("Permissions", Icons.Filled.Security, Modifier.weight(1f)) { onNavigate(Routes.PERMISSIONS) }
                NavChip("About", Icons.Filled.Info, Modifier.weight(1f)) { onNavigate(Routes.ABOUT) }
            }
        }
    }
}

@Composable
private fun NavChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    AssistChip(
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        leadingIcon = { Icon(icon, null, modifier = Modifier.size(AssistChipDefaults.IconSize), tint = MayaColors.Cyan) },
        modifier = modifier
    )
}

@Composable
private fun MessageBubble(m: ChatMessage) {
    val shape = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
        Text(
            text = (if (m.fromUser) "You: " else "MAYA AI: ") + m.text,
            modifier = Modifier
                .clip(shape)
                .background(if (m.fromUser) MayaColors.Blue.copy(alpha = 0.25f) else MayaColors.Purple.copy(alpha = 0.18f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MayaColors.TextPrimary
        )
    }
}

@Composable
private fun PendingCard(pending: PendingAction, vm: VoiceViewModel) {
    GlassCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), accent = MayaColors.Warn) {
        Text(pending.prompt, color = MayaColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        when (pending) {
            is PendingAction.ChooseContact -> {
                pending.options.forEachIndexed { index, c ->
                    OutlinedButton(onClick = { vm.choose(index) }, modifier = Modifier.fillMaxWidth()) {
                        Text("${c.name}  •  ${c.number}")
                    }
                }
                OutlinedButton(onClick = vm::cancelPending, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
            }
            else -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = vm::confirm) { Text("Yes, continue") }
                OutlinedButton(onClick = vm::cancelPending) { Text("No") }
            }
        }
    }
}
