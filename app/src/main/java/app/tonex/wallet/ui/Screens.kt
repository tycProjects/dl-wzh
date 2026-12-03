package app.tonex.wallet.ui

import app.tonex.wallet.AppConfig
import app.tonex.wallet.BuildConfig

import android.graphics.Bitmap
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import app.tonex.wallet.R
import app.tonex.wallet.data.*
import kotlinx.coroutines.launch

// ═════════ WALLET (home) ═════════
@Composable fun WalletScreen(vm: AppVm, nav: NavController) {
    val s by vm.settings.collectAsState(); val pf by vm.portfolio.collectAsState(); val txs by vm.txs.collectAsState()
    val ctx = LocalContext.current; val cs = MaterialTheme.colorScheme
    LazyColumn(contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { TopBar(s, vm, nav) }
        item { Appear(0) { BalanceCard(s, pf, vm, nav) } }
        item { Appear(1) { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ExpressiveButton(Icons.AutoMirrored.Rounded.Send, stringResource(R.string.send), cs.tertiaryContainer, cs.onTertiaryContainer, Modifier.weight(1f)) { nav.navigate("send") }
            ExpressiveButton(Icons.Rounded.QrCode2, stringResource(R.string.receive), cs.primaryContainer, cs.onPrimaryContainer, Modifier.weight(1f)) { nav.navigate("receive") }
            ExpressiveButton(Icons.Rounded.SwapHoriz, stringResource(R.string.swap), cs.secondaryContainer, cs.onSecondaryContainer, Modifier.weight(1f)) { nav.navigate("swap") }
            ExpressiveButton(Icons.Rounded.ShoppingCart, stringResource(R.string.buy), cs.surfaceVariant, cs.onSurface, Modifier.weight(1f)) { ctx.openUrl(Config.WALLET_BOT) }
        } } }
        item { Appear(2) { CardTile(s, nav) } }
        item { Appear(3) { SettingRow(Icons.Rounded.Image, stringResource(R.string.nft_gifts), null, null) { nav.navigate("nft") } } }
        item { SectionTitle(stringResource(R.string.assets)) }
        when (val p = pf) {
            is Load.Ok -> items(p.v.tokens) { TokenRow(it) }
            Load.Loading -> items(3) { Shimmer(Modifier.fillMaxWidth().height(72.dp)) }
            else -> item { Empty(stringResource(if (s.activeWallet == null) R.string.no_wallet else R.string.load_error)) }
        }
        item { SectionTitle(stringResource(R.string.recent_tx)) }
        when (val t = txs) {
            is Load.Ok -> if (t.v.isEmpty()) item { Empty(stringResource(R.string.no_tx)) } else items(t.v.take(5)) { TxRow(it) }
            Load.Loading -> items(3) { Shimmer(Modifier.fillMaxWidth().height(64.dp)) }
            else -> item { Empty(stringResource(R.string.no_tx)) }
        }
    }
}

