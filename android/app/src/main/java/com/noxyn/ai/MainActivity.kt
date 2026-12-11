package com.noxyn.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val Night = Color(0xFF090B12)
private val Panel = Color(0xFF121725)
private val Cyan = Color(0xFF65E6E0)
private val Muted = Color(0xFF9AA6B8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { NoxynApp() }
    }
}

data class ChatMessage(
    val text: String,
    val fromUser: Boolean,
    val details: String? = null
)

@Composable
fun NoxynApp() {
    var agent by remember { mutableStateOf("FABLE") }
    var backendUrl by remember { mutableStateOf("http://10.0.2.2:8000") }
    var model by remember { mutableStateOf("default") }
    var conversationId by remember { mutableStateOf<String?>(null) }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var teamMode by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    val messages = remember {
        mutableStateListOf(ChatMessage("I'm FABLE, your NØXYN assistant. What are we building today?", false))
    }
    val scope = rememberCoroutineScope()

    fun startNewChat() {
        if (!busy) {
            conversationId = null
            messages.clear()
            messages.add(ChatMessage("New session ready. I'm FABLE. What's the task?", false))
            agent = "FABLE"
            teamMode = false
        }
    }

    fun submitPrompt() {
        val prompt = draft.trim()
        if (prompt.isEmpty() || busy) return
        val useTeam = teamMode
        val selectedAgent = if (useTeam) "FABLE" else agent
        messages.add(ChatMessage(prompt, true))
        draft = ""
        busy = true
        scope.launch {
            val answer = if (useTeam) {
                NoxynApi.runTeam(backendUrl, prompt, model, conversationId)
            } else {
                NoxynApi.send(backendUrl, prompt, selectedAgent, model, conversationId)
            }
            conversationId = answer.conversationId ?: conversationId
            messages.add(ChatMessage(answer.text, false, answer.details))
            busy = false
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(background = Night, surface = Panel, primary = Cyan)) {
        Column(Modifier.fillMaxSize().background(Night)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier.size(38.dp).background(
                        Brush.linearGradient(listOf(Cyan, Color(0xFF6476FF))), CircleShape
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    Text("N", color = Night, fontWeight = FontWeight.Black, fontSize = 22.sp)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("NØXYN", color = Color.White, fontWeight = FontWeight.Black, letterSpacing = 2.sp, fontSize = 19.sp)
                    Text("AI ENGINEERING SYSTEM · v7.3 CORE", color = Muted, fontSize = 8.sp, letterSpacing = 1.0.sp)
                }
                IconButton(onClick = { startNewChat() }, enabled = !busy) {
                    Icon(Icons.Default.Add, "New chat", tint = Muted)
                }
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Default.Settings, "Settings", tint = Muted)
                }
            }
            Divider(color = Color(0xFF20283A))

            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    OutlinedButton(
                        onClick = { menuExpanded = true },
                        enabled = !teamMode,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Cyan)
                    ) {
                        Text(if (teamMode) "FABLE TEAM" else agent, fontWeight = FontWeight.Bold)
                        Text("  ▾", color = Muted)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        listOf("FABLE", "SOL", "ASTRA", "NEON", "ARGON").forEach { name ->
                            DropdownMenuItem(
                                text = { Text(name) },
                                onClick = { agent = name; menuExpanded = false }
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                Surface(color = Color(0xFF142B2B), shape = RoundedCornerShape(50)) {
                    Text(
                        "NØXYN CORE",
                        color = Cyan,
                        fontSize = 9.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (messages.size == 1) {
                Column(
                    Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        Modifier.size(92.dp).background(
                            Brush.radialGradient(listOf(Color(0xFF245B68), Color(0xFF14253B), Night)), CircleShape
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("N", color = Cyan, fontSize = 46.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.height(24.dp))
                    Text("Think bigger. Build faster.", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Your AI team is ready when you are.", color = Muted, fontSize = 14.sp)
                    Spacer(Modifier.height(26.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SuggestionChip("Build an app") { draft = "Help me build an Android app" }
                        SuggestionChip("Debug code") { draft = "Help me debug my code" }
                    }
                    SuggestionChip("Plan a project") { draft = "Help me plan a new project" }
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(messages) { message ->
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = if (message.fromUser) Alignment.End else Alignment.Start
                        ) {
                            Surface(
                                color = if (message.fromUser) Color(0xFF17383D) else Panel,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.widthIn(max = 330.dp)
                            ) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(
                                        message.text,
                                        color = Color(0xFFE8EDF5),
                                        fontSize = 14.sp,
                                        lineHeight = 21.sp
                                    )
                                    if (!message.details.isNullOrBlank()) {
                                        Spacer(Modifier.height(7.dp))
                                        Text(message.details, color = Cyan, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                    if (busy) {
                        item {
                            Text(
                                if (teamMode) "FABLE coordinating specialist agents…" else "$agent is thinking…",
                                color = Cyan,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            Surface(color = Panel, shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("MODEL", color = Muted, fontSize = 9.sp, letterSpacing = 1.2.sp)
                        Spacer(Modifier.width(8.dp))
                        Text(model, color = Cyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.weight(1f))
                        Text("Cloud / Local backend", color = Muted, fontSize = 10.sp)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("TEAM EXECUTION", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Text("FABLE + parallel specialist agents", color = Muted, fontSize = 9.sp)
                        }
                        Switch(
                            checked = teamMode,
                            onCheckedChange = { enabled ->
                                teamMode = enabled
                                if (enabled) agent = "FABLE"
                            },
                            enabled = !busy
                        )
                    }
                    Row(verticalAlignment = Alignment.Bottom) {
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Message NØXYN…", color = Muted) },
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = Cyan,
                                unfocusedBorderColor = Color(0xFF30394A)
                            ),
                            maxLines = 5
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledIconButton(
                            onClick = { submitPrompt() },
                            enabled = draft.isNotBlank() && !busy,
                            modifier = Modifier.size(52.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Cyan,
                                contentColor = Night
                            )
                        ) {
                            Icon(Icons.Default.ArrowUpward, "Send")
                        }
                    }
                }
            }
        }

        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("NØXYN settings") },
                text = {
                    Column {
                        Text("Backend URL", color = Muted, fontSize = 12.sp)
                        OutlinedTextField(value = backendUrl, onValueChange = { backendUrl = it }, singleLine = true)
                        Spacer(Modifier.height(8.dp))
                        Text("Model name (use default for server routing)", color = Muted, fontSize = 12.sp)
                        OutlinedTextField(value = model, onValueChange = { model = it }, singleLine = true)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "On a physical phone, use your backend server's LAN IP or public HTTPS URL. 10.0.2.2 is for Android emulators.",
                            color = Muted,
                            fontSize = 10.sp
                        )
                    }
                },
                confirmButton = { TextButton(onClick = { showSettings = false }) { Text("Save") } }
            )
        }
    }
}

@Composable
private fun SuggestionChip(label: String, onClick: () -> Unit) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(50),
        modifier = Modifier.padding(3.dp).clickable(onClick = onClick)
    ) {
        Text(label, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp))
    }
}
