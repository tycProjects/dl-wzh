package com.tournament.user.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tournament.user.data.*
import kotlinx.coroutines.launch

/** The "Player List" screen: who joined which slot (matches the screenshot). Own slots are green with a pencil. */
@Composable
fun PlayerListScreen(id: Int, nav: (String) -> Unit, onBack: () -> Unit) {
    val l = rememberLoader(id, 10000) { Repo.call { tournament(id) } }
    var edit by remember { mutableStateOf<Slot?>(null) }
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    GradientBg { Column(Modifier.fillMaxSize()) {
        l.Show { d ->
            val t = d.tournament
            val byNo = d.slots.associateBy { it.slot_no }
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp).height(64.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White) }
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.clip(RoundedCornerShape(50)).background(C.Accent).padding(horizontal = 22.dp, vertical = 8.dp)) { Bold("#${t.code}", 18) }
                    Spacer(Modifier.weight(1f)); Spacer(Modifier.size(48.dp))
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Card2 {
                            Row { InfoCell(Icons.Filled.SportsEsports, "Match Type", t.category.removePrefix("BR ").ifBlank { t.category }, Modifier.weight(1f)); InfoCell(Icons.Filled.SportsEsports, "Date", dateOf(t.start_time), Modifier.weight(1f)) }
                            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Color(0x55000000))
                            Row { InfoCell(Icons.Filled.Schedule, "Time", timeOf(t.start_time), Modifier.weight(1f)); InfoCell(Icons.Filled.MonetizationOn, "ENTRY FEE", "${t.entry_fee.toDoubleOrNull()?.toLong() ?: 0} TK", Modifier.weight(1f)) }
                        }
                    }
                    d.room?.let { r -> item { Card2 { Bold("ROOM DETAILS", 12, C.Gold); Spacer(Modifier.height(6.dp)); Bold("Room ID: ${r.room_id}", 18, C.Green); Bold("Password: ${r.room_pass}", 18, C.Green) } } }
                    item {
                        Card2 {
                            Row(verticalAlignment = Alignment.CenterVertically) { Bold("Player List", 19); Spacer(Modifier.weight(1f)); Bold("${d.slots.size} Joined", 13, C.Muted) }
                            Spacer(Modifier.height(14.dp))
                            for (r in 0 until (t.max_slots + 1) / 2) Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                for (c in 0..1) { val n = r * 2 + c + 1
                                    Box(Modifier.weight(1f)) { if (n <= t.max_slots) SlotCell(n, byNo[n], d.can_edit_names) { edit = it } } }
                            }
                        }
                    }
                    if (d.status() == "completed") item { ResultsBlock(id, d.result_screenshot) }
                }
                if (t.status == "open" && !d.already_joined)
                    Box(Modifier.navigationBarsPadding().padding(14.dp)) { PrimaryButton("Join match · ${money(t.entry_fee)}", onClick = { nav("join/$id") }) }
                else if (d.already_joined) Box(Modifier.navigationBarsPadding().padding(14.dp), Alignment.Center) { Bold("✔ You have joined this match", 14, C.Green) }
            }
        }
        SnackbarHost(snack)
    } }
    edit?.let { s ->
        var name by remember(s) { mutableStateOf(s.name) }
        AlertDialog(onDismissRequest = { edit = null }, containerColor = C.Card, title = { Bold("Edit name · Slot ${s.slot_no}", 18) },
            text = { Field(name, { name = it }, "Player name") },
            confirmButton = { TextButton({
                scope.launch {
                    Repo.call { renameSlot(id, s.slot_no, mapOf("name" to name.trim())) }.onSuccess { l.reload() }.onFailure { snack.showSnackbar(it.message ?: "Failed") }
                    edit = null
                }
            }) { Bold("Save", 15, C.Accent) } },
            dismissButton = { TextButton({ edit = null }) { Bold("Cancel", 15, C.Muted) } })
    }
}
private fun DetailRes.status() = tournament.status

@Composable
private fun InfoCell(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, m: Modifier) =
    Column(m, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = C.Accent, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Bold(label, 13, C.Muted, weight = androidx.compose.ui.text.font.FontWeight.Medium) }
        Spacer(Modifier.height(4.dp)); Bold(value, 17)
    }

