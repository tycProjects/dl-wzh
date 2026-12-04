package com.masrify.app.ui

import android.content.Intent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.masrify.app.App
import com.masrify.app.data.Track
import com.masrify.app.data.YtMusic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable fun Cover(url: String, size: androidx.compose.ui.unit.Dp, radius: Int = 16, mod: Modifier = Modifier) =
    AsyncImage(url, null, mod.size(size).clip(RoundedCornerShape(radius.dp)).background(Card), contentScale = ContentScale.Crop)

@Composable fun Title(text: String) =
    T(text, 40.sp, FontWeight.ExtraBold, mod = Modifier.padding(start = 24.dp, top = 56.dp, bottom = 12.dp), track = (-1.5).sp)

@Composable fun SectionTitle(text: String) =
    T(text, 22.sp, FontWeight.Bold, Color(0xFFB8B8BD), Modifier.padding(start = 24.dp, top = 24.dp, bottom = 12.dp))

@Composable
fun TrackRow(t: Track, number: Int? = null, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (number != null) T("$number", 26.sp, FontWeight.ExtraBold, mod = Modifier.width(34.dp))
        Cover(t.thumb, 54.dp, 12)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            T(t.title, 17.sp, FontWeight.SemiBold); T(t.artist, 14.sp, color = Dim)
        }
        CircleBtn(Modifier.size(36.dp)) { Icon(Ic.Dots, size = 20.dp) }
    }
}

@Composable
fun TrackCard(t: Track, onClick: () -> Unit) =
    Column(Modifier.width(150.dp).clickable(onClick = onClick)) {
        Cover(t.thumb, 150.dp, 20); Spacer(Modifier.height(8.dp))
        T(t.title, 15.sp, FontWeight.SemiBold); T(t.artist, 13.sp, color = Dim)
    }

/** Hasil pencarian ytmusicapi (di-port) dengan state loading sederhana. */
@Composable
fun rememberSearch(query: String): State<List<Track>> =
    produceState(emptyList(), query) {
        value = if (query.isBlank()) emptyList()
        else withContext(Dispatchers.IO) { runCatching { YtMusic.searchSongs(query) }.getOrDefault(emptyList()) }
    }

@Composable
fun rememberHome(enabled: Boolean): State<List<com.masrify.app.data.Shelf>> =
    produceState(emptyList(), enabled) {
        value = if (!enabled) emptyList() else withContext(Dispatchers.IO) { runCatching { YtMusic.homeSections() }.getOrDefault(emptyList()) }
    }

@Composable
fun HomeScreen(onRewrap: () -> Unit) {
    val app = App.i
    val history = remember { app.store.history() }
    val top = remember { app.store.topTracks(9) }
    val fav = remember { app.store.topArtists(1).firstOrNull() }
    val seed = fav ?: history.firstOrNull()?.artist ?: ""
    val more by rememberSearch(seed)
    val shelves by rememberHome(history.isEmpty())
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 200.dp)) {
        item { Title("Beranda") }
        item {  // banner rewrap
            Box(Modifier.padding(horizontal = 24.dp).fillMaxWidth().height(150.dp).clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF3A3A40), Color(0xFF111114))))) {
                T("26", 120.sp, FontWeight.Black, Color.White.copy(.10f), Modifier.align(Alignment.CenterEnd).padding(end = 20.dp))
                Column(Modifier.padding(20.dp).align(Alignment.BottomStart)) {
                    T("Rewrap tahunan kamu", 22.sp, FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    T("Lihat  →", 15.sp, FontWeight.SemiBold, mod = Modifier.glass(CircleShape).clickable(onClick = onRewrap)
                        .padding(horizontal = 18.dp, vertical = 8.dp))
                }
            }
        }
        if (top.isNotEmpty()) {
            item { SectionTitle("Paling sering diputar") }
            item { LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                items(top.chunked(3)) { page -> Column(Modifier.width(300.dp)) {
                    page.forEach { t -> TrackRow(t, top.indexOf(t) + 1) { app.play(top, top.indexOf(t)) } } } } } }
        }
        if (history.isEmpty()) items(shelves.take(4)) { sh ->
            SectionTitle(sh.title)
            LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(sh.tracks.take(12)) { t -> TrackCard(t) { app.play(sh.tracks, sh.tracks.indexOf(t)) } } } }
        if (more.isNotEmpty()) {
            item { SectionTitle("Lainnya seperti $seed") }
            item { LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                items(more.take(12)) { t -> TrackCard(t) { app.play(more, more.indexOf(t)) } } } }
        }
        if (history.isNotEmpty()) {
            item { SectionTitle("Riwayat") }
            items(history.take(10)) { t -> TrackRow(t) { app.play(history, history.indexOf(t)) } }
        }
    }
}

