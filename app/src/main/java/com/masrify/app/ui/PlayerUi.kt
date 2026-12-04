package com.masrify.app.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.masrify.app.App
import com.masrify.app.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import com.masrify.app.data.LyricLine
import com.masrify.app.data.YtMusic

class PS(val track: Track?, val playing: Boolean, val pos: Long, val dur: Long, val format: String, val line: String = "", val next: String = "")

@Composable
fun rememberPlayerState(fast: Boolean): PS {
    val p = App.i.player
    var id by remember { mutableStateOf(p.currentMediaItem?.mediaId) }
    var playing by remember { mutableStateOf(p.isPlaying) }
    var pos by remember { mutableLongStateOf(p.currentPosition) }
    var dur by remember { mutableLongStateOf(p.duration.coerceAtLeast(0)) }
    DisposableEffect(p) {
        val l = object : Player.Listener {
            override fun onMediaItemTransition(m: androidx.media3.common.MediaItem?, r: Int) { id = m?.mediaId }
            override fun onIsPlayingChanged(b: Boolean) { playing = b }
            override fun onPlaybackStateChanged(s: Int) { dur = p.duration.coerceAtLeast(0) }
        }
        p.addListener(l); onDispose { p.removeListener(l) }
    }
    LaunchedEffect(fast, playing) {   // polling hanya saat memutar => hemat baterai
        pos = p.currentPosition; dur = p.duration.coerceAtLeast(0)
        while (playing) { pos = p.currentPosition; dur = p.duration.coerceAtLeast(0); delay(if (fast) 300 else 600) }
    }
    val t = id?.let { App.i.tracks[it] }
    // lirik bertanda waktu dari getTimedLyrics (ts-npm-ytmusic-api)
    val lyrics by produceState(emptyList<LyricLine>(), id) {
        value = emptyList()
        val vid = id ?: return@produceState
        value = withContext(Dispatchers.IO) { runCatching { YtMusic.timedLyrics(vid) }.getOrDefault(emptyList()) }
    }
    val idx = lyrics.indexOfLast { it.startMs <= pos }
    return PS(t, playing, pos, dur, id?.let { App.i.streams[it]?.format }.orEmpty(),
        lyrics.getOrNull(idx)?.text.orEmpty(), lyrics.getOrNull(idx + 1)?.text.orEmpty())
}

@Composable
fun MiniPlayer(ps: PS, onOpen: () -> Unit) {
    val t = ps.track ?: return
    val p = App.i.player
    Row(Modifier.fillMaxWidth().height(72.dp).glass(CircleShape, strong = true).clickable(onClick = onOpen).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Cover(t.thumb, 48.dp, 12)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(t.title, 16.sp, FontWeight.Bold, mod = Modifier.weight(1f, false)); Spacer(Modifier.width(8.dp))
                T(t.artist, 13.sp, color = Color.White.copy(.65f), mod = Modifier.weight(1f, false)) }
            T(ps.line.ifEmpty { "♪" }, 15.sp, FontWeight.Medium, Accent) }
        CircleBtn(Modifier.size(46.dp).clickable { if (p.isPlaying) p.pause() else p.play() }) { Icon(if (ps.playing) Ic.Pause else Ic.Play, size = 26.dp) }
        Box(Modifier.size(46.dp).clickable { p.seekToNext() }, contentAlignment = Alignment.Center) { Icon(Ic.Next, size = 26.dp) }
    }
}

@Composable
fun GlassNavBar(tab: Int, onTab: (Int) -> Unit) {
    val icons = listOf(Ic.Home, Ic.Search, Ic.Music, Ic.Sliders)
    BoxWithConstraints(Modifier.fillMaxWidth().height(76.dp).glass(CircleShape, strong = true)) {
        val itemW = maxWidth / 4
        val x by animateDpAsState(itemW * tab, spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow), label = "pill")
        // "tetesan" kaca yang bergeser dengan efek pegas
        Box(Modifier.offset(x = x).width(itemW).fillMaxHeight().padding(7.dp).glass(CircleShape))
        Row(Modifier.fillMaxSize()) { icons.forEachIndexed { i, ic ->
            Box(Modifier.weight(1f).fillMaxHeight().clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onTab(i) },
                contentAlignment = Alignment.Center) { Icon(ic, tint = if (i == tab) Color.White else Color.White.copy(.6f), size = 30.dp) } } }
    }
}

