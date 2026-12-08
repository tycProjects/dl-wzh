package com.kiwii.browser.ui

import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.kiwii.browser.browser.BrowserViewModel
import com.kiwii.browser.browser.Overlay
import com.kiwii.browser.browser.TabState
import com.kiwii.browser.browser.UrlUtils
import com.kiwii.browser.browser.WebFactory
import com.kiwii.browser.data.Customization
import com.kiwii.browser.data.ProfileData

/** Chrome (address bar, action bar, tab strip) around the page. Every dimension comes from [Customization]. */
@Composable
fun BrowserScreen(vm: BrowserViewModel, profile: ProfileData) {
    val c = profile.customization
    val tab = vm.active
    val showChrome = vm.chromeVisible || tab == null || tab.isNewTab || vm.findOpen

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
    ) {
        AnimatedVisibility(
            visible = showChrome,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) { ChromeBar(vm, tab, profile, "top") }

        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(c.webMargin.dp)
                .clip(cornerShape(c, c.webCorner))
        ) {
            if (tab != null) {
                key(tab.id) {
                    if (tab.isNewTab) NewTabPage(vm, profile) else WebHost(vm, tab, profile)
                }
            }
        }

        if (vm.findOpen) FindBar(vm)

        AnimatedVisibility(
            visible = showChrome,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) { ChromeBar(vm, tab, profile, "bottom") }
    }
}

@Composable
private fun WebHost(vm: BrowserViewModel, tab: TabState, profile: ProfileData) {
    val scripts by vm.extScripts.collectAsState()
    val prefs = profile.prefs
    val c = profile.customization

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val wv = tab.webView ?: WebFactory.create(ctx, tab, vm).also { tab.webView = it }
                (wv.parent as? ViewGroup)?.removeView(wv)
                wv
            },
            update = { wv ->
                WebFactory.applyPrefs(wv, tab, prefs, vm.profileName(tab))
                WebFactory.installScripts(wv, tab, scripts)
                vm.consumePending(tab, wv)
            },
        )
        if (tab.loading && c.progressStyle != "hidden") {
            LinearProgressIndicator(
                progress = { tab.progress.coerceIn(0.03f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(c.progressThickness.dp)
                    .align(Alignment.TopCenter),
            )
        }
    }
}

// ---------------------------------------------------------------------------------------- chrome

private fun edgeShape(c: Customization, r: Int, atTop: Boolean): Shape {
    val big = r.dp
    val zero = 0.dp
    return if (c.cornerStyle == "cut") {
        if (atTop) CutCornerShape(zero, zero, big, big) else CutCornerShape(big, big, zero, zero)
    } else {
        if (atTop) RoundedCornerShape(zero, zero, big, big) else RoundedCornerShape(big, big, zero, zero)
    }
}

@Composable
private fun ChromeBar(vm: BrowserViewModel, tab: TabState?, profile: ProfileData, pos: String) {
    val c = profile.customization
    val showAddr = c.addressBarPosition == pos
    val showActions = c.showActionBar && c.actionBarPosition == pos
    val showStrip = c.showTabStrip && pos == "top"
    if (!showAddr && !showActions && !showStrip) return

    val cs = MaterialTheme.colorScheme
    val docked = c.chromeStyle == "docked"
    val flat = c.chromeStyle == "flat"
    val shape = if (docked) edgeShape(c, c.radiusBar, atTop = pos == "top") else cornerShape(c, c.radiusBar)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                if (docked) PaddingValues(0.dp)
                else PaddingValues(horizontal = c.chromeMarginH.dp, vertical = c.chromeMarginV.dp)
            ),
        shape = shape,
        color = if (flat) Color.Transparent else cs.surfaceContainer,
        tonalElevation = if (flat) 0.dp else c.elevation.dp,
        shadowElevation = if (c.chromeStyle == "floating") c.elevation.dp else 0.dp,
        border = if (c.borderWidth > 0f) BorderStroke(c.borderWidth.dp, cs.outlineVariant) else null,
    ) {
        Column(Modifier.padding(horizontal = c.chromePaddingH.dp, vertical = 4.dp)) {
            if (showStrip) {
                TabStrip(vm, c)
                Spacer(Modifier.height(4.dp))
            }
            if (showAddr) AddressBar(vm, tab, profile)
            if (showActions) ActionBar(vm, tab, profile)
        }
    }
}

@Composable
private fun TabStrip(vm: BrowserViewModel, c: Customization) {
    val cs = MaterialTheme.colorScheme
    LazyRow(
        Modifier
            .fillMaxWidth()
            .height(c.tabStripHeight.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(vm.tabs, key = { it.id }) { t ->
            val selected = t.id == vm.activeId
            val bg = when {
                selected && t.isPrivate -> cs.tertiaryContainer
                selected -> cs.primaryContainer
                else -> cs.surfaceContainerHighest
            }
            Surface(
                onClick = { vm.selectTab(t) },
                shape = cornerShape(c, c.radiusTab),
                color = bg,
                modifier = Modifier.height((c.tabStripHeight - 6).dp),
            ) {
                Row(
                    Modifier.padding(start = 10.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (t.isPrivate) KIcon("private", size = 16.dp) else SiteBadge(t, t.url, t.title, 16.dp)
                    Text(
                        t.displayTitle,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 110.dp),
                    )
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .clickable { vm.closeTab(t) },
                        contentAlignment = Alignment.Center,
                    ) { KIcon("close", size = 14.dp) }
                }
            }
        }
        item {
            Box(
                Modifier
                    .size((c.tabStripHeight - 6).dp)
                    .clip(cornerShape(c, c.radiusTab))
                    .background(cs.surfaceContainerHighest)
                    .clickable { vm.newTab() },
                contentAlignment = Alignment.Center,
            ) { KIcon("add", size = 18.dp) }
        }
    }
}

