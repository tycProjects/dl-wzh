package com.kiwii.browser.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.sharp.ArrowBack
import androidx.compose.material.icons.automirrored.sharp.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.sharp.*
import androidx.compose.ui.graphics.vector.ImageVector
import com.kiwii.browser.data.model.IconPackStyle
import com.kiwii.browser.data.model.ToolbarActionButton

object KiWiiIconResolver {

    fun iconFor(action: ToolbarActionButton, pack: IconPackStyle): ImageVector {
        return when (action) {
            ToolbarActionButton.BACK -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.AutoMirrored.Rounded.ArrowBack
                IconPackStyle.OUTLINED -> Icons.AutoMirrored.Outlined.ArrowBack
                IconPackStyle.SHARP -> Icons.AutoMirrored.Sharp.ArrowBack
                IconPackStyle.FILLED -> Icons.AutoMirrored.Filled.ArrowBack
            }
            ToolbarActionButton.FORWARD -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.AutoMirrored.Rounded.ArrowForward
                IconPackStyle.OUTLINED -> Icons.AutoMirrored.Outlined.ArrowForward
                IconPackStyle.SHARP -> Icons.AutoMirrored.Sharp.ArrowForward
                IconPackStyle.FILLED -> Icons.AutoMirrored.Filled.ArrowForward
            }
            ToolbarActionButton.HOME -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.Rounded.Home
                IconPackStyle.OUTLINED -> Icons.Outlined.Home
                IconPackStyle.SHARP -> Icons.Sharp.Home
                IconPackStyle.FILLED -> Icons.Filled.Home
            }
            ToolbarActionButton.REFRESH -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.Rounded.Refresh
                IconPackStyle.OUTLINED -> Icons.Outlined.Refresh
                IconPackStyle.SHARP -> Icons.Sharp.Refresh
                IconPackStyle.FILLED -> Icons.Filled.Refresh
            }
            ToolbarActionButton.TABS -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.Rounded.Layers
                IconPackStyle.OUTLINED -> Icons.Outlined.Layers
                IconPackStyle.SHARP -> Icons.Sharp.Layers
                IconPackStyle.FILLED -> Icons.Filled.Layers
            }
            ToolbarActionButton.EXTENSIONS -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.Rounded.Extension
                IconPackStyle.OUTLINED -> Icons.Outlined.Extension
                IconPackStyle.SHARP -> Icons.Sharp.Extension
                IconPackStyle.FILLED -> Icons.Filled.Extension
            }
            ToolbarActionButton.ADBLOCK_SHIELD -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.Rounded.Shield
                IconPackStyle.OUTLINED -> Icons.Outlined.Shield
                IconPackStyle.SHARP -> Icons.Sharp.Shield
                IconPackStyle.FILLED -> Icons.Filled.Shield
            }
            ToolbarActionButton.BOOKMARK -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.Rounded.BookmarkAdd
                IconPackStyle.OUTLINED -> Icons.Outlined.BookmarkAdd
                IconPackStyle.SHARP -> Icons.Sharp.BookmarkAdd
                IconPackStyle.FILLED -> Icons.Filled.BookmarkAdd
            }
            ToolbarActionButton.READER_MODE -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.Rounded.ChromeReaderMode
                IconPackStyle.OUTLINED -> Icons.Outlined.ChromeReaderMode
                IconPackStyle.SHARP -> Icons.Sharp.ChromeReaderMode
                IconPackStyle.FILLED -> Icons.Filled.ChromeReaderMode
            }
            ToolbarActionButton.SHARE -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.Rounded.Share
                IconPackStyle.OUTLINED -> Icons.Outlined.Share
                IconPackStyle.SHARP -> Icons.Sharp.Share
                IconPackStyle.FILLED -> Icons.Filled.Share
            }
            ToolbarActionButton.ACCOUNT -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.Rounded.AccountCircle
                IconPackStyle.OUTLINED -> Icons.Outlined.AccountCircle
                IconPackStyle.SHARP -> Icons.Sharp.AccountCircle
                IconPackStyle.FILLED -> Icons.Filled.AccountCircle
            }
            ToolbarActionButton.CUSTOMIZE_STUDIO -> when (pack) {
                IconPackStyle.ROUNDED -> Icons.Rounded.Palette
                IconPackStyle.OUTLINED -> Icons.Outlined.Palette
                IconPackStyle.SHARP -> Icons.Sharp.Palette
                IconPackStyle.FILLED -> Icons.Filled.Palette
            }
        }
    }

    fun labelFor(action: ToolbarActionButton): String = when (action) {
        ToolbarActionButton.BACK -> "Back"
        ToolbarActionButton.FORWARD -> "Forward"
        ToolbarActionButton.HOME -> "Home"
        ToolbarActionButton.REFRESH -> "Reload"
        ToolbarActionButton.TABS -> "Tabs"
        ToolbarActionButton.EXTENSIONS -> "Extensions"
        ToolbarActionButton.ADBLOCK_SHIELD -> "Shield"
        ToolbarActionButton.BOOKMARK -> "Bookmark"
        ToolbarActionButton.READER_MODE -> "Reader"
        ToolbarActionButton.SHARE -> "Share"
        ToolbarActionButton.ACCOUNT -> "Google Account"
        ToolbarActionButton.CUSTOMIZE_STUDIO -> "Studio"
    }
}
