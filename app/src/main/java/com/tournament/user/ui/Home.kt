package com.tournament.user.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tournament.user.data.*
import kotlinx.coroutines.delay
import androidx.compose.runtime.saveable.rememberSaveable

private data class Tab(val name: String, val icon: ImageVector)
private val tabs = listOf(Tab("Home", Icons.Filled.Home), Tab("My Matches", Icons.Filled.SportsEsports), Tab("Leaderboard", Icons.Filled.EmojiEvents), Tab("Wallet", Icons.Filled.AccountBalanceWallet), Tab("Profile", Icons.Filled.Person))

@Composable
fun MainScreen(nav: (String) -> Unit, onLogout: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val upd = rememberLoader("upd") { Repo.call { update("user", com.tournament.user.BuildConfig.VERSION_CODE) } }
    var dismissed by remember { mutableStateOf(false) }
    val uri = LocalUriHandler.current
    (upd.state.value as? UiState.Ok)?.data?.update?.let { u ->
        if (!dismissed) AlertDialog(onDismissRequest = { if (u.force_update == 0) dismissed = true }, containerColor = C.Card,
            title = { Bold("Update ${u.version_name}", 18) }, text = { Bold(u.notes ?: "A new version is available.", 14, C.Muted) },
            confirmButton = { TextButton({ uri.openUri(u.url) }) { Bold("Update", 15, C.Accent) } },
            dismissButton = { if (u.force_update == 0) TextButton({ dismissed = true }) { Bold("Later", 15, C.Muted) } })
    }
    Scaffold(containerColor = Color.Transparent, bottomBar = {
        NavigationBar(containerColor = Color(0xF2140726)) {
            tabs.forEachIndexed { i, t ->
                NavigationBarItem(selected = tab == i, onClick = { tab = i }, icon = { Icon(t.icon, t.name) }, label = { Bold(t.name, 10) },
                    colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, indicatorColor = C.Accent, unselectedIconColor = C.Muted))
            }
        }
    }) { pad ->
        GradientBg(Modifier.padding(bottom = pad.calculateBottomPadding())) {
            AnimatedContent(tab, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "tabs") { t ->
                when (t) {
                    0 -> HomeTab(nav)
                    1 -> MyMatchesScreen(nav)
                    2 -> LeaderboardScreen(null)
                    3 -> WalletScreen(nav)
                    else -> ProfileScreen(nav, onLogout)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeTab(nav: (String) -> Unit) {
    val cats = rememberLoader("cats", 20000) { Repo.call { categories() } }
    val contentL = rememberLoader("content") { Repo.call { content() } }
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxSize()) {
        TopBar((contentL.state.value as? UiState.Ok)?.data?.settings?.get("app_name") ?: "Legends Club", null) {
            IconButton({ nav("notifications") }) { Icon(Icons.Filled.Notifications, null, tint = Color.White) }
        }
        cats.Show { res ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                (contentL.state.value as? UiState.Ok)?.data?.sliders?.takeIf { it.isNotEmpty() }?.let { sl ->
                    item {
                        val ps = rememberPagerState { sl.size }
                        LaunchedEffect(sl.size) { while (sl.size > 1) { delay(4000); ps.animateScrollToPage((ps.currentPage + 1) % sl.size) } }
                        HorizontalPager(ps, Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp))) { i ->
                            AsyncImage(sl[i].image_url, null, Modifier.fillMaxSize().clickable(enabled = sl[i].link != null) { sl[i].link?.let(uri::openUri) }, contentScale = ContentScale.Crop)
                        }
                    }
                }
                item { Bold("Tournaments", 20) }
                items(res.categories.chunked(2)) { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        row.forEach { c -> Box(Modifier.weight(1f)) { CategoryCard(c) { nav("list/${c.ckey}/${android.net.Uri.encode(c.title)}") } } }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(c: Category, onClick: () -> Unit) = Card2(onClick = onClick) {
    Box(Modifier.fillMaxWidth().height(70.dp), Alignment.Center) {
        if (c.image_url != null) AsyncImage(c.image_url, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        else Icon(Icons.Filled.SportsEsports, null, tint = C.Accent, modifier = Modifier.size(52.dp))
    }
    Spacer(Modifier.height(10.dp)); Bold(c.title, 16, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    Bold("${c.open_count} open", 12, if (c.open_count > 0) C.Green else C.Muted, align = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

@Composable
fun StatusChip(status: String) {
    val (c, t) = when (status) { "open" -> C.Green to "OPEN"; "locked" -> C.Bronze to "FULL"; "live" -> C.Red to "LIVE"; "completed" -> C.Muted to "DONE"; else -> C.Muted to status.uppercase() }
    Box(Modifier.clip(RoundedCornerShape(50)).background(c.copy(alpha = .2f)).padding(horizontal = 10.dp, vertical = 3.dp)) { Bold(t, 11, c) }
}

@Composable
fun TournamentListScreen(ckey: String, title: String, nav: (String) -> Unit, onBack: () -> Unit) {
    var filter by remember { mutableStateOf<String?>(null) }
    val l = rememberLoader(ckey to filter, 15000) { Repo.call { tournaments(ckey, filter) } }
    GradientBg { Column(Modifier.fillMaxSize()) {
        TopBar(title, onBack)
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null to "All", "open" to "Open", "live" to "Live", "completed" to "Done").forEach { (k, n) ->
                FilterChip(filter == k, { filter = k }, { Bold(n, 13) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Accent))
            }
        }
        l.Show { res ->
            if (res.tournaments.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Bold("No matches yet", 16, C.Muted) }
            else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(res.tournaments, key = { it.id }) { t ->
                    Card2(onClick = { nav("players/${t.id}") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Bold("#${t.code}", 15, C.Accent); Spacer(Modifier.weight(1f)); StatusChip(t.status) }
                        Spacer(Modifier.height(6.dp)); Bold(t.title, 17)
                        Spacer(Modifier.height(8.dp))
                        Row { Bold("${dateOf(t.start_time)} · ${timeOf(t.start_time)}", 13, C.Muted); Spacer(Modifier.weight(1f)); Bold("${t.joined}/${t.max_slots}", 13, C.Muted) }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column { Bold("ENTRY", 10, C.Muted); Bold(money(t.entry_fee), 16, C.Gold) }
                            Spacer(Modifier.width(24.dp)); Column { Bold("PRIZE POOL", 10, C.Muted); Bold(money(t.prize_pool), 16, C.Green) }
                            Spacer(Modifier.weight(1f))
                            if (t.status == "open") Button({ nav("join/${t.id}") }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = C.Accent)) { Bold("Join", 14) }
                        }
                    }
                }
            }
        }
    } }
}