@Composable
private fun AddressBar(vm: BrowserViewModel, tab: TabState?, profile: ProfileData) {
    val c = profile.customization
    val cs = MaterialTheme.colorScheme
    val started = tab?.started == true
    val engine = vm.defaultEngine()
    val (fill, border) = when (c.addressBarStyle) {
        "filled" -> cs.primaryContainer to null
        "outlined" -> Color.Transparent to BorderStroke(maxOf(c.borderWidth, 1f).dp, cs.outline)
        else -> cs.surfaceContainerHighest to null
    }
    Surface(
        onClick = { vm.overlay = Overlay.Omnibox },
        shape = cornerShape(c, c.radiusUrlBar),
        color = fill,
        border = border,
        modifier = Modifier
            .fillMaxWidth()
            .height(c.addressBarHeight.dp)
            .padding(vertical = 2.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (c.showEngineButton && !started) {
                Box(
                    Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(cs.primary),
                    contentAlignment = Alignment.Center,
                ) { Text(engine.name.first().uppercase(), color = cs.onPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            } else if (c.showSecurityIcon && started) {
                KIcon(if (tab?.secure == true) "lock" else "lockOpen", size = 18.dp, tint = if (tab?.secure == true) cs.primary else cs.error)
            } else if (tab?.isPrivate == true) {
                KIcon("private", size = 18.dp)
            }

            val label = if (started && tab != null) UrlUtils.display(tab.url, c.urlDisplay) else "Search or type URL"
            Text(
                label,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
                color = if (started) cs.onSurface else cs.onSurfaceVariant,
            )

            if (c.showReloadInBar && started && tab != null) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { vm.perform("reload") },
                    contentAlignment = Alignment.Center,
                ) { KIcon(if (tab.loading) "close" else "reload", size = 20.dp) }
            }
        }
    }
}

private fun dynamicIcon(id: String, tab: TabState?, bookmarked: Boolean, c: Customization): String? {
    if (c.iconOverrides.containsKey(id)) return null
    return when (id) {
        "bookmark" -> if (bookmarked) "bookmarkOn" else null
        "reload" -> if (tab?.loading == true) "close" else null
        "desktop" -> if (tab?.desktop == true) "phone" else null
        else -> null
    }
}

@Composable
private fun ActionBar(vm: BrowserViewModel, tab: TabState?, profile: ProfileData) {
    val c = profile.customization
    val bookmarked = tab != null && tab.started && profile.bookmarks.any { it.url == tab.url }

    Row(
        Modifier
            .fillMaxWidth()
            .height(c.actionBarHeight.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        c.actionBarButtons.forEach { id ->
            val enabled = when (id) {
                "back" -> tab?.started == true
                "forward" -> tab?.canGoForward == true
                "bookmark", "share", "find", "reader", "print", "translate", "desktop" -> tab?.started == true
                else -> true
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                val icon: @Composable () -> Unit = {
                    if (id == "tabs") {
                        BadgedBox(badge = { Badge { Text("${vm.tabs.size}") } }) { ActionIcon("tabs") }
                    } else {
                        ActionIcon(id, override = dynamicIcon(id, tab, bookmarked, c))
                    }
                }
                if (c.labelsOnActionBar) {
                    Column(
                        Modifier
                            .clip(cornerShape(c, c.radiusButton.coerceAtMost(20)))
                            .clickable(enabled = enabled) { vm.perform(id) }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        icon()
                        Text(Actions.byId(id)?.label ?: id, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                    }
                } else {
                    IconButton(onClick = { vm.perform(id) }, enabled = enabled) { icon() }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------- find

@Composable
private fun FindBar(vm: BrowserViewModel) {
    val cs = MaterialTheme.colorScheme
    val c = LocalCustom.current
    val focus = LocalFocusManager.current
    Surface(
        color = cs.surfaceContainerHigh,
        shape = cornerShape(c, c.radiusUrlBar),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = c.chromeMarginH.dp, vertical = 4.dp),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                value = vm.findQuery,
                onValueChange = { vm.find(it) },
                singleLine = true,
                textStyle = TextStyle(color = cs.onSurface, fontSize = 16.sp),
                cursorBrush = SolidColor(cs.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { vm.findNext(true); focus.clearFocus() }),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .padding(vertical = 10.dp),
                decorationBox = { inner ->
                    if (vm.findQuery.isEmpty()) Text("Find in page", color = cs.onSurfaceVariant)
                    inner()
                },
            )
            if (vm.findQuery.isNotEmpty()) {
                Text(
                    if (vm.findCount == 0) "0" else "${vm.findIndex + 1}/${vm.findCount}",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant,
                )
            }
            IconButton(onClick = { vm.findNext(false) }) { KIcon("up") }
            IconButton(onClick = { vm.findNext(true) }) { KIcon("down") }
            IconButton(onClick = { vm.closeFind() }) { KIcon("close") }
        }
    }
}
