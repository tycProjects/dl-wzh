package com.kiwii.browser.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.kiwii.browser.browser.BrowserViewModel
import com.kiwii.browser.browser.Overlay
import com.kiwii.browser.browser.UrlUtils
import com.kiwii.browser.data.ProfileData
import com.kiwii.browser.data.Shortcut
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NewTabPage(vm: BrowserViewModel, profile: ProfileData) {
    val c = profile.customization
    val cs = MaterialTheme.colorScheme
    val bgModifier = when (c.ntpBackground) {
        "gradient" -> Modifier.background(Brush.verticalGradient(listOf(cs.primaryContainer.copy(alpha = 0.6f), cs.surface)))
        "solid" -> Modifier.background(cs.surfaceContainerLow)
        else -> Modifier.background(cs.surface)
    }

    val now by produceState(initialValue = LocalTime.now()) {
        while (true) { value = LocalTime.now(); delay(1000) }
    }
    var adding by remember { mutableStateOf(false) }
    var menuFor by remember { mutableStateOf<Shortcut?>(null) }

    Box(Modifier.fillMaxSize().then(bgModifier)) {
        if (c.ntpBackground == "image" && c.ntpImageUrl.isNotBlank()) {
            AsyncImage(
                model = c.ntpImageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = (20 * c.spacing).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height((56 * c.spacing).dp))
            if (c.ntpGreeting.isNotBlank()) {
                Text(
                    c.ntpGreeting,
                    style = MaterialTheme.typography.titleLarge,
                    color = cs.primary,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (c.ntpShowClock) {
                Text(
                    now.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
                    fontSize = c.ntpClockSize.sp,
                    fontWeight = FontWeight.Light,
                    color = cs.onSurface,
                )
                Text(
                    LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height((28 * c.spacing).dp))

            if (c.ntpShowSearch) {
                Surface(
                    onClick = { vm.overlay = Overlay.Omnibox },
                    shape = cornerShape(c, c.radiusUrlBar),
                    color = cs.surfaceContainerHighest,
                    shadowElevation = c.elevation.dp,
                    modifier = Modifier.fillMaxWidth().height(c.addressBarHeight.dp),
                ) {
                    Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        KIcon("search", tint = cs.onSurfaceVariant)
                        Text("Search with ${vm.defaultEngine().name} or type URL", color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Spacer(Modifier.height((28 * c.spacing).dp))
            }

            if (c.ntpShowShortcuts) {
                val cols = c.ntpColumns.coerceIn(2, 6)
                val items: List<Shortcut?> = profile.shortcuts + null // null = the "add" tile
                items.chunked(cols).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        row.forEachIndexed { i, s ->
                            val (bg, fg) = when (i % 3) {
                                0 -> cs.primaryContainer to cs.onPrimaryContainer
                                1 -> cs.secondaryContainer to cs.onSecondaryContainer
                                else -> cs.tertiaryContainer to cs.onTertiaryContainer
                            }
                            Column(
                                Modifier
                                    .weight(1f)
                                    .combinedClickable(
                                        onClick = { if (s == null) adding = true else vm.navigate(s.url) },
                                        onLongClick = { if (s != null) menuFor = s },
                                    ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    Modifier
                                        .size(c.ntpTileSize.dp)
                                        .clip(cornerShape(c, c.radiusTile))
                                        .background(if (s == null) cs.surfaceContainerHighest else bg),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (s == null) KIcon("add")
                                    else Text(
                                        (UrlUtils.host(s.url).ifBlank { s.title }).firstOrNull()?.uppercase() ?: "?",
                                        color = fg,
                                        fontSize = (c.ntpTileSize * 0.42f).sp,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    s?.title ?: "Add",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                                DropdownMenu(expanded = menuFor == s && s != null, onDismissRequest = { menuFor = null }) {
                                    DropdownMenuItem(
                                        text = { Text("Remove") },
                                        leadingIcon = { KIcon("delete", size = 20.dp) },
                                        onClick = {
                                            val target = s
                                            menuFor = null
                                            if (target != null) vm.repo.update { p -> p.copy(shortcuts = p.shortcuts - target) }
                                        },
                                    )
                                }
                            }
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
            Spacer(Modifier.height(48.dp))
        }
    }

    if (adding) AddShortcutDialog(
        onDismiss = { adding = false },
        onAdd = { title, url ->
            adding = false
            val full = UrlUtils.normalize(url.trim())
            vm.repo.update { p -> p.copy(shortcuts = p.shortcuts + Shortcut(title.ifBlank { UrlUtils.host(full) }, full)) }
        },
    )
}

@Composable
private fun AddShortcutDialog(onDismiss: () -> Unit, onAdd: (String, String) -> Unit) {
    var title by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add shortcut") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(url, { url = it }, label = { Text("Address") }, singleLine = true)
            }
        },
        confirmButton = { TextButton(onClick = { if (url.isNotBlank()) onAdd(title, url) }) { Text("Add") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
