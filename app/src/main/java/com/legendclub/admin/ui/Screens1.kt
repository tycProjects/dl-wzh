package com.legendclub.admin.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.legendclub.admin.SmsForwarder
import com.legendclub.admin.data.*
import kotlinx.coroutines.launch


@Composable
fun MatchesScreen(nav: (String) -> Unit, onBack: () -> Unit) {
    val l = rememberLoader("matches", 15000) { Repo.call { get("admin/tournaments") } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Matches", onBack) { IconButton({ nav("tform/0") }) { Icon(Icons.Filled.Add, null, tint = C.Text) } }
        l.Show { r ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(r.arr("tournaments"), key = { it.int("id") }) { t ->
                    Card2(onClick = { nav("tdetail/${t.int("id")}") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Bold("#${t.str("code")} · ${t.str("category")}", 14, C.Accent); Spacer(Modifier.weight(1f)); Bold(t.str("status").uppercase(), 11, when (t.str("status")) { "open" -> C.Green; "live" -> C.Red; "cancelled" -> C.Muted; else -> C.Bronze }) }
                        Bold(t.str("title"), 17, modifier = Modifier.padding(top = 4.dp))
                        Bold("${dateOf(t.str("start_time"))} · ${timeOf(t.str("start_time"))}", 13, C.Muted)
                        Row(Modifier.padding(top = 6.dp)) { Bold("Fee ${money(t.str("entry_fee"))}", 13, C.Gold); Spacer(Modifier.width(14.dp)); Bold("Prize ${money(t.str("prize_pool"))}", 13, C.Green); Spacer(Modifier.weight(1f)); Bold("${t.str("joined")}/${t.str("max_slots")}", 13, C.Muted) }
                    }
                }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun TournamentFormScreen(id: Int, onBack: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current; val scope = rememberCoroutineScope()
    val cats = rememberLoader("cats") { Repo.call { get("admin/categories") } }
    val all = rememberLoader("matches-edit") { Repo.call { get("admin/tournaments") } }
    var catId by remember { mutableStateOf("") }; var title by remember { mutableStateOf("") }; var fee by remember { mutableStateOf("") }
    var prize by remember { mutableStateOf("") }; var slots by remember { mutableStateOf("48") }; var start by remember { mutableStateOf("") }
    var rules by remember { mutableStateOf("") }; var notify by remember { mutableStateOf(true) }; var perKill by remember { mutableStateOf("") }; var map by remember { mutableStateOf("") }; var prizeDesc by remember { mutableStateOf("") }
    var loaded by remember { mutableStateOf(id == 0) }; var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    (all.state.value as? UiState.Ok)?.let { if (!loaded) { it.data.arr("tournaments").firstOrNull { t -> t.int("id") == id }?.let { t ->
        catId = t.str("category_id"); title = t.str("title"); fee = t.str("entry_fee"); prize = t.str("prize_pool"); slots = t.str("max_slots"); start = t.str("start_time"); rules = t.str("rules"); perKill = t.str("per_kill"); map = t.str("map"); prizeDesc = t.str("prize_desc") }; loaded = true } }
    GradientBg { Column(Modifier.fillMaxSize().imePadding()) {
        TopBar(if (id == 0) "New match" else "Edit match", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Bold("Category", 13, C.Muted)
            (cats.state.value as? UiState.Ok)?.data?.arr("categories")?.let { cs -> if (catId.isBlank()) catId = cs.firstOrNull()?.str("id") ?: ""
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { cs.forEach { c -> FilterChip(catId == c.str("id"), { catId = c.str("id") }, { Bold(c.str("title"), 13) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = C.Accent)) } } }
            Field(title, { title = it }, "Title"); Field(fee, { fee = it }, "Entry fee (per slot / per table)", keyboard = KeyboardType.Decimal)
            Field(prize, { prize = it }, "Win prize (total)", keyboard = KeyboardType.Decimal); Field(perKill, { perKill = it }, "Per kill (TK)", keyboard = KeyboardType.Decimal); Field(map, { map = it }, "Map (e.g. Barmuda)"); Field(prizeDesc, { prizeDesc = it }, "Prize details text (optional)"); Field(slots, { slots = it }, "Total slots", keyboard = KeyboardType.Number)
            OutlinedButton({ pickDateTime(ctx) { start = it } }, Modifier.fillMaxWidth().height(52.dp)) { Bold(if (start.isBlank()) "Pick date & time" else "${dateOf(start)} · ${timeOf(start)}", 15) }
            OutlinedTextField(rules, { rules = it }, Modifier.fillMaxWidth().height(140.dp), label = { Text("Rules") })
            if (id == 0) Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(notify, { notify = it }); Bold("Send 'new tournament' notification", 14) }
            err?.let { Bold(it, 13, C.Red) }
            PrimaryButton("Save", loading = busy, enabled = loaded && title.length >= 3 && start.isNotBlank() && catId.isNotBlank()) {
                busy = true; err = null
                val body = mapOf("category_id" to catId, "title" to title.trim(), "entry_fee" to fee.ifBlank { "0" }, "prize_pool" to prize.ifBlank { "0" }, "max_slots" to slots, "start_time" to start, "rules" to rules, "per_kill" to perKill.ifBlank { "0" }, "map" to map, "prize_desc" to prizeDesc, "notify" to (id == 0 && notify))
                scope.launch { Repo.call { if (id == 0) post("admin/tournaments", body) else put("admin/tournaments/$id", body) }.onSuccess { onBack() }.onFailure { err = it.message }; busy = false }
            }
        }
    } }
}

@Composable
fun TournamentDetailScreen(id: Int, nav: (String) -> Unit, onBack: () -> Unit) {
    val l = rememberLoader("td$id") { Repo.call { get("admin/tournaments") } }
    val pl = rememberLoader("pl$id") { Repo.call { get("admin/tournaments/$id/players") } }
    var msg by remember { mutableStateOf<String?>(null) }
    val act = rememberAction({ l.reload(); pl.reload() }) { msg = it }
    var dlg by remember { mutableStateOf("") }
    GradientBg { Column(Modifier.fillMaxSize()) {
        TopBar("Match details", onBack)
        l.Show { r ->
            val t = r.arr("tournaments").firstOrNull { it.int("id") == id } ?: return@Show Box(Modifier.fillMaxSize(), Alignment.Center) { Bold("Not found", 16, C.Muted) }
            val st = t.str("status"); val live = st != "completed" && st != "cancelled"
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Card2 { Bold("#${t.str("code")} · ${t.str("title")}", 18); Bold("${t.str("category")} · ${dateOf(t.str("start_time"))} ${timeOf(t.str("start_time"))}", 13, C.Muted)
                    Bold("Fee ${money(t.str("entry_fee"))} · Prize ${money(t.str("prize_pool"))} · ${t.str("joined")}/${t.str("max_slots")} joined", 13, C.Gold)
                    Bold("Status: ${st.uppercase()}", 13, C.Accent)
                    if (t.str("room_published") == "1") Bold("Room ${t.str("room_id")} / ${t.str("room_pass")}", 14, C.Green) }
                msg?.let { Bold(it, 13, if (it == "Done") C.Green else C.Red) }
                if (live) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf("open", "locked", "live").forEach { s -> Box(Modifier.weight(1f)) { SmallBtn(s.replaceFirstChar { it.uppercase() }, if (st == s) C.Green else C.AccentDark) { act { post("admin/tournaments/$id/status", mapOf("status" to s)) } } } } }
                    PrimaryButton("Publish Room ID & Password") { dlg = "room" }
                    PrimaryButton("Publish results", color = C.AccentDark) { nav("tresults/$id") }
                    PrimaryButton("Edit match", color = C.AccentDark) { nav("tform/$id") }
                    PrimaryButton("Cancel & refund everyone", color = C.Red) { dlg = "cancel" }
                }
                if (t.str("joined") == "0") PrimaryButton("Delete", color = C.Red) { dlg = "delete" }
                Bold("Players", 17)
                (pl.state.value as? UiState.Ok)?.data?.arr("players")?.forEach { p -> Card2 { Row { Bold("${p.str("slot_no")}", 16, C.Gold, modifier = Modifier.width(36.dp)); Column(Modifier.weight(1f)) {
                    Bold(p.str("ign"), 15); Bold("@${p.str("username")} · ${p.str("phone")}${p.str("team_name").let { if (it.isNotBlank()) " · team $it" else "" }}", 12, C.Muted) } } } }
            }
            when (dlg) {
                "room" -> FormDialog("Room details", listOf("Room ID", "Password"), "Publish", onOk = { v -> dlg = ""; act { post("admin/tournaments/$id/room", mapOf("room_id" to v[0].trim(), "room_pass" to v[1].trim())) } }, onNo = { dlg = "" })
                "cancel" -> Confirm("Cancel match?", "All entry fees are refunded and players are notified.", "Cancel match", { dlg = ""; act { post("admin/tournaments/$id/cancel") } }, { dlg = "" })
                "delete" -> Confirm("Delete match?", "This cannot be undone.", "Delete", { dlg = ""; act { delete("admin/tournaments/$id") }; onBack() }, { dlg = "" })
                else -> {}
            }
        }
    } }
}

