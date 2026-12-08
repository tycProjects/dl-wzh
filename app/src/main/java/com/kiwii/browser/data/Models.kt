package com.kiwii.browser.data

import kotlinx.serialization.Serializable

/**
 * Everything the user can tweak about how KiWii LOOKS and is LAID OUT.
 * Every value is a plain field, so presets, import/export and per-account profiles come for free.
 * Sizes are in dp unless noted.
 */
@Serializable
data class Customization(
    // ---- colour ----
    val themeMode: String = "system",          // system | light | dark | amoled
    val dynamicColor: Boolean = false,         // Material You wallpaper colours (Android 12+)
    val seed: Long = 0xFF7CB342,               // ARGB seed colour for the generated palette
    val paletteStyle: String = "tonal",        // tonal | vibrant | muted | mono
    val colorOverrides: Map<String, Long> = emptyMap(), // role name -> ARGB, wins over everything

    // ---- type ----
    val fontFamily: String = "default",        // default | sans | serif | mono | cursive
    val fontScale: Float = 1f,
    val fontWeight: Int = 400,
    val letterSpacing: Float = 0f,             // sp added to every text style

    // ---- shape / depth / motion ----
    val cornerStyle: String = "round",         // round | cut
    val radiusUrlBar: Int = 28,
    val radiusBar: Int = 32,
    val radiusTab: Int = 14,
    val radiusTile: Int = 22,
    val radiusCard: Int = 20,
    val radiusButton: Int = 50,
    val radiusSheet: Int = 28,
    val borderWidth: Float = 0f,
    val elevation: Int = 3,
    val spacing: Float = 1f,                   // multiplies list/page padding
    val motion: String = "expressive",         // expressive | standard

    // ---- chrome layout ----
    val addressBarPosition: String = "bottom", // top | bottom
    val actionBarPosition: String = "bottom",  // top | bottom
    val showActionBar: Boolean = true,
    val chromeStyle: String = "floating",      // floating | docked | flat
    val addressBarStyle: String = "tonal",     // tonal | filled | outlined
    val addressBarHeight: Int = 52,
    val actionBarHeight: Int = 56,
    val chromeMarginH: Int = 10,
    val chromeMarginV: Int = 6,
    val chromePaddingH: Int = 8,
    val showTabStrip: Boolean = true,
    val tabStripHeight: Int = 38,
    val hideChromeOnScroll: Boolean = true,
    val labelsOnActionBar: Boolean = false,
    val webCorner: Int = 0,                    // rounds the web page itself
    val webMargin: Int = 0,                    // gap around the web page

    // ---- address bar content ----
    val urlDisplay: String = "domain",         // domain | hostPath | full
    val showSecurityIcon: Boolean = true,
    val showEngineButton: Boolean = true,
    val showReloadInBar: Boolean = true,

    // ---- progress ----
    val progressStyle: String = "bar",         // bar | hidden
    val progressThickness: Int = 3,

    // ---- icons ----
    val iconStyle: String = "rounded",         // rounded | outlined | filled
    val iconSize: Int = 24,
    val iconOverrides: Map<String, String> = emptyMap(), // action id -> icon key

    // ---- buttons ----
    val actionBarButtons: List<String> = listOf("back", "forward", "newtab", "tabs", "menu"),
    val menuItems: List<String> = listOf(
        "newtab", "private", "bookmark", "bookmarks", "history", "downloads",
        "share", "find", "desktop", "reader", "print", "translate",
        "zoomIn", "zoomOut", "extensions", "accounts", "settings",
    ),
    val menuColumns: Int = 4,
    val tabGridColumns: Int = 2,

    // ---- new tab page ----
    val ntpShowClock: Boolean = true,
    val ntpShowSearch: Boolean = true,
    val ntpShowShortcuts: Boolean = true,
    val ntpGreeting: String = "KiWii",
    val ntpBackground: String = "gradient",    // gradient | solid | image
    val ntpImageUrl: String = "",
    val ntpColumns: Int = 4,
    val ntpTileSize: Int = 60,
    val ntpClockSize: Int = 64,
)

/** Behaviour settings: search, privacy, web engine. */
@Serializable
data class BrowserPrefs(
    val homepage: String = "kiwii://newtab",
    val defaultEngineId: String = "google",
    val searchSuggestions: Boolean = true,
    val javascript: Boolean = true,
    val uaMode: String = "chrome",             // chrome | default | desktop | custom
    val customUa: String = "",
    val textZoom: Int = 100,
    val forceDark: Boolean = false,
    val blockAds: Boolean = true,
    val blockTrackers: Boolean = true,
    val customBlockHosts: String = "",
    val httpsOnly: Boolean = false,
    val blockPopups: Boolean = true,
    val doNotTrack: Boolean = true,
    val thirdPartyCookies: Boolean = false,
    val saveHistory: Boolean = true,
    val restoreTabs: Boolean = true,
    val clearOnExit: Boolean = false,
    val allowLocation: Boolean = true,
    val allowMedia: Boolean = true,
    val extensionsEnabled: Boolean = true,
    val keepScreenOn: Boolean = false,
    val autoGoogleSignIn: Boolean = true,
    val isolateProfiles: Boolean = true,
)

@Serializable
data class SearchEngine(
    val id: String,
    val name: String,
    val keyword: String,
    val url: String,                 // contains {q}
    val suggestUrl: String? = null,  // contains {q}, returns OpenSearch-style JSON ["q",["a","b"]]
    val category: String = "General",
    val builtIn: Boolean = true,
    val enabled: Boolean = true,
)

@Serializable
data class Extension(
    val id: String,
    val name: String,
    val description: String = "",
    val version: String = "1.0",
    val author: String = "You",
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
    val matches: List<String> = listOf("*://*/*"),
    val excludes: List<String> = emptyList(),
    val runAt: String = "document-end",   // document-start | document-end | document-idle
    val js: String = "",                  // runs automatically on matching pages
    val css: String = "",                 // injected on matching pages
    val actionJs: String = "",            // runs when you tap the extension in the menu
    val actionLabel: String = "",
    val sourceUrl: String? = null,
)

@Serializable data class Bookmark(val url: String, val title: String, val created: Long)
@Serializable data class HistoryEntry(val url: String, val title: String, val time: Long)
@Serializable data class Shortcut(val title: String, val url: String)
@Serializable data class SavedTab(val url: String, val title: String)

@Serializable
data class Account(
    val id: String,
    val name: String,
    val email: String = "",
    val photoUrl: String? = null,
    val provider: String = "local",     // local | google
    val color: Long = 0xFF7CB342,
    val googleSub: String? = null,
    val created: Long = 0L,
) {
    companion object {
        const val LOCAL_ID = "local"
        fun local() = Account(id = LOCAL_ID, name = "Guest", provider = "local")
    }
}

@Serializable
data class AccountsFile(val accounts: List<Account> = listOf(Account.local()), val activeId: String = Account.LOCAL_ID)

/** One account = one profile: its own look, settings, engines, extensions, bookmarks, history. */
@Serializable
data class ProfileData(
    val customization: Customization = Customization(),
    val prefs: BrowserPrefs = BrowserPrefs(),
    val engines: List<SearchEngine> = Catalog.searchEngines,
    val extensions: List<Extension> = Catalog.builtInExtensions,
    val bookmarks: List<Bookmark> = emptyList(),
    val history: List<HistoryEntry> = emptyList(),
    val shortcuts: List<Shortcut> = Catalog.defaultShortcuts,
    val extStorage: Map<String, String> = emptyMap(),
    val savedTabs: List<SavedTab> = emptyList(),
)
