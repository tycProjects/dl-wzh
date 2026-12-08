package com.kiwii.browser.ui

import android.app.Activity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiwii.browser.browser.BrowserViewModel
import com.kiwii.browser.browser.SettingsPage
import com.kiwii.browser.data.BrowserPrefs
import com.kiwii.browser.data.Catalog
import com.kiwii.browser.data.Customization
import com.kiwii.browser.data.ProfileData
import com.kiwii.browser.data.SearchEngine
import com.kiwii.browser.data.Account

// ---------------------------------------------------------------------------------------- search

@Composable
internal fun SearchPage(vm: BrowserViewModel, profile: ProfileData) {
    var adding by remember { mutableStateOf(false) }
    val prefs = profile.prefs
    val grouped = profile.engines.groupBy { it.category }

    SubPage(vm, "Search engines") {
        Section("Behaviour") {
            SwitchRow("Search suggestions", prefs.searchSuggestions, "Fetched from the engine as you type") { v ->
                vm.repo.prefs { it.copy(searchSuggestions = v) }
            }
        }
        Section("Default engine") {
            profile.engines.filter { it.enabled }.forEach { e ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { vm.repo.prefs { it.copy(defaultEngineId = e.id) } }
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = prefs.defaultEngineId == e.id, onClick = null)
                    Spacer(Modifier.width(8.dp))
                    Text(e.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    if (e.keyword.isNotBlank()) {
                        Text(e.keyword, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        grouped.forEach { (category, list) ->
            Section(category) {
                list.forEach { e -> EngineRow(vm, e) }
            }
        }
        Section("Custom") {
            TextButton(onClick = { adding = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                KIcon("add", size = 18.dp)
                Spacer(Modifier.width(6.dp))
                Text("Add custom engine")
            }
        }
    }

    if (adding) AddEngineDialog(
        onDismiss = { adding = false },
        onAdd = { engine ->
            adding = false
            vm.repo.update { p -> p.copy(engines = p.engines + engine) }
        },
    )
}

@Composable
private fun EngineRow(vm: BrowserViewModel, e: SearchEngine) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(e.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (e.keyword.isNotBlank()) "Keyword: ${e.keyword}" else e.url.substringAfter("://").substringBefore('/'),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Switch(
            checked = e.enabled,
            onCheckedChange = { on ->
                vm.repo.update { p -> p.copy(engines = p.engines.map { if (it.id == e.id) it.copy(enabled = on) else it }) }
            },
        )
        if (!e.builtIn) {
            IconButton(onClick = { vm.repo.update { p -> p.copy(engines = p.engines - e) } }) { KIcon("delete") }
        }
    }
}

@Composable
private fun AddEngineDialog(onDismiss: () -> Unit, onAdd: (SearchEngine) -> Unit) {
    var name by remember { mutableStateOf("") }
    var keyword by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom search engine") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(value = keyword, onValueChange = { keyword = it }, label = { Text("Keyword (optional)") }, singleLine = true)
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Search URL, use {q}") },
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && url.contains("{q}"),
                onClick = {
                    onAdd(
                        SearchEngine(
                            id = "custom_" + System.nanoTime(),
                            name = name.trim(),
                            keyword = keyword.trim(),
                            url = url.trim(),
                            category = "Custom",
                            builtIn = false,
                        )
                    )
                },
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------------------------------- extensions

@Composable
internal fun ExtensionsPage(vm: BrowserViewModel, profile: ProfileData) {
    var url by remember { mutableStateOf("") }
    var pasting by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf("") }

    fun toggle(id: String) = vm.repo.update { p ->
        p.copy(extensions = p.extensions.map { if (it.id == id) it.copy(enabled = !it.enabled) else it })
    }

    SubPage(vm, "Extensions") {
        Section("Extensions") {
            SwitchRow("Enable extensions", profile.prefs.extensionsEnabled, "Turns every extension on or off at once") { v ->
                vm.repo.prefs { it.copy(extensionsEnabled = v) }
            }
        }

        Section("Install") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Accepts KiWii extensions (JSON) and userscripts (.user.js, Tampermonkey / Greasemonkey style).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Script or extension URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { if (url.isNotBlank()) { vm.installExtensionFromUrl(url); url = "" } },
                        enabled = url.isNotBlank(),
                    ) { Text("Install from URL") }
                    OutlinedButton(onClick = { pasting = true }) { Text("Paste code") }
                }
            }
        }

        Section("Installed (${profile.extensions.size})") {
            profile.extensions.forEach { e ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(e.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                e.description.ifBlank { "${e.author} - v${e.version}" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Switch(checked = e.enabled, onCheckedChange = { toggle(e.id) })
                    }
                    Row {
                        if (e.actionJs.isNotBlank()) {
                            TextButton(onClick = { vm.runExtensionAction(e) }) { Text(e.actionLabel.ifBlank { "Run" }) }
                        }
                        if (!e.builtIn) {
                            TextButton(onClick = { vm.repo.update { p -> p.copy(extensions = p.extensions - e) } }) { Text("Remove") }
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }
            TextButton(
                onClick = { vm.repo.update { p -> p.copy(extensions = Catalog.builtInExtensions + p.extensions.filterNot { it.builtIn }) } },
                modifier = Modifier.padding(horizontal = 8.dp),
            ) { Text("Restore built-in extensions") }
        }
    }

    if (pasting) AlertDialog(
        onDismissRequest = { pasting = false },
        title = { Text("Paste extension code") },
        text = {
            OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                minLines = 6,
                maxLines = 12,
                placeholder = { Text("// ==UserScript==\n// @name ...\n// ==/UserScript==") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                vm.installExtensionFromText(code)
                code = ""
                pasting = false
            }) { Text("Install") }
        },
        dismissButton = { TextButton(onClick = { pasting = false }) { Text("Cancel") } },
    )
}

// ---------------------------------------------------------------------------------------- accounts

@Composable
internal fun AccountsPage(vm: BrowserViewModel, profile: ProfileData) {
    val accounts by vm.repo.accounts.collectAsState()
    val activeId by vm.repo.activeId.collectAsState()
    val activity = LocalContext.current as? Activity
    var creating by remember { mutableStateOf(false) }

    SubPage(vm, "Accounts") {
        Section("Your accounts") {
            accounts.forEach { a ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { vm.switchAccount(a.id) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(a, 44.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            when {
                                a.provider == "google" -> a.email.ifBlank { "Google account" }
                                else -> "Local profile"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (a.id == activeId) KIcon("check", tint = MaterialTheme.colorScheme.primary)
                    if (a.id != Account.LOCAL_ID) {
                        IconButton(onClick = { vm.removeAccount(a) }) { KIcon("delete") }
                    }
                }
            }
        }

        Section("Add an account") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { activity?.let { vm.signInWithGoogle(it, silent = false) } },
                    enabled = !vm.signingIn && vm.auth.isConfigured && activity != null,
                    modifier = Modifier.fillMaxWidth(),
                    shape = cornerShape(LocalCustom.current, LocalCustom.current.radiusButton),
                ) {
                    Text(if (vm.signingIn) "Signing in..." else "Continue with Google")
                }
                if (!vm.auth.isConfigured) {
                    Text(
                        "Google sign-in needs a Web client ID. Add kiwii.googleWebClientId to local.properties, then rebuild (see README).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    Text(
                        "Sign in with a Google account on this device. No password is typed or stored by KiWii.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = { creating = true }, modifier = Modifier.fillMaxWidth()) { Text("Create a local profile") }
            }
        }

        Section("Behaviour") {
            SwitchRow("Quick sign-in on launch", profile.prefs.autoGoogleSignIn, "Re-selects your last Google account automatically") { v ->
                vm.repo.prefs { it.copy(autoGoogleSignIn = v) }
            }
            SwitchRow("Separate data per account", profile.prefs.isolateProfiles, "Each account keeps its own cookies and logins") { v ->
                vm.repo.prefs { it.copy(isolateProfiles = v) }
            }
        }
    }

    if (creating) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { creating = false },
            title = { Text("New local profile") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true) },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = { vm.addLocalProfile(name.trim()); creating = false }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { creating = false }) { Text("Cancel") } },
        )
    }
}

