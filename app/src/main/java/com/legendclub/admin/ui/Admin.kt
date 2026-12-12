package com.legendclub.admin.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.gson.JsonObject
import com.legendclub.admin.AutoDepositService
import com.legendclub.admin.data.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable

private object Ind { val bg = Color(0xFF070711); val card = Color(0xFF1E1D2F); val key = Color(0xFF262638); val accent = Color(0xFF7169F8); val accent2 = Color(0xFF4F46E5); val muted = Color(0xFF9694B5) }
private fun String.spaced() = this

// ---------------- Welcome + PIN (indigo, like the web admin) ----------------
@Composable
fun WelcomeScreen(onEnter: () -> Unit) = Box(Modifier.fillMaxSize().background(Ind.bg).background(Brush.radialGradient(listOf(Ind.accent2.copy(alpha = 0.28f), Color.Transparent), radius = 1100f)), Alignment.Center) {
    Column(Modifier.fillMaxWidth(0.86f).clip(RoundedCornerShape(40.dp)).background(Ind.card).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(40.dp)).padding(horizontal = 26.dp, vertical = 34.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(84.dp).shadow(18.dp, RoundedCornerShape(26.dp), ambientColor = Ind.accent, spotColor = Ind.accent).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Ind.accent, Ind.accent2))), Alignment.Center) { Icon(Icons.Filled.SportsEsports, null, tint = Color.White, modifier = Modifier.size(46.dp)) }
        Spacer(Modifier.height(16.dp)); Bold("OFFICIAL MANAGEMENT PORTAL", 12, Ind.accent, letterSpacing = 3f)
        Spacer(Modifier.height(8.dp)); Row { Bold("LEGEND ", 34, Color.White, weight = FontWeight.Black); Bold("CLUB", 34, Ind.accent, weight = FontWeight.Black) }
        Spacer(Modifier.height(10.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.width(56.dp).height(2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Ind.accent)))); Icon(Icons.Filled.WorkspacePremium, null, tint = Ind.accent, modifier = Modifier.padding(horizontal = 10.dp).size(24.dp)); Box(Modifier.width(56.dp).height(2.dp).background(Brush.horizontalGradient(listOf(Ind.accent, Color.Transparent)))) }
        Spacer(Modifier.height(20.dp)); Bold("Welcome Back, Admin", 26, Color.White); Bold("Your tournament management starts here.", 14, Ind.muted, align = TextAlign.Center, weight = FontWeight.Normal)
        Spacer(Modifier.height(20.dp)); Row(Modifier.clip(RoundedCornerShape(50)).background(Ind.bg.copy(alpha = 0.6f)).border(1.dp, Ind.accent.copy(alpha = 0.3f), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Shield, null, tint = Ind.accent, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(8.dp)); Bold("SECURE ADMIN ACCESS", 12, Ind.accent, letterSpacing = 2f) }
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth().height(58.dp).shadow(14.dp, RoundedCornerShape(18.dp), ambientColor = Ind.accent, spotColor = Ind.accent).clip(RoundedCornerShape(18.dp)).background(Brush.horizontalGradient(listOf(Ind.accent, Ind.accent2))).clickable(onClick = onEnter), Arrangement.Center, Alignment.CenterVertically) {
            Bold("ENTER ADMIN PANEL", 15, Color.White, letterSpacing = 1.5f); Spacer(Modifier.width(10.dp)); Icon(Icons.AutoMirrored.Filled.ArrowForward, null, tint = Color.White) }
        Spacer(Modifier.height(18.dp)); Bold("LEGEND CLUB  •  ADMINISTRATION", 11, Ind.muted, letterSpacing = 2f, weight = FontWeight.Normal)
    }
}