@Composable
private fun SlotCell(n: Int, s: Slot?, canEdit: Boolean, onEdit: (Slot) -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Row(Modifier.fillMaxWidth().height(44.dp).clip(shape).background(Color(0x33FFFFFF)).border(1.dp, Color(0x22FFFFFF), shape)) {
        Box(Modifier.width(46.dp).fillMaxHeight().background(C.Dark), Alignment.Center) { Bold("$n", 20, if (s?.mine == true) C.Green else if (s != null) Color.White else Color(0xFFB0A8C0)) }
        Row(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 6.dp), Arrangement.Center, Alignment.CenterVertically) {
            if (s == null) Bold("-------", 14, C.Muted)
            else {
                Bold(s.name, 14, if (s.mine) C.Green else Color.White, maxLines = 1, modifier = Modifier.weight(1f, fill = false))
                if (s.mine && canEdit) IconButton({ onEdit(s) }, Modifier.size(28.dp)) { Icon(Icons.Filled.Edit, "Edit", tint = C.Green, modifier = Modifier.size(15.dp)) }
            }
        }
    }
}

@Composable
private fun ResultsBlock(id: Int, shot: String?) {
    val r = rememberLoader("res$id") { Repo.call { results(id) } }
    Card2 {
        Bold("Results", 19); Spacer(Modifier.height(8.dp))
        r.Show { res ->
            res.results.forEach { x ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Bold("#${x.position}", 15, C.Gold, modifier = Modifier.width(40.dp)); Bold(x.ign, 15, modifier = Modifier.weight(1f)); Bold("${x.kills} kills", 12, C.Muted); Spacer(Modifier.width(10.dp)); Bold(money(x.prize), 15, C.Green)
                }
            }
        }
        shot?.let { Spacer(Modifier.height(10.dp)); AsyncImage(it, null, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.FillWidth) }
    }
}

