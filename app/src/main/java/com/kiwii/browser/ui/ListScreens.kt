package com.kiwii.browser.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiwii.browser.browser.BrowserViewModel
import com.kiwii.browser.browser.UrlUtils
import com.kiwii.browser.data.ProfileData
import java.text.DateFormat
import java.util.Date

@Composable
fun BookmarksScreen(vm: BrowserViewModel, profile: ProfileData) {
    var query by remember { mutableStateOf("") }
    val items = profile.bookmarks.filter { query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true) }
    KScreen("Bookmarks", onBack = { vm.closeOverlay() }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SearchField(query, { query = it }, "Search bookmarks")
            if (items.isEmpty()) EmptyHint("No bookmarks yet", "Tap the bookmark button while viewing a page.")
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(items, key = { it.url }) { b ->
                    ListItem(
                        headlineContent = { Text(b.title.ifBlank { b.url }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(UrlUtils.host(b.url).ifBlank { b.url }, maxLines = 1) },
                        leadingContent = { KIcon("bookmarkOn", tint = MaterialTheme.colorScheme.primary) },
                        trailingContent = {
                            IconButton(onClick = { vm.repo.update { p -> p.copy(bookmarks = p.bookmarks - b) } }) { KIcon("delete") }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { vm.navigate(b.url) },
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryScreen(vm: BrowserViewModel, profile: ProfileData) {
    var query by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    val items = profile.history.filter { query.isBlank() || it.title.contains(query, true) || it.url.contains(query, true) }.take(300)
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    KScreen(
        "History", onBack = { vm.closeOverlay() },
        actions = { IconButton(onClick = { confirm = true }) { KIcon("delete") } },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SearchField(query, { query = it }, "Search history")
            if (items.isEmpty()) EmptyHint("Nothing here", "Pages you visit (outside private tabs) show up here.")
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                items(items, key = { it.url + it.time }) { h ->
                    ListItem(
                        headlineContent = { Text(h.title.ifBlank { h.url }, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text(UrlUtils.host(h.url) + "  -  " + fmt.format(Date(h.time)), maxLines = 1) },
                        leadingContent = { KIcon("history", tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                        trailingContent = {
                            IconButton(onClick = { vm.repo.update { p -> p.copy(history = p.history - h) } }) { KIcon("close") }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable { vm.navigate(h.url) },
                    )
                }
            }
        }
    }

    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Clear all history?") },
        text = { Text("This removes every visited page from this profile.") },
        confirmButton = { TextButton(onClick = { vm.clearBrowsingData(true, false, false); confirm = false }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } },
    )
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, hint: String) {
    val c = LocalCustom.current
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true,
        placeholder = { Text(hint) },
        leadingIcon = { KIcon("search") },
        shape = cornerShape(c, c.radiusUrlBar),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
private fun EmptyHint(title: String, text: String) {
    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