@Composable
fun LoginScreen(onOk: () -> Unit) {
    var pin by remember { mutableStateOf("") }; var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    fun submit(p: String) { busy = true; err = null; scope.launch { Repo.call { login(p) }.onSuccess { onOk() }.onFailure { err = it.message; pin = "" }; busy = false } }
    fun press(k: String) { if (busy) return; if (k == "<") { pin = pin.dropLast(1); return }; if (pin.length < 4) { pin += k; if (pin.length == 4) submit(pin) } }
    Box(Modifier.fillMaxSize().background(Ind.bg).background(Brush.radialGradient(listOf(Ind.accent2.copy(alpha = 0.22f), Color.Transparent), radius = 1100f)), Alignment.Center) {
        Column(Modifier.fillMaxWidth(0.86f).clip(RoundedCornerShape(36.dp)).background(Ind.card).border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(36.dp)).padding(vertical = 30.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(70.dp).shadow(16.dp, RoundedCornerShape(22.dp), ambientColor = Ind.accent, spotColor = Ind.accent).clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Ind.accent, Ind.accent2))), Alignment.Center) { Icon(Icons.Filled.Shield, null, tint = Color.White, modifier = Modifier.size(38.dp)) }
            Spacer(Modifier.height(10.dp)); Row { Bold("LEGEND ", 26, Color.White, weight = FontWeight.Black); Bold("ADMIN", 26, Ind.accent, weight = FontWeight.Black) }
            Spacer(Modifier.height(16.dp)); Bold("SECURITY ACCESS", 18, Ind.accent, letterSpacing = 3f); Bold("Enter your 4-digit admin PIN to continue", 13, Ind.muted, align = TextAlign.Center, weight = FontWeight.Normal)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) { repeat(4) { i -> val on = i < pin.length
                val c by animateColorAsState(if (on) Ind.accent else Color(0xFF3A3A50), tween(150), label = "d"); val s by androidx.compose.animation.core.animateFloatAsState(if (on) 1.25f else 1f, tween(150), label = "s")
                Box(Modifier.size(15.dp).graphicsLayer { scaleX = s; scaleY = s }.background(c, CircleShape)) } }
            Box(Modifier.height(34.dp), Alignment.Center) { if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = Ind.accent, strokeWidth = 2.dp) else err?.let { Bold(it, 12, Color(0xFFFF6B81), align = TextAlign.Center) } }
            listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "<")).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.padding(vertical = 7.dp)) { row.forEach { k ->
                    Box(Modifier.width(74.dp).height(56.dp).clip(RoundedCornerShape(18.dp)).background(if (k.isEmpty()) Color.Transparent else Ind.key).border(1.dp, if (k.isEmpty()) Color.Transparent else Color.White.copy(alpha = 0.05f), RoundedCornerShape(18.dp)).clickable(enabled = k.isNotEmpty() && !busy) { press(k) }, Alignment.Center) {
                        if (k == "<") Icon(Icons.AutoMirrored.Filled.Backspace, null, tint = Color(0xFFFF6B81)) else Bold(k, 22, Color.White) } } }
            }
            Spacer(Modifier.height(10.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.Lock, null, tint = Ind.accent, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(6.dp)); Bold("Protected admin area", 13, Ind.muted, weight = FontWeight.Normal) }
        }
    }
}

// ---------------- Shell: Home / Shop / Theme ----------------
private val adminNav = listOf(NavItem(Icons.Outlined.Home, "Home"), NavItem(Icons.Outlined.Storefront, "Shop"), NavItem(Icons.Outlined.Palette, "Theme"))

@Composable
fun AdminMain(nav: (String) -> Unit, onLogout: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { if (Session.smsEnabled) com.legendclub.admin.SmsForwarder.flush(); Repo.call { get("admin/settings") }.onSuccess { r -> val s = r.obj("settings"); if (s.str("theme_primary").isNotBlank()) Theme.apply(s.str("theme_primary"), s.str("theme_light") == "1") } }
    Box(Modifier.fillMaxSize()) {
        GradientBg { Column(Modifier.fillMaxSize()) {
            AdminHeader(nav, onLogout)
            AnimatedContent(tab, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "t") { t -> when (t) { 0 -> DashboardTab(nav); 1 -> ListPane("shop_items"); else -> ThemeTab() } }
        } }
        PillNav(adminNav, tab, { tab = it }, Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun AdminHeader(nav: (String) -> Unit, onLogout: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Column { Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 18.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).shadow(8.dp, CircleShape, ambientColor = C.Accent, spotColor = C.Accent).background(C.Accent, CircleShape)); Spacer(Modifier.width(12.dp))
        Bold("LEGEND.ADMIN", 26, modifier = Modifier.weight(1f), weight = FontWeight.Black)
        Box { Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1A1A1C)).border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp)).clickable { menu = true }, Alignment.Center) { Icon(Icons.Filled.MoreVert, null, tint = Color.White) }
            DropdownMenu(menu, { menu = false }, modifier = Modifier.background(Color(0xFF110508))) {
                listOf(Triple("Admin", Icons.Filled.ManageAccounts, "users"), Triple("Shop Admin", Icons.Filled.Storefront, "shop"), Triple("Edit", Icons.Filled.Edit, "edit")).forEach { (n, ic, r) ->
                    DropdownMenuItem({ Bold(n, 18, weight = FontWeight.Medium) }, { menu = false; nav(r) }, leadingIcon = { Icon(ic, null, tint = C.Accent) }) } } }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF3A1215)).clickable { AutoDepositService.stop(androidx.compose.ui.platform.LocalContext.current); Session.logout(); onLogout() }, Alignment.Center) { Icon(Icons.Filled.PowerSettingsNew, null, tint = Color(0xFFFF4D4D)) }
    }; HorizontalDivider(color = C.Line.copy(alpha = 0.3f)) }
}

