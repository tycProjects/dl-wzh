package com.universal.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import android.net.Uri
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.universal.app.data.EngineRegistry
import com.universal.app.data.ExternalEngine
import com.universal.app.data.Game
import com.universal.app.data.GameConsole
import com.universal.app.data.Maker
import com.universal.app.data.ZipImporter

private val pagePadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 100.dp)
private val gap = Arrangement.spacedBy(12.dp)

@Composable
private fun InfoCard(content: @Composable () -> Unit) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { content() }
    }
}

/** Écran principal : tous les jeux, recherche, filtres, liste ou grille. */
@Composable
fun GamesScreen(
    vm: LibraryViewModel,
    games: List<Game>,
    onImport: () -> Unit,
    onImportFolder: () -> Unit,
    onPlay: (Game) -> Unit,
) {
    val shown = vm.filtered(games)
    val chipConsoles = (games.map { it.console } + listOfNotNull(vm.consoleFilter))
        .distinct().sortedBy { it.ordinal }
    var toDelete by remember { mutableStateOf<Game?>(null) }
    val totalPlay = games.sumOf { it.playTimeMs }
    var coverFor by remember { mutableStateOf<String?>(null) }
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { image ->
        val id = coverFor
        coverFor = null
        if (image != null && id != null) vm.setCover(id, image)
    }
    val pickCover = { g: Game -> coverFor = g.id; coverPicker.launch(arrayOf("image/*")) }

    LazyVerticalGrid(
        columns = if (vm.grid) GridCells.Adaptive(150.dp) else GridCells.Fixed(1),
        modifier = Modifier.fillMaxSize(),
        contentPadding = pagePadding,
        verticalArrangement = gap,
        horizontalArrangement = gap,
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "UNIVERSAL",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        if (games.isEmpty()) "Tous tes jeux, une seule app."
                        else "${games.size} jeu${if (games.size > 1) "x" else ""}" +
                            if (totalPlay >= 60_000) " · ${formatDuration(totalPlay)} jouées" else "",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (games.isNotEmpty()) {
                    IconButton(onClick = vm::toggleGrid) {
                        Icon(
                            if (vm.grid) Icons.Default.ViewList else Icons.Default.GridView,
                            contentDescription = if (vm.grid) "Afficher en liste" else "Afficher en grille",
                        )
                    }
                }
            }
        }
        if (games.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                OutlinedTextField(
                    value = vm.query,
                    onValueChange = { vm.query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    placeholder = { Text("Rechercher un jeu") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (vm.query.isNotEmpty()) {
                            IconButton(onClick = { vm.query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Effacer")
                            }
                        }
                    },
                )
            }
            item(span = { GridItemSpan(maxLineSpan) }) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = vm.favoritesOnly,
                            onClick = { vm.favoritesOnly = !vm.favoritesOnly },
                            label = { Text("Favoris") },
                        )
                    }
                    item {
                        FilterChip(
                            selected = vm.sort == SortMode.NAME,
                            onClick = { vm.sort = if (vm.sort == SortMode.NAME) SortMode.RECENT else SortMode.NAME },
                            label = { Text(if (vm.sort == SortMode.NAME) "A–Z" else "Récents") },
                        )
                    }
                    if (chipConsoles.size > 1 || vm.consoleFilter != null) {
                        items(chipConsoles) { c ->
                            FilterChip(
                                selected = vm.consoleFilter == c,
                                onClick = { vm.consoleFilter = if (vm.consoleFilter == c) null else c },
                                label = { Text(c.label) },
                            )
                        }
                    }
                }
            }
        }
        when {
            games.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Default.SportsEsports,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text("Aucun jeu pour l'instant", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            "Importe un .nes pour jouer tout de suite. Les jeux Nintendo, PlayStation, SEGA et Dreamcast " +
                                "se lancent dans l'émulateur externe de ton choix. Tu peux importer des fichiers, des " +
                                "archives ZIP, 7z ou GZ, un dossier entier, ou partager un jeu vers UNIVERSAL depuis ton " +
                                "gestionnaire de fichiers. Xbox, Xbox 360 et Wii U sont reconnues et classées.",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Button(onClick = onImport) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Text("  Importer des jeux")
                        }
                        OutlinedButton(onClick = onImportFolder) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null)
                            Text("  Importer un dossier")
                        }
                    }
                }
            }
            shown.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "Aucun résultat.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    textAlign = TextAlign.Center,
                )
            }
            else -> items(shown, key = { it.id }) { g ->
                if (vm.grid) {
                    GameTile(
                        g, { vm.toggleFavorite(g.id) }, { toDelete = g },
                        { pickCover(g) }, { vm.clearCover(g.id) }, { onPlay(g) },
                    )
                } else {
                    GameCard(
                        g, { vm.toggleFavorite(g.id) }, { toDelete = g },
                        { pickCover(g) }, { vm.clearCover(g.id) }, { onPlay(g) },
                    )
                }
            }
        }
    }
    DeleteDialog(toDelete, { toDelete = null }, { vm.remove(it) })
}