@Composable private fun TopBar(s: AppSettings, vm: AppVm, nav: NavController) {
    Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("TONORA", style = TextStyle(brush = Brush.horizontalGradient(listOf(VioletSoft, Violet)), fontSize = 24.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp))
        Spacer(Modifier.weight(1f))
        GlassIconButton(Icons.Rounded.Refresh, stringResource(R.string.refresh)) { vm.refresh() }
        Spacer(Modifier.width(10.dp))
        val initial = (s.profileName.ifBlank { s.activeWallet?.name ?: "T" }).take(1).uppercase()
        val spin = rememberInfiniteTransition(label = "spin")
        val rot by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "rot")
        Box(Modifier.size(48.dp).pressable { nav.navigate("account") }, contentAlignment = Alignment.Center) {
            Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = rot }.clip(CookieShape(9, 0.07f)).background(MaterialTheme.colorScheme.primary))
            Text(initial, color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable private fun BalanceCard(s: AppSettings, pf: Load<Portfolio>, vm: AppVm, nav: NavController) {
    val ctx = LocalContext.current; val cs = MaterialTheme.colorScheme; val ink = cs.onPrimaryContainer
    val shape = RoundedCornerShape(40.dp)
    Box(Modifier.fillMaxWidth().clip(shape).background(Brush.linearGradient(listOf(cs.primaryContainer, cs.primary)))
        .border(1.dp, Brush.linearGradient(listOf(Color.White.copy(.6f), Color.White.copy(.05f))), shape)) {
        Canvas(Modifier.matchParentSize()) { // liquid-glass sheen
            drawCircle(Color.White.copy(.16f), size.width * .6f, Offset(size.width * 1.0f, -size.height * .2f))
            drawCircle(Color.White.copy(.08f), size.width * .4f, Offset(0f, size.height * 1.1f))
        }
        Column(Modifier.padding(24.dp)) {
            val w = s.activeWallet
            if (w == null) {
                Text(stringResource(R.string.no_wallet), color = ink, fontSize = 16.sp)
                Spacer(Modifier.height(16.dp)); PillButton(stringResource(R.string.add_wallet), ink, cs.primaryContainer) { nav.navigate("wallets") }
                return@Column
            }
            Row(Modifier.clip(RoundedCornerShape(20.dp)).pressable { ctx.copy(w.address) }.background(ink.copy(.12f)).padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(w.name + " · " + shortAddr(w.address), fontSize = 13.sp, color = ink); Spacer(Modifier.width(8.dp)); Icon(Icons.Rounded.ContentCopy, null, Modifier.size(14.dp), tint = ink)
            }
            Spacer(Modifier.height(18.dp))
            Text(stringResource(R.string.wallet_balance), color = ink.copy(.7f), fontSize = 14.sp)
            when (pf) {
                is Load.Ok -> {
                    var shown by remember { mutableStateOf(false) }; LaunchedEffect(Unit) { shown = true }
                    AnimatedVisibility(shown, enter = fadeIn(tween(700)) + scaleIn(tween(700), 0.9f)) {
                        Column {
                            Row(verticalAlignment = Alignment.Bottom) {
                                AnimatedNumber(pf.v.ton, { fmtAmt(it) }, TextStyle(fontFamily = Condensed, fontSize = 68.sp, color = ink, fontWeight = FontWeight.Bold))
                                Text(" TON", Modifier.padding(bottom = 12.dp), fontSize = 20.sp, color = ink, fontWeight = FontWeight.SemiBold)
                            }
                            AnimatedNumber(pf.v.totalUsd, { "≈ " + fmtUsd(it) }, MaterialTheme.typography.titleLarge.copy(color = ink.copy(.75f)))
                        }
                    }
                }
                Load.Loading -> { Spacer(Modifier.height(12.dp)); WavyProgress(Modifier.width(200.dp).height(18.dp), ink); Spacer(Modifier.height(12.dp)) }
                is Load.Err -> { Text(stringResource(R.string.load_error), color = ink); Spacer(Modifier.height(10.dp)); PillButton(stringResource(R.string.retry), ink, cs.primaryContainer) { vm.refresh() } }
                Load.Idle -> {}
            }
        }
    }
}

@Composable private fun CardTile(s: AppSettings, nav: NavController) {
    val d = CardDesigns[s.cardDesign.coerceIn(0, CardDesigns.lastIndex)]
    GlassCard(onClick = { nav.navigate("card") }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.width(76.dp).height(48.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(d.colors)))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.virtual_card), fontWeight = FontWeight.Bold)
                Text(stringResource(statusRes(s.cardStatus)), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null)
        }
    }
}
fun statusRes(st: String) = when (st) { "CONNECTED" -> R.string.st_connected; "PENDING" -> R.string.st_pending; else -> R.string.st_none }

@Composable fun TokenRow(t: Token) {
    Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TokenAvatar(t.symbol)
        Column(Modifier.weight(1f)) { Text(t.symbol, fontWeight = FontWeight.Bold); Text(t.name, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Column(horizontalAlignment = Alignment.End) {
            Text(fmtAmt(t.amount), fontWeight = FontWeight.SemiBold)
            Text(t.usd?.let { fmtUsd(it) } ?: "—", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ChangeText(t.change24h)
        }
    }
}
@Composable fun TxRow(t: Tx) {
    val ctx = LocalContext.current
    Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp)).pressable { ctx.openUrl("${Config.EXPLORER}/transaction/${t.hash}") }.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(40.dp).clip(CircleShape).background((if (t.incoming) Up else VioletSoft).copy(.18f)), contentAlignment = Alignment.Center) {
            Icon(if (t.incoming) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward, null, tint = if (t.incoming) Up else VioletSoft)
        }
        Column(Modifier.weight(1f)) {
            Text(stringResource(if (t.incoming) R.string.received else R.string.sent), fontWeight = FontWeight.SemiBold)
            Text(if (t.counterparty.isBlank()) fmtTime(t.timeSec) else shortAddr(t.counterparty) + " · " + fmtTime(t.timeSec), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Text((if (t.incoming) "+" else "−") + fmtAmt(t.amountTon) + " TON", fontWeight = FontWeight.SemiBold, color = if (t.incoming) Up else MaterialTheme.colorScheme.onSurface)
    }
}

