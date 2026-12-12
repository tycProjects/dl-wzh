package com.legendclub.admin.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.legendclub.admin.data.*
import com.legendclub.admin.AutoDepositService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable


@Composable
fun MoneyScreen(onBack: () -> Unit) {
    var part by rememberSaveable { mutableStateOf("dep") }; var st by rememberSaveable { mutableStateOf("pending") }
    val l = rememberLoader(part to st, 10000) { Repo.call { when (part) { "dep" -> get("admin/deposits", mapOf("status" to st)); "wd" -> get("admin/withdrawals", mapOf("status" to if (st == "approved") "paid" else st)); else -> get("admin/sms") } } }
    var msg by remember { mutableStateOf<String?>(null) }; val act = rememberAction({ l.reload() }) { msg = it }
    Column(Modifier.fillMaxSize()) {
        TopBar("Withdrawals & Deposits", onBack)
        Chips(listOf("dep" to "Deposits", "wd" to "Withdrawals", "sms" to "SMS inbox"), part) { part = it }
        if (part != "sms") { Spacer(Modifier.height(6.dp)); Chips(listOf("pending" to "Pending", "approved" to if (part == "wd") "Paid" else "Approved", "rejected" to "Rejected"), st) { st = it } }
        msg?.let { Bold(it, 13, if (it == "Done") C.Green else C.Red, modifier = Modifier.padding(16.dp, 6.dp)) }
        l.Show { r ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (part) {
                    "dep" -> items(r.arr("deposits"), key = { it.str("id") }) { d -> Card2 {
                        Row { Bold("${d.str("username")} · ${d.str("method").uppercase()}", 15, modifier = Modifier.weight(1f)); Bold(money(d.str("amount")), 17, C.Gold) }
                        Bold("TrxID ${d.str("trx_id")}${d.str("sender_number").let { if (it.isNotBlank()) " · from $it" else "" }}", 13, C.Muted); Bold(d.str("created_at") + if (d.str("auto_matched") == "1") " · auto (SMS)" else "", 11, C.Muted)
                        if (d.str("status") == "pending") { Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallBtn("Approve", C.Green) { act { post("admin/deposits/${d.str("id")}/approve") } }; SmallBtn("Reject", C.Red) { act { post("admin/deposits/${d.str("id")}/reject", mapOf("note" to "")) } } } } } }
                    "wd" -> items(r.arr("withdrawals"), key = { it.str("id") }) { d -> Card2 {
                        Row { Bold("${d.str("username")} · ${d.str("method").uppercase()}", 15, modifier = Modifier.weight(1f)); Bold(money(d.str("amount")), 17, C.Gold) }
                        Bold("Send to ${d.str("number")}", 14, C.Green); Bold(d.str("created_at"), 11, C.Muted)
                        if (d.str("status") == "pending") { Spacer(Modifier.height(8.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallBtn("Mark paid", C.Green) { act { post("admin/withdrawals/${d.str("id")}/paid") } }; SmallBtn("Reject & refund", C.Red) { act { post("admin/withdrawals/${d.str("id")}/reject", mapOf("note" to "")) } } } } } }
                    else -> items(r.arr("sms"), key = { it.str("id") }) { d -> Card2 { Row { Bold("${d.str("provider").uppercase()} · ${d.str("trx_id")}", 14, modifier = Modifier.weight(1f)); Bold(money(d.str("amount")), 16, C.Gold) }
                        Bold("from ${d.str("payer")} · ${d.str("created_at")}", 12, C.Muted); Bold(if (d.str("claimed") == "1") "Matched a deposit" else "Waiting for user's TrxID", 12, if (d.str("claimed") == "1") C.Green else C.Bronze) } }
                }
            }
        }
    }
}

@Composable
fun NotifyScreen(onBack: () -> Unit) {
    val hist = rememberLoader("nh", 20000) { Repo.call { get("admin/notifications") } }
    var title by remember { mutableStateOf("") }; var body by remember { mutableStateOf("") }; var link by remember { mutableStateOf("") }; var uid by remember { mutableStateOf("") }; var imgLink by remember { mutableStateOf("") }
    var img by remember { mutableStateOf<String?>(null) }; var msg by remember { mutableStateOf<String?>(null) }; var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val pick = rememberUploader { r -> r.onSuccess { img = it; msg = null }.onFailure { msg = it.message } }
    GradientBg { Column(Modifier.fillMaxSize().imePadding()) {
        TopBar("Send notification", onBack)
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { Field(title, { title = it }, "Title") }
            item { Field(body, { body = it }, "Message") }
            item { Field(link, { link = it }, "Link (optional) — e.g. site.com or https://…") }
            item { Field(uid, { uid = it }, "User ID (empty = everyone; copy it from Users tab)") }
            item { Field(imgLink, { imgLink = it }, "Image link (optional, instead of gallery)") }
            item { OutlinedButton(pick, Modifier.fillMaxWidth().height(52.dp)) { Bold(if (img == null) "Add image from gallery (optional)" else "Change image", 14) } }
            img?.let { u -> item { Row(verticalAlignment = Alignment.CenterVertically) { AsyncImage(u, null, Modifier.size(90.dp), contentScale = ContentScale.Crop); Spacer(Modifier.width(12.dp)); TextButton({ img = null }) { Bold("Remove", 14, C.Red) } } } }
            msg?.let { m -> item { Bold(m, 13, if (m == "Sent") C.Green else C.Red) } }
            item { PrimaryButton("Send", loading = busy, enabled = title.length >= 2 && body.isNotBlank()) {
                busy = true; msg = null
                val b = mutableMapOf<String, Any?>("title" to title.trim(), "body" to body.trim(), "link" to link.trim(), "image_url" to (img ?: imgLink.trim().ifBlank { null }))
                if (uid.isNotBlank()) b["user_id"] = uid.trim()
                scope.launch { Repo.call { post("admin/notify", b) }.onSuccess { msg = "Sent"; title = ""; body = ""; link = ""; img = null; imgLink = ""; hist.reload() }.onFailure { msg = it.message }; busy = false }
            } }
            item { Bold("History", 17) }
            (hist.state.value as? UiState.Ok)?.data?.arr("notifications")?.let { list -> items(list, key = { it.str("id") }) { n -> Card2 {
                Bold(n.str("title"), 15); Bold(n.str("body"), 13, C.Muted)
                Bold((if (n.str("username").isBlank()) "Everyone" else "To ${n.str("username")}") + " · ${n.str("type")} · ${n.str("created_at")}", 11, C.Muted)
                Bold("FCM accepted ${n.str("sent_ok")} · failed ${n.str("sent_fail")}", 11, if (n.int("sent_fail") > 0) C.Red else C.Green) } } }
        }
    } }
}
