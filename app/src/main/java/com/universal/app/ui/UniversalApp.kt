package com.universal.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.universal.app.data.Game
import com.universal.app.data.GameConsole

enum class Screen(val label: String, val icon: ImageVector) {
    GAMES("Jeux", Icons.Default.SportsEsports),
    CONSOLES("Consoles", Icons.Default.Apps),
    SETTINGS("Réglages", Icons.Default.Settings),
    PLAYER("Lecteur", Icons.Default.PlayArrow),
}

private val navScreens = listOf(Screen.GAMES, Screen.CONSOLES, Screen.SETTINGS)

@Composable
fun UniversalApp(vm: LibraryViewModel = viewModel()) {
    var screen by rememberSaveable { mutableStateOf(Screen.GAMES) }
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val games by vm.games.collectAsStateWithLifecycle()
    val selectedGame = games.firstOrNull { it.id == selectedId }
    val snackbar = remember { SnackbarHostState() }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.import(uris)
    }
    val pick = { launcher.launch(arrayOf("*/*")) }
    val folderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) vm.scanFolder(tree)
    }
    val pickFolder = { folderLauncher.launch(null) }
    val play = { g: Game -> selectedId = g.id; screen = Screen.PLAYER }
    var importMenu by remember { mutableStateOf(false) }

    // Le bouton Retour revient toujours à la liste de jeux avant de quitter l'app.
    BackHandler(enabled = screen != Screen.GAMES) { screen = Screen.GAMES }

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(
                it,
                duration = if (it.length > 60) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            vm.message = null
        }
    }

    if (screen == Screen.PLAYER && selectedGame != null) {
        // Plein écran, sans barre de navigation.
        PlayerScreen(
            game = selectedGame,
            onBack = { screen = Screen.GAMES },
            onSession = { ms -> vm.recordSession(selectedGame.id, ms) },
        )
    } else {
        val tab = if (screen == Screen.PLAYER) Screen.GAMES else screen
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbar) },
                floatingActionButton = {
                    if (tab == Screen.GAMES) {
                        Box {
                            ExtendedFloatingActionButton(
                                onClick = { importMenu = true },
                                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                                text = { Text("Importer") },
                            )
                            DropdownMenu(expanded = importMenu, onDismissRequest = { importMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Fichiers, ZIP, 7z, GZ") },
                                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                    onClick = { importMenu = false; pick() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Dossier entier") },
                                    leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                                    onClick = { importMenu = false; pickFolder() },
                                )
                                if (vm.lastFolder != null) {
                                    DropdownMenuItem(
                                        text = { Text("Rescanner le dossier") },
                                        leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                        onClick = { importMenu = false; vm.rescanLastFolder() },
                                    )
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    if (!wide) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            navScreens.forEach { s ->
                                NavigationBarItem(
                                    selected = tab == s,
                                    onClick = { screen = s },
                                    icon = { Icon(s.icon, contentDescription = s.label) },
                                    label = { Text(s.label, maxLines = 1) },
                                )
                            }
                        }
                    }
                },
            ) { pad ->
                Row(Modifier.padding(pad).fillMaxSize()) {
                    if (wide) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            navScreens.forEach { s ->
                                NavigationRailItem(
                                    selected = tab == s,
                                    onClick = { screen = s },
                                    icon = { Icon(s.icon, contentDescription = s.label) },
                                    label = { Text(s.label) },
                                )
                            }
                        }
                    }
                    when (tab) {
                        Screen.CONSOLES -> ConsolesScreen(games)
                        Screen.SETTINGS -> SettingsScreen(vm, onPickFolder = { pickFolder() })
                        else -> GamesScreen(vm, games, onImport = { pick() }, onImportFolder = { pickFolder() }, onPlay = play)
                    }
                }
            }
        }
    }

    vm.busy?.let { text ->
        AlertDialog(
            onDismissRequest = {},
            title = { Text("Import en cours") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(text)
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(
                        "Les gros jeux peuvent prendre quelques minutes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = vm::cancelImport) { Text("Annuler") } },
        )
    }

    vm.pending?.let { p ->
        val options = p.detection.candidates.ifEmpty { GameConsole.entries.toList() }
        AlertDialog(
            onDismissRequest = vm::cancelPending,
            title = { Text("Quelle console ?") },
            text = {
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        p.detection.note ?: "Console non identifiée.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(p.name, modifier = Modifier.padding(vertical = 8.dp))
                    options.forEach { c ->
                        TextButton(onClick = { vm.confirmPending(c) }) { Text(c.label) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = vm::cancelPending) { Text("Annuler") } },
        )
    }
}