/** Join wizard: 1 Slots/Tables -> 2 Names -> 3 Confirm. Solo = fee per slot, Duo/Squad = fee per table. */
@Composable
fun JoinScreen(id: Int, onBack: () -> Unit, onDone: () -> Unit) {
    val l = rememberLoader(id) { Repo.call { tournament(id) } }
    val scope = rememberCoroutineScope()
    var step by remember { mutableIntStateOf(1) }
    val sel = remember { mutableStateListOf<Int>() }
    val names = remember { mutableStateMapOf<Int, String>() }
    val teams = remember { mutableStateMapOf<Int, String>() }
    var agreed by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }; var err by remember { mutableStateOf<String?>(null) }
    GradientBg { Column(Modifier.fillMaxSize()) {
        TopBar("Join match", { if (step > 1) step-- else onBack() })
        l.Show { d ->
            val t = d.tournament; val g = t.team_size; val max = d.max_slots_per_join
            val taken = d.slots.map { it.slot_no }.toSet()
            fun tableOf(n: Int) = (n - 1) / g + 1
            fun tableSlots(tb: Int) = ((tb - 1) * g + 1..minOf(tb * g, t.max_slots)).toList()
            val tables = if (g > 1) sel.map { tableOf(it) }.distinct().sorted() else emptyList()
            val units = if (g > 1) tables.size else sel.size
            val fee = (t.entry_fee.toDoubleOrNull() ?: 0.0) * units
            if (d.already_joined) { Box(Modifier.fillMaxSize(), Alignment.Center) { Bold("You have already joined this match", 16, C.Muted) }; return@Show }
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                listOf("Slots", "Names", "Confirm").forEachIndexed { i, n ->
                    val on = step >= i + 1
                    Box(Modifier.size(28.dp).clip(RoundedCornerShape(50)).background(if (on) C.Accent else Color(0x33FFFFFF)), Alignment.Center) { Bold("${i + 1}", 13) }
                    Spacer(Modifier.width(6.dp)); Bold(n, 13, if (on) Color.White else C.Muted)
                    if (i < 2) HorizontalDivider(Modifier.weight(1f).padding(horizontal = 8.dp), color = if (step > i + 1) C.Accent else Color(0x33FFFFFF))
                }
            }
            AnimatedContent(step, Modifier.weight(1f), transitionSpec = { (slideInHorizontally(tween(200)) { it / 4 } + fadeIn(tween(200))) togetherWith fadeOut(tween(100)) }, label = "wiz") { s ->
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    when (s) {
                        1 -> {
                            item { Bold(if (g == 1) "Pick a slot to secure your position" else "Pick a table for your team", 15, C.Muted)
                                if (g == 1) Bold("You can book up to $max slots at once. ${t.max_slots - taken.size} left.", 12, C.Muted) }
                            if (g == 1) items((1..t.max_slots).chunked(6)) { row ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    row.forEach { n -> val tk = n in taken; val on = n in sel
                                        Box(Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(12.dp)).background(if (tk) C.Dark else if (on) C.Accent else Color(0x33FFFFFF))
                                            .clickable(enabled = !tk) { if (on) sel.remove(n) else if (sel.size < max) sel.add(n) }, Alignment.Center) { Bold("$n", 15, if (tk) Color(0xFF555555) else Color.White) } }
                                    repeat(6 - row.size) { Spacer(Modifier.weight(1f)) }
                                }
                            } else items((1..(t.max_slots + g - 1) / g).toList()) { tb ->
                                val ts = tableSlots(tb); val tk = ts.any { it in taken }; val on = ts.all { it in sel } && !tk
                                Card2(onClick = if (tk) null else { { if (on) sel.removeAll(ts) else if (tables.size < max) sel.addAll(ts) } }) {
                                    Row(verticalAlignment = Alignment.CenterVertically) { Bold("Table $tb", 16, if (tk) C.Muted else Color.White); Spacer(Modifier.weight(1f)); Bold(if (tk) "TAKEN" else if (on) "SELECTED" else "FREE", 12, if (tk) C.Red else if (on) C.Accent else C.Green) }
                                    Bold("Slots " + ts.joinToString(", "), 12, C.Muted)
                                }
                            }
                        }
                        2 -> {
                            val list = if (g == 1) sel.sorted() else tables.flatMap { tableSlots(it) }
                            if (g == 4) items(tables) { tb -> Field(teams[tb] ?: "", { teams[tb] = it }, "Team name · Table $tb") }
                            items(list) { n -> Field(names[n] ?: "", { names[n] = it }, if (g == 1) "Slot $n" else "Player · slot $n") }
                        }
                        else -> {
                            item { Card2 {
                                Bold("Match #${t.code}", 16, C.Accent); Spacer(Modifier.height(8.dp))
                                (if (g == 1) sel.sorted() else tables.flatMap { tableSlots(it) }).forEach { n -> Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) { Bold("Slot $n", 14, C.Muted); Spacer(Modifier.weight(1f)); Bold(names[n] ?: "", 14) } }
                                HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Color(0x33FFFFFF))
                                Row { Bold(if (g > 1) "${tables.size} table(s)" else "${sel.size} slot(s)", 14, C.Muted); Spacer(Modifier.weight(1f)); Bold(money("%.2f".format(fee)), 20, C.Gold) }
                            } }
                            item { Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(agreed, { agreed = it }); Bold("I agree to the tournament rules", 14) } }
                            d.rules?.takeIf { it.isNotBlank() }?.let { r -> item { Bold(r, 12, C.Muted) } }
                            err?.let { e -> item { Bold(e, 13, C.Red) } }
                        }
                    }
                }
            }
            val ready = when (step) { 1 -> units > 0; 2 -> (if (g == 1) sel.toList() else tables.flatMap { tableSlots(it) }).all { !names[it].isNullOrBlank() } && (g != 4 || tables.all { !teams[it].isNullOrBlank() }); else -> agreed }
            Box(Modifier.navigationBarsPadding().padding(14.dp)) {
                PrimaryButton(if (step < 3) "Next" else "Pay ${money("%.2f".format(fee))} & Join", loading = busy, enabled = ready) {
                    if (step < 3) step++ else {
                        busy = true; err = null
                        val entries = (if (g == 1) sel.sorted() else tables.flatMap { tableSlots(it) }).map { Entry(it, names[it]!!.trim()) }
                        scope.launch {
                            Repo.call { join(id, JoinReq(entries, teams.mapKeys { it.key.toString() })) }.onSuccess { onDone() }.onFailure { err = it.message; if (it.message?.contains("taken") == true) { step = 1; sel.clear(); l.reload() } }
                            busy = false
                        }
                    }
                }
            }
        }
    } }
}
