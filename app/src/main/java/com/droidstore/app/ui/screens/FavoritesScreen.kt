package com.droidstore.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.droidstore.app.data.AppItem
import com.droidstore.app.ui.tr

/** Избранное: приложения, которые пользователь сохранил. */
@Composable
fun FavoritesScreen(onBack: () -> Unit, onOpenApp: (Int) -> Unit) {
    var apps by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        apps = runCatching { Api.myFavoriteApps() }.getOrDefault(emptyList())
        loaded = true
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { TextButton(onClick = onBack) { Text(tr("Назад")) } }
        item { Text(tr("Избранное"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold) }
        if (loaded && apps.isEmpty()) {
            item { Text(tr("В избранном пока пусто. Откройте приложение и нажмите «В избранное»."), style = MaterialTheme.typography.bodyMedium) }
        }
        items(apps, key = { it.id }) { app ->
            AppCard(app, onClick = { onOpenApp(app.id) })
        }
    }
}
