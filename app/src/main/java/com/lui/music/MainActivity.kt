package com.lui.music

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.delay

private data class Track(val title: String, val subtitle: String, val uri: Uri)

class MainActivity : ComponentActivity() {
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        player = ExoPlayer.Builder(this).build()
        setContent { LuiMusicApp(player!!) }
    }

    override fun onStop() {
        super.onStop()
        // Playback remains active while this Activity is stopped only as long as the process lives.
        // A future version can move playback into a MediaSessionService for robust background playback.
    }

    override fun onDestroy() {
        player?.release()
        player = null
        super.onDestroy()
    }
}

@Composable
private fun LuiMusicApp(player: ExoPlayer) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var tab by remember { mutableStateOf("Home") }
    var tracks by remember { mutableStateOf(listOf<Track>()) }
    var current by remember { mutableStateOf<Track?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var showOnline by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var onlineName by remember { mutableStateOf("") }
    var themeName by remember { mutableStateOf("Midnight") }
    var expandedPlayer by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    val palettes = mapOf(
        "Midnight" to listOf(Color(0xFF090B18), Color(0xFF241C49), Color(0xFF8B5CF6)),
        "Ocean" to listOf(Color(0xFF061521), Color(0xFF103D55), Color(0xFF36B7D4)),
        "Sakura" to listOf(Color(0xFF1C101B), Color(0xFF512B49), Color(0xFFFF83B5)),
        "Latte" to listOf(Color(0xFF211A17), Color(0xFF574337), Color(0xFFD5A879)),
        "Snow" to listOf(Color(0xFF101827), Color(0xFF34445F), Color(0xFF9CB8E8))
    )
    val palette = palettes[themeName] ?: palettes.getValue("Midnight")
    val background = Brush.linearGradient(listOf(palette[0], palette[1], palette[0]))

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val added = uris.map { uri ->
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            val name = uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':') ?: "Audio track"
            Track(name, "On this device", uri)
        }
        tracks = (tracks + added).distinctBy { it.uri }
        message = if (added.isNotEmpty()) "Added ${added.size} track(s)" else ""
    }

    LaunchedEffect(player) {
        while (true) {
            isPlaying = player.isPlaying
            delay(350)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = palette[0], surface = Color(0x332B2B45), primary = palette[2],
        onBackground = Color.White, onSurface = Color.White
    )) {
        Box(Modifier.fillMaxSize().background(background)) {
            // Soft ambient light blooms behind the translucent panels.
            Box(Modifier.offset(x = 230.dp, y = 100.dp).size(180.dp).blur(70.dp).background(palette[2].copy(alpha = .28f), CircleShape))
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("LUI", fontSize = 13.sp, color = palette[2], fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
                        Text("Music", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                    GlassIconButton(Icons.Default.NotificationsNone) { message = "You're all caught up ✨" }
                    Spacer(Modifier.width(9.dp))
                    GlassIconButton(Icons.Default.Settings) { tab = "Settings" }
                }

                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Home", "Library", "Online", "Settings").forEach { item ->
                        val selected = tab == item
                        Box(
                            Modifier.clip(CircleShape)
                                .background(if (selected) palette[2].copy(alpha = .28f) else Color.White.copy(alpha = .06f))
                                .border(1.dp, if (selected) palette[2].copy(alpha = .65f) else Color.White.copy(alpha = .12f), CircleShape)
                                .clickable { tab = item }.padding(horizontal = 18.dp, vertical = 10.dp)
                        ) { Text(item, color = Color.White, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 13.sp) }
                    }
                }

                Spacer(Modifier.height(18.dp))
                when (tab) {
                    "Home" -> HomeScreen(
                        palette, tracks, current, isPlaying,
                        onAdd = { picker.launch(arrayOf("audio/*")) },
                        onOnline = { showOnline = true },
                        onTrack = { playTrack(player, it); current = it },
                        onExpand = { expandedPlayer = true }
                    )
                    "Library" -> LibraryScreen(palette, tracks, current, onAdd = { picker.launch(arrayOf("audio/*")) }, onTrack = {
                        playTrack(player, it); current = it
                    })
                    "Online" -> OnlineScreen(palette, onAdd = { showOnline = true })
                    else -> SettingsScreen(palette, themeName, palettes.keys.toList(), { themeName = it })
                }

                Spacer(Modifier.weight(1f))
                if (current != null) {
                    MiniPlayer(
                        track = current!!, playing = isPlaying, accent = palette[2],
                        onPlay = { if (player.isPlaying) player.pause() else player.play() },
                        onExpand = { expandedPlayer = true },
                        onNext = { if (tracks.isNotEmpty()) {
                            val next = (tracks.indexOf(current) + 1).let { if (it >= tracks.size) 0 else it }
                            current = tracks[next]; playTrack(player, current!!)
                        }}
                    )
                }
                BottomBar(palette[2], tab) { tab = it }
            }

            if (showOnline) {
                AlertDialog(
                    onDismissRequest = { showOnline = false },
                    title = { Text("Add online audio", color = Color.White) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Paste a direct audio stream URL (MP3, M4A, AAC, or a supported stream). Use music you own or have permission to stream.", color = Color.LightGray, fontSize = 12.sp)
                            OutlinedTextField(value = onlineName, onValueChange = { onlineName = it }, label = { Text("Track name") }, singleLine = true)
                            OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("Direct audio URL") }, singleLine = true)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            val parsed = runCatching { Uri.parse(url.trim()) }.getOrNull()
                            if (parsed != null && (parsed.scheme == "https" || parsed.scheme == "http") && !parsed.host.isNullOrBlank()) {
                                val track = Track(onlineName.ifBlank { "Online stream" }, "Online audio", parsed)
                                tracks = tracks + track
                                playTrack(player, track); current = track
                                showOnline = false; url = ""; onlineName = ""; tab = "Online"
                            } else message = "Enter a valid http or https audio URL"
                        }) { Text("Add & play") }
                    },
                    dismissButton = { TextButton(onClick = { showOnline = false }) { Text("Cancel") } },
                    containerColor = Color(0xFF24243B)
                )
            }

            if (expandedPlayer && current != null) {
                FullPlayer(
                    track = current!!, playing = isPlaying, accent = palette[2],
                    onDismiss = { expandedPlayer = false },
                    onPlay = { if (player.isPlaying) player.pause() else player.play() },
                    onNext = {
                        if (tracks.isNotEmpty()) {
                            val next = (tracks.indexOf(current) + 1).let { if (it >= tracks.size) 0 else it }
                            current = tracks[next]; playTrack(player, current!!)
                        }
                    },
                    onPrevious = {
                        if (tracks.isNotEmpty()) {
                            val prev = (tracks.indexOf(current) - 1).let { if (it < 0) tracks.lastIndex else it }
                            current = tracks[prev]; playTrack(player, current!!)
                        }
                    }
                )
            }

            AnimatedVisibility(visible = message.isNotBlank(), modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp)) {
                Text(message, color = Color.White, modifier = Modifier.clip(CircleShape).background(Color(0xEE292943)).padding(horizontal = 18.dp, vertical = 10.dp))
            }
        }
    }
}