private class Tile(val icon: ImageVector, val label: String, val route: String, val tint: Color)
@Composable
fun DashboardTab(nav: (String) -> Unit) {
    val l = rememberLoader("dash", 15000) { Repo.call { get("admin/dashboard") } }
    val core = listOf(Tile(Icons.Filled.SportsEsports, "Matches", "matches", Color(0xFFE11D48)), Tile(Icons.Filled.Layers, "Categories", "categories", Color(0xFF29B6F6)), Tile(Icons.Filled.Groups, "Users", "users", Color(0xFF22C55E)),
        Tile(Icons.Filled.EmojiEvents, "Results", "results", Color(0xFFF5B800)), Tile(Icons.Filled.MenuBook, "Rule Categories", "rule_cats", Color(0xFF06B6D4)), Tile(Icons.Filled.AccountBalanceWallet, "Withdrawals", "money", Color(0xFFEF4444)))
    val conf = listOf(Tile(Icons.Filled.Tune, "App Settings", "settings", Color(0xFFF5B800)), Tile(Icons.Filled.PhotoLibrary, "Sliders", "sliders", Color(0xFFD946EF)), Tile(Icons.Filled.Send, "Notify", "notify", Color(0xFFD97706)),
        Tile(Icons.Filled.CloudDownload, "App Update", "update", Color(0xFF22C55E)), Tile(Icons.Filled.SupportAgent, "Support & Social", "support_social", Color(0xFFF43F5E)), Tile(Icons.Filled.VpnKey, "Change PIN", "change_pin", Color(0xFFFF2D55)))
    l.Show { r ->
        val s = r.obj("stats")
        LazyColumn(contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 150.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                val shape = RoundedCornerShape(30.dp)
                Column(Modifier.fillMaxWidth().shadow(14.dp, shape, ambientColor = C.Accent, spotColor = C.Accent).clip(shape).background(Brush.linearGradient(listOf(C.Accent, C.AccentDark))).padding(28.dp)) {
                    Bold(s.str("users"), 56, Color.White, weight = FontWeight.Black); Bold("Total Registered Users", 18, Color.White, weight = FontWeight.Medium)
                    Spacer(Modifier.height(12.dp)); Row(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.16f)).padding(horizontal = 18.dp, vertical = 8.dp)) { Bold("Banned ", 17, Color.White, weight = FontWeight.Normal); Bold(s.str("banned"), 17, Color.White) }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Chip2("Deposits ${s.str("pending_deposits")}"); Chip2("Withdrawals ${s.str("pending_withdrawals")}"); Chip2("Live ${s.str("open_tournaments")}") }
                }
            }
            item { Bold("CORE MODULES", 16, C.Muted, letterSpacing = 2f, modifier = Modifier.padding(start = 4.dp, top = 8.dp)) }
            items(core.chunked(2)) { row -> Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { row.forEach { tl -> Box(Modifier.weight(1f)) { TileCard(tl) { nav(tl.route) } } } } }
            item { Bold("CONFIGURATION", 16, C.Muted, letterSpacing = 2f, modifier = Modifier.padding(start = 4.dp, top = 8.dp)) }
            items(conf.chunked(2)) { row -> Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { row.forEach { tl -> Box(Modifier.weight(1f)) { TileCard(tl) { nav(tl.route) } } } } }
        }
    }
}
@Composable private fun Chip2(t: String) = Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.12f)).padding(horizontal = 12.dp, vertical = 5.dp)) { Bold(t, 13, Color.White, weight = FontWeight.Medium) }
@Composable
private fun TileCard(t: Tile, onClick: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(C.Tile.copy(alpha = 0.55f)).border(1.dp, Color.White.copy(alpha = 0.05f), shape).clickable(onClick = onClick).padding(vertical = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(70.dp).clip(RoundedCornerShape(20.dp)).background(t.tint.copy(alpha = 0.22f)), Alignment.Center) { Icon(t.icon, null, tint = t.tint, modifier = Modifier.size(34.dp)) }
        Spacer(Modifier.height(12.dp)); Bold(t.label, 18, weight = FontWeight.SemiBold)
    }
}