@Composable
fun ResultsScreen(id: Int, onBack: () -> Unit) {
    val pl = rememberLoader("rp$id") { Repo.call { get("admin/tournaments/$id/players") } }
    val pos = remember { mutableStateMapOf<Int, String>() }; val kills = remember { mutableStateMapOf<Int, String>() }; val prize = remember { mutableStateMapOf<Int, String>() }
    var shot by remember { mutableStateOf<String?>(null) }; var msg by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    val upload = rememberUploader { r -> r.onSuccess { shot = it; msg = null }.onFailure { msg = it.message } }
    GradientBg { Column(Modifier.fillMaxSize().imePadding()) {
        TopBar("Publish results", onBack)
        pl.Show { r ->
            val players = r.arr("players")
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Bold("Fill position (and prize) only for the slots that should appear in the result.", 12, C.Muted) }
                items(players, key = { it.int("slot_no") }) { p -> val n = p.int("slot_no")
                    Card2 { Bold("Slot $n · ${p.str("ign")}", 15); Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.weight(1f)) { Field(pos[n] ?: "", { pos[n] = it }, "Pos", keyboard = KeyboardType.Number) }
                            Box(Modifier.weight(1f)) { Field(kills[n] ?: "", { kills[n] = it }, "Kills", keyboard = KeyboardType.Number) }
                            Box(Modifier.weight(1.3f)) { Field(prize[n] ?: "", { prize[n] = it }, "Prize ৳", keyboard = KeyboardType.Decimal) } } } }
                item { OutlinedButton(upload, Modifier.fillMaxWidth().height(52.dp)) { Bold(if (shot == null) "Upload result screenshot (gallery)" else "Screenshot uploaded ✔", 14) } }
                msg?.let { item { Bold(it, 13, if (it == "Published") C.Green else C.Red) } }
            }
            Box(Modifier.navigationBarsPadding().padding(14.dp)) { PrimaryButton("Publish & pay prizes", loading = busy, enabled = pos.values.any { it.isNotBlank() }) { confirm = true } }
            if (confirm) Confirm("Publish results?", "Prizes are paid to wallets now. This cannot be repeated.", "Publish", {
                confirm = false; busy = true
                val rows = players.filter { !pos[it.int("slot_no")].isNullOrBlank() }.map { p -> val n = p.int("slot_no")
                    mapOf("slot_no" to n, "position" to (pos[n]!!.toIntOrNull() ?: 1), "kills" to (kills[n]?.toIntOrNull() ?: 0), "prize" to (prize[n]?.ifBlank { "0" } ?: "0")) }
                scope.launch { Repo.call { post("admin/tournaments/$id/results", mapOf("rows" to rows, "screenshot_url" to shot)) }.onSuccess { msg = "Published"; onBack() }.onFailure { msg = it.message }; busy = false }
            }, { confirm = false })
        }
    } }
}
