package com.tournament.user.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tournament.user.data.*
import androidx.compose.runtime.saveable.rememberSaveable

@Composable
fun LeaderboardScreen(onBack: (() -> Unit)?) {
    val periods = listOf("weekly" to "Weekly", "monthly" to "Monthly", "all" to "All-Time")
    var p by rememberSaveable { mutableStateOf("weekly") }
    val l = rememberLoader(p, 30000) { Repo.call { leaderboard(p) } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Leaderboard", onBack)
        Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0x33FFFFFF)).padding(6.dp)) {
            periods.forEach { (k, n) ->
                val on = p == k
                val bg by animateColorAsState(if (on) C.Accent else Color.Transparent, tween(200), label = "tab")
                Box(Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(14.dp)).background(bg).clickable { p = k }, Alignment.Center) { Bold(n, 15) }
            }
        }
        l.Show { r ->
            Box(Modifier.fillMaxSize()) {
                if (r.top.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Bold("No winners yet", 16, C.Muted) }
                else LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp)) {
                    item { Podium(r.top) }
                    item { Row(Modifier.fillMaxWidth().padding(vertical = 12.dp, horizontal = 8.dp)) { Bold("#", 13, C.Muted, modifier = Modifier.width(44.dp)); Bold("Player", 13, C.Muted, modifier = Modifier.weight(1f)); Bold("Earnings", 13, C.Muted) } }
                    itemsIndexed(r.top.drop(3)) { _, x ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Bold("${x.rank}", 15, C.Muted, modifier = Modifier.width(44.dp)); Avatar(x.avatar_url, 36); Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) { Bold(x.name, 15, maxLines = 1); Bold("${x.matches} Matches", 11, C.Muted) }
                            Bold(money(x.earnings), 16, C.Gold)
                        }
                    }
                }
                r.me?.let { m ->
                    Row(Modifier.align(Alignment.BottomCenter).padding(16.dp).fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color(0xFF141414)).border(1.dp, Color(0x559B4FE0), RoundedCornerShape(22.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Bold("${m.rank}", 18, C.Gold, modifier = Modifier.width(34.dp)); Avatar(m.avatar_url, 46); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) { Bold("You", 17); Bold("${m.matches} Matches Played", 11, C.Muted) }
                        Column(horizontalAlignment = Alignment.End) { Bold("Earnings", 10, C.Muted); Bold(money(m.earnings), 19, C.Gold) }
                    }
                }
            }
        }
    }
}

@Composable
fun Avatar(url: String?, size: Int, ring: Color = C.Gold) {
    Box(Modifier.size(size.dp).clip(CircleShape).background(Color.Black).border(2.dp, ring, CircleShape), Alignment.Center) {
        if (url != null) AsyncImage(url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Filled.EmojiEvents, null, tint = ring, modifier = Modifier.size((size / 2).dp))
    }
}

@Composable
private fun Podium(top: List<LeaderRow>) {
    val glow by rememberInfiniteTransition(label = "g").animateFloat(.96f, 1.04f, infiniteRepeatable(tween(1200), RepeatMode.Reverse), label = "g")
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
        listOf(1, 0, 2).forEach { i ->
            val x = top.getOrNull(i)
            val first = i == 0; val ring = when (i) { 0 -> C.Gold; 1 -> C.Silver; else -> C.Bronze }; val sz = if (first) 96 else 74
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                if (x == null) { Spacer(Modifier.height(sz.dp)); return@Column }
                if (first) Bold("👑", 30)
                Box(Modifier.scale(if (first) glow else 1f)) {
                    Box(Modifier.size((sz + 18).dp).background(Brush.radialGradient(listOf(ring.copy(alpha = .45f), Color.Transparent)), CircleShape), Alignment.Center) { Avatar(x.avatar_url, sz, ring) }
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.clip(RoundedCornerShape(50)).background(ring).padding(horizontal = 12.dp, vertical = 2.dp)) { Bold("#${i + 1}", 12, Color.Black) }
                Spacer(Modifier.height(4.dp)); Bold(x.name, if (first) 17 else 14, maxLines = 1)
                Bold("${x.matches} Matches", 11, C.Muted); Bold(money(x.earnings), if (first) 20 else 16, C.Gold)
            }
        }
    }
}