// ═════════ ACTIVITY ═════════
@Composable fun ActivityScreen(vm: AppVm) {
    val txs by vm.txs.collectAsState()
    LazyColumn(contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.nav_activity), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            GlassIconButton(Icons.Rounded.Refresh) { vm.refresh() } } }
        when (val t = txs) {
            is Load.Ok -> if (t.v.isEmpty()) item { Empty(stringResource(R.string.no_tx)) } else items(t.v) { TxRow(it) }
            Load.Loading -> { item { WavyProgress() }; items(6) { Shimmer(Modifier.fillMaxWidth().height(64.dp)) } }
            is Load.Err -> item { Empty(stringResource(R.string.load_error), stringResource(R.string.retry)) { vm.refresh() } }
            Load.Idle -> item { Empty(stringResource(R.string.no_wallet)) }
        }
    }
}

// ═════════ SWAP (indicative rate from public price feed; execution on a DEX) ═════════
@Composable fun SwapScreen(vm: AppVm) {
    val ctx = LocalContext.current; val prices by vm.prices.collectAsState()
    val syms = listOf("TON", "USDT", "NOT")
    var from by remember { mutableStateOf("TON") }; var to by remember { mutableStateOf("USDT") }; var amt by remember { mutableStateOf("") }
    var turns by remember { mutableIntStateOf(0) }
    val rot by animateFloatAsState(turns * 180f, spring(0.6f, 200f), label = "flip")
    LaunchedEffect(Unit) { vm.loadPrices() }
    val a = amt.replace(',', '.').toDoubleOrNull()
    val pf = prices[from]?.usd; val pt = prices[to]?.usd
    val out = if (a != null && pf != null && pt != null) a * pf / pt else null
    Column(Modifier.fillMaxSize().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 110.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(stringResource(R.string.nav_swap), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        GlassCard(shape = RoundedCornerShape(32.dp)) {
            Text(stringResource(R.string.you_pay), color = MaterialTheme.colorScheme.onSurfaceVariant)
            TokenChips(syms, from) { from = it }
            GlassField(amt, { amt = it }, stringResource(R.string.amount), keyboard = KeyboardType.Decimal)
        }
        Box(Modifier.align(Alignment.CenterHorizontally).size(48.dp).glass(CircleShape).pressable { val t = from; from = to; to = t; turns++ }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.SwapVert, null, Modifier.rotate(rot))
        }
        GlassCard(shape = RoundedCornerShape(32.dp)) {
            Text(stringResource(R.string.you_get), color = MaterialTheme.colorScheme.onSurfaceVariant)
            TokenChips(syms, to) { to = it }
            Text(out?.let { "≈ " + fmtAmt(it) + " " + to } ?: "—", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.swap_note), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PrimaryButton(stringResource(R.string.open_dex)) { ctx.openUrl("${Config.SWAP_URL}?ft=$from&tt=$to") }
    }
}
@Composable private fun TokenChips(syms: List<String>, sel: String, onSel: (String) -> Unit) {
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        syms.forEach { FilterChip(sel == it, { onSel(it) }, { Text(it) }, shape = RoundedCornerShape(16.dp)) }
    }
}

