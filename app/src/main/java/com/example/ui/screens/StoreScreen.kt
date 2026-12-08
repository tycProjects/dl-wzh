package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Shop
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.store.StoreAppItem
import com.example.store.StoreCategory
import com.example.store.StoreChannel
import com.example.ui.StoreUiState
import com.example.ui.components.GlassCard
import com.example.ui.components.formatBytes
import com.example.ui.theme.LocalForgeGlassTokens
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PlayStoreTab(val title: String) {
    FOR_YOU("Untuk Anda"),
    TOP_CHARTS("Populer"),
    CATEGORIES("Kategori"),
    CHANNELS("Sumber")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StoreScreen(
    state: StoreUiState,
    onSearchQueryChange: (String) -> Unit,
    onSearchGithubLive: () -> Unit,
    onSelectChannel: (StoreChannel?) -> Unit,
    onSelectCategory: (StoreCategory?) -> Unit,
    onSyncCatalog: () -> Unit,
    onInstallStoreApp: (StoreAppItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedDetailApp by remember { mutableStateOf<StoreAppItem?>(null) }
    var activeTabIndex by remember { mutableIntStateOf(0) }
    val activeTab = PlayStoreTab.entries[activeTabIndex]

    val openPlayStore: (String) -> Unit = remember(context) {
        { pkg ->
            val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg"))
            runCatching { context.startActivity(marketIntent) }
                .onFailure { runCatching { context.startActivity(webIntent) } }
        }
    }

    val openPlayStoreSearch: (String) -> Unit = remember(context) {
        { query ->
            val encoded = Uri.encode(query)
            val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=$encoded&c=apps"))
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=$encoded&c=apps"))
            runCatching { context.startActivity(marketIntent) }
                .onFailure { runCatching { context.startActivity(webIntent) } }
        }
    }

    val openPlayStoreHome: () -> Unit = remember(context) {
        {
            val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://apps"))
            val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps"))
            runCatching { context.startActivity(marketIntent) }
                .onFailure { runCatching { context.startActivity(webIntent) } }
        }
    }

    val openReleaseUrl: (String) -> Unit = remember(context) {
        { url ->
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }

    val handleAppAction: (StoreAppItem) -> Unit = { item ->
        when {
            !item.playStorePackage.isNullOrBlank() -> openPlayStore(item.playStorePackage)
            !item.directApkUrl.isNullOrBlank() ||
                !item.githubRepo.isNullOrBlank() ||
                !item.fdroidPackageId.isNullOrBlank() -> onInstallStoreApp(item)
            !item.releasePageUrl.isNullOrBlank() -> openReleaseUrl(item.releasePageUrl)
        }
    }

    val query = state.searchQuery.trim()
    val filteredItems = remember(state.items, state.selectedChannel, state.selectedCategory, query) {
        state.items.filter { item ->
            val matchesChannel = state.selectedChannel == null || item.channel == state.selectedChannel
            val matchesCat = state.selectedCategory == null || item.category == state.selectedCategory
            val matchesQuery = query.isEmpty() ||
                item.name.contains(query, ignoreCase = true) ||
                item.developer.contains(query, ignoreCase = true) ||
                item.description.contains(query, ignoreCase = true) ||
                item.packageId.contains(query, ignoreCase = true) ||
                item.tags.any { it.contains(query, ignoreCase = true) } ||
                item.channel.title.contains(query, ignoreCase = true)
            matchesChannel && matchesCat && matchesQuery
        }
    }

    val featuredItems = remember(state.items) {
        val preferredIds = listOf(
            "sz_shizuku",
            "gh_termux",
            "mod_revanced",
            "gh_seal",
            "gh_obtainium",
            "mod_lawnchair"
        )
        val picked = preferredIds.mapNotNull { id -> state.items.firstOrNull { it.id == id } }
        if (picked.isNotEmpty()) picked else state.items.take(6)
    }

    val recommendedTripleGroups = remember(state.items) {
        state.items.take(12).chunked(3)
    }

    val playStoreItems = remember(state.items) {
        state.items.filter { it.channel == StoreChannel.PLAY_STORE }
    }

    val topRatedItems = remember(filteredItems) {
        filteredItems.sortedWith(
            compareByDescending<StoreAppItem> { it.rating }
                .thenByDescending { it.isLiveSynced }
        )
    }

    val lastSyncLabel = remember(state.lastSyncedAtMillis, state.items.size) {
        val countPrefix = "${state.items.size} aplikasi"
        if (state.lastSyncedAtMillis <= 0L) "$countPrefix • Siap sinkronisasi"
        else {
            val fmt = SimpleDateFormat("dd MMM HH:mm", Locale.getDefault())
            "$countPrefix • Update: ${fmt.format(Date(state.lastSyncedAtMillis))}"
        }
    }

    if (selectedDetailApp != null) {
        val app = selectedDetailApp!!
        StoreAppDetailSheet(
            item = app,
            isDownloading = state.downloadingAppId == app.id,
            downloadProgress = if (state.downloadingAppId == app.id) state.downloadProgress else 0f,
            onPrimaryAction = {
                selectedDetailApp = null
                handleAppAction(app)
            },
            onOpenSourcePage = {
                app.releasePageUrl?.let(openReleaseUrl)
            },
            onSearchPlayAlternative = {
                openPlayStoreSearch(app.name)
            },
            onDismiss = { selectedDetailApp = null }
        )
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Play Store Top Search Bar + Sync Header + Play Store Tabs
        item {
            Column(
                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = {
                        Text(
                            stringResource(R.string.store_search_hint),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close))
                                }
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearchGithubLive() }),
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = LocalForgeGlassTokens.current.glassFillElevated,
                        unfocusedContainerColor = LocalForgeGlassTokens.current.glassFill
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("store_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.isSyncing) MaterialTheme.colorScheme.tertiary
                                    else Color(0xFF3EF2C8)
                                )
                        )
                        Text(
                            text = state.statusNote ?: lastSyncLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = onSyncCatalog,
                        enabled = !state.isSyncing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("store_sync_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (state.isSyncing) "Sinkron…" else "Perbarui")
                    }
                }

                if (state.isSyncing || state.isSearchingGithub) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }

                if (query.isEmpty()) {
                    SecondaryTabRow(
                        selectedTabIndex = activeTabIndex,
                        containerColor = Color.Transparent,
                        divider = { HorizontalDivider(color = LocalForgeGlassTokens.current.borderTop.copy(alpha = 0.25f)) }
                    ) {
                        PlayStoreTab.entries.forEachIndexed { idx, tab ->
                            Tab(
                                selected = idx == activeTabIndex,
                                onClick = { activeTabIndex = idx },
                                text = {
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (idx == activeTabIndex) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("store_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // 2. SEARCH MODE (Live F-Droid + GitHub Search + Play Store Search)
        if (query.length >= 2) {
            item {
                GlassCard(modifier = Modifier.widthIn(max = 760.dp), contentPadding = 12.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Pencarian 4.000+ APK Langsung",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onSearchGithubLive,
                                enabled = !state.isSearchingGithub,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("store_github_live_search")
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (state.isSearchingGithub) "Mencari…" else "Cari F-Droid & GitHub",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = { openPlayStoreSearch(query) },
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("store_play_live_search")
                            ) {
                                Icon(Icons.Default.Shop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Play Store Asli", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (state.searchResults.isNotEmpty()) {
                item {
                    StoreSectionHeader(
                        title = "Hasil Live F-Droid & GitHub",
                        subtitle = "${state.searchResults.size} APK siap unduh & pasang langsung",
                        icon = Icons.Default.Verified,
                        modifier = Modifier.widthIn(max = 760.dp)
                    )
                }
                items(state.searchResults, key = { "live_${it.id}" }) { app ->
                    StoreVerticalAppRow(
                        item = app,
                        isDownloading = state.downloadingAppId == app.id,
                        downloadProgress = if (state.downloadingAppId == app.id) state.downloadProgress else 0f,
                        onRowClick = { selectedDetailApp = app },
                        onActionClick = { handleAppAction(app) },
                        modifier = Modifier.widthIn(max = 760.dp)
                    )
                }
            }

            if (filteredItems.isNotEmpty()) {
                item {
                    StoreSectionHeader(
                        title = "Cocok di Katalog ForgeAPK",
                        subtitle = "${filteredItems.size} aplikasi ditemukan",
                        icon = Icons.Default.GridView,
                        modifier = Modifier.widthIn(max = 760.dp)
                    )
                }
                items(filteredItems, key = { "match_${it.id}" }) { app ->
                    StoreVerticalAppRow(
                        item = app,
                        isDownloading = state.downloadingAppId == app.id,
                        downloadProgress = if (state.downloadingAppId == app.id) state.downloadProgress else 0f,
                        onRowClick = { selectedDetailApp = app },
                        onActionClick = { handleAppAction(app) },
                        modifier = Modifier.widthIn(max = 760.dp)
                    )
                }
            } else if (state.searchResults.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.widthIn(max = 760.dp)) {
                        Text(
                            text = "Belum ada di daftar cepat. Ketuk 'Cari F-Droid & GitHub' untuk mencari di 4.000+ APK atau buka 'Play Store Asli'.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // 3. PLAY STORE-STYLE TAB CONTENT
            when (activeTab) {
                PlayStoreTab.FOR_YOU -> {
                    // Editorial Featured Banner Carousel
                    item {
                        LazyRow(
                            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(featuredItems, key = { "feat_${it.id}" }) { item ->
                                StoreFeaturedBannerCard(
                                    item = item,
                                    isDownloading = state.downloadingAppId == item.id,
                                    downloadProgress = if (state.downloadingAppId == item.id) state.downloadProgress else 0f,
                                    onCardClick = { selectedDetailApp = item },
                                    onActionClick = { handleAppAction(item) }
                                )
                            }
                        }
                    }

                    // Play Store-style 3-row swipeable carousel: Rekomendasi Populer
                    if (recommendedTripleGroups.isNotEmpty()) {
                        item {
                            StoreSectionHeader(
                                title = "Direkomendasikan untuk Anda",
                                subtitle = "Aplikasi pilihan paling banyak dipasang minggu ini",
                                icon = Icons.Default.Star,
                                showAllAction = true,
                                onViewAllClick = { activeTabIndex = PlayStoreTab.TOP_CHARTS.ordinal },
                                modifier = Modifier.widthIn(max = 760.dp)
                            )
                        }
                        item {
                            LazyRow(
                                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recommendedTripleGroups) { group ->
                                    Column(
                                        modifier = Modifier.width(296.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        group.forEach { app ->
                                            StoreCompactListCell(
                                                item = app,
                                                isDownloading = state.downloadingAppId == app.id,
                                                downloadProgress = if (state.downloadingAppId == app.id) state.downloadProgress else 0f,
                                                onCardClick = { selectedDetailApp = app },
                                                onActionClick = { handleAppAction(app) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Play Store Direct Quick Access Card + Horizontal Carousel
                    if (playStoreItems.isNotEmpty()) {
                        item {
                            StoreSectionHeader(
                                title = "Google Play Store Pilihan",
                                subtitle = "Aplikasi populer resmi • Buka langsung di Play Store",
                                icon = Icons.Default.Shop,
                                showAllAction = true,
                                onViewAllClick = openPlayStoreHome,
                                modifier = Modifier.widthIn(max = 760.dp)
                            )
                        }
                        item {
                            LazyRow(
                                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(playStoreItems, key = { "ps_row_${it.id}" }) { app ->
                                    StoreCompactTileCard(
                                        item = app,
                                        isDownloading = false,
                                        downloadProgress = 0f,
                                        onCardClick = { selectedDetailApp = app },
                                        onActionClick = { handleAppAction(app) }
                                    )
                                }
                            }
                        }
                    }

                    // Remaining channels as rich Play Store shelves
                    listOf(
                        StoreChannel.SHIZUKU_STORE,
                        StoreChannel.GITHUB_TRUSTED,
                        StoreChannel.APK_MOD
                    ).forEach { channel ->
                        val itemsForChannel = state.items.filter { it.channel == channel }
                        if (itemsForChannel.isNotEmpty()) {
                            item(key = "shelf_hdr_${channel.name}") {
                                StoreSectionHeader(
                                    title = channel.title,
                                    subtitle = channel.subtitle,
                                    icon = channelIcon(channel),
                                    showAllAction = true,
                                    onViewAllClick = {
                                        onSelectChannel(channel)
                                        activeTabIndex = PlayStoreTab.CHANNELS.ordinal
                                    },
                                    modifier = Modifier.widthIn(max = 760.dp)
                                )
                            }
                            item(key = "shelf_row_${channel.name}") {
                                LazyRow(
                                    modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    items(itemsForChannel, key = { "tile_${it.id}" }) { app ->
                                        StoreCompactTileCard(
                                            item = app,
                                            isDownloading = state.downloadingAppId == app.id,
                                            downloadProgress = if (state.downloadingAppId == app.id) state.downloadProgress else 0f,
                                            onCardClick = { selectedDetailApp = app },
                                            onActionClick = { handleAppAction(app) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PlayStoreTab.TOP_CHARTS -> {
                    item {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = state.selectedChannel == null,
                                onClick = { onSelectChannel(null) },
                                label = { Text("Terpopuler Semua") }
                            )
                            StoreChannel.entries.forEach { channel ->
                                FilterChip(
                                    selected = state.selectedChannel == channel,
                                    onClick = {
                                        onSelectChannel(if (state.selectedChannel == channel) null else channel)
                                    },
                                    leadingIcon = {
                                        Icon(channelIcon(channel), contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(channel.badge) }
                                )
                            }
                        }
                    }

                    item {
                        StoreSectionHeader(
                            title = "Peringkat Paling Populer",
                            subtitle = "${topRatedItems.size} aplikasi berdasarkan rating & unduhan",
                            icon = Icons.Default.Leaderboard,
                            modifier = Modifier.widthIn(max = 760.dp)
                        )
                    }

                    itemsIndexed(topRatedItems, key = { _, app -> "rank_${app.id}" }) { index, app ->
                        StoreRankedAppRow(
                            rank = index + 1,
                            item = app,
                            isDownloading = state.downloadingAppId == app.id,
                            downloadProgress = if (state.downloadingAppId == app.id) state.downloadProgress else 0f,
                            onRowClick = { selectedDetailApp = app },
                            onActionClick = { handleAppAction(app) },
                            modifier = Modifier.widthIn(max = 760.dp)
                        )
                    }
                }

                PlayStoreTab.CATEGORIES -> {
                    if (state.selectedCategory == null) {
                        item {
                            StoreSectionHeader(
                                title = "Jelajahi Kategori Aplikasi",
                                subtitle = "Pilih kategori seperti di Google Play Store",
                                icon = Icons.Default.Category,
                                modifier = Modifier.widthIn(max = 760.dp)
                            )
                        }
                        val catPairs = StoreCategory.entries.chunked(2)
                        items(catPairs) { pair ->
                            Row(
                                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { cat ->
                                    val count = state.items.count { it.category == cat }
                                    StoreCategoryCard(
                                        category = cat,
                                        appCount = count,
                                        onClick = { onSelectCategory(cat) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    } else {
                        val cat = state.selectedCategory
                        item {
                            Row(
                                modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StoreSectionHeader(
                                    title = cat.label,
                                    subtitle = "${filteredItems.size} aplikasi di kategori ini",
                                    icon = categoryIcon(cat),
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { onSelectCategory(null) }) {
                                    Text("Semua Kategori")
                                }
                            }
                        }
                        items(filteredItems, key = { "cat_${it.id}" }) { app ->
                            StoreVerticalAppRow(
                                item = app,
                                isDownloading = state.downloadingAppId == app.id,
                                downloadProgress = if (state.downloadingAppId == app.id) state.downloadProgress else 0f,
                                onRowClick = { selectedDetailApp = app },
                                onActionClick = { handleAppAction(app) },
                                modifier = Modifier.widthIn(max = 760.dp)
                            )
                        }
                    }
                }

                PlayStoreTab.CHANNELS -> {
                    item {
                        Column(
                            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = state.selectedChannel == null,
                                    onClick = { onSelectChannel(null) },
                                    label = { Text("Semua Store (${state.items.size})") },
                                    modifier = Modifier.testTag("store_filter_all")
                                )
                                StoreChannel.entries.forEach { channel ->
                                    FilterChip(
                                        selected = state.selectedChannel == channel,
                                        onClick = {
                                            onSelectChannel(if (state.selectedChannel == channel) null else channel)
                                        },
                                        leadingIcon = {
                                            Icon(channelIcon(channel), contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text(channel.title) },
                                        modifier = Modifier.testTag("store_filter_${channel.name.lowercase()}")
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StoreCategory.entries.forEach { cat ->
                                    FilterChip(
                                        selected = state.selectedCategory == cat,
                                        onClick = {
                                            onSelectCategory(if (state.selectedCategory == cat) null else cat)
                                        },
                                        label = { Text(cat.label) }
                                    )
                                }
                            }
                        }
                    }

                    items(filteredItems, key = { "ch_${it.id}" }) { app ->
                        StoreVerticalAppRow(
                            item = app,
                            isDownloading = state.downloadingAppId == app.id,
                            downloadProgress = if (state.downloadingAppId == app.id) state.downloadProgress else 0f,
                            onRowClick = { selectedDetailApp = app },
                            onActionClick = { handleAppAction(app) },
                            modifier = Modifier.widthIn(max = 760.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreSectionHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    showAllAction: Boolean = false,
    onViewAllClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (showAllAction && onViewAllClick != null) Modifier.clickable { onViewAllClick() }
                else Modifier
            )
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showAllAction && onViewAllClick != null) {
            IconButton(onClick = onViewAllClick) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Lihat semua $title")
            }
        }
    }
}

@Composable
private fun StoreFeaturedBannerCard(
    item: StoreAppItem,
    isDownloading: Boolean,
    downloadProgress: Float,
    onCardClick: () -> Unit,
    onActionClick: () -> Unit
) {
    val tokens = LocalForgeGlassTokens.current
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = Modifier
            .width(304.dp)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(item.accentArgb).copy(alpha = 0.28f),
                        tokens.glassFillElevated
                    )
                )
            )
            .border(0.75.dp, tokens.borderTop.copy(alpha = 0.42f), shape)
            .clickable { onCardClick() }
            .padding(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)
                ) {
                    Text(
                        text = "${item.channel.badge} • ${item.category.label}",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = "${item.rating} ★",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFBBF24)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isDownloading) {
                LinearProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp))
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    StoreAppAvatar(item = item, size = 40.dp)
                    Column {
                        Text(
                            text = item.developer,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Text(
                            text = "${item.downloadCountHint} • ${if (item.sizeBytes > 0) formatBytes(item.sizeBytes) else item.version}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                Button(
                    onClick = onActionClick,
                    enabled = !isDownloading,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = when {
                            isDownloading -> "${(downloadProgress * 100).toInt()}%"
                            item.playStorePackage != null -> "Buka"
                            else -> stringResource(R.string.btn_install_apk)
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun StoreCompactListCell(
    item: StoreAppItem,
    isDownloading: Boolean,
    downloadProgress: Float,
    onCardClick: () -> Unit,
    onActionClick: () -> Unit
) {
    val tokens = LocalForgeGlassTokens.current
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(tokens.glassFill)
            .border(0.75.dp, tokens.borderTop.copy(alpha = 0.25f), shape)
            .clickable { onCardClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        StoreAppAvatar(item = item, size = 46.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${item.category.label} • ${item.rating} ★ • ${if (item.sizeBytes > 0) formatBytes(item.sizeBytes) else item.downloadCountHint}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isDownloading) {
                LinearProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp))
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable(enabled = !isDownloading) { onActionClick() }
        ) {
            Text(
                text = when {
                    isDownloading -> "${(downloadProgress * 100).toInt()}%"
                    item.playStorePackage != null -> "Buka"
                    else -> stringResource(R.string.btn_install_apk)
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StoreCompactTileCard(
    item: StoreAppItem,
    isDownloading: Boolean,
    downloadProgress: Float,
    onCardClick: () -> Unit,
    onActionClick: () -> Unit
) {
    val tokens = LocalForgeGlassTokens.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .width(138.dp)
            .clip(shape)
            .background(tokens.glassFill)
            .border(0.75.dp, tokens.borderTop.copy(alpha = 0.28f), shape)
            .clickable { onCardClick() }
            .padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            StoreAppAvatar(item = item, size = 50.dp)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Text(
                    text = "${item.rating}★",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (item.sizeBytes > 0) formatBytes(item.sizeBytes) else item.downloadCountHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isDownloading) {
            LinearProgressIndicator(
                progress = { downloadProgress },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp))
            )
        } else {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onActionClick() }
            ) {
                Text(
                    text = if (item.playStorePackage != null) "Play Store" else stringResource(R.string.btn_install_apk),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(vertical = 6.dp, horizontal = 10.dp),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StoreRankedAppRow(
    rank: Int,
    item: StoreAppItem,
    isDownloading: Boolean,
    downloadProgress: Float,
    onRowClick: () -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.clickable { onRowClick() },
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "$rank",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (rank <= 3) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(26.dp)
            )
            StoreAppAvatar(item = item, size = 48.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.category.label} • ${item.rating} ★ • ${item.downloadCountHint}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${item.channel.badge} • ${if (item.sizeBytes > 0) formatBytes(item.sizeBytes) else item.version}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
            }
            Button(
                onClick = onActionClick,
                enabled = !isDownloading,
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = when {
                        isDownloading -> "${(downloadProgress * 100).toInt()}%"
                        item.playStorePackage != null -> "Buka"
                        else -> stringResource(R.string.btn_install_apk)
                    },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        if (isDownloading) {
            LinearProgressIndicator(
                progress = { downloadProgress },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp))
            )
        }
    }
}

@Composable
private fun StoreCategoryCard(
    category: StoreCategory,
    appCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = categoryAccentColor(category)
    GlassCard(
        modifier = modifier.clickable { onClick() },
        contentPadding = 14.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accent.copy(alpha = 0.16f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = categoryIcon(category),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$appCount aplikasi",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StoreVerticalAppRow(
    item: StoreAppItem,
    isDownloading: Boolean,
    downloadProgress: Float,
    onRowClick: () -> Unit,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.clickable { onRowClick() },
        contentPadding = 12.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StoreAppAvatar(item = item, size = 52.dp)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = item.channel.badge,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = "${item.developer} • ${item.rating} ★ • ${item.version}" +
                        (if (item.sizeBytes > 0) " • ${formatBytes(item.sizeBytes)}" else ""),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onActionClick,
                enabled = !isDownloading,
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = when {
                        isDownloading -> "${(downloadProgress * 100).toInt()}%"
                        item.playStorePackage != null -> "Buka"
                        else -> stringResource(R.string.btn_install_apk)
                    },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
        if (isDownloading) {
            LinearProgressIndicator(
                progress = { downloadProgress },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp))
            )
        }
    }
}

@Composable
private fun StoreAppAvatar(item: StoreAppItem, size: Dp) {
    val shape = RoundedCornerShape(size * 0.28f)
    var imageLoadFailed by remember(item.iconUrl) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(item.accentArgb),
                        Color(item.accentArgb).copy(alpha = 0.72f)
                    )
                )
            )
            .border(0.75.dp, Color.White.copy(alpha = 0.22f), shape),
        contentAlignment = Alignment.Center
    ) {
        if (!item.iconUrl.isNullOrBlank() && !imageLoadFailed) {
            AsyncImage(
                model = item.iconUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                onError = { imageLoadFailed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val initials = item.name.trim().split(Regex("\\s+"))
                .filter { it.isNotEmpty() }.take(2)
                .map { it.first().uppercaseChar() }.joinToString("").ifEmpty { "AP" }
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun StoreAppDetailSheet(
    item: StoreAppItem,
    isDownloading: Boolean,
    downloadProgress: Float,
    onPrimaryAction: () -> Unit,
    onOpenSourcePage: () -> Unit,
    onSearchPlayAlternative: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StoreAppAvatar(item = item, size = 64.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${item.developer} • ${item.channel.title}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = item.packageId,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Play Store-style 4-column stats strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatCell(label = "Rating", value = "${item.rating} ★", modifier = Modifier.weight(1f))
                    VerticalDivider(modifier = Modifier.height(26.dp))
                    StatCell(label = "Unduhan", value = item.downloadCountHint, modifier = Modifier.weight(1f))
                    VerticalDivider(modifier = Modifier.height(26.dp))
                    StatCell(
                        label = "Ukuran",
                        value = if (item.sizeBytes > 0) formatBytes(item.sizeBytes) else "Dinamis",
                        modifier = Modifier.weight(1f)
                    )
                    VerticalDivider(modifier = Modifier.height(26.dp))
                    StatCell(label = "Versi", value = item.version, modifier = Modifier.weight(1f))
                }
            }

            if (isDownloading) {
                LinearProgressIndicator(
                    progress = { downloadProgress },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(999.dp))
                )
            }

            Button(
                onClick = onPrimaryAction,
                enabled = !isDownloading,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(
                    imageVector = if (item.playStorePackage != null) Icons.Default.OpenInNew else Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        isDownloading -> "Mengunduh ${(downloadProgress * 100).toInt()}%"
                        item.playStorePackage != null -> stringResource(R.string.btn_open_play_store)
                        else -> "Unduh & Pasang APK"
                    },
                    fontWeight = FontWeight.Bold
                )
            }

            if (item.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item.tags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Tentang aplikasi ini", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(item.description, style = MaterialTheme.typography.bodyMedium)
            }

            if (item.releaseNotes.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Apa yang baru (${item.version})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = item.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!item.releasePageUrl.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onOpenSourcePage,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Halaman Sumber")
                    }
                }
                if (item.playStorePackage == null) {
                    OutlinedButton(
                        onClick = onSearchPlayAlternative,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Default.Shop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Cari Play Store")
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

private fun channelIcon(channel: StoreChannel): ImageVector = when (channel) {
    StoreChannel.GITHUB_TRUSTED -> Icons.Default.Code
    StoreChannel.SHIZUKU_STORE -> Icons.Default.Terminal
    StoreChannel.PLAY_STORE -> Icons.Default.Shop
    StoreChannel.APK_MOD -> Icons.Default.Extension
}

private fun categoryIcon(category: StoreCategory): ImageVector = when (category) {
    StoreCategory.TOOLS -> Icons.Default.Build
    StoreCategory.MEDIA -> Icons.Default.PlayCircle
    StoreCategory.UTILITY -> Icons.Default.SettingsSuggest
    StoreCategory.CUSTOMIZATION -> Icons.Default.Palette
    StoreCategory.PRODUCTIVITY -> Icons.Default.WorkOutline
    StoreCategory.PRIVACY -> Icons.Default.Security
    StoreCategory.BROWSER -> Icons.Default.Public
    StoreCategory.EMULATOR -> Icons.Default.SportsEsports
}

private fun categoryAccentColor(category: StoreCategory): Color = when (category) {
    StoreCategory.TOOLS -> Color(0xFF0EA5E9)
    StoreCategory.MEDIA -> Color(0xFFE11D48)
    StoreCategory.UTILITY -> Color(0xFF10B981)
    StoreCategory.CUSTOMIZATION -> Color(0xFF8B5CF6)
    StoreCategory.PRODUCTIVITY -> Color(0xFF2563EB)
    StoreCategory.PRIVACY -> Color(0xFF15803D)
    StoreCategory.BROWSER -> Color(0xFFF97316)
    StoreCategory.EMULATOR -> Color(0xFF7C3AED)
}
