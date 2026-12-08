package com.kiwii.browser.ui

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kiwii.browser.browser.BrowserViewModel
import com.kiwii.browser.browser.UrlUtils
import com.kiwii.browser.data.ProfileData

/** Full-screen search box: pick an engine, get history / bookmark / live suggestions. */
@Composable
fun OmniboxScreen(vm: BrowserViewModel, profile: ProfileData) {
    val c = LocalCustom.current
    val cs = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val tab = vm.active
    val startText = if (tab?.started == true) tab.url else ""
    var field by remember { mutableStateOf(TextFieldValue(startText, selection = TextRange(0, startText.length))) }
    val focus = remember { FocusRequester() }
    val suggestions by vm.suggestions.collectAsState()
    val engines = profile.engines.filter { it.enabled }

    LaunchedEffect(Unit) { focus.requestFocus() }
    LaunchedEffect(field.text, vm.omniEngineId) { vm.onOmniQuery(field.text) }

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let { spoken ->
                vm.navigate(spoken, vm.omniEngine())
            }
        }
    }

    fun submit(text: String) {
        if (text.isBlank()) return
        vm.navigate(text, if (vm.omniEngineId != null) vm.omniEngine() else null)
    }

    val q = field.text.trim()
    val local = remember(q, profile.history, profile.bookmarks) {
        if (q.length < 2) emptyList() else {
            val b = profile.bookmarks.filter { it.title.contains(q, true) || it.url.contains(q, true) }.map { Triple("bookmarkOn", it.title, it.url) }
            val h = profile.history.filter { it.title.contains(q, true) || it.url.contains(q, true) }.map { Triple("history", it.title, it.url) }
            (b + h).distinctBy { it.third }.take(5)
        }
    }

    Surface(Modifier.fillMaxSize(), color = cs.surface) {
        Column(Modifier.systemBarsPadding().imePadding()) {
            Row(
                Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { vm.closeOverlay() }) { KIcon("back") }
                TextField(
                    value = field,
                    onValueChange = { field = it },
                    placeholder = { Text("Search or type URL") },
                    singleLine = true,
                    shape = cornerShape(c, c.radiusUrlBar),
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        focusedContainerColor = cs.surfaceContainerHighest,
                        unfocusedContainerColor = cs.surfaceContainerHighest,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go, keyboardType = KeyboardType.Uri),
                    keyboardActions = KeyboardActions(onGo = { submit(field.text) }),
                    modifier = Modifier.weight(1f).focusRequester(focus),
                    trailingIcon = {
                        if (field.text.isNotEmpty()) {
                            IconButton(onClick = { field = TextFieldValue("") }) { KIcon("close") }
                        }
                    },
                )
                IconButton(onClick = {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    try { voice.launch(intent) } catch (_: ActivityNotFoundException) { vm.toast("Voice search isn't available on this device") }
                }) { KIcon("mic") }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 4.dp),
            ) {
                items(engines, key = { it.id }) { e ->
                    val selected = (vm.omniEngineId ?: vm.defaultEngine().id) == e.id
                    FilterChip(
                        selected = selected,
                        onClick = { vm.omniEngineId = e.id },
                        label = { Text(e.name) },
                        shape = cornerShape(c, c.radiusTab),
                    )
                }
            }

            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
                if (q.isNotEmpty()) {
                    item {
                        val isUrl = UrlUtils.looksLikeUrl(q)
                        SuggestionRow(
                            icon = if (isUrl) "language" else "search",
                            title = if (isUrl) "Go to $q" else "Search ${vm.omniEngine().name} for \"$q\"",
                            subtitle = null,
                            onClick = { submit(q) },
                            onFill = null,
                        )
                    }
                }
                items(local, key = { "l" + it.third }) { (icon, title, url) ->
                    SuggestionRow(icon, title.ifBlank { url }, url, onClick = { vm.navigate(url) }, onFill = { field = TextFieldValue(url, TextRange(url.length)) })
                }
                items(suggestions, key = { "s$it" }) { s ->
                    SuggestionRow("search", s, null, onClick = { submit(s) }, onFill = { field = TextFieldValue(s, TextRange(s.length)) })
                }
            }
        }
    }
}

@Composable
private fun SuggestionRow(icon: String, title: String, subtitle: String?, onClick: () -> Unit, onFill: (() -> Unit)?) {
    ListItem(
        headlineContent = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = { if (subtitle != null) Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingContent = { KIcon(icon, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
        trailingContent = { if (onFill != null) IconButton(onClick = onFill) { KIcon("up", modifier = Modifier.rotate(-45f)) } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    )
}