// ---------------- Theme page ----------------
private class ThemeOpt(val name: String, val hex: String, val light: Boolean = false)
private val themes = listOf(ThemeOpt("Neon Purple", "#A855F7"), ThemeOpt("Pastel Green", "#16A34A"), ThemeOpt("Blueberry", "#4F6EE8"), ThemeOpt("Haiti", "#5B5775"), ThemeOpt("iPhone Black Glass", "#2B2D31"),
    ThemeOpt("iPhone White Glass", "#E8EEFC", true), ThemeOpt("Ocean Cyan", "#06B6D4"), ThemeOpt("Sunset Orange", "#F97316"), ThemeOpt("Rose Pink", "#FF4D8D"), ThemeOpt("Crimson Red", "#E11D48"),
    ThemeOpt("Gold Luxury", "#F5B800"), ThemeOpt("Aurora Teal", "#14B8A6"), ThemeOpt("Midnight Indigo", "#6366F1"))
private fun hexOf(c: Color) = "#%02X%02X%02X".format((c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt())

@Composable
fun ThemeTab() {
    val scope = rememberCoroutineScope()
    var sel by remember { mutableStateOf(hexOf(Theme.primary)) }; var light by remember { mutableStateOf(Theme.light) }
    val custom = remember { mutableStateListOf<String>() }; var edit by remember { mutableStateOf(false) }; var msg by remember { mutableStateOf<String?>(null) }
    val mixed = remember(custom.toList()) { if (custom.isEmpty()) null else { val cs = custom.map { android.graphics.Color.parseColor(it) }; "#%02X%02X%02X".format(cs.sumOf { android.graphics.Color.red(it) } / cs.size, cs.sumOf { android.graphics.Color.green(it) } / cs.size, cs.sumOf { android.graphics.Color.blue(it) } / cs.size) } }
    LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 150.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Bold("App Theme", 32, modifier = Modifier.padding(start = 6.dp)) }
        item { Card2(padding = 18) {
            Bold("App Theme", 22, C.Accent); Bold("Tap a theme. It changes the whole user app and this admin app.", 14, C.Muted, weight = FontWeight.Normal); Spacer(Modifier.height(12.dp))
            themes.chunked(2).forEach { row -> Row(Modifier.padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) { row.forEach { th ->
                val on = sel.equals(th.hex, true) && light == th.light
                Row(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(C.Tile).border(if (on) 2.dp else 1.dp, if (on) C.Accent else Color.White.copy(alpha = 0.05f), RoundedCornerShape(16.dp)).clickable { sel = th.hex; light = th.light }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(Color(android.graphics.Color.parseColor(th.hex)), CircleShape).border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape)); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) { Bold(th.name, 16, weight = FontWeight.SemiBold); Bold(if (th.light) "Light" else "Dark", 13, C.Muted, weight = FontWeight.Normal) }
                    if (on) Icon(Icons.Filled.Check, null, tint = C.Accent) }
                }; if (row.size == 1) Spacer(Modifier.weight(1f)) } }
        } }
        item { Card2(padding = 18) {
            Bold("Custom Theme", 22, C.Accent); Bold("Add up to 5 colours and they mix into one theme colour.", 14, C.Muted, weight = FontWeight.Normal); Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                custom.forEachIndexed { i, c -> Box(Modifier.size(56.dp).background(Color(android.graphics.Color.parseColor(c)), CircleShape).border(2.dp, Color.White.copy(alpha = 0.3f), CircleShape).clickable { custom.removeAt(i) }, Alignment.TopEnd) { Icon(Icons.Filled.Close, null, tint = Color.White, modifier = Modifier.size(16.dp).background(Color.Black, CircleShape)) } }
                if (custom.size < 5) Box(Modifier.size(56.dp).border(1.dp, C.Muted, CircleShape).clickable { edit = true }, Alignment.Center) { Icon(Icons.Filled.Add, null, tint = C.Muted) } }
            mixed?.let { m -> Spacer(Modifier.height(12.dp)); Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Tile).clickable { sel = m }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).background(Color(android.graphics.Color.parseColor(m)), RoundedCornerShape(14.dp))); Spacer(Modifier.width(14.dp)); Column { Bold(m, 22); Bold("Mix of ${custom.size} colours. Tap to use.", 14, C.Muted, weight = FontWeight.Normal) } } }
            Spacer(Modifier.height(14.dp)); Row(verticalAlignment = Alignment.CenterVertically) { Bold("Mode", 18, modifier = Modifier.weight(1f))
                Row(Modifier.clip(RoundedCornerShape(12.dp)).border(1.dp, C.Line, RoundedCornerShape(12.dp))) { listOf(false to "Dark", true to "Light").forEach { (v, n) -> Box(Modifier.background(if (light == v) C.Accent else Color.Transparent).clickable { light = v }.padding(horizontal = 22.dp, vertical = 10.dp)) { Bold(n, 16, if (light == v) Color.White else C.Muted) } } } }
            Spacer(Modifier.height(14.dp)); msg?.let { Bold(it, 14, if (it == "Applied") C.Green else C.Red); Spacer(Modifier.height(6.dp)) }
            PrimaryButton("APPLY TO WHOLE APP") { Theme.apply(sel, light); scope.launch { Repo.call { put("admin/settings", mapOf("theme_primary" to sel, "theme_light" to if (light) "1" else "0")) }.onSuccess { msg = "Applied" }.onFailure { msg = it.message } } }
        } }
    }
    if (edit) FormDialog("Add colour", listOf("Hex colour (e.g. #FF3366)"), "Add", listOf("#"), onOk = { v -> edit = false; val h = v[0].trim().let { if (it.startsWith("#")) it else "#$it" }; try { android.graphics.Color.parseColor(h); custom.add(h.uppercase()) } catch (_: Exception) { msg = "Invalid colour" } }, onNo = { edit = false })
}

