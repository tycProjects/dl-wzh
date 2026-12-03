package com.droidstore.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidstore.app.data.Api
import com.droidstore.app.ui.components.glassCardColors
import com.droidstore.app.ui.tr

/** Публичный профиль: имя, галочки, число оценок и уровень. */
@Composable
fun PublicProfileScreen(userId: String, onBack: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var badges by remember { mutableStateOf<List<String>>(emptyList()) }
    var ratings by remember { mutableStateOf(0L) }
    var level by remember { mutableStateOf(1) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(userId) {
        val p = runCatching { Api.publicProfile(userId) }.getOrNull()
        if (p != null) {
            name = p.optString("name")
            val arr = p.optJSONArray("badges")
            badges = (0 until (arr?.length() ?: 0)).map { arr!!.getString(it) }
            ratings = p.optLong("ratings_count")
            level = p.optInt("level", 1)
        }
        loaded = true
    }
    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TextButton(onClick = onBack) { Text(tr("Назад")) }
        Text(name.ifBlank { tr("Пользователь") }, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (badges.isNotEmpty()) {
            Text(badges.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Card(shape = RoundedCornerShape(28.dp), colors = glassCardColors(), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${tr("Уровень")} $level", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(progress = { ((ratings % (level * level)).toFloat() / (level * level)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
                Text("${tr("Оценок")}: $ratings", style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (loaded && name.isBlank()) {
            Text(tr("Профиль не найден."), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
