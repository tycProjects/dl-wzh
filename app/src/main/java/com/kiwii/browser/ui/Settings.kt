package com.kiwii.browser.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiwii.browser.browser.BrowserViewModel
import com.kiwii.browser.browser.SettingsPage
import com.kiwii.browser.data.Catalog
import com.kiwii.browser.data.Customization
import com.kiwii.browser.data.ProfileData
import com.kiwii.browser.data.SearchEngine
import kotlin.math.roundToInt

/** Routes to the settings page the user picked. Every page writes straight into the live profile. */
@Composable
fun SettingsRoot(vm: BrowserViewModel, profile: ProfileData) {
    val c = profile.customization
    when (vm.settingsPage) {
        SettingsPage.Home -> SettingsHome(vm)
        SettingsPage.Appearance -> AppearancePage(vm, c)
        SettingsPage.Shapes -> ShapesPage(vm, c)
        SettingsPage.Typography -> TypographyPage(vm, c)
        SettingsPage.Layout -> LayoutPage(vm, c)
        SettingsPage.Buttons -> ButtonsPage(vm, c)
        SettingsPage.Icons -> IconsPage(vm, c)
        SettingsPage.NewTab -> NewTabSettingsPage(vm, c)
        SettingsPage.Search -> SearchPage(vm, profile)
        SettingsPage.Extensions -> ExtensionsPage(vm, profile)
        SettingsPage.Accounts -> AccountsPage(vm, profile)
        SettingsPage.Privacy -> PrivacyPage(vm, profile)
        SettingsPage.Browsing -> BrowsingPage(vm, profile)
        SettingsPage.About -> AboutPage(vm)
    }
}

// ---------------------------------------------------------------------------------------- building blocks

@Composable
internal fun SubPage(vm: BrowserViewModel, title: String, content: @Composable ColumnScope.() -> Unit) {
    KScreen(title, onBack = { vm.closeOverlay() }) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .padding(bottom = 32.dp),
            content = content,
        )
    }
}

@Composable
internal fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    val c = LocalCustom.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        Surface(
            shape = cornerShape(c, c.radiusCard),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(vertical = 6.dp)) { content() }
        }
    }
}

@Composable
internal fun NavRow(icon: String, title: String, subtitle: String? = null, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        KIcon(icon, tint = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        KIcon("chevron", tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun SwitchRow(title: String, checked: Boolean, subtitle: String? = null, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
internal fun IntSliderRow(title: String, value: Int, range: IntRange, suffix: String = "", onChange: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text("$value$suffix", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first - 1).coerceAtLeast(0),
        )
    }
}

@Composable
internal fun FloatSliderRow(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    fmt: (Float) -> String = { "%.2f".format(it) },
    onChange: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(fmt(value), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

@Composable
internal fun ChoiceRow(title: String, options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    val c = LocalCustom.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(bottom = 8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { (id, label) ->
                FilterChip(
                    selected = id == selected,
                    onClick = { onSelect(id) },
                    label = { Text(label) },
                    shape = cornerShape(c, c.radiusTab),
                )
            }
        }
    }
}

/** Multi-select chips: used for choosing which buttons appear on the bar and in the menu. */
@Composable
internal fun ToggleChips(options: List<Pair<String, String>>, selected: List<String>, onToggle: (String) -> Unit) {
    val c = LocalCustom.current
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (id, label) ->
            FilterChip(
                selected = id in selected,
                onClick = { onToggle(id) },
                label = { Text(label) },
                shape = cornerShape(c, c.radiusTab),
            )
        }
    }
}

@Composable
internal fun SwatchRow(colors: List<Long>, selected: Long?, onPick: (Long) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        colors.forEach { argb ->
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(argb.toColor())
                    .clickable { onPick(argb) },
                contentAlignment = Alignment.Center,
            ) {
                if (selected == argb) KIcon("check", tint = Color.White, size = 20.dp)
            }
        }
    }
}

private fun List<String>.toggled(id: String): List<String> = if (id in this) this - id else this + id

// ---------------------------------------------------------------------------------------- home