// ---------------- Pages opened from the dashboard ----------------
@Composable fun Page(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) = GradientBg { Column(Modifier.fillMaxSize().imePadding()) { TopBar(title, onBack); content() } }

@Composable
fun UsersScreen(onBack: () -> Unit) {
    var q by remember { mutableStateOf("") }; var query by remember { mutableStateOf("") }
    LaunchedEffect(q) { delay(400); query = q }
    val l = rememberLoader(query) { Repo.call { get("admin/users", mapOf("q" to query)) } }
    var msg by remember { mutableStateOf<String?>(null) }; val act = rememberAction({ l.reload() }) { msg = it }
    var dlg by remember { mutableStateOf<Pair<String, JsonObject>?>(null) }
    Page("Users", onBack) {
        Box(Modifier.padding(16.dp, 12.dp)) { Field(q, { q = it }, "Search user name, email, uid...", leading = Icons.Filled.Search) }
        Row(Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF111B2E)).border(1.dp, Color(0xFF1E3A5F), RoundedCornerShape(16.dp)).padding(14.dp)) {
            Icon(Icons.Filled.Lock, null, tint = Color(0xFF60A5FA), modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Bold("Passwords are never stored or shown. Firebase keeps them encrypted, even the admin cannot read them. If a player forgot the password, use Send reset link on their card.", 13, Color(0xFF93C5FD), weight = FontWeight.Normal) }
        msg?.let { Bold(it, 13, if (it == "Done") C.Green else C.Red, modifier = Modifier.padding(16.dp, 6.dp)) }
        l.Show { r -> LazyColumn(contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items(r.arr("users"), key = { it.str("id") }) { u -> val banned = u.str("status") == "banned"
                Card2(padding = 18) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(58.dp).clip(CircleShape).border(2.dp, C.Accent, CircleShape).background(C.Tile), Alignment.Center) { Bold(u.str("username").take(1).uppercase(), 24, C.Accent) }
                        Spacer(Modifier.width(12.dp)); Column { Bold(u.str("username"), 22); Bold("HB #${u.str("hb")}", 16, Color(0xFFF48FB1)) } }
                    Spacer(Modifier.height(10.dp))
                    listOf("Email:" to u.str("email"), "Phone:" to u.str("phone"), "Game UID:" to u.str("game_uid"), "Joined:" to dateOf(u.str("created_at")), "ID:" to u.str("id")).forEach { (k, v) -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Bold(k, 15, C.Muted, Modifier.weight(1f), weight = FontWeight.Normal); Bold(v, 15, weight = FontWeight.Medium, maxLines = 1) } }
                    if (banned) Bold("BANNED: ${u.str("ban_reason")}", 13, C.Red)
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF232335)).padding(14.dp), Arrangement.SpaceBetween) {
                        Column { Bold("Deposit", 13, C.Muted, weight = FontWeight.Normal); Bold("৳${u.str("deposit").toDoubleOrNull()?.toLong() ?: 0}", 22, C.Green) }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) { Bold("Winning", 13, C.Muted, weight = FontWeight.Normal); Bold("৳${u.str("winning").toDoubleOrNull()?.toLong() ?: 0}", 22, C.Gold) }
                        Column(horizontalAlignment = Alignment.End) { Bold("Total", 13, C.Muted, weight = FontWeight.Normal); Bold("৳${u.str("balance").toDoubleOrNull()?.toLong() ?: 0}", 22) } }
                    Spacer(Modifier.height(14.dp)); HorizontalDivider(color = Color.White.copy(alpha = 0.06f)); Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.weight(1f)) { PrimaryButton("EDIT BALANCE", gradient = false) { dlg = "balance" to u } }
                        Box(Modifier.weight(1f)) { Box(Modifier.fillMaxWidth().height(54.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF3A1B1E)).clickable { if (banned) act { post("admin/users/${u.str("id")}/unban") } else dlg = "ban" to u }, Alignment.Center) { Bold(if (banned) "UNBAN" else "BAN", 17, Color(0xFFFF4D4D)) } } }
                    Spacer(Modifier.height(10.dp)); Row(Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF1B1B26)).clickable { dlg = "reset" to u }, Arrangement.Center, Alignment.CenterVertically) { Icon(Icons.Filled.Email, null, tint = C.Muted, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Bold("SEND PASSWORD RESET LINK", 15, C.Muted) }
                    Spacer(Modifier.height(10.dp)); Row(Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(14.dp)).background(Color(0xFF3A1B1E)).clickable { dlg = "remove" to u }, Arrangement.Center, Alignment.CenterVertically) { Icon(Icons.Filled.PersonRemove, null, tint = Color(0xFFFF4D4D), modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Bold("REMOVE ACCOUNT", 15, Color(0xFFFF4D4D)) }
                    Spacer(Modifier.height(8.dp)); Bold("Message this player", 14, C.Accent, Modifier.clickable { dlg = "notify" to u }.padding(4.dp))
                } } } }
    }
    dlg?.let { (k, u) -> val id = u.str("id"); val close = { dlg = null }
        when (k) {
            "ban" -> FormDialog("Ban ${u.str("username")}", listOf("Reason"), "Ban", onOk = { v -> close(); act { post("admin/users/$id/ban", mapOf("reason" to v[0])) } }, onNo = close)
            "balance" -> FormDialog("Edit balance", listOf("Deposit ৳", "Winning ৳"), "Save", listOf(u.str("deposit"), u.str("winning")), onOk = { v -> close(); act { post("admin/users/$id/balance", mapOf("deposit" to v[0], "winning" to v[1])) } }, onNo = close)
            "reset" -> Confirm("Send reset link?", "A password reset email goes to ${u.str("email")}.", "Send", { close(); act { post("admin/users/$id/reset") } }, close)
            "remove" -> Confirm("Remove account?", "This deletes ${u.str("username")}'s profile and balance. They can no longer use the app. This cannot be undone.", "Remove", { close(); act { post("admin/users/$id/remove") } }, close)
            "notify" -> FormDialog("Message ${u.str("username")}", listOf("Title", "Message"), "Send", onOk = { v -> close(); act { post("admin/notify", mapOf("user_id" to id, "title" to v[0], "body" to v[1])) } }, onNo = close)
        } }
}

