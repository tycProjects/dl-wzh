package com.droidstore.app.ui.screens

import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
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
import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.pressScale
import com.droidstore.app.data.Api
import com.droidstore.app.data.AppItem
import com.droidstore.app.data.Studio
import com.droidstore.app.ui.components.BadgeChip
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.LiquidGlassImage
import com.droidstore.app.ui.components.Stars
import com.droidstore.app.ui.components.glassCardColors

/** Страница студии: баннер, галочки, все опубликованные приложения студии. */
@Composable
fun StudioPageScreen(studioId: Int, studioName: String, onBack: () -> Unit, onOpenApp: (Int) -> Unit) {
    var studio by remember { mutableStateOf<Studio?>(null) }
    var apps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var trophyNames by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(studioId) {
        trophyNames = runCatching { Api.trophies("studio", studioId) }.getOrDefault(emptyList())
    }

    LaunchedEffect(studioId) {
        try {
            studio = Api.studioInfo(studioId)
            apps = Api.studioPublicApps(studioId)
        } catch (e: Exception) {
            error = tr("Не удалось загрузить студию. Проверьте интернет.")
        } finally {
            loaded = true
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { TextButton(onClick = onBack) { Text("Назад") } }
        item {
            Card(
                shape = RoundedCornerShape(40.dp),
                colors = glassCardColors(MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    studio?.bannerPath?.let { path ->
                        LiquidGlassImage(url = Api.imageUrl(path), modifier = Modifier.fillMaxWidth().height(160.dp))
                    }
                    Text(
                        studio?.name ?: studioName,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    studio?.let { st ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            st.badges.forEach { BadgeChip(it) }
                        }
                        Text(tr("Кубки"), style = MaterialTheme.typography.titleMedium)
                        if (trophyNames.isEmpty()) {
                            Text(tr("Кубков пока нет."), style = MaterialTheme.typography.bodyMedium)
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                trophyNames.forEach { name -> com.droidstore.app.ui.components.Trophy3D(name) }
                            }
                        }
                        if (st.description.isNotBlank()) {
                            Text(st.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }
        }
        item { Text("Приложения (${apps.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold) }
        item { ErrorText(error) }
        if (loaded && apps.isEmpty() && error == null) {
            item { Text(tr("Пока нет опубликованных приложений."), style = MaterialTheme.typography.bodyMedium) }
        }
        itemsIndexed(apps, key = { _, it -> it.id }) { index, app ->
            val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
            EnterAnimation(index) {
            Card(
                shape = RoundedCornerShape(32.dp),
                colors = glassCardColors(MaterialTheme.colorScheme.surfaceContainerHigh),
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(source)
                    .clickable(interactionSource = source, indication = null) { onOpenApp(app.id) },
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(app.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(app.shortDescription, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Stars(app.ratingAverage, app.ratingCount)
                    Text("Скачиваний: ${app.downloads}", style = MaterialTheme.typography.labelLarge)
                }
            }
            }
        }
    }
}
