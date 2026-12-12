package com.legendclub.admin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.legendclub.admin.data.*
import kotlinx.coroutines.launch

/** No server to manage any more: Firebase hosts everything. This screen shows health, the push key and JSON backup/restore. */
@Composable
fun ServerScreen(onBack: () -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val st = rememberLoader("srv", 15000) { Repo.call { get("admin/server/status") } }
    var msg by remember { mutableStateOf<String?>(null) }; var keyOn by remember { mutableStateOf(com.legendclub.admin.Fcm.hasKey()) }
    var export by remember { mutableStateOf<String?>(null) }; var restoreJson by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val saver = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")) { u ->
        if (u != null && export != null) { ctx.contentResolver.openOutputStream(u)?.use { it.write(export!!.toByteArray()) }; msg = "Backup saved"; export = null } }
    val keyPicker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) try {
            val txt = ctx.contentResolver.openInputStream(u)!!.use { it.readBytes().decodeToString() }; val j = org.json.JSONObject(txt)
            j.getString("client_email"); j.getString("private_key")
            if (j.getString("project_id") != "legend-club-99aeb") { msg = "This key is for project ${j.getString("project_id")}, not legend-club-99aeb"; return@rememberLauncherForActivityResult }
            Session.pushKey = txt; keyOn = true; msg = "Push key saved on this phone"
        } catch (e: Exception) { msg = "Not a valid service-account JSON" } }
    val restorePicker = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { u ->
        if (u != null) restoreJson = ctx.contentResolver.openInputStream(u)?.use { it.readBytes().decodeToString() } }
    GradientBg { Column(Modifier.fillMaxSize()) {
        TopBar("Server & backup", onBack)
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            st.Show { r ->
                val db = r.obj("database")
                Card2 {
                    Row { Bold("Firebase database", 15, modifier = Modifier.weight(1f)); Bold("${db.str("status").uppercase()} · ${db.str("latency_ms")} ms", 14, C.Green) }
                    Row { Bold("Push (FCM)", 15, modifier = Modifier.weight(1f)); Bold(if (keyOn) "key imported" else "no push key", 14, if (keyOn) C.Green else C.Red) }
                    Bold("Users ${r.str("users")} · Devices with push ${r.str("devices")}", 12, C.Muted)
                }
            }
            msg?.let { Bold(it, 13, if (it.startsWith("Not") || it.startsWith("This")) C.Red else C.Green) }
            Bold("Push notifications", 17)
            Bold("Firebase console > Project settings > Service accounts > Generate new private key. Pick that JSON file here. It stays on this phone only; anyone with the file can send pushes, so keep it private.", 12, C.Muted)
            PrimaryButton(if (keyOn) "Replace push key" else "Import push key (JSON)") { keyPicker.launch(arrayOf("application/json", "text/plain", "*/*")) }
            if (keyOn) PrimaryButton("Remove push key from this phone", color = C.Red) { Session.pushKey = null; keyOn = false }
            Bold("Backup", 17)
            Bold("Exports the whole database as one JSON file. Restore replaces everything, so export first.", 12, C.Muted)
            PrimaryButton("Export backup") { scope.launch { Repo.call { get("admin/backup/export") }.onSuccess { export = it.str("json"); saver.launch("legendclub-backup.json") }.onFailure { msg = "Not: " + it.message } } }
            PrimaryButton("Restore from file", color = C.Red) { restorePicker.launch(arrayOf("application/json", "text/plain", "*/*")) }
        }
        restoreJson?.let { js -> FormDialog("Restore backup", listOf("Type RESTORE to confirm"), "Restore", onOk = { v -> restoreJson = null
            scope.launch { Repo.call { post("admin/backup/restore", mapOf("json" to js, "confirm" to v[0])) }.onSuccess { msg = "Restored" }.onFailure { msg = "Not restored: " + it.message } } }, onNo = { restoreJson = null }) }
    } }
}

@Composable
fun ContentScreen(onBack: () -> Unit) {
    var tab by remember { mutableStateOf("sliders") }
    GradientBg { Column(Modifier.fillMaxSize().imePadding()) {
        TopBar("Content & settings", onBack)
        Row(Modifier.horizontalScroll(rememberScrollState())) { Chips(listOf("sliders" to "Sliders", "social_links" to "Social", "shop_items" to "Shop", "settings" to "Settings", "update" to "App update"), tab) { tab = it } }
        when (tab) { "settings" -> SettingsPane(); "update" -> UpdatePane(); else -> ListPane(tab) }
    } }
}