@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val l = rememberLoader("catsadm") { Repo.call { get("admin/categories") } }
    var msg by remember { mutableStateOf<String?>(null) }; val act = rememberAction({ l.reload() }) { msg = it }
    var edit by remember { mutableStateOf<JsonObject?>(null) }; var add by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }; var team by remember { mutableStateOf("1") }; var img by remember { mutableStateOf("") }
    val pick = rememberUploader(aspects = listOf("2.4:1" to 2.4f, "16:9" to 16f / 9f, "1:1" to 1f)) { r -> r.onSuccess { img = it }.onFailure { msg = it.message } }
    Page("Categories", onBack) {
        Row(Modifier.padding(16.dp)) { Box(Modifier.weight(1f)) { PrimaryButton("+ Add category") { title = ""; team = "1"; img = ""; edit = null; add = true } } }
        msg?.let { Bold(it, 13, if (it == "Done") C.Green else C.Red, modifier = Modifier.padding(horizontal = 16.dp)) }
        l.Show { r -> LazyColumn(contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { items(r.arr("categories"), key = { it.str("id") }) { c ->
            Card2 { Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(width = 96.dp, height = 44.dp).clip(RoundedCornerShape(10.dp)).background(C.Tile)) { if (c.str("image_url").isNotBlank()) AsyncImage(c.str("image_url"), null, Modifier.fillMaxSize(), contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
                Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Bold(c.str("title"), 19); Bold("Team size ${c.str("team_size")}", 13, C.Muted, weight = FontWeight.Normal) }
                SmallBtn("Edit") { title = c.str("title"); team = c.str("team_size"); img = c.str("image_url"); edit = c; add = true }; Spacer(Modifier.width(6.dp)); SmallBtn("Delete", C.Red) { act { delete("admin/categories/${c.str("id")}") } } } } } } }
    }
    if (add) AlertDialog(onDismissRequest = { add = false }, containerColor = C.Card, title = { Bold(if (edit == null) "New category" else "Edit category", 20) }, text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Field(title, { title = it }, "Title (e.g. BR SOLO)"); Field(team, { team = it }, "Team size (1 solo, 2 duo, 4 squad)", keyboard = KeyboardType.Number)
        OutlinedButton(pick, Modifier.fillMaxWidth()) { Bold(if (img.isBlank()) "Pick image (crop)" else "Image ready ✔", 14) }; Field(img, { img = it }, "or image link") } },
        confirmButton = { TextButton({ add = false; act { post("admin/categories", mapOf("id" to (edit?.str("id") ?: ""), "title" to title, "team_size" to team, "image_url" to img, "sort" to (edit?.str("sort") ?: ""))) } }) { Bold("Save", 16, C.Accent) } }, dismissButton = { TextButton({ add = false }) { Bold("Cancel", 16, C.Muted) } })
}

