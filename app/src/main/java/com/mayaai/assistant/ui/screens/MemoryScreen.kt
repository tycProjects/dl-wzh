package com.mayaai.assistant.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mayaai.assistant.memory.MemoryViewModel
import com.mayaai.assistant.ui.components.GlassCard
import com.mayaai.assistant.ui.components.ScreenScaffold
import com.mayaai.assistant.ui.components.StatusMessage
import com.mayaai.assistant.ui.components.mayaFieldColors
import com.mayaai.assistant.ui.theme.MayaColors

@Composable
fun MemoryScreen(onBack: () -> Unit, vm: MemoryViewModel = hiltViewModel()) {
    val facts by vm.facts.collectAsStateWithLifecycle()
    val enabled by vm.memoryEnabled.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    var newFact by remember { mutableStateOf("") }

    ScreenScaffold(title = "Memory Management", onBack = onBack) {
        Spacer(Modifier.height(8.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Save conversation history", Modifier.weight(1f), color = MayaColors.TextPrimary, style = MaterialTheme.typography.titleMedium)
                Switch(checked = enabled, onCheckedChange = vm::setEnabled)
            }
            Text(
                "When off, new conversations are not written to the database. Gemini does not remember anything by itself: " +
                    "only the current conversation and the facts below are sent to it as context.",
                color = MayaColors.TextSecondary, style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = vm::clearHistory, modifier = Modifier.padding(top = 8.dp)) { Text("Clear conversation history") }
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth(), accent = MayaColors.Purple) {
            Text("Long-term memory", style = MaterialTheme.typography.titleMedium, color = MayaColors.TextPrimary)
            Text(
                "Facts you explicitly ask MAYA AI to remember (say \"yaad rakho …\") or add here. Stored only on this device.",
                color = MayaColors.TextSecondary, style = MaterialTheme.typography.bodySmall
            )
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newFact, onValueChange = { newFact = it },
                    modifier = Modifier.weight(1f), label = { Text("New fact") }, colors = mayaFieldColors()
                )
                Button(
                    onClick = { vm.add(newFact); newFact = "" },
                    enabled = newFact.isNotBlank(), modifier = Modifier.padding(start = 8.dp)
                ) { Text("Add") }
            }
            if (facts.isEmpty()) Text("No facts stored.", color = MayaColors.TextSecondary, modifier = Modifier.padding(top = 8.dp))
            facts.forEach { f ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(f.text, Modifier.weight(1f), color = MayaColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    IconButton(onClick = { vm.delete(f.id) }) { Icon(Icons.Filled.Delete, "Delete fact", tint = MayaColors.Danger) }
                }
            }
            if (facts.isNotEmpty()) OutlinedButton(onClick = vm::clearFacts) { Text("Delete all facts") }
        }
        StatusMessage(error, isError = true, modifier = Modifier.padding(top = 8.dp))
    }
}