private fun fmt(ms: Long): String { val s = (ms / 1000).toInt(); return "%d:%02d".format(s / 60, s % 60) }

@Composable
fun FullPlayer(ps: PS, onClose: () -> Unit) {
    val t = ps.track ?: return
    val p = App.i.player
    var liked by remember(t.id) { mutableStateOf(App.i.store.isLiked(t.id)) }
    var drag by remember { mutableStateOf<Float?>(null) }
    val frac = drag ?: if (ps.dur > 0) (ps.pos.toFloat() / ps.dur).coerceIn(0f, 1f) else 0f
    Box(Modifier.fillMaxSize().background(Color(0xFF111114))
        .pointerInput(Unit) { detectDragGestures { _, d -> if (d.y > 40f) onClose() } }) {
        // latar: sampul diburamkan (blur nyata di Android 12+, di bawahnya cukup scrim gelap)
        AsyncImage(t.thumb, null, Modifier.fillMaxSize().blur(70.dp).alpha(.75f), contentScale = ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(.25f), Color.Black.copy(.75f)))))
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp).statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(top = 10.dp).width(48.dp).height(5.dp).clip(CircleShape).background(Color.White.copy(.5f)).clickable(onClick = onClose))
            Spacer(Modifier.weight(.6f))
            Cover(YtMusic.bigThumb(t.thumb), 320.dp, 28, Modifier.fillMaxWidth().aspectRatio(1f).size(320.dp))
            Spacer(Modifier.weight(.5f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { T(t.title, 26.sp, FontWeight.ExtraBold); T(t.artist, 18.sp, color = Color.White.copy(.65f)) }
                if (ps.format.isNotEmpty()) T(ps.format, 11.sp, FontWeight.Bold, mod = Modifier.border(1.dp, Color.White.copy(.7f), RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 3.dp))
                Spacer(Modifier.width(10.dp))
                CircleBtn(Modifier.size(46.dp).clickable { liked = App.i.store.toggleLike(t) }) { Icon(if (liked) Ic.HeartFill else Ic.Heart, if (liked) Color(0xFFFF5C7A) else Color.White, 26.dp) }
                Spacer(Modifier.width(8.dp))
                CircleBtn(Modifier.size(46.dp).clickable(onClick = onClose)) { Icon(Ic.Down, size = 26.dp) }
            }
            if (ps.line.isNotEmpty()) { Spacer(Modifier.height(14.dp)); T("♪  " + ps.line, 18.sp, FontWeight.SemiBold, Accent, lines = 2)
                if (ps.next.isNotEmpty()) T(ps.next, 15.sp, color = Color.White.copy(.5f)) }
            Spacer(Modifier.height(18.dp))
            // progress bar kaca yang bisa digeser
            BoxWithConstraints(Modifier.fillMaxWidth().height(28.dp).pointerInput(ps.dur) {
                detectTapGestures { o -> p.seekTo((o.x / size.width * ps.dur).toLong()) } }
                .pointerInput(ps.dur) { detectDragGestures(onDragEnd = { drag?.let { p.seekTo((it * ps.dur).toLong()) }; drag = null },
                    onDragCancel = { drag = null }) { c, _ -> drag = (c.position.x / size.width).coerceIn(0f, 1f) } },
                contentAlignment = Alignment.CenterStart) {
                Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(Color.White.copy(.22f)))
                Box(Modifier.width(maxWidth * frac).height(10.dp).clip(CircleShape).background(Color.White))
            }
            Row(Modifier.fillMaxWidth()) { T(fmt((frac * ps.dur).toLong()), 14.sp, color = Color.White.copy(.7f), mod = Modifier.weight(1f))
                T(fmt(ps.dur), 14.sp, color = Color.White.copy(.7f)) }
            Spacer(Modifier.weight(.4f))
            Row(Modifier.fillMaxWidth().height(92.dp).glass(CircleShape, true), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clickable { p.seekToPrevious() }, contentAlignment = Alignment.Center) { Icon(Ic.Prev, size = 40.dp) }
                CircleBtn(Modifier.size(70.dp).clickable { if (p.isPlaying) p.pause() else p.play() }) { Icon(if (ps.playing) Ic.Pause else Ic.Play, size = 44.dp) }
                Box(Modifier.size(64.dp).clickable { p.seekToNext() }, contentAlignment = Alignment.Center) { Icon(Ic.Next, size = 40.dp) }
            }
            Spacer(Modifier.weight(.5f))
        }
    }
}
