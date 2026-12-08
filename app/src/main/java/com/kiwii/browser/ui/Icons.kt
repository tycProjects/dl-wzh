package com.kiwii.browser.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

class IconEntry(
    val key: String,
    val label: String,
    private val filled: ImageVector,
    private val outlined: ImageVector,
    private val rounded: ImageVector,
) {
    fun forStyle(style: String): ImageVector = when (style) {
        "filled" -> filled
        "outlined" -> outlined
        else -> rounded
    }
}

/**
 * The icon pool. Every icon in KiWii is looked up here by key, in the user's chosen style (rounded /
 * outlined / filled), at the user's chosen size, optionally swapped for another key per action.
 */
object IconPool {
    private fun e(key: String, label: String, f: ImageVector, o: ImageVector, r: ImageVector) = IconEntry(key, label, f, o, r)

    val all: List<IconEntry> by lazy {
        listOf(
            e("back", "Arrow back", Icons.AutoMirrored.Filled.ArrowBack, Icons.AutoMirrored.Outlined.ArrowBack, Icons.AutoMirrored.Rounded.ArrowBack),
            e("forward", "Arrow forward", Icons.AutoMirrored.Filled.ArrowForward, Icons.AutoMirrored.Outlined.ArrowForward, Icons.AutoMirrored.Rounded.ArrowForward),
            e("reload", "Refresh", Icons.Filled.Refresh, Icons.Outlined.Refresh, Icons.Rounded.Refresh),
            e("close", "Close", Icons.Filled.Close, Icons.Outlined.Close, Icons.Rounded.Close),
            e("home", "Home", Icons.Filled.Home, Icons.Outlined.Home, Icons.Rounded.Home),
            e("tabs", "Tabs", Icons.Filled.Tab, Icons.Outlined.Tab, Icons.Rounded.Tab),
            e("layers", "Layers", Icons.Filled.Layers, Icons.Outlined.Layers, Icons.Rounded.Layers),
            e("menu", "Dots", Icons.Filled.MoreVert, Icons.Outlined.MoreVert, Icons.Rounded.MoreVert),
            e("menuAlt", "Hamburger", Icons.Filled.Menu, Icons.Outlined.Menu, Icons.Rounded.Menu),
            e("apps", "Grid", Icons.Filled.Apps, Icons.Outlined.Apps, Icons.Rounded.Apps),
            e("add", "Plus", Icons.Filled.Add, Icons.Outlined.Add, Icons.Rounded.Add),
            e("bookmark", "Bookmark", Icons.Filled.BookmarkBorder, Icons.Outlined.BookmarkBorder, Icons.Rounded.BookmarkBorder),
            e("bookmarkOn", "Bookmarked", Icons.Filled.Bookmark, Icons.Outlined.Bookmark, Icons.Rounded.Bookmark),
            e("bookmarks", "Bookmarks", Icons.Filled.Bookmarks, Icons.Outlined.Bookmarks, Icons.Rounded.Bookmarks),
            e("history", "History", Icons.Filled.History, Icons.Outlined.History, Icons.Rounded.History),
            e("download", "Download", Icons.Filled.Download, Icons.Outlined.Download, Icons.Rounded.Download),
            e("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, Icons.Rounded.Settings),
            e("extension", "Extension", Icons.Filled.Extension, Icons.Outlined.Extension, Icons.Rounded.Extension),
            e("person", "Account", Icons.Filled.AccountCircle, Icons.Outlined.AccountCircle, Icons.Rounded.AccountCircle),
            e("share", "Share", Icons.Filled.Share, Icons.Outlined.Share, Icons.Rounded.Share),
            e("search", "Search", Icons.Filled.Search, Icons.Outlined.Search, Icons.Rounded.Search),
            e("find", "Find in page", Icons.Filled.FindInPage, Icons.Outlined.FindInPage, Icons.Rounded.FindInPage),
            e("desktop", "Desktop", Icons.Filled.Computer, Icons.Outlined.Computer, Icons.Rounded.Computer),
            e("phone", "Phone", Icons.Filled.Smartphone, Icons.Outlined.Smartphone, Icons.Rounded.Smartphone),
            e("reader", "Reader", Icons.Filled.MenuBook, Icons.Outlined.MenuBook, Icons.Rounded.MenuBook),
            e("print", "Print", Icons.Filled.Print, Icons.Outlined.Print, Icons.Rounded.Print),
            e("private", "Private", Icons.Filled.VisibilityOff, Icons.Outlined.VisibilityOff, Icons.Rounded.VisibilityOff),
            e("translate", "Translate", Icons.Filled.Translate, Icons.Outlined.Translate, Icons.Rounded.Translate),
            e("lock", "Secure", Icons.Filled.Lock, Icons.Outlined.Lock, Icons.Rounded.Lock),
            e("lockOpen", "Not secure", Icons.Filled.LockOpen, Icons.Outlined.LockOpen, Icons.Rounded.LockOpen),
            e("mic", "Microphone", Icons.Filled.Mic, Icons.Outlined.Mic, Icons.Rounded.Mic),
            e("star", "Star", Icons.Filled.Star, Icons.Outlined.Star, Icons.Rounded.Star),
            e("favorite", "Heart", Icons.Filled.Favorite, Icons.Outlined.Favorite, Icons.Rounded.Favorite),
            e("palette", "Palette", Icons.Filled.Palette, Icons.Outlined.Palette, Icons.Rounded.Palette),
            e("tune", "Tune", Icons.Filled.Tune, Icons.Outlined.Tune, Icons.Rounded.Tune),
            e("shield", "Shield", Icons.Filled.Shield, Icons.Outlined.Shield, Icons.Rounded.Shield),
            e("zoomIn", "Zoom in", Icons.Filled.ZoomIn, Icons.Outlined.ZoomIn, Icons.Rounded.ZoomIn),
            e("zoomOut", "Zoom out", Icons.Filled.ZoomOut, Icons.Outlined.ZoomOut, Icons.Rounded.ZoomOut),
            e("copy", "Copy", Icons.Filled.ContentCopy, Icons.Outlined.ContentCopy, Icons.Rounded.ContentCopy),
            e("openNew", "Open in new", Icons.Filled.OpenInNew, Icons.Outlined.OpenInNew, Icons.Rounded.OpenInNew),
            e("delete", "Delete", Icons.Filled.Delete, Icons.Outlined.Delete, Icons.Rounded.Delete),
            e("edit", "Edit", Icons.Filled.Edit, Icons.Outlined.Edit, Icons.Rounded.Edit),
            e("bolt", "Bolt", Icons.Filled.Bolt, Icons.Outlined.Bolt, Icons.Rounded.Bolt),
            e("explore", "Explore", Icons.Filled.Explore, Icons.Outlined.Explore, Icons.Rounded.Explore),
            e("language", "Globe", Icons.Filled.Language, Icons.Outlined.Language, Icons.Rounded.Language),
            e("dark", "Moon", Icons.Filled.DarkMode, Icons.Outlined.DarkMode, Icons.Rounded.DarkMode),
            e("light", "Sun", Icons.Filled.LightMode, Icons.Outlined.LightMode, Icons.Rounded.LightMode),
            e("pin", "Pin", Icons.Filled.PushPin, Icons.Outlined.PushPin, Icons.Rounded.PushPin),
            e("fullscreen", "Fullscreen", Icons.Filled.Fullscreen, Icons.Outlined.Fullscreen, Icons.Rounded.Fullscreen),
            e("check", "Check", Icons.Filled.Check, Icons.Outlined.Check, Icons.Rounded.Check),
            e("up", "Up", Icons.Filled.KeyboardArrowUp, Icons.Outlined.KeyboardArrowUp, Icons.Rounded.KeyboardArrowUp),
            e("down", "Down", Icons.Filled.KeyboardArrowDown, Icons.Outlined.KeyboardArrowDown, Icons.Rounded.KeyboardArrowDown),
            e("chevron", "Chevron", Icons.Filled.ChevronRight, Icons.Outlined.ChevronRight, Icons.Rounded.ChevronRight),
            e("upload", "Upload", Icons.Filled.Upload, Icons.Outlined.Upload, Icons.Rounded.Upload),
            e("link", "Link", Icons.Filled.Link, Icons.Outlined.Link, Icons.Rounded.Link),
            e("image", "Image", Icons.Filled.Image, Icons.Outlined.Image, Icons.Rounded.Image),
        )
    }

    private val byKey: Map<String, IconEntry> by lazy { all.associateBy { it.key } }

    fun get(key: String, style: String): ImageVector =
        (byKey[key] ?: byKey.getValue("extension")).forStyle(style)

    fun label(key: String): String = byKey[key]?.label ?: key
}

/** An icon by pool key, styled and sized from the user's customization. */
@Composable
fun KIcon(
    key: String,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: Dp? = null,
    description: String? = null,
) {
    val c = LocalCustom.current
    Icon(
        imageVector = IconPool.get(key, c.iconStyle),
        contentDescription = description,
        tint = tint,
        modifier = modifier.size(size ?: c.iconSize.dp),
    )
}

/** An icon for a browser action (honours per-action icon overrides). */
@Composable
fun ActionIcon(actionId: String, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, size: Dp? = null, override: String? = null) {
    val c = LocalCustom.current
    val key = override ?: c.iconOverrides[actionId] ?: Actions.byId(actionId)?.icon ?: actionId
    KIcon(key, modifier, tint, size, Actions.byId(actionId)?.label)
}