@Composable
private fun SettingsHome(vm: BrowserViewModel) {
    val accounts by vm.repo.accounts.collectAsState()
    val activeId by vm.repo.activeId.collectAsState()
    val active = accounts.firstOrNull { it.id == activeId } ?: accounts.first()

    SubPage(vm, "Settings") {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(cornerShape(LocalCustom.current, LocalCustom.current.radiusCard))
                .clickable { vm.settingsPage = SettingsPage.Accounts }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(active, 48.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(active.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (active.email.isNotBlank()) active.email else "Local profile",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            KIcon("chevron", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Section("Look") {
            NavRow("palette", "Theme & colors", "Mode, accent, palette") { vm.settingsPage = SettingsPage.Appearance }
            NavRow("shield", "Shapes & depth", "Corners, borders, elevation") { vm.settingsPage = SettingsPage.Shapes }
            NavRow("tune", "Typography", "Font, size, weight, spacing") { vm.settingsPage = SettingsPage.Typography }
            NavRow("layers", "Layout & chrome", "Bars, address bar, tabs, web page") { vm.settingsPage = SettingsPage.Layout }
            NavRow("apps", "Buttons & menu", "What appears on the bar and menu") { vm.settingsPage = SettingsPage.Buttons }
            NavRow("star", "Icons", "Style, size, per-button icons") { vm.settingsPage = SettingsPage.Icons }
            NavRow("home", "New tab page", "Clock, shortcuts, background") { vm.settingsPage = SettingsPage.NewTab }
        }
        Section("Browsing") {
            NavRow("search", "Search engines", "${vm.repo.profile.value.engines.count { it.enabled }} enabled") { vm.settingsPage = SettingsPage.Search }
            NavRow("explore", "Browsing", "Homepage, desktop mode, zoom") { vm.settingsPage = SettingsPage.Browsing }
            NavRow("lock", "Privacy & blocking", "Ad & tracker blocking, history, data") { vm.settingsPage = SettingsPage.Privacy }
        }
        Section("Extend") {
            NavRow("extension", "Extensions", "Built-in tools, user scripts") { vm.settingsPage = SettingsPage.Extensions }
            NavRow("person", "Accounts", "Google sign-in, profiles") { vm.settingsPage = SettingsPage.Accounts }
        }
        Section("KiWii") {
            NavRow("bolt", "About KiWii", "Version, reset") { vm.settingsPage = SettingsPage.About }
        }
    }
}

// ---------------------------------------------------------------------------------------- appearance

@Composable
private fun AppearancePage(vm: BrowserViewModel, c: Customization) {
    var editingRole by remember { mutableStateOf<String?>(null) }
    val cs = MaterialTheme.colorScheme

    SubPage(vm, "Theme & colors") {
        Section("Presets") {
            FlowRow(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Catalog.presets.forEach { (name, preset) ->
                    AssistChip(onClick = { vm.repo.update { p -> p.copy(customization = preset) } }, label = { Text(name) })
                }
            }
        }
        Section("Mode") {
            ChoiceRow(
                "Appearance",
                listOf("system" to "System", "light" to "Light", "dark" to "Dark", "amoled" to "AMOLED black"),
                c.themeMode,
            ) { m -> vm.repo.customize { it.copy(themeMode = m) } }
            SwitchRow("Dynamic color", c.dynamicColor, "Use colours from your wallpaper (Android 12+)") { v ->
                vm.repo.customize { it.copy(dynamicColor = v) }
            }
        }
        Section("Accent") {
            Text(
                "Seed colour",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(start = 16.dp, top = 8.dp),
            )
            SwatchRow(Catalog.seedSwatches, c.seed) { v -> vm.repo.customize { it.copy(seed = v) } }
            ChoiceRow(
                "Palette style",
                listOf("tonal" to "Tonal", "vibrant" to "Vibrant", "muted" to "Muted", "mono" to "Monochrome"),
                c.paletteStyle,
            ) { s -> vm.repo.customize { it.copy(paletteStyle = s) } }
        }
        Section("Colour roles (advanced)") {
            Text(
                "Tap a role to pick its colour exactly. Overrides win over the generated palette.",
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Palette.roles.forEach { role ->
                val overridden = c.colorOverrides.containsKey(role)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { editingRole = role }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Palette.read(cs, role)),
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(role, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    if (overridden) Text("custom", color = cs.primary, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }

    editingRole?.let { role ->
        AlertDialog(
            onDismissRequest = { editingRole = null },
            title = { Text("Colour: $role") },
            text = {
                SwatchRow(Catalog.seedSwatches, c.colorOverrides[role]) { v ->
                    vm.repo.customize { it.copy(colorOverrides = it.colorOverrides + (role to v)) }
                    editingRole = null
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.repo.customize { it.copy(colorOverrides = it.colorOverrides - role) }
                    editingRole = null
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { editingRole = null }) { Text("Close") } },
        )
    }
}

// ---------------------------------------------------------------------------------------- shapes

@Composable
private fun ShapesPage(vm: BrowserViewModel, c: Customization) {
    SubPage(vm, "Shapes & depth") {
        Section("Corners") {
            ChoiceRow("Corner style", listOf("round" to "Round", "cut" to "Cut"), c.cornerStyle) { s ->
                vm.repo.customize { it.copy(cornerStyle = s) }
            }
            IntSliderRow("Address bar radius", c.radiusUrlBar, 0..50, "dp") { v -> vm.repo.customize { it.copy(radiusUrlBar = v) } }
            IntSliderRow("Bar radius", c.radiusBar, 0..50, "dp") { v -> vm.repo.customize { it.copy(radiusBar = v) } }
            IntSliderRow("Tab radius", c.radiusTab, 0..30, "dp") { v -> vm.repo.customize { it.copy(radiusTab = v) } }
            IntSliderRow("Tile radius", c.radiusTile, 0..48, "dp") { v -> vm.repo.customize { it.copy(radiusTile = v) } }
            IntSliderRow("Card radius", c.radiusCard, 0..40, "dp") { v -> vm.repo.customize { it.copy(radiusCard = v) } }
            IntSliderRow("Button radius", c.radiusButton, 0..50, "dp") { v -> vm.repo.customize { it.copy(radiusButton = v) } }
            IntSliderRow("Sheet radius", c.radiusSheet, 0..40, "dp") { v -> vm.repo.customize { it.copy(radiusSheet = v) } }
        }
        Section("Depth & density") {
            FloatSliderRow("Border width", c.borderWidth, 0f..4f, steps = 7, fmt = { "%.1f dp".format(it) }) { v ->
                vm.repo.customize { it.copy(borderWidth = v) }
            }
            IntSliderRow("Elevation", c.elevation, 0..12, "dp") { v -> vm.repo.customize { it.copy(elevation = v) } }
            FloatSliderRow("Spacing", c.spacing, 0.5f..2f, steps = 5, fmt = { "%.2fx".format(it) }) { v ->
                vm.repo.customize { it.copy(spacing = v) }
            }
            ChoiceRow("Motion", listOf("expressive" to "Expressive", "standard" to "Standard"), c.motion) { m ->
                vm.repo.customize { it.copy(motion = m) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- typography

@Composable
private fun TypographyPage(vm: BrowserViewModel, c: Customization) {
    SubPage(vm, "Typography") {
        Section("Font") {
            ChoiceRow(
                "Typeface",
                listOf("default" to "Default", "sans" to "Sans", "serif" to "Serif", "mono" to "Mono", "cursive" to "Cursive"),
                c.fontFamily,
            ) { f -> vm.repo.customize { it.copy(fontFamily = f) } }
            FloatSliderRow("Text size", c.fontScale, 0.8f..1.6f, steps = 15, fmt = { "%.2fx".format(it) }) { v ->
                vm.repo.customize { it.copy(fontScale = v) }
            }
            IntSliderRow("Weight offset", c.fontWeight, 300..700) { v -> vm.repo.customize { it.copy(fontWeight = v) } }
            FloatSliderRow("Letter spacing", c.letterSpacing, -1f..3f, steps = 39, fmt = { "%.1f sp".format(it) }) { v ->
                vm.repo.customize { it.copy(letterSpacing = v) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- layout

@Composable
private fun LayoutPage(vm: BrowserViewModel, c: Customization) {
    SubPage(vm, "Layout & chrome") {
        Section("Position") {
            ChoiceRow("Address bar at", listOf("top" to "Top", "bottom" to "Bottom"), c.addressBarPosition) { v ->
                vm.repo.customize { it.copy(addressBarPosition = v) }
            }
            ChoiceRow("Action bar at", listOf("top" to "Top", "bottom" to "Bottom"), c.actionBarPosition) { v ->
                vm.repo.customize { it.copy(actionBarPosition = v) }
            }
            SwitchRow("Show action bar", c.showActionBar) { v -> vm.repo.customize { it.copy(showActionBar = v) } }
            SwitchRow("Show tab strip", c.showTabStrip, "Tabs across the top") { v -> vm.repo.customize { it.copy(showTabStrip = v) } }
            SwitchRow("Hide bars while scrolling", c.hideChromeOnScroll) { v -> vm.repo.customize { it.copy(hideChromeOnScroll = v) } }
        }
        Section("Bar style") {
            ChoiceRow("Chrome style", listOf("floating" to "Floating", "docked" to "Docked", "flat" to "Flat"), c.chromeStyle) { v ->
                vm.repo.customize { it.copy(chromeStyle = v) }
            }
            ChoiceRow("Address bar style", listOf("tonal" to "Tonal", "filled" to "Filled", "outlined" to "Outlined"), c.addressBarStyle) { v ->
                vm.repo.customize { it.copy(addressBarStyle = v) }
            }
            IntSliderRow("Address bar height", c.addressBarHeight, 40..72, "dp") { v -> vm.repo.customize { it.copy(addressBarHeight = v) } }
            IntSliderRow("Action bar height", c.actionBarHeight, 44..80, "dp") { v -> vm.repo.customize { it.copy(actionBarHeight = v) } }
            IntSliderRow("Horizontal margin", c.chromeMarginH, 0..24, "dp") { v -> vm.repo.customize { it.copy(chromeMarginH = v) } }
            IntSliderRow("Vertical margin", c.chromeMarginV, 0..16, "dp") { v -> vm.repo.customize { it.copy(chromeMarginV = v) } }
            IntSliderRow("Inner padding", c.chromePaddingH, 0..20, "dp") { v -> vm.repo.customize { it.copy(chromePaddingH = v) } }
            SwitchRow("Labels under action buttons", c.labelsOnActionBar) { v -> vm.repo.customize { it.copy(labelsOnActionBar = v) } }
        }
        Section("Tabs & web page") {
            IntSliderRow("Tab strip height", c.tabStripHeight, 30..56, "dp") { v -> vm.repo.customize { it.copy(tabStripHeight = v) } }
            IntSliderRow("Tab grid columns", c.tabGridColumns, 1..3) { v -> vm.repo.customize { it.copy(tabGridColumns = v) } }
            IntSliderRow("Web page corner radius", c.webCorner, 0..40, "dp") { v -> vm.repo.customize { it.copy(webCorner = v) } }
            IntSliderRow("Web page margin", c.webMargin, 0..24, "dp") { v -> vm.repo.customize { it.copy(webMargin = v) } }
        }
        Section("Address bar content") {
            ChoiceRow("Show address as", listOf("domain" to "Domain", "hostPath" to "Domain + path", "full" to "Full URL"), c.urlDisplay) { v ->
                vm.repo.customize { it.copy(urlDisplay = v) }
            }
            SwitchRow("Security icon", c.showSecurityIcon) { v -> vm.repo.customize { it.copy(showSecurityIcon = v) } }
            SwitchRow("Search engine badge", c.showEngineButton, "Shows your engine before you search") { v ->
                vm.repo.customize { it.copy(showEngineButton = v) }
            }
            SwitchRow("Reload button in address bar", c.showReloadInBar) { v -> vm.repo.customize { it.copy(showReloadInBar = v) } }
        }
        Section("Loading indicator") {
            ChoiceRow("Progress", listOf("bar" to "Bar", "hidden" to "Hidden"), c.progressStyle) { v ->
                vm.repo.customize { it.copy(progressStyle = v) }
            }
            IntSliderRow("Progress thickness", c.progressThickness, 1..8, "dp") { v ->
                vm.repo.customize { it.copy(progressThickness = v) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- buttons

@Composable
private fun ButtonsPage(vm: BrowserViewModel, c: Customization) {
    val opts = Actions.all.map { it.id to it.label }
    SubPage(vm, "Buttons & menu") {
        Section("Action bar buttons") {
            Text(
                "Tap to add or remove. Order follows the list below.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            ToggleChips(opts, c.actionBarButtons) { id ->
                vm.repo.customize { it.copy(actionBarButtons = it.actionBarButtons.toggled(id)) }
            }
        }
        Section("Menu items") {
            ToggleChips(opts, c.menuItems) { id ->
                vm.repo.customize { it.copy(menuItems = it.menuItems.toggled(id)) }
            }
            IntSliderRow("Menu columns", c.menuColumns, 2..6) { v -> vm.repo.customize { it.copy(menuColumns = v) } }
        }
    }
}

// ---------------------------------------------------------------------------------------- icons

@Composable
private fun IconsPage(vm: BrowserViewModel, c: Customization) {
    var editing by remember { mutableStateOf<String?>(null) }
    SubPage(vm, "Icons") {
        Section("Style") {
            ChoiceRow("Icon style", listOf("rounded" to "Rounded", "outlined" to "Outlined", "filled" to "Filled"), c.iconStyle) { s ->
                vm.repo.customize { it.copy(iconStyle = s) }
            }
            IntSliderRow("Icon size", c.iconSize, 16..40, "dp") { v -> vm.repo.customize { it.copy(iconSize = v) } }
        }
        Section("Per-button icons") {
            Actions.all.forEach { a ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { editing = a.id }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ActionIcon(a.id)
                    Spacer(Modifier.width(16.dp))
                    Text(a.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    if (c.iconOverrides.containsKey(a.id)) {
                        Text("changed", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    editing?.let { id ->
        IconPickerDialog(vm, c, id) { editing = null }
    }
}

@Composable
private fun IconPickerDialog(vm: BrowserViewModel, c: Customization, actionId: String, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Icon for ${Actions.byId(actionId)?.label ?: actionId}") },
        text = {
            LazyVerticalGrid(columns = GridCells.Fixed(5), modifier = Modifier.height(340.dp)) {
                items(IconPool.all) { e ->
                    IconButton(onClick = {
                        vm.repo.customize { it.copy(iconOverrides = it.iconOverrides + (actionId to e.key)) }
                        onDone()
                    }) {
                        Icon(e.forStyle(c.iconStyle), contentDescription = e.label)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.repo.customize { it.copy(iconOverrides = it.iconOverrides - actionId) }
                onDone()
            }) { Text("Reset") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Close") } },
    )
}

// ---------------------------------------------------------------------------------------- new tab

@Composable
private fun NewTabSettingsPage(vm: BrowserViewModel, c: Customization) {
    SubPage(vm, "New tab page") {
        Section("Show") {
            SwitchRow("Clock & date", c.ntpShowClock) { v -> vm.repo.customize { it.copy(ntpShowClock = v) } }
            SwitchRow("Search box", c.ntpShowSearch) { v -> vm.repo.customize { it.copy(ntpShowSearch = v) } }
            SwitchRow("Shortcuts", c.ntpShowShortcuts, "Long-press a shortcut to remove it") { v ->
                vm.repo.customize { it.copy(ntpShowShortcuts = v) }
            }
        }
        Section("Content") {
            OutlinedTextField(
                value = c.ntpGreeting,
                onValueChange = { v -> vm.repo.customize { it.copy(ntpGreeting = v.take(40)) } },
                label = { Text("Greeting") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )
            ChoiceRow("Background", listOf("gradient" to "Gradient", "solid" to "Solid", "image" to "Image"), c.ntpBackground) { v ->
                vm.repo.customize { it.copy(ntpBackground = v) }
            }
            if (c.ntpBackground == "image") {
                OutlinedTextField(
                    value = c.ntpImageUrl,
                    onValueChange = { v -> vm.repo.customize { it.copy(ntpImageUrl = v.trim()) } },
                    label = { Text("Image URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }
        Section("Layout") {
            IntSliderRow("Shortcut columns", c.ntpColumns, 2..6) { v -> vm.repo.customize { it.copy(ntpColumns = v) } }
            IntSliderRow("Shortcut size", c.ntpTileSize, 40..88, "dp") { v -> vm.repo.customize { it.copy(ntpTileSize = v) } }
            IntSliderRow("Clock size", c.ntpClockSize, 40..96, "sp") { v -> vm.repo.customize { it.copy(ntpClockSize = v) } }
        }
    }
}
