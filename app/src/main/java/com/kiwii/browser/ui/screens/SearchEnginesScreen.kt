package com.kiwii.browser.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kiwii.browser.ui.KiWiiViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchEnginesScreen(
    viewModel: KiWiiViewModel,
    onBack: () -> Unit
) {
    val engines by viewModel.searchEngines.collectAsState()
    val activeId by viewModel.activeEngineId.collectAsState()
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search Engines") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Rounded.Add, null) },
                text = { Text("Custom Engine") }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(engines, key = { it.id }) { engine ->
                ElevatedCard(
                    onClick = { viewModel.selectSearchEngine(engine.id) },
                    shape = MaterialTheme.shapes.large
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = engine.id == activeId,
                            onClick = { viewModel.selectSearchEngine(engine.id) }
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(engine.name, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.width(8.dp))
                                AssistChip(onClick = {}, label = { Text(engine.bangShortcut) })
                            }
                            Text(
                                engine.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (engine.isCustom) {
                            IconButton(onClick = { viewModel.removeSearchEngine(engine.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var template by remember { mutableStateOf("https://example.com/search?q={query}") }
        var bang by remember { mutableStateOf("!ex") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Custom Search Engine") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") })
                    OutlinedTextField(value = template, onValueChange = { template = it }, label = { Text("URL with {query}") })
                    OutlinedTextField(value = bang, onValueChange = { bang = it }, label = { Text("Bang Shortcut (e.g. !ex)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank() && template.contains("{query}")) {
                        viewModel.addCustomSearchEngine(name, template, bang)
                        showAdd = false
                    }
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}
