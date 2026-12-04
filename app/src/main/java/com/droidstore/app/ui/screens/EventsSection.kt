package com.droidstore.app.ui.screens

import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidstore.app.ui.tr
import com.droidstore.app.data.Api
import com.droidstore.app.data.AppItem
import com.droidstore.app.ui.components.glassCardColors
import org.json.JSONObject

/** Подборки-события из админки: своя подборка по id, топ по скачиваниям, топ по рейтингу, новинки. */
@Composable
fun EventsSection(onOpenApp: (Int) -> Unit) {
    var events by remember { mutableStateOf<List<JSONObject>>(emptyList()) }
    LaunchedEffect(Unit) {
        try { events = Api.events() } catch (e: Exception) { events = emptyList() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        events.forEach { ev -> EventCard(ev, onOpenApp) }
    }
}

@Composable
private fun EventCard(ev: JSONObject, onOpenApp: (Int) -> Unit) {
    var apps by remember(ev.optLong("id")) { mutableStateOf<List<AppItem>>(emptyList()) }
    LaunchedEffect(ev.optLong("id")) {
        try {
            apps = when (ev.optString("kind")) {
                "top_downloads" -> Api.topApps("downloads")
                "top_rated" -> Api.topApps("rating_avg")
                "newest" -> Api.topApps("published_at")
                else -> {
                    val ids = ev.optJSONArray("app_ids")?.let { arr -> (0 until arr.length()).map { arr.getInt(it) } } ?: emptyList()
                    Api.appsByIds(ids)
                }
            }
        } catch (e: Exception) {
            apps = emptyList()
        }
    }
    androidx.compose.material3.Card(
        shape = RoundedCornerShape(32.dp),
        colors = glassCardColors(MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        val context = androidx.compose.ui.platform.LocalContext.current
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (ev.optString("image_path").isNotBlank()) {
                com.droidstore.app.ui.components.RemoteImage(
                    url = Api.imageUrl(ev.optString("image_path")),
                    modifier = Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(24.dp)),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
            }
            Text(ev.optString("title"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            if (ev.optString("body").isNotBlank()) {
                Text(ev.optString("body"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            if (ev.optString("video_path").isNotBlank()) {
                androidx.compose.material3.FilledTonalButton(
                    onClick = {
                        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW)
                            .setDataAndType(android.net.Uri.parse(Api.imageUrl(ev.optString("video_path"))), "video/*")
                        context.startActivity(intent)
                    },
                    shape = androidx.compose.foundation.shape.CircleShape,
                ) { Text(tr("Смотреть видео")) }
            }
            if (ev.optString("kind") == "vote") {
                val opts = ev.optJSONArray("options")
                VoteBlock(
                    eventId = ev.optLong("id"),
                    options = (0 until (opts?.length() ?: 0)).map { opts!!.getString(it) },
                )
            }
            apps.take(5).forEach { app ->
                Text(
                    "• ${app.title}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.clickable { onOpenApp(app.id) },
                )
            }
        }
    }
}
