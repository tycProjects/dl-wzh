package com.kiwii.browser.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.kiwii.browser.browser.BrowserViewModel
import com.kiwii.browser.browser.JsDialogState
import com.kiwii.browser.browser.LinkMenuState
import com.kiwii.browser.browser.Overlay
import com.kiwii.browser.browser.SitePrompt
import com.kiwii.browser.browser.UrlUtils
import com.kiwii.browser.data.ProfileData

/** The whole app: theme, browser chrome, full-screen overlays, menu sheet and dialogs. */
@Composable
fun KiWiiRoot(vm: BrowserViewModel) {
    val profile by vm.profile.collectAsState()
    val c = profile.customization

    KiWiiTheme(c) {
        CompositionLocalProvider(LocalCustom provides c) {
            Box(Modifier.fillMaxSize()) {
                BrowserScreen(vm, profile)

                AnimatedContent(
                    targetState = vm.overlay,
                    transitionSpec = { (fadeIn() + slideInVertically { it / 10 }) togetherWith fadeOut() },
                    label = "overlay",
                ) { o ->
                    if (o != Overlay.None && o != Overlay.Menu) {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                            when (o) {
                                Overlay.Omnibox -> OmniboxScreen(vm, profile)
                                Overlay.Tabs -> TabSwitcher(vm)
                                Overlay.Bookmarks -> BookmarksScreen(vm, profile)
                                Overlay.History -> HistoryScreen(vm, profile)
                                Overlay.Settings -> SettingsRoot(vm, profile)
                                else -> Unit
                            }
                        }
                    }
                }

                if (vm.overlay == Overlay.Menu) MenuSheet(vm, profile)

                vm.fullscreenView?.let { view ->
                    AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
                }

                vm.jsDialog?.let { JsDialog(vm, it) }
                vm.linkMenu?.let { LinkDialog(vm, it) }
                vm.sitePrompt?.let { SitePromptDialog(vm, it) }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- menu

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MenuSheet(vm: BrowserViewModel, profile: ProfileData) {
    val c = profile.customization
    val tab = vm.active
    val started = tab?.started == true
    val bookmarked = started && profile.bookmarks.any { it.url == tab?.url }
    val needsPage = setOf("bookmark", "share", "find", "reader", "print", "translate", "desktop")
    val menuActions = c.menuItems.mapNotNull { Actions.byId(it) }
    val exts = profile.extensions.filter { it.enabled && it.actionLabel.isNotBlank() }
    val cols = c.menuColumns.coerceIn(2, 6)
    val close = { vm.overlay = Overlay.None }

    ModalBottomSheet(
        onDismissRequest = close,
        shape = cornerShape(c, c.radiusSheet),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
        ) {
            Text(tab?.displayTitle ?: "KiWii", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (started && tab != null) {
                Text(UrlUtils.display(tab.url, "domain"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Spacer(Modifier.height(12.dp))

            menuActions.chunked(cols).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    row.forEach { a ->
                        val enabled = if (a.id in needsPage) started else true
                        val override = if (a.id == "bookmark" && bookmarked) "bookmarkOn" else null
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(cornerShape(c, c.radiusTile))
                                .clickable(enabled = enabled) { close(); vm.perform(a.id) }
                                .padding(vertical = 10.dp)
                                .alpha(if (enabled) 1f else 0.38f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ActionIcon(a.id, override = override)
                            Text(
                                if (a.id == "bookmark" && bookmarked) "Bookmarked" else a.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }

            if (exts.isNotEmpty()) {
                Text("Extensions", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp))
                exts.forEach { e ->
                    ListItem(
                        headlineContent = { Text(e.actionLabel) },
                        supportingContent = { Text(e.name) },
                        leadingContent = { KIcon("extension") },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clip(cornerShape(c, c.radiusTile)).clickable { close(); vm.runExtensionAction(e) },
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- dialogs

@Composable
private fun JsDialog(vm: BrowserViewModel, d: JsDialogState) {
    var text by remember(d) { mutableStateOf(if (d is JsDialogState.Prompt) d.default else "") }
    AlertDialog(
        onDismissRequest = { d.cancel(); vm.jsDialog = null },
        title = { Text(d.origin.ifBlank { "This page says" }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                Text(d.message)
                if (d is JsDialogState.Prompt) {
                    OutlinedTextField(
                        value = text,
                        onValueChange = { text = it },
                        singleLine = true,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { d.ok(text); vm.jsDialog = null }) { Text("OK") } },
        dismissButton = { TextButton(onClick = { d.cancel(); vm.jsDialog = null }) { Text("Cancel") } },
    )
}

@Composable
private fun LinkDialog(vm: BrowserViewModel, s: LinkMenuState) {
    val ctx = LocalContext.current
    val close = { vm.linkMenu = null }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(s.link ?: "Image", maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column {
                s.link?.let { link ->
                    LinkAction("openNew", "Open in new tab") { vm.openInNewTab(link, s.isPrivate); close() }
                    LinkAction("copy", "Copy link") {
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                            .setPrimaryClip(ClipData.newPlainText("link", link))
                        vm.toast("Link copied")
                        close()
                    }
                    LinkAction("share", "Share link") {
                        ctx.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, link),
                                null,
                            )
                        )
                        close()
                    }
                }
                s.image?.let { img ->
                    LinkAction("download", "Save image") { vm.download(img, null, null, null, s.isPrivate); close() }
                }
            }
        },
        confirmButton = { TextButton(onClick = close) { Text("Cancel") } },
    )
}

@Composable
private fun LinkAction(icon: String, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KIcon(icon, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SitePromptDialog(vm: BrowserViewModel, p: SitePrompt) {
    AlertDialog(
        onDismissRequest = { vm.sitePrompt = null; p.onDeny() },
        title = { Text(p.title) },
        confirmButton = { TextButton(onClick = { vm.sitePrompt = null; p.onAllow() }) { Text("Allow") } },
        dismissButton = { TextButton(onClick = { vm.sitePrompt = null; p.onDeny() }) { Text("Block") } },
    )
}