@Composable
fun ResultsListScreen(nav: (String) -> Unit, onBack: () -> Unit) {
    val l = rememberLoader("reslist", 15000) { Repo.call { get("admin/tournaments") } }
    Page("Results", onBack) { l.Show { r ->
        val list = r.arr("tournaments").filter { it.str("status") != "cancelled" && it.int("joined") > 0 }
        if (list.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Bold("No matches with players yet", 17, C.Muted, weight = FontWeight.Normal) }
        else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { items(list, key = { it.int("id") }) { t -> val done = t.str("status") == "completed"
            Card2(onClick = { if (!done) nav("tresults/${t.int("id")}") }) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Bold("#${t.str("code")} ${t.str("title")}", 19); Bold("${t.str("category")} · ${t.str("joined")} players · ${dateTimeShort(t.str("start_time"))}", 13, C.Muted, weight = FontWeight.Normal) }
                Bold(if (done) "PUBLISHED" else "PUBLISH", 13, if (done) C.Green else C.Accent) } } } }
    } }
}

@Composable
fun RuleCatsScreen(onBack: () -> Unit) = Page("Rule Categories", onBack) { ListPane("rule_categories") }
@Composable
fun SlidersScreen(onBack: () -> Unit) = Page("Sliders", onBack) { ListPane("sliders") }

/** One generic settings form: every row is a key stored under app_settings (user app reads the same keys). */
@Composable
fun SettingsFormScreen(title: String, keys: List<Pair<String, String>>, onBack: () -> Unit, extra: @Composable ColumnScope.() -> Unit = {}) {
    val l = rememberLoader("sf$title") { Repo.call { get("admin/settings") } }
    val v = remember { mutableStateMapOf<String, String>() }; var msg by remember { mutableStateOf<String?>(null) }; val scope = rememberCoroutineScope()
    Page(title, onBack) { l.Show { r ->
        val s = r.obj("settings"); LaunchedEffect(r) { keys.forEach { (k, _) -> if (v[k] == null) v[k] = s.str(k) } }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            keys.forEach { (k, n) -> if (k.startsWith("!")) Row(verticalAlignment = Alignment.CenterVertically) { Bold(n, 17, modifier = Modifier.weight(1f)); Switch(v[k.drop(1)] == "1", { v[k.drop(1)] = if (it) "1" else "0" }) } else Column { Bold(n, 13, C.Muted, weight = FontWeight.Medium); Spacer(Modifier.height(4.dp)); Field(v[k] ?: "", { v[k] = it }, n) } }
            msg?.let { Bold(it, 14, if (it == "Saved") C.Green else C.Red) }
            PrimaryButton("Save") { scope.launch { Repo.call { put("admin/settings", v.filterKeys { !it.startsWith("!") }.toMap()) }.onSuccess { msg = "Saved" }.onFailure { msg = it.message } } }
            extra()
        } } }
}