private fun playTrack(player: ExoPlayer, track: Track) {
    player.setMediaItem(MediaItem.fromUri(track.uri))
    player.prepare()
    player.playWhenReady = true
}

@Composable
private fun HomeScreen(
    palette: List<Color>, tracks: List<Track>, current: Track?, playing: Boolean,
    onAdd: () -> Unit, onOnline: () -> Unit, onTrack: (Track) -> Unit, onExpand: () -> Unit
) {
    LazyColumn(
        Modifier.fillMaxWidth().weightless().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Column {
                Text("GOOD MUSIC, GOOD MOOD ✦", color = palette[2], fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                Text("Feel every\nbeat.", color = Color.White, fontSize = 38.sp, lineHeight = 42.sp, fontWeight = FontWeight.ExtraBold)
                Text("Your personal sound space.", color = Color.LightGray, fontSize = 14.sp)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionCard("Add music", "From your device", Icons.Default.LibraryMusic, palette[2], Modifier.weight(1f), onAdd)
                ActionCard("Online audio", "Stream by URL", Icons.Default.Language, Color(0xFF55B9D4), Modifier.weight(1f), onOnline)
            }
        }
        item {
            GlassPanel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("YOUR LIBRARY", color = palette[2], fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Text("${tracks.size} tracks ready", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Pick a track and let it play.", color = Color.LightGray, fontSize = 12.sp)
                    }
                    Box(Modifier.size(54.dp).clip(CircleShape).background(palette[2].copy(alpha = .22f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Headphones, null, tint = palette[2], modifier = Modifier.size(28.dp))
                    }
                }
            }
        }
        item { Text("Recently added", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold) }
        if (tracks.isEmpty()) {
            item { EmptyState(palette[2], "Your next favorite starts here", "Add local songs or a direct online audio stream.") }
        } else {
            items(tracks.takeLast(5).reversed()) { track ->
                TrackRow(track, palette[2], current == track) { onTrack(track) }
            }
        }
        if (current != null) item { Text(if (playing) "Now playing: ${current.title}" else "Paused: ${current.title}", color = Color.LightGray, fontSize = 12.sp) }
    }
}

