package com.universal.app.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.universal.app.data.Compat
import com.universal.app.data.CoverStore
import com.universal.app.data.EngineRegistry
import com.universal.app.data.Game
import com.universal.app.data.GameConsole
import com.universal.app.data.Maker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun Tag(text: String, container: Color, content: Color) {
    Surface(shape = RoundedCornerShape(50), color = container) {
        Text(
            text,
            color = content,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }
}

/** Change à chaque retour au premier plan : sert à rafraîchir l'état « émulateur installé ». */
@Composable
fun rememberResumeTick(): Int {
    val owner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return tick
}

@Composable
fun CompatTag(console: GameConsole) {
    val context = LocalContext.current
    val tick = rememberResumeTick()
    val compat = remember(console, tick) { EngineRegistry.compat(console, context) }
    when (compat) {
        Compat.READY -> Tag("Jouable", Color(0xFF0F3320), Color(0xFF6EE7A0))
        Compat.EXTERNAL_READY -> Tag("Jouable (externe)", Color(0xFF0F3320), Color(0xFF6EE7A0))
        Compat.EXTERNAL_MISSING -> Tag("Émulateur à installer", Color(0xFF3A2A00), Color(0xFFFFC857))
        Compat.NO_ENGINE -> Tag("Bientôt", Color(0xFF1C2438), Color(0xFF9AA6C0))
    }
}

@Composable
fun ExperimentalTag() = Tag("Expérimental", Color(0xFF3A2A00), Color(0xFFFFC857))

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}

private fun makerGradient(maker: Maker): List<Color> = when (maker) {
    Maker.SONY -> listOf(Color(0xFF2F63E0), Color(0xFF0B1B45))
    Maker.NINTENDO -> listOf(Color(0xFFD9434E), Color(0xFF3A0F16))
    Maker.MICROSOFT -> listOf(Color(0xFF32A956), Color(0xFF0A2A14))
    Maker.SEGA -> listOf(Color(0xFF2A92EE), Color(0xFF08203A))
}

/** Jaquette du jeu si l'utilisateur en a choisi une, sinon pastille de couleur de la console. */
@Composable
fun Cover(console: GameConsole, game: Game? = null, size: Dp = 56.dp) {
    val context = LocalContext.current
    val rev = game?.coverRev ?: 0L
    val image = if (game != null && rev > 0L) {
        produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, game.id, rev) {
            value = withContext(Dispatchers.IO) { runCatching { CoverStore.load(context, game.id) }.getOrNull() }
        }.value
    } else null
    val shape = RoundedCornerShape(if (size > 70.dp) 20.dp else 16.dp)
    if (image != null) {
        Image(
            bitmap = image,
            contentDescription = game?.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(shape),
        )
        return
    }
    Box(
        Modifier.size(size)
            .clip(shape)
            .background(Brush.linearGradient(makerGradient(console.maker))),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            console.name,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = if (size > 70.dp) 16.sp else 13.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** Menu ⋮ d'un jeu : jaquette, retrait. */
@Composable
private fun GameMenu(
    game: Game,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Choisir une jaquette") },
            onClick = { onDismiss(); onCover() },
        )
        if (game.coverRev > 0L) {
            DropdownMenuItem(
                text = { Text("Retirer la jaquette") },
                onClick = { onDismiss(); onRemoveCover() },
            )
        }
        DropdownMenuItem(
            text = { Text("Retirer de la bibliothèque") },
            onClick = { onDismiss(); onDelete() },
        )
    }
}

@Composable
fun GameCard(
    game: Game,
    onFav: () -> Unit,
    onDelete: () -> Unit,
    onCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onPlay: () -> Unit,
) {
    val c = game.console
    var menu by remember { mutableStateOf(false) }
    Card(
        onClick = onPlay,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Cover(c, game)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    game.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${c.label} · ${formatSize(game.size)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompatTag(c)
                    if (c.experimental) ExperimentalTag()
                }
                if (game.lastPlayed > 0) {
                    val time = if (game.playTimeMs >= 60_000) " · ${formatDuration(game.playTimeMs)}" else ""
                    Text(
                        "Joué le ${formatDate(game.lastPlayed)}$time",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = onFav) {
                    Icon(
                        if (game.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favori",
                        tint = if (game.favorite) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Plus", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    GameMenu(game, menu, { menu = false }, onCover, onRemoveCover, onDelete)
                }
            }
        }
    }
}

/** Version compacte d'une carte de jeu, pour l'affichage en grille. */
@Composable
fun GameTile(
    game: Game,
    onFav: () -> Unit,
    onDelete: () -> Unit,
    onCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onPlay: () -> Unit,
) {
    val c = game.console
    var menu by remember { mutableStateOf(false) }
    Card(
        onClick = onPlay,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Cover(c, game, size = 96.dp)
            Text(
                game.title,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                "${c.label} · ${formatSize(game.size)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            CompatTag(c)
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onFav) {
                    Icon(
                        if (game.favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favori",
                        tint = if (game.favorite) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "Plus", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    GameMenu(game, menu, { menu = false }, onCover, onRemoveCover, onDelete)
                }
            }
        }
    }
}

@Composable
fun DeleteDialog(game: Game?, onDismiss: () -> Unit, onConfirm: (Game) -> Unit) {
    if (game == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Retirer de la bibliothèque ?") },
        text = { Text("« ${game.title} » sera retiré d'UNIVERSAL. Le fichier original n'est pas supprimé.") },
        confirmButton = {
            TextButton(onClick = { onConfirm(game); onDismiss() }) { Text("Retirer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