@Composable
fun UpdateScreen(onBack: () -> Unit) = SettingsFormScreen("App Update", listOf("!app_off" to "App Shutdown (users see a server problem popup)", "app_off_message" to "Shutdown message (optional)"), onBack) { Spacer(Modifier.height(8.dp)); HorizontalDivider(color = C.Line); Bold("Publish a new version", 20); UpdatePane(scroll = false) }

@Composable
fun ChangePinScreen(onBack: () -> Unit) {
    var o by remember { mutableStateOf("") }; var n by remember { mutableStateOf("") }; var c by remember { mutableStateOf("") }; var msg by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    Page("Change PIN", onBack) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Field(o, { if (it.length <= 8) o = it.filter(Char::isDigit) }, "Current PIN", password = true, keyboard = KeyboardType.NumberPassword); Field(n, { if (it.length <= 8) n = it.filter(Char::isDigit) }, "New PIN (4-8 digits)", password = true, keyboard = KeyboardType.NumberPassword); Field(c, { if (it.length <= 8) c = it.filter(Char::isDigit) }, "Confirm new PIN", password = true, keyboard = KeyboardType.NumberPassword)
        msg?.let { Bold(it, 14, if (it == "PIN changed") C.Green else C.Red) }
        PrimaryButton("Change PIN", loading = busy, enabled = o.length >= 4 && n.length >= 4) { if (n != c) msg = "PINs do not match" else { busy = true; scope.launch { Repo.call { changePin(o, n) }.onSuccess { msg = "PIN changed"; o = ""; n = ""; c = "" }.onFailure { msg = it.message }; busy = false } } }
    } }
}

@Composable
fun EditContentScreen(nav: (String) -> Unit, onBack: () -> Unit) = Page("Edit app content", onBack) { Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Bold("Tap what you want to change in the user app.", 15, C.Muted, weight = FontWeight.Normal)
    listOf("Texts: app name, notice, welcome popup" to "edit_texts", "Banner pictures (Home slider)" to "sliders", "Category pictures and names" to "categories", "Shop pictures" to "shop", "Logo / support / social links" to "support_social").forEach { (t, r) -> Card2(onClick = { nav(r) }) { Row(verticalAlignment = Alignment.CenterVertically) { Bold(t, 18, modifier = Modifier.weight(1f)); Icon(Icons.Filled.ChevronRight, null) } } }
} }

@Composable
fun SmsAndServerCard(nav: (String) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var sms by remember { mutableStateOf(Session.smsEnabled) }
    val perm = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { r -> val ok = r[android.Manifest.permission.RECEIVE_SMS] == true; Session.smsEnabled = ok; sms = ok; if (ok) AutoDepositService.start(ctx) }
    Card2 {
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Bold("Auto-read bKash / Nagad SMS", 17); Bold("Only on the phone that receives the payments. Only sender 'bKash' or 'NAGAD' is read. A small notification stays on so deposits keep matching.", 12, C.Muted, weight = FontWeight.Normal) }
            Switch(sms, { on -> if (!on) { Session.smsEnabled = false; sms = false; AutoDepositService.stop(ctx) } else if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECEIVE_SMS) == android.content.pm.PackageManager.PERMISSION_GRANTED) { Session.smsEnabled = true; sms = true; AutoDepositService.start(ctx) } else perm.launch(arrayOf(android.Manifest.permission.RECEIVE_SMS, android.Manifest.permission.POST_NOTIFICATIONS)) }) }
    }
    Card2(onClick = { nav("server") }) { Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Bold("Server, push key & backup", 17); Bold("Import the push key, export / restore the database.", 12, C.Muted, weight = FontWeight.Normal) }; Icon(Icons.Filled.ChevronRight, null) } }
}