@Composable
private fun LibraryScreen(palette: List<Color>, tracks: List<Track>, current: Track?, onAdd: () -> Unit, onTrack: (Track) -> Unit) {
    Column(Modifier.fillMaxWidth().weightless().padding(horizontal = 20.dp)) {
        Text("Your collection", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
        Text("Local tracks and online streams", color = Color.LightGray, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = palette[2])) {
            Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Import audio")
        }
        Spacer(Modifier.height(12.dp))
        if (tracks.isEmpty()) EmptyState(palette[2], "No music yet", "Tap Import audio to choose songs from your phone.")
        else LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            items(tracks) { track -> TrackRow(track, palette[2], current == track) { onTrack(track) } }
        }
    }
}

@Composable
private fun OnlineScreen(palette: List<Color>, onAdd: () -> Unit) {
    Column(Modifier.fillMaxWidth().weightless().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Online music", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
        Text("Bring a direct audio stream link and play it in LUI.", color = Color.LightGray, fontSize = 14.sp)
        GlassPanel {
            Icon(Icons.Default.Public, null, tint = palette[2], modifier = Modifier.size(34.dp))
            Text("Stream your own sources", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Text("This starter supports direct HTTP(S) audio URLs. It does not scrape Spotify, YouTube, or other services.", color = Color.LightGray, fontSize = 12.sp)
            Button(onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = palette[2])) { Text("Add online audio") }
        }
        Text("Tip: a webpage link is not necessarily an audio stream. Use a direct media URL provided by the rights holder or streaming provider.", color = Color.LightGray, fontSize = 12.sp)
    }
}

@Composable
private fun SettingsScreen(palette: List<Color>, selected: String, themes: List<String>, onSelect: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().weightless().padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
        Text("Theme studio", color = Color.White, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
        Text("Choose the atmosphere of your player.", color = Color.LightGray, fontSize = 13.sp)
        themes.forEach { theme ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = if (theme == selected) .13f else .06f))
                    .border(1.dp, if (theme == selected) palette[2] else Color.White.copy(alpha = .12f), RoundedCornerShape(18.dp))
                    .clickable { onSelect(theme) }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(when (theme) {
                    "Ocean" -> Color(0xFF36B7D4); "Sakura" -> Color(0xFFFF83B5)
                    "Latte" -> Color(0xFFD5A879); "Snow" -> Color(0xFF9CB8E8)
                    else -> Color(0xFF8B5CF6)
                }))
                Spacer(Modifier.width(12.dp))
                Text(theme, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (theme == selected) Icon(Icons.Default.CheckCircle, null, tint = palette[2])
            }
        }
        GlassPanel {
            Text("LUI MUSIC · v1.0.0", color = Color.White, fontWeight = FontWeight.Bold)
            Text("A glass-inspired personal music player.", color = Color.LightGray, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MiniPlayer(track: Track, playing: Boolean, accent: Color, onPlay: () -> Unit, onExpand: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 7.dp)
            .clip(RoundedCornerShape(20.dp)).background(Color(0xCC282840))
            .border(1.dp, Color.White.copy(alpha = .16f), RoundedCornerShape(20.dp))
            .clickable { onExpand() }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Brush.linearGradient(listOf(accent, Color(0xFF252342)))), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.MusicNote, null, tint = Color.White)
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp)
            Text(track.subtitle, color = Color.LightGray, fontSize = 10.sp)
        }
        IconButton(onClick = onPlay) { Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.White) }
        IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, tint = Color.White) }
    }
}