@Composable
fun ListPane(table: String) {
    val l = rememberLoader(table) { Repo.call { get("admin/content/$table") } }
    var msg by remember { mutableStateOf<String?>(null) }; val act = rememberAction({ l.reload() }) { msg = it }
    var a by remember(table) { mutableStateOf("") }; var b by remember(table) { mutableStateOf("") }; var c by remember(table) { mutableStateOf("") }; var img by remember(table) { mutableStateOf<String?>(null) }; var imgLink by remember(table) { mutableStateOf("") }
    val pick = rememberUploader { r -> r.onSuccess { img = it }.onFailure { msg = it.message } }
    val hasImage = table != "social_links" && table != "rule_categories"
    LazyColumn(contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 150.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Card2 {
            Bold("Add new", 15)
            if (table == "sliders") Field(a, { a = it }, "Link (optional)")
            if (table == "rule_categories") { Field(a, { a = it }, "Rule title"); Spacer(Modifier.height(8.dp)); Field(c, { c = it }, "Rule text") }
            if (table == "social_links") { Field(a, { a = it }, "Name (e.g. Facebook)"); Spacer(Modifier.height(8.dp)); Field(b, { b = it }, "URL") }
            if (table == "shop_items") { Field(a, { a = it }, "Text (optional)"); Spacer(Modifier.height(8.dp)); Field(b, { b = it }, "Link (optional) — opens when the picture is tapped"); Spacer(Modifier.height(8.dp)); Field(c, { c = it }, "Description (optional)") }
            if (hasImage) { Spacer(Modifier.height(8.dp)); Field(imgLink, { imgLink = it }, "Image link (optional, instead of gallery)") }
            if (hasImage) { Spacer(Modifier.height(8.dp)); OutlinedButton(pick, Modifier.fillMaxWidth()) { Bold(if (img == null) "Pick image from gallery" else "Image ready ✔", 14) } }
            Spacer(Modifier.height(8.dp))
            msg?.let { Bold(it, 12, if (it == "Done") C.Green else C.Red) }
            PrimaryButton("Add", enabled = (!hasImage || img != null || imgLink.isNotBlank() || table == "shop_items" && (a.isNotBlank() || c.isNotBlank()))) {
                val body: Map<String, Any?> = when (table) {
                    "sliders" -> mapOf("image_url" to (img ?: imgLink.trim().ifBlank { null }), "link" to a)
                    "social_links" -> mapOf("name" to a, "url" to b)
                    "rule_categories" -> mapOf("title" to a, "text" to c)
                    else -> mapOf("title" to a, "link" to b, "description" to c, "image_url" to (img ?: imgLink.trim().ifBlank { null }))
                }
                act { post("admin/content/$table", body) }; a = ""; b = ""; c = ""; img = null; imgLink = ""
            }
        } }
        (l.state.value as? UiState.Ok)?.data?.arr("items")?.let { list -> items(list, key = { it.str("id") }) { i -> Card2 { Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Bold(i.str("title").ifBlank { i.str("name") }.ifBlank { i.str("image_url").takeLast(30) }, 14); Bold(i.str("url").ifBlank { i.str("link") }.ifBlank { i.str("description") }, 11, C.Muted) }
            SmallBtn("Delete", C.Red) { act { delete("admin/content/$table/${i.str("id")}") } } } } } }
    }
}

@Composable
fun SettingsPane() {
    val l = rememberLoader("settings") { Repo.call { get("admin/settings") } }
    val keys = listOf("app_name" to "App name", "min_deposit" to "Minimum deposit", "min_withdraw" to "Minimum withdraw", "bkash_number" to "bKash number (shown to users)", "nagad_number" to "Nagad number (shown to users)", "support_link" to "Support link")
    val v = remember { mutableStateMapOf<String, String>() }; var msg by remember { mutableStateOf<String?>(null) }; val scope = rememberCoroutineScope()
    l.Show { r ->
        val s = r.obj("settings"); LaunchedEffect(r) { keys.forEach { (k, _) -> if (v[k] == null) v[k] = s.str(k) } }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            keys.forEach { (k, n) -> Field(v[k] ?: "", { v[k] = it }, n) }
            msg?.let { Bold(it, 13, if (it == "Saved") C.Green else C.Red) }
            PrimaryButton("Save settings") { scope.launch { Repo.call { put("admin/settings", v.toMap()) }.onSuccess { msg = "Saved" }.onFailure { msg = it.message } } }
        }
    }
}

@Composable
fun UpdatePane(scroll: Boolean = true) {
    var app by remember { mutableStateOf("user") }; var code by remember { mutableStateOf("") }; var name by remember { mutableStateOf("") }; var url by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }; var force by remember { mutableStateOf(false) }; var msg by remember { mutableStateOf<String?>(null) }; val scope = rememberCoroutineScope()
    Column((if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Chips(listOf("user" to "User app", "admin" to "Admin app"), app) { app = it }
        Field(code, { code = it }, "Version code (number, higher than installed)", keyboard = KeyboardType.Number); Field(name, { name = it }, "Version name (e.g. 1.0.1)")
        Field(url, { url = it }, "APK download link"); Field(notes, { notes = it }, "What's new")
        Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(force, { force = it }); Bold("Force update (users cannot skip)", 14) }
        msg?.let { Bold(it, 13, if (it == "Published") C.Green else C.Red) }
        PrimaryButton("Publish update", enabled = code.isNotBlank() && name.isNotBlank() && url.isNotBlank()) {
            scope.launch { Repo.call { post("admin/updates", mapOf("app" to app, "version_code" to (code.toIntOrNull() ?: 0), "version_name" to name, "url" to url, "force_update" to force, "notes" to notes)) }.onSuccess { msg = "Published" }.onFailure { msg = it.message } }
        }
    }
}
