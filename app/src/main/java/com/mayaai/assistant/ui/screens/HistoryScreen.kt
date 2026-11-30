package com.mayaai.assistant.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.compose.BackHandler
import com.mayaai.assistant.memory.HistoryViewModel
import com.mayaai.assistant.ui.components.GlassCard
import com.mayaai.assistant.ui.components.ScreenScaffold
import com.mayaai.assistant.ui.components.StatusMessage
import com.mayaai.assistant.ui.components.mayaFieldColors
import com.mayaai.assistant.ui.theme.MayaColors
import java.text.DateFormat
import java.util.Date

internal fun formatTime(ts: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(ts))

@Composable
fun HistoryScreen(onBack: () -> Unit, vm: HistoryViewModel = hiltViewModel()) {
    val query by vm.query.collectAsStateWithLifecycle()
    val conversations by vm.conversations.collectAsStateWithLifecycle()
    val selected by vm.selectedId.collectAsStateWithLifecycle()
    val messages by vm.messages.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }

    // Back from an opened conversation returns to the list first.
    BackHandler(enabled = selected != null) { vm.open(null) }

    ScreenScaffold(
        title = if (selected == null) "Conversation History" else "Conversation",
        onBack = { if (selected != null) vm.open(null) else onBack() },
        scrollable = false
    ) {
        StatusMessage(error, isError = true)
        if (selected == null) {
            OutlinedTextField(
                value = query, onValueChange = vm::setQuery,
                modifier = Modifier.fillMaxWidth(), singleLine = true,
                label = { Text("Search history") }, colors = mayaFieldColors()
            )
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.End) {
                OutlinedButton(onClick = { confirmClear = true }, enabled = conversations.isNotEmpty()) { Text("Clear all history") }
            }
            if (conversations.isEmpty()) {
                Text(
                    if (query.isBlank()) "No saved conversations yet. (Saving can be turned off in Memory Management.)" else "No matches.",
                    color = MayaColors.TextSecondary
                )
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                items(conversations, key = { it.id }) { c ->
                    GlassCard(Modifier.fillMaxWidth().clickable { vm.open(c.id) }) {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.title, style = MaterialTheme.typography.titleMedium, color = MayaColors.TextPrimary, maxLines = 2)
                                Text(formatTime(c.updatedAt), style = MaterialTheme.typography.labelSmall, color = MayaColors.TextSecondary)
                            }
                            IconButton(onClick = { vm.delete(c.id) }) {
                                Icon(Icons.Filled.Delete, "Delete conversation", tint = MayaColors.Danger)
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxSize()) {
                items(messages, key = { it.id }) { m ->
                    GlassCard(
                        Modifier.fillMaxWidth(),
                        accent = if ((m.role == "user")) MayaColors.Blue else MayaColors.Purple
                    ) {
                        Text(
                            (if ((m.role == "user")) "You" else "MAYA AI") + "  •  " + formatTime(m.timestamp),
                            style = MaterialTheme.typography.labelSmall, color = MayaColors.TextSecondary
                        )
                        Text(m.text, color = MayaColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear all history?") },
            text = { Text("All saved conversations will be permanently deleted from this device. Long-term memory facts are kept.") },
            confirmButton = { TextButton(onClick = { vm.clearAll(); confirmClear = false }) { Text("Delete all") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } }
        )
    }
}
