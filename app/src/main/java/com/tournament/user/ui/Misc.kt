package com.tournament.user.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.tournament.user.data.*
import com.tournament.user.push.Push
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import androidx.compose.foundation.clickable

@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    val l = rememberLoader("notifs", 20000) { Repo.call { notifications() } }
    val uri = LocalUriHandler.current
    GradientBg { Column(Modifier.fillMaxSize()) {
        TopBar("Notifications", onBack)
        l.Show { r ->
            if (r.notifications.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Bold("No notifications", 16, C.Muted) }
            else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(r.notifications, key = { it.nid }) { n ->
                    Card2(onClick = n.link?.let { lk -> { uri.openUri(lk) } }) {
                        Bold(n.title, 16); Spacer(Modifier.height(4.dp)); Bold(n.body, 14, C.Muted, weight = androidx.compose.ui.text.font.FontWeight.Medium)
                        n.image_url?.let { AsyncImage(it, null, Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.FillWidth) }
                        n.link?.let { Bold("Open link ›", 13, C.Accent, modifier = Modifier.padding(top = 8.dp)) }
                        Bold(n.created_at, 11, C.Muted, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    } }
}

@Composable
fun MyMatchesScreen(nav: (String) -> Unit) {
    val l = rememberLoader("mm", 15000) { Repo.call { myMatches() } }
    Column(Modifier.fillMaxSize()) {
        TopBar("My Matches")
        l.Show { r ->
            if (r.matches.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Bold("You haven't joined any match", 16, C.Muted) }
            else LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                items(r.matches, key = { it.id }) { m ->
                    Card2(onClick = { nav("players/${m.id}") }) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Bold("#${m.code} · ${m.category}", 14, C.Accent); Spacer(Modifier.weight(1f)); StatusChip(m.status) }
                        Bold(m.title, 17, modifier = Modifier.padding(top = 4.dp)); Bold("${dateOf(m.start_time)} · ${timeOf(m.start_time)}", 13, C.Muted)
                        Bold("Slots: ${m.slots ?: "-"}", 13, C.Muted)
                        if (m.room_id != null) { Spacer(Modifier.height(8.dp)); Bold("Room ID: ${m.room_id}", 16, C.Green); Bold("Password: ${m.room_pass}", 16, C.Green) }
                        else if (m.status != "completed" && m.status != "cancelled") Bold("Room ID & password will appear here before the match", 12, C.Muted, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(nav: (String) -> Unit, onLogout: () -> Unit) {
    val meL = rememberLoader("me2") { Repo.call { me() } }
    val contentL = rememberLoader("content") { Repo.call { content() } }
    val ctx = LocalContext.current; val uri = LocalUriHandler.current; val scope = rememberCoroutineScope()
    var ign by remember { mutableStateOf<String?>(null) }; var msg by remember { mutableStateOf<String?>(null) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        if (u != null) scope.launch {
            val bytes = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } } ?: return@launch
            val type = ctx.contentResolver.getType(u) ?: "image/jpeg"
            val part = MultipartBody.Part.createFormData("file", "avatar", bytes.toRequestBody(type.toMediaType()))
            Repo.call { avatar(part) }.onSuccess { meL.reload() }.onFailure { msg = it.message }
        }
    }
    Column(Modifier.fillMaxSize()) {
        TopBar("Profile")
        meL.Show { r ->
            val u = r.user; if (ign == null) ign = u.ign ?: u.username
            Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.clickable { pick.launch("image/*") }) { Avatar(u.avatar_url, 96, C.Accent) }
                Bold("Tap photo to change", 11, C.Muted); Bold(u.username, 20); Bold("${u.email} · ${u.phone}", 13, C.Muted)
                Field(ign ?: "", { ign = it }, "In-game name")
                msg?.let { Bold(it, 13, C.Green) }
                PrimaryButton("Save") { scope.launch { Repo.call { updateMe(mapOf("ign" to (ign ?: "").trim())) }.onSuccess { msg = "Saved" }.onFailure { msg = it.message } } }
                val set = (contentL.state.value as? UiState.Ok)?.data
                set?.settings?.get("support_link")?.takeIf { it.isNotBlank() }?.let { PrimaryButton("Customer support", color = C.AccentDark) { uri.openUri(it) } }
                set?.social?.forEach { s -> PrimaryButton(s.name, color = C.AccentDark) { uri.openUri(s.url) } }
                PrimaryButton("Notifications", color = C.AccentDark) { nav("notifications") }
                PrimaryButton("Logout", color = C.Red) { Push.logout(); Session.logout(); onLogout() }
                Bold("v${com.tournament.user.BuildConfig.VERSION_NAME}", 11, C.Muted)
            }
        }
    }
}