// ═════════ SEND (ton:// deep link signed by the user's wallet app) ═════════
@Composable fun SendScreen(vm: AppVm, nav: NavController) {
    val ctx = LocalContext.current; val pf by vm.portfolio.collectAsState()
    var addr by remember { mutableStateOf("") }; var amt by remember { mutableStateOf("") }; var note by remember { mutableStateOf("") }
    var usdt by remember { mutableStateOf(false) }; var confirm by remember { mutableStateOf(false) }
    val sym = if (usdt) "USDT" else "TON"
    val a = amt.replace(',', '.').toDoubleOrNull()
    val bal = (pf as? Load.Ok)?.v?.tokens?.firstOrNull { it.symbol == sym }?.amount
    val addrOk = isValidAddress(addr.trim()); val amtOk = a != null && a > 0 && (bal == null || a <= bal)
    SubScreen(stringResource(R.string.send), nav) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(!usdt, { usdt = false }, { Text("TON") }, shape = RoundedCornerShape(16.dp))
            FilterChip(usdt, { usdt = true }, { Text("USDT") }, shape = RoundedCornerShape(16.dp))
        }
        GlassField(addr, { addr = it.trim() }, stringResource(R.string.recipient), error = addr.isNotEmpty() && !addrOk,
            trailing = { IconButton({ addr = paste(ctx) }) { Icon(Icons.Rounded.ContentPaste, null) } })
        GlassField(amt, { amt = it }, stringResource(R.string.amount) + " ($sym)", keyboard = KeyboardType.Decimal, error = amt.isNotEmpty() && !amtOk,
            trailing = { if (bal != null) TextButton({ amt = fmtAmt(bal).replace(",", "") }) { Text("MAX") } })
        if (bal != null) Text(stringResource(R.string.available) + ": " + fmtAmt(bal) + " " + sym, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        GlassField(note, { note = it }, stringResource(R.string.comment))
        Text(stringResource(R.string.send_note), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        PrimaryButton(stringResource(R.string.continue_), enabled = addrOk && amtOk) { confirm = true }
    }
    if (confirm) ConfirmDialog(stringResource(R.string.confirm_send),
        listOf(stringResource(R.string.recipient) to shortAddr(addr), stringResource(R.string.amount) to fmtAmt(a ?: 0.0) + " $sym"), { confirm = false }) {
        val units = if (usdt) 1e6 else 1e9
        ctx.openUrl(tonLink(addr, ((a ?: 0.0) * units).toLong(), note, if (usdt) Config.USDT_MASTER else null))
    }
}

// ═════════ RECEIVE ═════════
@Composable fun ReceiveScreen(vm: AppVm, nav: NavController) {
    val s by vm.settings.collectAsState(); val ctx = LocalContext.current
    val w = s.activeWallet; var amt by remember { mutableStateOf("") }
    SubScreen(stringResource(R.string.receive), nav) {
        if (w == null) { Empty(stringResource(R.string.no_wallet), stringResource(R.string.add_wallet)) { nav.navigate("wallets") }; return@SubScreen }
        val nano = amt.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }?.let { (it * 1e9).toLong() }
        val link = tonLink(w.address, nano, null)
        val bmp: Bitmap = remember(link) { qrBitmap(link) }
        GlassCard(shape = RoundedCornerShape(36.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally).size(250.dp).clip(RoundedCornerShape(24.dp)).background(Color.White).padding(12.dp)) {
                Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize())
            }
            Spacer(Modifier.height(14.dp))
            Text(w.address, textAlign = TextAlign.Center, fontSize = 13.sp, modifier = Modifier.fillMaxWidth())
        }
        GlassField(amt, { amt = it }, stringResource(R.string.amount) + " (TON, " + stringResource(R.string.optional) + ")", keyboard = KeyboardType.Decimal)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { PrimaryButton(stringResource(R.string.copy)) { ctx.copy(w.address) } }
            Box(Modifier.weight(1f)) { GhostButton(stringResource(R.string.share)) { ctx.share(link) } }
        }
    }
}