private val cats = listOf("Dangdut" to 0xFF4B3A6B, "Hip-hop" to 0xFF6B3F2E, "J-Rap" to 0xFF3C3C40, "Party" to 0xFF5A4A78,
    "1970s" to 0xFF4D6B4D, "Chill" to 0xFF48566B, "Indie" to 0xFF6B6030, "Rock 90an" to 0xFF5B2E2E)

@Composable
fun SearchScreen() {
    val app = App.i
    var text by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf("") }
    val results by rememberSearch(submitted)
    val sugg by produceState(emptyList<String>(), text) {
        value = emptyList(); if (text.length < 2) return@produceState
        delay(300)   // debounce
        value = withContext(Dispatchers.IO) { runCatching { YtMusic.searchSuggestions(text) }.getOrDefault(emptyList()) }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 200.dp)) {
        item { Title("Cari") }
        item {
            Box(Modifier.padding(horizontal = 24.dp).fillMaxWidth().clip(CircleShape).background(Card).padding(horizontal = 22.dp, vertical = 16.dp)) {
                if (text.isEmpty()) T("Cari lagu, artis…", 18.sp, color = Dim)
                BasicTextField(text, { text = it }, Modifier.fillMaxWidth(), singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 18.sp), cursorBrush = SolidColor(Color.White),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { submitted = text }))
            }
        }
        if (text.isNotBlank() && text != submitted && sugg.isNotEmpty()) {
            items(sugg.take(8)) { q -> T(q, 17.sp, FontWeight.Medium, mod = Modifier.fillMaxWidth().clickable { text = q; submitted = q }.padding(horizontal = 28.dp, vertical = 12.dp)) }
        } else if (submitted.isBlank()) {
            item { SectionTitle("Untuk kamu") }
            items(cats.chunked(2)) { row -> Row(Modifier.padding(horizontal = 24.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (n, c) -> Box(Modifier.weight(1f).height(84.dp).clip(RoundedCornerShape(22.dp)).background(Color(c))
                    .clickable { text = n; submitted = n }.padding(18.dp)) { T(n, 20.sp, FontWeight.Bold) } } } }
        } else items(results) { t -> TrackRow(t) { app.play(results, results.indexOf(t)) } }
    }
}

@Composable
fun LibraryScreen() {
    val app = App.i
    val liked = remember { app.store.liked() }
    val hist = remember { app.store.history() }
    val all = (liked + hist).distinctBy { it.id }
    @Composable fun Stat(label: String, n: Int, mod: Modifier) = Column(mod.clip(RoundedCornerShape(26.dp)).background(Card).padding(18.dp)) {
        T(label, 20.sp, FontWeight.Bold); T("$n", 52.sp, FontWeight.ExtraBold, Color(0xFFD0D0D5)) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 200.dp)) {
        item { Title("Pustaka") }
        item { Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Stat("Lagu", all.size, Modifier.weight(1f)); Stat("Disukai", liked.size, Modifier.weight(1f)) }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Stat("Album", all.map { it.album }.filter { it.isNotBlank() }.distinct().size, Modifier.weight(1f))
                Stat("Artis", all.map { it.artist }.filter { it.isNotBlank() }.distinct().size, Modifier.weight(1f)) } } }
        if (liked.isNotEmpty()) { item { SectionTitle("Disukai") }; items(liked) { t -> TrackRow(t) { app.play(liked, liked.indexOf(t)) } } }
    }
}

