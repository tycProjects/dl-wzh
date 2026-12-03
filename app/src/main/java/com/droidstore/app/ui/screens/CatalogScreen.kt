package com.droidstore.app.ui.screens

import com.droidstore.app.ui.tr
import com.droidstore.app.ui.components.AnimatedFilledTonalButton

import androidx.compose.foundation.background
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import com.droidstore.app.ui.components.glassCardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidstore.app.data.Api
import com.droidstore.app.data.AppItem
import com.droidstore.app.data.CATEGORIES
import com.droidstore.app.ui.components.AppIcon
import com.droidstore.app.ui.components.CatalogSkeleton
import com.droidstore.app.ui.components.ErrorText
import com.droidstore.app.ui.components.Stars
import com.droidstore.app.ui.components.pressScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun networkError(): String = tr("Нет связи с сервером. Проверьте интернет и попробуйте снова.")

@Composable
fun CatalogScreen(onOpenApp: (Int) -> Unit) {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("downloads") }
    var category by remember { mutableStateOf<String?>(null) }
    var minRating by remember { mutableStateOf(0.0) }
    var verifiedOnly by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<AppItem>?>(null) }
    var popular by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var fresh by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var top by remember { mutableStateOf<List<AppItem>>(emptyList()) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }

    // Поиск и фильтры: запрос уходит с небольшой задержкой, чтобы не спамить сервер на каждой букве
    LaunchedEffect(query, sort, category, reloadKey) {
        if (query.isNotBlank()) delay(350)
        error = null
        try {
            apps = Api.catalog(query.trim(), sort, category)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            error = networkError() + " [" + (e.message ?: e.javaClass.simpleName).take(160) + "]"
        }
    }
    // Разделы главной: отдельные выборки без поиска и фильтров
    LaunchedEffect(reloadKey) {
        scope.launch {
            runCatching {
                popular = Api.catalog("", "downloads").take(8)
                fresh = Api.catalog("", "new").take(8)
                top = Api.catalog("", "rating").take(8)
            }
        }
    }

    val showSections = query.isBlank() && category == null
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
        com.droidstore.app.ui.ScrollFx.offset = listState.firstVisibleItemIndex * 300f + listState.firstVisibleItemScrollOffset
    }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        tr("Каталог"),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        tr("Приложения для Android"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AnimatedFilledTonalButton(onClick = { reloadKey++ }, shape = CircleShape) { Text(tr("Обновить")) }
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(tr("Поиск приложений")) },
                leadingIcon = { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            com.droidstore.app.ui.components.PillSegmented(
                options = listOf("downloads" to tr("Популярные"), "new" to tr("Новинки"), "rating" to tr("Рейтинг")),
                selected = sort,
                onSelect = { sort = it },
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { FilterChip(selected = category == null, onClick = { category = null }, label = { Text(tr("Все")) }) }
                items(CATEGORIES) { (key, label) ->
                    FilterChip(selected = category == key, onClick = { category = key }, label = { Text(label) })
                }
            }
        }
        item { ErrorText(error) }

        item { com.droidstore.app.ui.screens.EventsSection(onOpenApp = onOpenApp) }
        if (showSections && popular.isNotEmpty()) {
            item { HeroCard(popular.first(), onClick = { onOpenApp(popular.first().id) }) }
        }
        if (showSections) {
            appRow(tr("Популярные"), popular, onOpenApp)
            appRow(tr("Новинки"), fresh, onOpenApp)
            appRow(tr("Лучшие по рейтингу"), top, onOpenApp)
            item {
                Text(tr("Все приложения"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
        }

        val list = apps?.filter { a ->
            (minRating <= 0.0 || (a.ratingAverage ?: 0.0) >= minRating) &&
                (!verifiedOnly || a.studioBadges.any { it.startsWith("verified") })
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.0 to tr("Любой рейтинг"), 4.0 to "от 4★", 4.5 to "от 4.5★").forEach { (value, label) ->
                    FilterChip(selected = minRating == value, onClick = { minRating = value }, label = { Text(label) })
                }
                FilterChip(selected = verifiedOnly, onClick = { verifiedOnly = !verifiedOnly }, label = { Text(tr("Проверенные студии")) })
            }
        }
        when {
            list == null && error == null -> item { CatalogSkeleton() }
            list == null -> item { Text(tr("Каталог не загрузился."), style = MaterialTheme.typography.bodyMedium) }
            list.isEmpty() -> item {
                Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        if (query.isBlank()) tr("Пока нет опубликованных приложений.") else "Ничего не найдено по запросу «${query.trim()}».",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(tr("Попробуйте другой запрос или категорию."), style = MaterialTheme.typography.bodyMedium)
                }
            }
            else -> items(list, key = { it.id }) { app ->
                AppCard(app, onClick = { onOpenApp(app.id) })
            }
        }
        item { Spacer(Modifier.height(96.dp)) }
    }
}

/** Горизонтальный ряд приложений с заголовком. Пустой ряд не показывается. */
private fun LazyListScope.appRow(title: String, apps: List<AppItem>, onOpen: (Int) -> Unit) {
    if (apps.isEmpty()) return
    item {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    }
    item {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(apps, key = { it.id }) { app -> MiniCard(app, onClick = { onOpen(app.id) }) }
        }
    }
}

@Composable
private fun MiniCard(app: AppItem, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Column(
        Modifier
            .width(132.dp)
            .pressScale(source)
            .clickable(interactionSource = source, indication = LocalIndication.current, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        AppIcon(com.droidstore.app.data.Api.imageUrl(app.iconPath), 96)
        Text(app.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Stars(app.ratingAverage, null)
    }
}

@Composable
fun AppCard(app: AppItem, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Card(
        shape = RoundedCornerShape(32.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.08f)),
        colors = glassCardColors(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(source)
            .clickable(interactionSource = source, indication = LocalIndication.current, onClick = onClick),
    ) {
        Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(com.droidstore.app.data.Api.imageUrl(app.iconPath), 84)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(app.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (app.status == "suspended") {
                    Text("Ограничено: ${app.restrictionReason.ifBlank { "причинанеуказана" }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(app.studioName ?: "", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    com.droidstore.app.ui.components.VerifiedSeal(app.studioBadges, 14)
                }
                if (app.badges.isNotEmpty() || app.isBeta) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (if (app.isBeta) listOf("beta") + app.badges else app.badges).take(3).forEach { b ->
                            com.droidstore.app.ui.components.BadgeChip(b)
                        }
                    }
                }
                Text(app.shortDescription, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Stars(app.ratingAverage, app.ratingCount)
                    Text("Скачиваний: ${app.downloads}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Большая выразительная карточка первого приложения (Material 3 Expressive). */
@Composable
private fun HeroCard(app: AppItem, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Card(
        shape = RoundedCornerShape(40.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(source)
            .clickable(interactionSource = source, indication = LocalIndication.current, onClick = onClick),
    ) {
        Column(Modifier.background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(androidx.compose.ui.graphics.Color(0xFF7A3FB0), androidx.compose.ui.graphics.Color(0xFFB98BFF), androidx.compose.ui.graphics.Color(0xFFFF7AC6)))).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Выбор редакции"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(com.droidstore.app.data.Api.imageUrl(app.iconPath), 88)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text(app.studioName ?: "", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Stars(app.ratingAverage, app.ratingCount)
                }
            }
            Text(app.shortDescription, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