@Composable
private fun FullPlayer(track: Track, playing: Boolean, accent: Color, onDismiss: () -> Unit, onPlay: () -> Unit, onNext: () -> Unit, onPrevious: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF15152B), Color(0xFF080914))))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onDismiss) { Icon(Icons.Default.KeyboardArrowDown, null, tint = Color.White) }
                Spacer(Modifier.weight(1f))
                Text("NOW PLAYING", color = Color.LightGray, fontSize = 11.sp, letterSpacing = 2.sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = {}) { Icon(Icons.Default.MoreHoriz, null, tint = Color.White) }
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(32.dp)).background(Brush.linearGradient(listOf(accent, Color(0xFF1D1B37)))), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.GraphicEq, null, tint = Color.White.copy(alpha = .9f), modifier = Modifier.size(120.dp))
            }
            Spacer(Modifier.height(36.dp))
            Text(track.title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.subtitle, color = Color.LightGray, fontSize = 14.sp)
            Spacer(Modifier.height(28.dp))
            Slider(value = 0f, onValueChange = {}, colors = SliderDefaults.colors(thumbColor = accent, activeTrackColor = accent))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("—:—", color = Color.LightGray, fontSize = 11.sp); Text("LIVE / AUDIO", color = Color.LightGray, fontSize = 11.sp)
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious) { Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
                IconButton(onClick = onPlay, modifier = Modifier.size(72.dp).clip(CircleShape).background(accent)) {
                    Icon(if (playing) Icons.Default.Pause else Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(40.dp))
                }
                IconButton(onClick = onNext) { Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(34.dp)) }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun TrackRow(track: Track, accent: Color, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
            .background(if (selected) accent.copy(alpha = .18f) else Color.White.copy(alpha = .055f))
            .border(1.dp, if (selected) accent.copy(alpha = .55f) else Color.White.copy(alpha = .08f), RoundedCornerShape(17.dp))
            .clickable { onClick() }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(accent.copy(alpha = .2f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.MusicNote, null, tint = accent)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(track.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.subtitle, color = Color.LightGray, fontSize = 11.sp)
        }
        Icon(Icons.Default.PlayCircle, null, tint = accent, modifier = Modifier.size(27.dp))
    }
}

@Composable
private fun ActionCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    GlassPanel(modifier.clickable { onClick() }) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(26.dp))
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(subtitle, color = Color.LightGray, fontSize = 11.sp)
    }
}

@Composable
private fun GlassPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp))
            .background(Color.White.copy(alpha = .075f))
            .border(1.dp, Color.White.copy(alpha = .15f), RoundedCornerShape(23.dp))
            .padding(17.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
        content = content
    )
}

@Composable
private fun EmptyState(accent: Color, title: String, subtitle: String) {
    GlassPanel {
        Icon(Icons.Default.LibraryMusic, null, tint = accent, modifier = Modifier.size(34.dp))
        Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(subtitle, color = Color.LightGray, fontSize = 12.sp)
    }
}

@Composable
private fun GlassIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(Color.White.copy(alpha = .08f))
        .border(1.dp, Color.White.copy(alpha = .15f), CircleShape).clickable { onClick() },
        contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White)
    }
}

@Composable
private fun BottomBar(accent: Color, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp)).background(Color(0xAA17172B))
            .border(1.dp, Color.White.copy(alpha = .12f), RoundedCornerShape(22.dp))
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        listOf("Home" to Icons.Default.Home, "Library" to Icons.Default.LibraryMusic, "Online" to Icons.Default.Public, "Settings" to Icons.Default.Settings).forEach { (name, icon) ->
            Column(Modifier.clip(RoundedCornerShape(14.dp)).clickable { onSelect(name) }.padding(horizontal = 12.dp, vertical = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(icon, null, tint = if (selected == name) accent else Color.LightGray)
                Text(name, color = if (selected == name) accent else Color.LightGray, fontSize = 9.sp)
            }
        }
    }
}

// Keep the screen containers measured by their parent Column.
private fun Modifier.weightless(): Modifier = this