@Composable
fun ProfileScreen(onRewrap: () -> Unit) {
    val s = App.i.store
    var editing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(s.name) }
    val h = (s.totalMs / 3_600_000); val m = (s.totalMs / 60_000) % 60
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 200.dp)) {
        item { Title("Halo lagi, $name!") }
        item { Column(Modifier.padding(horizontal = 24.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Color(0xFF2B2B2F)).padding(22.dp)) {
            T("KARTU ID", 13.sp, FontWeight.Bold, Dim)
            if (editing) BasicTextField(name, { name = it; s.name = it.ifBlank { "Pengguna" } }, textStyle = TextStyle(color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold),
                cursorBrush = SolidColor(Color.White), singleLine = true)
            else T(name, 30.sp, FontWeight.ExtraBold, mod = Modifier.clickable { editing = true })
            T("bergabung ${SimpleDateFormat("d MMM yyyy", Locale("id")).format(Date(s.joinedAt))}", 14.sp, color = Dim) } }
        item { Spacer(Modifier.height(16.dp)); Row(Modifier.padding(horizontal = 24.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Card).padding(24.dp),
            verticalAlignment = Alignment.CenterVertically) {
            T("${h}j", 52.sp, FontWeight.ExtraBold); Spacer(Modifier.width(12.dp)); T("${m}m", 52.sp, FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f)); T("Total waktu dengar", 17.sp, FontWeight.Bold, mod = Modifier.width(110.dp)) } }
        item { Spacer(Modifier.height(16.dp)); Row(Modifier.padding(horizontal = 24.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Card)
            .clickable(onClick = onRewrap).padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
            T("Rewrap 26", 22.sp, FontWeight.Bold, Modifier.weight(1f)); T("Lihat →", 16.sp, color = Dim) } }
        item { Spacer(Modifier.height(16.dp)); Row(Modifier.padding(horizontal = 24.dp).fillMaxWidth().clip(RoundedCornerShape(30.dp)).background(Card).padding(24.dp)) {
            Column { T("Versi aplikasi", 15.sp, color = Dim); T("1.0.0", 40.sp, FontWeight.ExtraBold) } } }
    }
}

@Composable
fun RewrapDialog(onClose: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val s = App.i.store
    val songs = remember { s.topTracks(5) }; val artists = remember { s.topArtists(5) }; val albums = remember { s.topAlbums(4) }
    val mins = s.totalMs / 60_000
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF1E1E22), Color(0xFF55555A))))
        .clickable(enabled = false) {}) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(24.dp, 56.dp, 24.dp, 120.dp)) {
            item { T(s.name + " | Tahunan", 22.sp, FontWeight.Bold); T("$mins", 96.sp, FontWeight.Black, track = (-4).sp); T("menit didengarkan", 20.sp, color = Color.White.copy(.6f)) }
            item { SectionTitle("LAGU TERATAS") }
            items(songs.size) { T("${it + 1}. ${songs[it].title}", 19.sp, FontWeight.SemiBold, mod = Modifier.padding(vertical = 4.dp)) }
            item { SectionTitle("ARTIS TERATAS") }
            items(artists.size) { T("${it + 1}. ${artists[it]}", 19.sp, FontWeight.SemiBold, mod = Modifier.padding(vertical = 4.dp)) }
            if (albums.isNotEmpty()) { item { SectionTitle("ALBUM TERATAS") }
                item { LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) { items(albums) { a -> Column(Modifier.width(130.dp)) {
                    Cover(a.thumb, 130.dp, 18); T(a.album, 14.sp, FontWeight.SemiBold); T(a.artist, 12.sp, color = Color.White.copy(.6f)) } } } } }
        }
        Row(Modifier.align(Alignment.BottomCenter).padding(24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            T("Bagikan", 16.sp, FontWeight.SemiBold, mod = Modifier.glass(CircleShape).clickable {
                val txt = "Rewrap MASRIFY 26: $mins menit. Top: " + songs.joinToString { it.title }
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, txt), null)) }
                .padding(horizontal = 26.dp, vertical = 12.dp))
            T("Tutup", 16.sp, FontWeight.SemiBold, mod = Modifier.glass(CircleShape).clickable(onClick = onClose).padding(horizontal = 26.dp, vertical = 12.dp))
        }
    }
}