// ---------------------------------------------------------------------------------------- privacy

@Composable
internal fun PrivacyPage(vm: BrowserViewModel, profile: ProfileData) {
    val p = profile.prefs
    SubPage(vm, "Privacy & blocking") {
        Section("Blocking") {
            SwitchRow("Block ads", p.blockAds, "Network-level, applies to every page") { v -> vm.repo.prefs { it.copy(blockAds = v) } }
            SwitchRow("Block trackers", p.blockTrackers, "Analytics and tracking scripts") { v -> vm.repo.prefs { it.copy(blockTrackers = v) } }
            SwitchRow("Block pop-ups", p.blockPopups, "Pop-ups that aren't from a tap") { v -> vm.repo.prefs { it.copy(blockPopups = v) } }
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = p.customBlockHosts,
                    onValueChange = { v -> vm.repo.prefs { it.copy(customBlockHosts = v) } },
                    label = { Text("Custom blocked domains") },
                    supportingText = { Text("One per line, e.g. annoying-site.com") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Section("Connection") {
            SwitchRow("HTTPS only", p.httpsOnly, "Upgrades http:// pages to https://") { v -> vm.repo.prefs { it.copy(httpsOnly = v) } }
            SwitchRow("Send Do Not Track", p.doNotTrack, "DNT and Global Privacy Control headers") { v -> vm.repo.prefs { it.copy(doNotTrack = v) } }
            SwitchRow("Third-party cookies", p.thirdPartyCookies, "Off is safer") { v -> vm.repo.prefs { it.copy(thirdPartyCookies = v) } }
        }
        Section("History") {
            SwitchRow("Save history", p.saveHistory) { v -> vm.repo.prefs { it.copy(saveHistory = v) } }
            SwitchRow("Restore tabs on launch", p.restoreTabs) { v -> vm.repo.prefs { it.copy(restoreTabs = v) } }
        }
        Section("Clear data") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { vm.clearBrowsingData(true, false, false) }, modifier = Modifier.fillMaxWidth()) { Text("Clear history") }
                FilledTonalButton(onClick = { vm.clearBrowsingData(false, true, false) }, modifier = Modifier.fillMaxWidth()) { Text("Clear cookies & site data") }
                FilledTonalButton(onClick = { vm.clearBrowsingData(false, false, true) }, modifier = Modifier.fillMaxWidth()) { Text("Clear cache") }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- browsing

@Composable
internal fun BrowsingPage(vm: BrowserViewModel, profile: ProfileData) {
    val p: BrowserPrefs = profile.prefs
    SubPage(vm, "Browsing") {
        Section("Start") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                OutlinedTextField(
                    value = p.homepage,
                    onValueChange = { v -> vm.repo.prefs { it.copy(homepage = v.trim()) } },
                    label = { Text("Homepage") },
                    supportingText = { Text("Use kiwii://newtab for the new tab page") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Section("Page") {
            SwitchRow("JavaScript", p.javascript, "Most sites need it") { v -> vm.repo.prefs { it.copy(javascript = v) } }
            SwitchRow("Force dark pages", p.forceDark, "Android 10+ algorithmic darkening") { v -> vm.repo.prefs { it.copy(forceDark = v) } }
            IntSliderRow("Text zoom", p.textZoom, 50..200, "%") { v -> vm.repo.prefs { it.copy(textZoom = v) } }
            SwitchRow("Keep screen on while browsing", p.keepScreenOn) { v -> vm.repo.prefs { it.copy(keepScreenOn = v) } }
        }
        Section("Browser identity") {
            ChoiceRow(
                "User agent",
                listOf("chrome" to "Chrome (recommended)", "default" to "WebView default", "desktop" to "Desktop", "custom" to "Custom"),
                p.uaMode,
            ) { m -> vm.repo.prefs { it.copy(uaMode = m) } }
            if (p.uaMode == "custom") {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    OutlinedTextField(
                        value = p.customUa,
                        onValueChange = { v -> vm.repo.prefs { it.copy(customUa = v) } },
                        label = { Text("User agent string") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        Section("Permissions") {
            SwitchRow("Allow location requests", p.allowLocation, "Each site still asks first") { v -> vm.repo.prefs { it.copy(allowLocation = v) } }
            SwitchRow("Allow camera & microphone requests", p.allowMedia, "Each site still asks first") { v -> vm.repo.prefs { it.copy(allowMedia = v) } }
        }
    }
}

// ---------------------------------------------------------------------------------------- about

@Composable
internal fun AboutPage(vm: BrowserViewModel) {
    SubPage(vm, "About KiWii") {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("KiWii 1.0.0", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "A browser where every pixel, shape, icon and colour is yours to change. Material 3 Expressive throughout.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Section("Highlights") {
            listOf(
                "Tabs, private tabs, bookmarks, history, find in page",
                "${Catalog.searchEngines.size} search engines with live suggestions",
                "Extensions and userscripts with per-site matching",
                "Built-in ad, tracker and popup blocking",
                "Accounts with one-tap Google sign-in",
                "Separate cookies and data per account",
                "Look presets, custom palettes, shapes, fonts and icons",
            ).forEach { line ->
                Text("•  $line", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }
        }
        Section("Reset") {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { vm.repo.customize { Customization() } }, modifier = Modifier.fillMaxWidth()) { Text("Reset look to default") }
                OutlinedButton(
                    onClick = { vm.repo.update { p -> ProfileData(bookmarks = p.bookmarks, history = p.history) } },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Reset settings (keeps bookmarks & history)") }
            }
        }
    }
}
