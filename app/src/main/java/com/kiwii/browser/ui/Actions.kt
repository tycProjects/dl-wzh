package com.kiwii.browser.ui

class BrowserAction(val id: String, val label: String, val icon: String)

/** Every button that can live on the action bar or in the menu. */
object Actions {
    val all: List<BrowserAction> = listOf(
        BrowserAction("back", "Back", "back"),
        BrowserAction("forward", "Forward", "forward"),
        BrowserAction("reload", "Reload", "reload"),
        BrowserAction("stop", "Stop", "close"),
        BrowserAction("home", "Home", "home"),
        BrowserAction("newtab", "New tab", "add"),
        BrowserAction("private", "Private tab", "private"),
        BrowserAction("closetab", "Close tab", "close"),
        BrowserAction("tabs", "Tabs", "tabs"),
        BrowserAction("menu", "Menu", "menu"),
        BrowserAction("focus", "Search", "search"),
        BrowserAction("bookmark", "Bookmark", "bookmark"),
        BrowserAction("bookmarks", "Bookmarks", "bookmarks"),
        BrowserAction("history", "History", "history"),
        BrowserAction("downloads", "Downloads", "download"),
        BrowserAction("share", "Share", "share"),
        BrowserAction("find", "Find in page", "find"),
        BrowserAction("desktop", "Desktop site", "desktop"),
        BrowserAction("reader", "Reader mode", "reader"),
        BrowserAction("print", "Print / PDF", "print"),
        BrowserAction("translate", "Translate", "translate"),
        BrowserAction("zoomIn", "Zoom in", "zoomIn"),
        BrowserAction("zoomOut", "Zoom out", "zoomOut"),
        BrowserAction("extensions", "Extensions", "extension"),
        BrowserAction("accounts", "Accounts", "person"),
        BrowserAction("settings", "Settings", "settings"),
    )

    private val map = all.associateBy { it.id }
    fun byId(id: String): BrowserAction? = map[id]
}