// ═════════ NFT / GIFTS ═════════
@Composable fun NftScreen(vm: AppVm, nav: NavController) {
    val n by vm.nfts.collectAsState(); val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    SubScreen(stringResource(R.string.nft_gifts), nav) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(tab == 0, { tab = 0 }, { Text("NFT") }, shape = RoundedCornerShape(16.dp))
            FilterChip(tab == 1, { tab = 1 }, { Text("Gifts") }, shape = RoundedCornerShape(16.dp))
        }
        when (val x = n) {
            is Load.Ok -> {
                val list = x.v.filter { it.isGift == (tab == 1) }
                if (list.isEmpty()) Empty(stringResource(if (tab == 1 && Config.GIFT_COLLECTIONS.isEmpty()) R.string.gifts_cfg else R.string.no_nft))
                else list.chunked(2).forEach { row -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { it2 -> NftCard(it2, Modifier.weight(1f)) { ctx.openUrl("${Config.EXPLORER}/${it2.address}") } }
                    if (row.size == 1) Spacer(Modifier.weight(1f)) } }
            }
            Load.Loading -> Shimmer(Modifier.fillMaxWidth().height(160.dp))
            else -> Empty(stringResource(R.string.no_wallet))
        }
    }
}
@Composable private fun NftCard(n: Nft, m: Modifier, onClick: () -> Unit) {
    val hue = n.address.hashCode().mod(360).toFloat()
    Column(m.glass(RoundedCornerShape(26.dp)).pressable(onClick).padding(10.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(listOf(Color.hsv(hue, .5f, .9f), Color.hsv((hue + 60) % 360, .7f, .45f)))))
        Spacer(Modifier.height(8.dp)); Text(n.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Text(shortAddr(n.collection), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
}

// ═════════ SETTINGS & SUB-SETTINGS ═════════
@Composable fun SettingsScreen(vm: AppVm, nav: NavController) {
    val s by vm.settings.collectAsState()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp, 8.dp, 20.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 12.dp))
        SettingRow(Icons.Rounded.AccountBalanceWallet, stringResource(R.string.wallets), s.activeWallet?.name ?: stringResource(R.string.no_wallet), null, groupShape(0, 4)) { nav.navigate("wallets") }
        SettingRow(Icons.Rounded.CreditCard, stringResource(R.string.virtual_card), stringResource(statusRes(s.cardStatus)), null, groupShape(1, 4)) { nav.navigate("card") }
        SettingRow(Icons.Rounded.Link, "TON Connect", null, null, groupShape(2, 4)) { nav.navigate("tonconnect") }
        SettingRow(Icons.Rounded.Image, stringResource(R.string.nft_gifts), null, null, groupShape(3, 4)) { nav.navigate("nft") }
        Spacer(Modifier.height(12.dp))
        SettingRow(Icons.Rounded.Security, stringResource(R.string.security), stringResource(if (s.hasPasscode) R.string.pass_on else R.string.pass_off), null, groupShape(0, 4)) { nav.navigate("security") }
        SettingRow(Icons.Rounded.Language, stringResource(R.string.language), null, null, groupShape(1, 4)) { nav.navigate("language") }
        SettingRow(Icons.Rounded.Palette, stringResource(R.string.theme), null, null, groupShape(2, 4)) { nav.navigate("theme") }
        SettingRow(Icons.Rounded.Person, stringResource(R.string.account), null, null, groupShape(3, 4)) { nav.navigate("account") }
        Text("Tonex ${BuildConfig.VERSION_NAME}", Modifier.fillMaxWidth().padding(top = 16.dp), textAlign = TextAlign.Center, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable fun WalletsScreen(vm: AppVm, nav: NavController) {
    val s by vm.settings.collectAsState(); val ctx = LocalContext.current
    var add by remember { mutableStateOf(false) }; var del by remember { mutableStateOf<Int?>(null) }
    SubScreen(stringResource(R.string.wallets), nav) {
        if (s.wallets.isEmpty()) Empty(stringResource(R.string.no_wallet))
        s.wallets.forEachIndexed { i, w ->
            SettingRow(Icons.Rounded.AccountBalanceWallet, w.name, shortAddr(w.address), trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (i == s.active) Icon(Icons.Rounded.Check, null, tint = Up)
                    IconButton({ ctx.copy(w.address) }) { Icon(Icons.Rounded.ContentCopy, null, Modifier.size(20.dp)) }
                    IconButton({ del = i }) { Icon(Icons.Rounded.Delete, null, Modifier.size(20.dp), tint = Down) }
                }
            }) { vm.setActive(i) }
        }
        PrimaryButton(stringResource(R.string.add_wallet)) { add = true }
        Text(stringResource(R.string.watch_only), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (add) {
        var n by remember { mutableStateOf("") }; var a by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { add = false }, shape = RoundedCornerShape(32.dp), containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(stringResource(R.string.add_wallet)) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassField(n, { n = it }, stringResource(R.string.name))
                GlassField(a, { a = it.trim() }, stringResource(R.string.address), error = a.isNotEmpty() && !isValidAddress(a),
                    trailing = { IconButton({ a = paste(ctx) }) { Icon(Icons.Rounded.ContentPaste, null) } }) } },
            confirmButton = { TextButton({ if (isValidAddress(a)) { vm.addWallet(n, a); add = false } else ctx.toast(ctx.getString(R.string.bad_address)) }) { Text(stringResource(R.string.add)) } },
            dismissButton = { TextButton({ add = false }) { Text(stringResource(R.string.cancel)) } })
    }
    del?.let { i -> ConfirmDialog(stringResource(R.string.remove_wallet), listOf(stringResource(R.string.name) to (s.wallets.getOrNull(i)?.name ?: "")), { del = null }) { vm.removeWallet(i) } }
}