@Composable
fun ConsolesScreen(games: List<Game>) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Consoles", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        Maker.entries.forEach { maker ->
            item {
                Text(
                    maker.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            items(GameConsole.entries.filter { it.maker == maker }) { c ->
                val count = games.count { it.consoleId == c.name }
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(c.label, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (count == 0) "Aucun jeu" else "$count jeu${if (count > 1) "x" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (c.experimental) ExperimentalTag()
                            CompatTag(c)
                        }
                    }
                }
            }
        }
    }
}

/** Réglages : commandes, manette, moteurs et infos, regroupés sur une seule page. */
@Composable
fun SettingsScreen(vm: LibraryViewModel, onPickFolder: () -> Unit) {
    val ctx = LocalContext.current
    val games by vm.games.collectAsStateWithLifecycle()
    val usage by produceState(0L to 0, games) {
        value = withContext(Dispatchers.IO) { runCatching { ZipImporter.usage(ctx) }.getOrDefault(0L to 0) }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = pagePadding, verticalArrangement = gap) {
        item { Text("Réglages", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        item {
            InfoCard {
                SectionTitle("Dossier de jeux")
                Text(
                    vm.lastFolder?.let { Uri.parse(it).lastPathSegment?.substringAfterLast(':') ?: it }
                        ?: "Aucun dossier choisi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onPickFolder) { Text(if (vm.lastFolder == null) "Choisir" else "Changer") }
                    if (vm.lastFolder != null) {
                        OutlinedButton(onClick = vm::rescanLastFolder) { Text("Rescanner") }
                    }
                }
                Text(
                    "Importe tous les jeux et ZIP du dossier et de ses sous-dossiers. Les doublons sont ignorés : " +
                        "rescanne après avoir ajouté de nouveaux fichiers.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            InfoCard {
                SectionTitle("Bibliothèque")
                Text(
                    "${games.size} jeu${if (games.size > 1) "x" else ""} · " +
                        "${games.count { it.coverRev > 0L }} jaquette${if (games.count { it.coverRev > 0L } > 1) "s" else ""} personnalisée" +
                        if (games.count { it.coverRev > 0L } > 1) "s" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = vm::removeUnreachable) { Text("Retirer les jeux introuvables") }
                Text(
                    "Vérifie que chaque fichier est encore lisible et retire de la liste ceux qui ont été " +
                        "supprimés ou dont l'accès a été perdu. Aucun fichier n'est supprimé.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            InfoCard {
                SectionTitle("Stockage")
                Text(
                    if (usage.second == 0) "Aucune copie dans l'app."
                    else "Copies dans l'app : ${formatSize(usage.first)} (${usage.second} fichier${if (usage.second > 1) "s" else ""}).",
                )
                Text(
                    "Les jeux extraits d'une archive ou reçus d'une autre application sont copiés dans l'app : " +
                        "ils occupent de la place en plus de l'original. Les retirer de la bibliothèque supprime leur copie.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = vm::cleanStorage) { Text("Nettoyer les copies inutiles") }
            }
        }
        item {
            InfoCard {
                SectionTitle("Commandes tactiles")
                ControlSettingsPanel()
            }
        }
        item {
            InfoCard {
                SectionTitle("Manette")
                ControllerInputPanel()
                val context = LocalContext.current
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Inverser A et B (NES)", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Switch(
                        checked = ControlPrefs.swapAB,
                        onCheckedChange = { ControlPrefs.swapAB = it; ControlPrefs.save(context) },
                    )
                }
            }
        }
        item {
            InfoCard {
                SectionTitle("Moteurs")
                val context = LocalContext.current
                val tick = rememberResumeTick()
                EngineRegistry.engines.forEach { e ->
                    val state = remember(tick, e) {
                        when {
                            e !is ExternalEngine -> "intégré"
                            e.isInstalled(context) -> "externe · installé"
                            else -> "externe · non installé"
                        }
                    }
                    Text(e.name, fontWeight = FontWeight.SemiBold)
                    Text(
                        e.consoles.joinToString { it.label } + " · " + state,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    "Seule la NES est jouable dans UNIVERSAL. Les autres consoles se lancent dans un émulateur " +
                        "externe à installer séparément (BIOS ou clés de ta propre console requis pour certaines). " +
                        "Wii U, Virtual Boy, Xbox et PlayStation 3 / 4 n'ont pas encore d'émulateur Android à piloter : " +
                        "leurs jeux sont importés et classés. Le bouton « Ouvrir avec… » du jeu permet de choisir " +
                        "n'importe quelle autre application.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            InfoCard {
                SectionTitle("À propos")
                Text("UNIVERSAL · version 1.0 bêta", fontWeight = FontWeight.SemiBold)
                Text(
                    "Aucun jeu, BIOS ou firmware n'est fourni. Tes fichiers ne sont jamais copiés ni supprimés.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
