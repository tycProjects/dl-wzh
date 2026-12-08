package com.kiwii.browser.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiwii.browser.browser.BrowserViewModel
import com.kiwii.browser.browser.UrlUtils

@Composable
fun TabSwitcher(vm: BrowserViewModel) {
    val c = LocalCustom.current
    val cs = MaterialTheme.colorScheme
    val visible = vm.tabs.filter { it.isPrivate == vm.tabsShowPrivate }
    val pad = (12 * c.spacing).dp

    KScreen(
        title = "${visible.size} ${if (vm.tabsShowPrivate) "private " else ""}tab${if (visible.size == 1) "" else "s"}",
        onBack = { vm.closeOverlay() },
        actions = {
            TextButton(onClick = { vm.closeAllTabs(vm.tabsShowPrivate) }) { Text("Close all") }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { vm.newTab(private = vm.tabsShowPrivate); vm.overlay = com.kiwii.browser.browser.Overlay.None },
                shape = cornerShape(c, c.radiusButton),
            ) {
                KIcon(if (vm.tabsShowPrivate) "private" else "add")
                Text("  New ${if (vm.tabsShowPrivate) "private " else ""}tab")
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.padding(horizontal = pad), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !vm.tabsShowPrivate, onClick = { vm.tabsShowPrivate = false }, label = { Text("Normal") }, shape = cornerShape(c, c.radiusTab))
                FilterChip(
                    selected = vm.tabsShowPrivate, onClick = { vm.tabsShowPrivate = true },
                    label = { Text("Private (${vm.tabs.count { it.isPrivate }})") },
                    leadingIcon = { KIcon("private", size = 18.dp) }, shape = cornerShape(c, c.radiusTab),
                )
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(c.tabGridColumns.coerceIn(1, 4)),
                contentPadding = PaddingValues(pad, pad, pad, 96.dp),
                horizontalArrangement = Arrangement.spacedBy(pad),
                verticalArrangement = Arrangement.spacedBy(pad),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(visible, key = { it.id }) { t ->
                    val selected = t.id == vm.activeId
                    Surface(
                        onClick = { vm.selectTab(t) },
                        shape = cornerShape(c, c.radiusCard),
                        color = if (t.isPrivate) cs.tertiaryContainer else if (selected) cs.primaryContainer else cs.surfaceContainerHigh,
                        border = if (selected) BorderStroke(2.dp, cs.primary) else null,
                        modifier = Modifier.fillMaxWidth().height(150.dp),
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (t.isPrivate) KIcon("private", size = 20.dp) else SiteBadge(t, t.url, t.title, 22.dp)
                                Text(
                                    t.displayTitle, style = MaterialTheme.typography.titleSmall, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                                )
                                IconButton(onClick = { vm.closeTab(t) }, modifier = Modifier.padding(0.dp)) { KIcon("close", size = 18.dp) }
                            }
                            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                Text(
                                    if (t.isNewTab) "KiWii" else UrlUtils.host(t.url).ifBlank { t.url },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (!t.isNewTab) {
                                Text(t.url, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