@Composable fun TonConnectScreen(vm: AppVm, nav: NavController) {
    val st by vm.tonConnect.state.collectAsState(); val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    SubScreen("TON Connect", nav) {
        GlassCard(shape = RoundedCornerShape(32.dp)) {
            Text(stringResource(R.string.status), color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(when (st) { TcState.Unavailable -> stringResource(R.string.tc_unavail); TcState.Disconnected -> stringResource(R.string.st_none); is TcState.Connected -> shortAddr((st as TcState.Connected).address) }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("Manifest: " + AppConfig.TONCONNECT_MANIFEST_URL.ifBlank { "—" }, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(stringResource(R.string.tc_info), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        PrimaryButton(stringResource(R.string.connect)) {
            scope.launch { vm.tonConnect.connect().onSuccess { vm.addWallet(it.name, it.address) }.onFailure { ctx.toast(ctx.getString(R.string.tc_unavail)) } }
        }
        GhostButton(stringResource(R.string.add_by_address)) { nav.navigate("wallets") }
    }
}

@Composable fun SecurityScreen(vm: AppVm, nav: NavController) {
    val s by vm.settings.collectAsState(); val ctx = LocalContext.current; val auth = rememberAuth()
    SubScreen(stringResource(R.string.security), nav) {
        SettingRow(Icons.Rounded.Pin, stringResource(R.string.passcode), stringResource(if (s.hasPasscode) R.string.pass_on else R.string.pass_off),
            { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) }) { nav.navigate("passcode") }
        if (s.hasPasscode) Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SettingRow(Icons.Rounded.Fingerprint, stringResource(R.string.use_bio), stringResource(R.string.use_bio_d), { ExpressiveSwitch(s.useBio) }, groupShape(0, 2)) { vm.setUseBio(!s.useBio) }
            SettingRow(Icons.Rounded.Delete, stringResource(R.string.remove_passcode), null, null, groupShape(1, 2)) { auth(ctx.getString(R.string.remove_passcode)) { vm.removePasscode() } }
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            SettingRow(Icons.Rounded.Lock, stringResource(R.string.app_lock), stringResource(R.string.app_lock_d), { ExpressiveSwitch(s.appLock) }, groupShape(0, 2)) {
                auth(ctx.getString(R.string.app_lock)) { vm.setAppLock(!s.appLock) }
            }
            SettingRow(Icons.Rounded.VerifiedUser, stringResource(R.string.test_auth), null, null, groupShape(1, 2)) {
                auth(ctx.getString(R.string.test_auth)) { ctx.toast(ctx.getString(R.string.ok)) }
            }
        }
        GlassCard { Text(stringResource(R.string.sec_policy) + " " + stringResource(R.string.pass_policy), fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable fun LanguageScreen(vm: AppVm, nav: NavController) {
    val s by vm.settings.collectAsState()
    SubScreen(stringResource(R.string.language), nav) {
        listOf("" to stringResource(R.string.system), "en" to "English", "ru" to "Русский").forEach { (c, n) -> RadioRow(n, s.lang == c) { vm.setLang(c) } }
    }
}
@Composable fun ThemeScreen(vm: AppVm, nav: NavController) {
    val s by vm.settings.collectAsState()
    SubScreen(stringResource(R.string.theme), nav) {
        listOf(R.string.system to Icons.Rounded.PhoneAndroid, R.string.light to Icons.Rounded.LightMode, R.string.dark to Icons.Rounded.DarkMode).forEachIndexed { i, (r, ic) ->
            RadioRow(stringResource(r), s.theme == i, { Icon(ic, null) }) { vm.setTheme(i) }
        }
        if (android.os.Build.VERSION.SDK_INT >= 31)
            SettingRow(Icons.Rounded.Palette, stringResource(R.string.dynamic_color), stringResource(R.string.dynamic_color_d), { ExpressiveSwitch(s.dynamic) }) { vm.setDynamic(!s.dynamic) }
    }
}
@Composable fun AccountScreen(vm: AppVm, nav: NavController) {
    val s by vm.settings.collectAsState(); var name by remember(s.profileName) { mutableStateOf(s.profileName) }; var wipe by remember { mutableStateOf(false) }
    SubScreen(stringResource(R.string.account), nav) {
        GlassField(name, { name = it }, stringResource(R.string.profile_name))
        PrimaryButton(stringResource(R.string.save)) { vm.setProfile(name) }
        GhostButton(stringResource(R.string.wipe), danger = true) { wipe = true }
        Text(stringResource(R.string.wipe_d), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (wipe) ConfirmDialog(stringResource(R.string.wipe), emptyList(), { wipe = false }) { vm.clearAll() }
}
