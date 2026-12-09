package com.kiwii.browser.ui.screens

import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiwii.browser.data.model.*
import com.kiwii.browser.ui.KiWiiViewModel
import com.kiwii.browser.ui.components.CustomizableToolbar
import com.kiwii.browser.ui.components.ExpressiveOmnibox
import com.kiwii.browser.ui.components.KiWiiWebView
import com.kiwii.browser.ui.theme.LocalCustomization

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: KiWiiViewModel,
    onOpenCustomize: () -> Unit,
    onOpenExtensions: () -> Unit,
    onOpenSearchEngines: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenLibrary: () -> Unit
) {
    val cfg = LocalCustomization.current
    val tab by viewModel.activeTab.collectAsState()
    val tabs by viewModel.tabs.collectAsState()
    val activeEngine by viewModel.activeSearchEngine.collectAsState()
    val extensions by viewModel.extensions.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val accountState by viewModel.accountState.collectAsState()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var showTabSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var forceDarkWeb by remember { mutableStateOf(false) }

    val handleToolbarAction: (ToolbarActionButton) -> Unit = { action ->
        when (action) {
            ToolbarActionButton.BACK -> webViewRef?.goBack()
            ToolbarActionButton.FORWARD -> webViewRef?.goForward()
            ToolbarActionButton.HOME -> viewModel.updateActiveTab { it.copy(url = "kiwii://newtab", title = "New Tab") }
            ToolbarActionButton.REFRESH -> webViewRef?.reload()
            ToolbarActionButton.TABS -> showTabSheet = true
            ToolbarActionButton.EXTENSIONS -> onOpenExtensions()
            ToolbarActionButton.ADBLOCK_SHIELD -> viewModel.toggleExtension("kiwii_adblock")
            ToolbarActionButton.BOOKMARK -> viewModel.toggleBookmarkForCurrentPage()
            ToolbarActionButton.READER_MODE -> {
                viewModel.updateActiveTab { it.copy(readerMode = !it.readerMode) }
                webViewRef?.reload()
            }
            ToolbarActionButton.SHARE -> { /* Share intent hook */ }
            ToolbarActionButton.ACCOUNT -> onOpenAccounts()
            ToolbarActionButton.CUSTOMIZE_STUDIO -> onOpenCustomize()
        }
    }

    Scaffold(
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                if (cfg.toolbarPosition == ToolbarPosition.TOP) {
                    CustomizableToolbar(
                        tabCount = tabs.size,
                        canGoBack = tab.canGoBack,
                        canGoForward = tab.canGoForward,
                        onAction = handleToolbarAction
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Box {
                    ExpressiveOmnibox(
                        currentUrl = tab.url,
                        isLoading = tab.isLoading,
                        progress = tab.progress,
                        blockedCount = tab.blockedTrackersCount,
                        activeEngine = activeEngine,
                        activeAccount = accountState.activeAccount,
                        onNavigate = { viewModel.navigateToInput(it) },
                        onEngineBadgeClick = onOpenSearchEngines,
                        onAccountClick = onOpenAccounts,
                        onMenuClick = { showMoreMenu = true },
                        onSwipeTab = { delta ->
                            val next = (viewModel.activeTabIndex.value + delta).coerceIn(0, tabs.lastIndex)
                            viewModel.selectTab(next)
                        }
                    )
                    DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Customization Studio") },
                            leadingIcon = { Icon(Icons.Rounded.Palette, null) },
                            onClick = { showMoreMenu = false; onOpenCustomize() }
                        )
                        DropdownMenuItem(
                            text = { Text("Extensions (${extensions.count { it.enabled }})") },
                            leadingIcon = { Icon(Icons.Rounded.Extension, null) },
                            onClick = { showMoreMenu = false; onOpenExtensions() }
                        )
                        DropdownMenuItem(
                            text = { Text("Search Engines (${activeEngine.name})") },
                            leadingIcon = { Icon(Icons.Rounded.Search, null) },
                            onClick = { showMoreMenu = false; onOpenSearchEngines() }
                        )
                        DropdownMenuItem(
                            text = { Text("Google Account & Sign-In") },
                            leadingIcon = { Icon(Icons.Rounded.AccountCircle, null) },
                            onClick = { showMoreMenu = false; onOpenAccounts() }
                        )
                        DropdownMenuItem(
                            text = { Text("Bookmarks, History & Downloads") },
                            leadingIcon = { Icon(Icons.Rounded.Bookmarks, null) },
                            onClick = { showMoreMenu = false; onOpenLibrary() }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(if (tab.desktopMode) "Mobile Site" else "Desktop Site") },
                            leadingIcon = { Icon(Icons.Rounded.DesktopWindows, null) },
                            onClick = {
                                showMoreMenu = false
                                viewModel.updateActiveTab { it.copy(desktopMode = !it.desktopMode) }
                                webViewRef?.reload()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (forceDarkWeb) "Disable Dark Web" else "Force Dark Web") },
                            leadingIcon = { Icon(Icons.Rounded.DarkMode, null) },
                            onClick = { showMoreMenu = false; forceDarkWeb = !forceDarkWeb }
                        )
                        DropdownMenuItem(
                            text = { Text("New Incognito Tab") },
                            leadingIcon = { Icon(Icons.Rounded.PrivacyTip, null) },
                            onClick = { showMoreMenu = false; viewModel.newTab(incognito = true) }
                        )
                    }
                }
            }
        },
        bottomBar = {
            if (cfg.toolbarPosition != ToolbarPosition.TOP) {
                Box(modifier = Modifier.navigationBarsPadding()) {
                    CustomizableToolbar(
                        tabCount = tabs.size,
                        canGoBack = tab.canGoBack,
                        canGoForward = tab.canGoForward,
                        onAction = handleToolbarAction
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (tab.url == "kiwii://newtab") {
                NewTabPage(
                    tab = tab,
                    activeEngine = activeEngine,
                    bookmarks = bookmarks,
                    extensions = extensions,
                    account = accountState.activeAccount,
                    onSearchSubmit = { viewModel.navigateToInput(it) },
                    onBookmarkClick = { viewModel.navigateToInput(it.url) },
                    onEngineClick = onOpenSearchEngines,
                    onToggleExtension = { viewModel.toggleExtension(it) },
                    onOpenCustomize = onOpenCustomize
                )
            } else {
                KiWiiWebView(
                    tab = tab,
                    extensions = extensions,
                    forceDarkWeb = forceDarkWeb,
                    quickGoogleEmail = if (accountState.quickGoogleLoginOnWebsites) {
                        accountState.activeAccount?.email
                    } else null,
                    modifier = Modifier.fillMaxSize(),
                    onWebViewCreated = { webViewRef = it },
                    onPageUpdated = { url, title, back, fwd, prog, loading ->
                        viewModel.updateActiveTab {
                            it.copy(
                                url = url,
                                title = title,
                                canGoBack = back,
                                canGoForward = fwd,
                                progress = prog,
                                isLoading = loading
                            )
                        }
                    },
                    onTrackerBlocked = {
                        viewModel.updateActiveTab { it.copy(blockedTrackersCount = it.blockedTrackersCount + 1) }
                    },
                    onDownloadRequested = { name, url, mime ->
                        viewModel.recordDownload(name, url, mime)
                    },
                    onHistoryRecord = { title, url ->
                        viewModel.recordHistory(title, url)
                    }
                )
            }
        }
    }

    if (showTabSheet) {
        ModalBottomSheet(onDismissRequest = { showTabSheet = false }) {
            TabSwitcherContent(
                tabs = tabs,
                activeIndex = viewModel.activeTabIndex.collectAsState().value,
                layoutMode = cfg.tabLayoutMode,
                onSelect = { viewModel.selectTab(it); showTabSheet = false },
                onClose = { viewModel.closeTab(it) },
                onNewTab = { incognito -> viewModel.newTab(incognito = incognito); showTabSheet = false }
            )
        }
    }
}

@Composable
private fun NewTabPage(
    tab: BrowserTab,
    activeEngine: SearchEngine,
    bookmarks: List<BookmarkItem>,
    extensions: List<ExtensionItem>,
    account: GoogleAccountProfile?,
    onSearchSubmit: (String) -> Unit,
    onBookmarkClick: (BookmarkItem) -> Unit,
    onEngineClick: () -> Unit,
    onToggleExtension: (String) -> Unit,
    onOpenCustomize: () -> Unit
) {
    val cfg = LocalCustomization.current
    var query by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(vertical = 24.dp)
    ) {
        if (cfg.showNtpGreeting) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (tab.isIncognito) "Incognito KiWii" else "KiWii",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = account?.let { "Welcome back, ${it.givenName ?: it.displayName}" }
                                ?: "Expressive. Customizable. Yours.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalIconButton(onClick = onOpenCustomize) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Customize")
                    }
                }
            }
        }

        if (cfg.showNtpSearchBar) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search with ${activeEngine.name}...") },
                    leadingIcon = {
                        AssistChip(
                            onClick = onEngineClick,
                            label = { Text(activeEngine.bangShortcut) }
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { onSearchSubmit(query) }) {
                            Icon(Icons.Rounded.ArrowForward, contentDescription = "Go")
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (cfg.showNtpSpeedDial && bookmarks.isNotEmpty()) {
            item {
                Text("Speed Dial", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                LazyVerticalGrid(
                    columns = GridCells.Fixed(cfg.ntpColumns.coerceIn(2, 5)),
                    modifier = Modifier.heightIn(max = 220.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(bookmarks.take(8)) { bm ->
                        ElevatedCard(
                            onClick = { onBookmarkClick(bm) },
                            shape = MaterialTheme.shapes.large
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        bm.title.firstOrNull()?.uppercase() ?: "W",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    bm.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (cfg.showNtpQuickExtensions) {
            item {
                Text("Quick Extensions", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    extensions.take(3).forEach { ext ->
                        FilterChip(
                            selected = ext.enabled,
                            onClick = { onToggleExtension(ext.id) },
                            label = {
                                Text(
                                    ext.name.substringBefore(" ("),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TabSwitcherContent(
    tabs: List<BrowserTab>,
    activeIndex: Int,
    layoutMode: TabLayoutMode,
    onSelect: (Int) -> Unit,
    onClose: (Int) -> Unit,
    onNewTab: (incognito: Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Open Tabs (${tabs.size})", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { onNewTab(true) }) {
                    Icon(Icons.Rounded.PrivacyTip, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Incognito")
                }
                Button(onClick = { onNewTab(false) }) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Tab")
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        if (layoutMode == TabLayoutMode.GRID) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.heightIn(max = 420.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(tabs.size) { index ->
                    val t = tabs[index]
                    OutlinedCard(
                        onClick = { onSelect(index) },
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.outlinedCardColors(
                            containerColor = if (index == activeIndex) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    t.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = { onClose(index) }, modifier = Modifier.size(24.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(16.dp))
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                t.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(tabs) { index, t ->
                    ListItem(
                        headlineContent = { Text(t.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(t.url, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingContent = {
                            IconButton(onClick = { onClose(index) }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close")
                            }
                        },
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onSelect(index) }
                    )
                }
            }
        }
    }
}
