package com.kiwii.browser.browser

import android.Manifest
import android.app.Activity
import android.app.Application
import android.app.DownloadManager
import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Environment
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.GeolocationPermissions
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kiwii.browser.KiWiiApp
import com.kiwii.browser.auth.AuthResult
import com.kiwii.browser.auth.GoogleAuth
import com.kiwii.browser.auth.GoogleUser
import com.kiwii.browser.data.Account
import com.kiwii.browser.data.Bookmark
import com.kiwii.browser.data.BrowserPrefs
import com.kiwii.browser.data.Catalog
import com.kiwii.browser.data.Customization
import com.kiwii.browser.data.Extension
import com.kiwii.browser.data.HistoryEntry
import com.kiwii.browser.data.ProfileData
import com.kiwii.browser.data.Repo
import com.kiwii.browser.data.SavedTab
import com.kiwii.browser.data.SearchEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

enum class Overlay { None, Omnibox, Tabs, Menu, Bookmarks, History, Settings }

enum class SettingsPage(val title: String) {
    Home("Settings"), Appearance("Theme & colors"), Shapes("Shapes & depth"), Typography("Typography"),
    Layout("Layout & chrome"), Buttons("Buttons & menu"), Icons("Icons"), NewTab("New tab page"),
    Search("Search engines"), Extensions("Extensions"), Accounts("Accounts"), Privacy("Privacy & blocking"),
    Browsing("Browsing"), About("About KiWii"),
}

sealed class JsDialogState(val origin: String, val message: String) {
    abstract fun ok(text: String? = null)
    abstract fun cancel()

    class Alert(origin: String, message: String, private val r: JsResult) : JsDialogState(origin, message) {
        override fun ok(text: String?) = r.confirm()
        override fun cancel() = r.confirm()
    }

    class Confirm(origin: String, message: String, private val r: JsResult) : JsDialogState(origin, message) {
        override fun ok(text: String?) = r.confirm()
        override fun cancel() = r.cancel()
    }

    class Prompt(origin: String, message: String, val default: String, private val r: JsPromptResult) : JsDialogState(origin, message) {
        override fun ok(text: String?) = r.confirm(text ?: "")
        override fun cancel() = r.cancel()
    }
}

data class LinkMenuState(val link: String?, val image: String?, val isPrivate: Boolean)

class SitePrompt(val title: String, val onAllow: () -> Unit, val onDeny: () -> Unit)

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    val app: Application get() = getApplication()
    val repo: Repo = (application as KiWiiApp).repo
    val profile: StateFlow<ProfileData> = repo.profile
    val prefs: BrowserPrefs get() = repo.profile.value.prefs
    val custom: Customization get() = repo.profile.value.customization
    val auth = GoogleAuth(application)

    // ---------------------------------------------------------------- UI state
    val tabs = mutableStateListOf<TabState>()
    var activeId by mutableStateOf<String?>(null)
    val active: TabState? get() = tabs.firstOrNull { it.id == activeId }

    var overlay by mutableStateOf(Overlay.None)
    var settingsPage by mutableStateOf(SettingsPage.Home)
    var chromeVisible by mutableStateOf(true)
    var tabsShowPrivate by mutableStateOf(false)

    var findOpen by mutableStateOf(false)
    var findQuery by mutableStateOf("")
    var findCount by mutableIntStateOf(0)
    var findIndex by mutableIntStateOf(0)

    var jsDialog by mutableStateOf<JsDialogState?>(null)
    var linkMenu by mutableStateOf<LinkMenuState?>(null)
    var sitePrompt by mutableStateOf<SitePrompt?>(null)
    var fullscreenView by mutableStateOf<View?>(null)
    var signingIn by mutableStateOf(false)
    var omniEngineId by mutableStateOf<String?>(null)

    val suggestions = MutableStateFlow<List<String>>(emptyList())
    val extScripts = MutableStateFlow<List<String>>(emptyList())

    // hooks the activity fills in
    var fileLauncher: ((Intent) -> Unit)? = null
    var permissionLauncher: ((Array<String>, (Map<String, Boolean>) -> Unit) -> Unit)? = null
    private var fullscreenCb: WebChromeClient.CustomViewCallback? = null
    private var pendingFile: ValueCallback<Array<Uri>>? = null
    private var suggestJob: Job? = null

    @Volatile private var blockSet: Set<String> = emptySet()

    init {
        restoreTabs()

        viewModelScope.launch {
            repo.profile.map { if (it.prefs.extensionsEnabled) it.extensions else emptyList() }
                .distinctUntilChanged()
                .collect { extScripts.value = ExtensionEngine.scripts(app, it) }
        }
        viewModelScope.launch {
            repo.profile.map { it.prefs }.distinctUntilChanged().collect { p ->
                blockSet = buildSet {
                    if (p.blockAds) addAll(Catalog.adHosts)
                    if (p.blockTrackers) addAll(Catalog.trackerHosts)
                    p.customBlockHosts.lines().map { it.trim().lowercase() }
                        .filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { add(it) }
                }
            }
        }
    }

    // ---------------------------------------------------------------- helpers for the web layer

    fun profileName(tab: TabState): String? = profileNameFor(tab.isPrivate)

    fun profileNameFor(isPrivate: Boolean): String? = when {
        isPrivate -> "kiwii_private"
        prefs.isolateProfiles -> "acct_" + repo.activeId.value.filter { it.isLetterOrDigit() || it == '_' }
        else -> null
    }

    fun isBlockedHost(host: String): Boolean {
        val set = blockSet
        if (set.isEmpty()) return false
        var h = host.lowercase()
        while (h.contains('.')) {
            if (h in set) return true
            h = h.substringAfter('.')
        }
        return false
    }

    fun extGet(id: String, key: String): String = repo.profile.value.extStorage["$id::$key"].orEmpty()
    fun extSet(id: String, key: String, value: String) =
        repo.update { it.copy(extStorage = it.extStorage + ("$id::$key" to value.take(20_000))) }

    private fun headers(): Map<String, String> =
        if (prefs.doNotTrack) mapOf("DNT" to "1", "Sec-GPC" to "1") else emptyMap()

    fun toast(msg: String) = Toast.makeText(app, msg, Toast.LENGTH_SHORT).show()

    // ---------------------------------------------------------------- tabs

    fun newTab(url: String = NEW_TAB_URL, private: Boolean = false, select: Boolean = true): TabState {
        val t = TabState(private, url)
        tabs.add(t)
        if (select) activeId = t.id
        chromeVisible = true
        return t
    }

    fun openInNewTab(url: String, private: Boolean) {
        newTab(url, private)
    }

    fun selectTab(tab: TabState) {
        activeId = tab.id
        chromeVisible = true
        overlay = Overlay.None
        if (findOpen) closeFind()
    }

    fun closeTab(tab: TabState) {
        val index = tabs.indexOf(tab)
        if (index < 0) return
        val wasActive = tab.id == activeId
        tab.destroyWebView()
        tabs.removeAt(index)
        if (tab.isPrivate && tabs.none { it.isPrivate }) clearPrivateData()
        if (tabs.isEmpty()) {
            newTab()
        } else if (wasActive) {
            activeId = tabs[(index - 1).coerceAtLeast(0)].id
        }
    }

    fun closeTabOf(webView: WebView) {
        tabs.firstOrNull { it.webView === webView }?.let { closeTab(it) }
    }

    fun closeAllTabs(private: Boolean) {
        tabs.filter { it.isPrivate == private }.forEach { it.destroyWebView(); tabs.remove(it) }
        if (private) clearPrivateData()
        if (tabs.isEmpty()) newTab() else if (tabs.none { it.id == activeId }) activeId = tabs.first().id
        tabsShowPrivate = false
    }

    private fun clearPrivateData() {
        runCatching { WebFactory.cookieManagerFor("kiwii_private").removeAllCookies(null) }
        runCatching { WebFactory.profileFor("kiwii_private")?.webStorage?.deleteAllData() }
    }

    fun saveTabs() {
        val saved = tabs.filter { !it.isPrivate && it.started && it.url.startsWith("http") }.map { SavedTab(it.url, it.title) }
        repo.update { it.copy(savedTabs = saved) }
        repo.flush()
    }

    private fun restoreTabs() {
        val saved = repo.profile.value.savedTabs
        if (prefs.restoreTabs && saved.isNotEmpty()) {
            saved.forEach { s -> newTab(s.url, false, false).also { it.title = s.title } }
            activeId = tabs.first().id
        } else {
            newTab()
        }
    }

    // ---------------------------------------------------------------- navigation

    fun defaultEngine(): SearchEngine {
        val p = repo.profile.value
        return p.engines.firstOrNull { it.id == p.prefs.defaultEngineId && it.enabled }
            ?: p.engines.firstOrNull { it.enabled } ?: Catalog.searchEngines.first()
    }

    fun navigate(input: String, engine: SearchEngine? = null) {
        val tab = active ?: newTab()
        load(tab, UrlUtils.resolve(input, repo.profile.value.engines, defaultEngine(), engine))
        overlay = Overlay.None
    }

    fun load(tab: TabState, url: String) {
        if (UrlUtils.isNewTab(url)) {
            tab.destroyWebView()
            tab.started = false
            tab.url = NEW_TAB_URL
            tab.title = ""
            tab.pendingUrl = null
            tab.loading = false
            tab.progress = 0f
            tab.canGoBack = false
            tab.canGoForward = false
            return
        }
        tab.url = url
        tab.started = true
        val wv = tab.webView
        if (wv != null) wv.loadUrl(url, headers()) else tab.pendingUrl = url
        chromeVisible = true
    }

    fun consumePending(tab: TabState, wv: WebView) {
        tab.pendingUrl?.let { wv.loadUrl(it, headers()); tab.pendingUrl = null }
    }

    /** Back button logic. Returns false when the app should close. */
    fun handleBack(): Boolean {
        if (fullscreenView != null) { exitFullscreen(); return true }
        if (overlay != Overlay.None) { closeOverlay(); return true }
        if (findOpen) { closeFind(); return true }
        val t = active ?: return false
        val wv = t.webView
        if (t.started && wv != null && wv.canGoBack()) { wv.goBack(); return true }
        if (tabs.size > 1) { closeTab(t); return true }
        if (t.started) { load(t, NEW_TAB_URL); return true }
        return false
    }

    fun closeOverlay() {
        if (overlay == Overlay.Settings && settingsPage != SettingsPage.Home) settingsPage = SettingsPage.Home
        else overlay = Overlay.None
    }

    fun openSettings(page: SettingsPage = SettingsPage.Home) {
        settingsPage = page
        overlay = Overlay.Settings
    }

    fun onWebScroll(dy: Int, y: Int) {
        if (!custom.hideChromeOnScroll || findOpen) { chromeVisible = true; return }
        when {
            y <= 4 -> chromeVisible = true
            dy > 14 -> chromeVisible = false
            dy < -14 -> chromeVisible = true
        }
    }

    // ---------------------------------------------------------------- history & bookmarks

    fun recordVisit(tab: TabState, url: String) {
        if (tab.isPrivate || !prefs.saveHistory || !url.startsWith("http")) return
        val entry = HistoryEntry(url, tab.title, System.currentTimeMillis())
        repo.update { p -> p.copy(history = (listOf(entry) + p.history.filterNot { it.url == url }).take(3000)) }
    }

    fun updateHistoryTitle(url: String, title: String) {
        if (title.isBlank()) return
        val first = repo.profile.value.history.firstOrNull() ?: return
        if (first.url != url || first.title == title) return
        repo.update { p -> p.copy(history = listOf(first.copy(title = title)) + p.history.drop(1)) }
    }

    fun isBookmarked(url: String) = repo.profile.value.bookmarks.any { it.url == url }

    fun toggleBookmark() {
        val t = active ?: return
        if (!t.started) return
        if (isBookmarked(t.url)) {
            repo.update { p -> p.copy(bookmarks = p.bookmarks.filterNot { it.url == t.url }) }
            toast("Bookmark removed")
        } else {
            val b = Bookmark(t.url, t.displayTitle, System.currentTimeMillis())
            repo.update { p -> p.copy(bookmarks = listOf(b) + p.bookmarks) }
            toast("Bookmarked")
        }
    }

    fun clearBrowsingData(history: Boolean, cookies: Boolean, cache: Boolean) {
        if (history) repo.update { it.copy(history = emptyList()) }
        if (cookies) {
            runCatching { WebFactory.cookieManagerFor(profileNameFor(false)).removeAllCookies(null) }
            runCatching { WebStorage.getInstance().deleteAllData() }
            clearPrivateData()
        }
        if (cache) tabs.forEach { it.webView?.clearCache(true) }
        toast("Cleared")
    }

    // ---------------------------------------------------------------- actions

    fun perform(id: String) {
        val t = active
        when (id) {
            "back" -> t?.let { if (it.webView?.canGoBack() == true) it.webView?.goBack() else if (it.started) load(it, NEW_TAB_URL) }
            "forward" -> t?.webView?.takeIf { it.canGoForward() }?.goForward()
            "reload" -> t?.let { if (it.loading) it.webView?.stopLoading() else it.webView?.reload() }
            "stop" -> t?.webView?.stopLoading()
            "home" -> navigate(prefs.homepage)
            "newtab" -> { newTab(); overlay = Overlay.None }
            "private" -> { newTab(private = true); overlay = Overlay.None }
            "closetab" -> t?.let { closeTab(it) }
            "tabs" -> overlay = Overlay.Tabs
            "menu" -> overlay = Overlay.Menu
            "focus" -> overlay = Overlay.Omnibox
            "bookmark" -> toggleBookmark()
            "bookmarks" -> overlay = Overlay.Bookmarks
            "history" -> overlay = Overlay.History
            "downloads" -> app.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "settings" -> openSettings()
            "extensions" -> openSettings(SettingsPage.Extensions)
            "accounts" -> openSettings(SettingsPage.Accounts)
            "share" -> share()
            "find" -> if (t?.started == true) { findOpen = true; chromeVisible = true }
            "desktop" -> t?.let { it.desktop = !it.desktop; it.webView?.let { wv -> WebFactory.applyPrefs(wv, it, prefs, profileName(it)) } }
            "reader" -> runExtensionAction("reader-mode")
            "print" -> printPage()
            "translate" -> t?.takeIf { it.started }?.let { load(it, "https://translate.google.com/translate?sl=auto&u=" + Uri.encode(it.url)) }
            "zoomIn" -> repo.prefs { it.copy(textZoom = (it.textZoom + 10).coerceAtMost(300)) }
            "zoomOut" -> repo.prefs { it.copy(textZoom = (it.textZoom - 10).coerceAtLeast(50)) }
        }
    }

    private fun share() {
        val t = active?.takeIf { it.started } ?: return
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, t.url)
            putExtra(Intent.EXTRA_SUBJECT, t.displayTitle)
        }
        app.startActivity(Intent.createChooser(send, "Share page").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun printPage() {
        val wv = active?.webView ?: return toast("Open a page first")
        val pm = wv.context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val name = active?.displayTitle ?: "KiWii page"
        pm.print(name, wv.createPrintDocumentAdapter(name), PrintAttributes.Builder().build())
    }

    // ---------------------------------------------------------------- find in page

    fun find(q: String) {
        findQuery = q
        val wv = active?.webView ?: return
        wv.setFindListener { idx, total, _ -> findIndex = idx; findCount = total }
        if (q.isEmpty()) wv.clearMatches() else wv.findAllAsync(q)
    }

    fun findNext(forward: Boolean) { active?.webView?.findNext(forward) }

    fun closeFind() {
        findOpen = false
        findQuery = ""
        findCount = 0
        active?.webView?.clearMatches()
    }

    // ---------------------------------------------------------------- downloads, files, permissions, dialogs

    fun download(url: String, ua: String?, disposition: String?, mime: String?, isPrivate: Boolean) {
        if (!url.startsWith("http")) return toast("This kind of download isn't supported")
        runCatching {
            val req = DownloadManager.Request(Uri.parse(url)).apply {
                mime?.let { setMimeType(it) }
                ua?.let { addRequestHeader("User-Agent", it) }
                WebFactory.cookieManagerFor(profileNameFor(isPrivate)).getCookie(url)?.let { addRequestHeader("Cookie", it) }
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, disposition, mime))
            }
            (app.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
            toast("Downloading...")
        }.onFailure { toast("Download failed") }
    }

    fun showLinkMenu(link: String?, image: String?, isPrivate: Boolean) {
        if (link.isNullOrBlank() && image.isNullOrBlank()) return
        linkMenu = LinkMenuState(link?.takeIf { it.isNotBlank() }, image?.takeIf { it.isNotBlank() }, isPrivate)
    }

    fun enterFullscreen(view: View, cb: WebChromeClient.CustomViewCallback) {
        fullscreenCb?.onCustomViewHidden()
        fullscreenView = view
        fullscreenCb = cb
    }

    fun exitFullscreen() {
        fullscreenView = null
        fullscreenCb?.onCustomViewHidden()
        fullscreenCb = null
    }

    fun chooseFile(cb: ValueCallback<Array<Uri>>, params: WebChromeClient.FileChooserParams): Boolean {
        pendingFile?.onReceiveValue(null)
        pendingFile = cb
        val launcher = fileLauncher
        if (launcher == null) { cb.onReceiveValue(null); pendingFile = null; return false }
        return runCatching { launcher(params.createIntent()); true }.getOrElse { cb.onReceiveValue(null); pendingFile = null; false }
    }

    fun onFileResult(resultCode: Int, data: Intent?) {
        pendingFile?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
        pendingFile = null
    }

    private fun ensurePermissions(perms: List<String>, done: (Boolean) -> Unit) {
        val missing = perms.filter { ContextCompat.checkSelfPermission(app, it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) return done(true)
        val launcher = permissionLauncher ?: return done(false)
        launcher(missing.toTypedArray()) { result -> done(result.values.all { it }) }
    }

    fun onWebPermission(request: PermissionRequest) {
        val host = request.origin.host.orEmpty()
        val needed = request.resources.mapNotNull {
            when (it) {
                PermissionRequest.RESOURCE_VIDEO_CAPTURE -> Manifest.permission.CAMERA
                PermissionRequest.RESOURCE_AUDIO_CAPTURE -> Manifest.permission.RECORD_AUDIO
                else -> null
            }
        }
        if (needed.isEmpty()) return request.grant(request.resources)
        if (!prefs.allowMedia) return request.deny()
        val what = needed.joinToString(" and ") { if (it == Manifest.permission.CAMERA) "camera" else "microphone" }
        sitePrompt = SitePrompt(
            "Allow $host to use your $what?",
            onAllow = { ensurePermissions(needed) { ok -> if (ok) request.grant(request.resources) else request.deny() } },
            onDeny = { request.deny() },
        )
    }

    fun onGeolocation(origin: String, cb: GeolocationPermissions.Callback) {
        if (!prefs.allowLocation) return cb.invoke(origin, false, false)
        sitePrompt = SitePrompt(
            "Allow ${Uri.parse(origin).host ?: origin} to see your location?",
            onAllow = { ensurePermissions(listOf(Manifest.permission.ACCESS_FINE_LOCATION)) { ok -> cb.invoke(origin, ok, false) } },
            onDeny = { cb.invoke(origin, false, false) },
        )
    }

    fun showJsDialog(state: JsDialogState) {
        jsDialog?.cancel()
        jsDialog = state
    }

    // ---------------------------------------------------------------- omnibox

    fun omniEngine(): SearchEngine =
        repo.profile.value.engines.firstOrNull { it.id == omniEngineId && it.enabled } ?: defaultEngine()

    fun onOmniQuery(q: String) {
        suggestJob?.cancel()
        if (q.isBlank() || !prefs.searchSuggestions || active?.isPrivate == true || UrlUtils.looksLikeUrl(q)) {
            suggestions.value = emptyList()
            return
        }
        val engine = omniEngine()
        suggestJob = viewModelScope.launch {
            delay(150)
            suggestions.value = withContext(Dispatchers.IO) { UrlUtils.fetchSuggestions(engine, q) }
        }
    }

    // ---------------------------------------------------------------- extensions

    fun runExtensionAction(id: String) {
        val ext = repo.profile.value.extensions.firstOrNull { it.id == id && it.enabled }
            ?: return toast("Extension is turned off")
        runExtensionAction(ext)
    }

    fun runExtensionAction(ext: Extension) {
        val wv = active?.takeIf { it.started }?.webView ?: return toast("Open a page first")
        wv.evaluateJavascript(ExtensionEngine.actionScript(ext), null)
    }

    fun installExtension(ext: Extension) {
        repo.update { p -> p.copy(extensions = p.extensions.filterNot { it.id == ext.id } + ext) }
        toast("Installed ${ext.name}. Reload the page to apply.")
    }

    fun installExtensionFromText(text: String, source: String? = null) {
        val ext = ExtensionEngine.parse(text, source) ?: return toast("That doesn't look like an extension or user script")
        installExtension(ext)
    }

    fun installExtensionFromUrl(url: String) {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    val c = URL(UrlUtils.normalize(url.trim())).openConnection() as HttpURLConnection
                    c.connectTimeout = 8000; c.readTimeout = 8000
                    c.inputStream.bufferedReader().use { it.readText().take(2_000_000) }
                }.getOrNull()
            }
            if (text == null) toast("Couldn't download that file") else installExtensionFromText(text, url)
        }
    }

    // ---------------------------------------------------------------- accounts

    fun signInWithGoogle(activity: Activity, silent: Boolean) {
        if (signingIn) return
        signingIn = true
        viewModelScope.launch {
            val r = auth.signIn(activity, silent)
            signingIn = false
            when (r) {
                is AuthResult.Ok -> onGoogleUser(r.user, switch = !silent || repo.activeAccount.provider == "local" && repo.accounts.value.size == 1)
                is AuthResult.Failed -> if (!silent && !r.cancelled) toast(r.message)
            }
        }
    }

    /** Runs once at launch: quietly re-adopts an already-authorised Google account. */
    fun autoSignIn(activity: Activity) {
        if (!prefs.autoGoogleSignIn || !auth.isConfigured || signingIn) return
        signInWithGoogle(activity, silent = true)
    }

    private fun onGoogleUser(u: GoogleUser, switch: Boolean) {
        val id = "g_" + u.sub.filter { it.isLetterOrDigit() }.take(24)
        val palette = Catalog.seedSwatches
        val account = Account(
            id = id, name = u.name, email = u.email, photoUrl = u.photoUrl, provider = "google",
            color = palette[(u.email.hashCode() and 0x7fffffff) % palette.size], googleSub = u.sub,
            created = repo.accounts.value.firstOrNull { it.id == id }?.created ?: System.currentTimeMillis(),
        )
        val isNew = repo.accounts.value.none { it.id == id }
        repo.upsertAccount(account)
        if (switch) switchAccount(id)
        if (isNew || switch) toast("Signed in as ${u.email}")
    }

    fun addLocalProfile(name: String) {
        val id = "p_" + java.lang.Long.toString(System.currentTimeMillis(), 36)
        val palette = Catalog.seedSwatches
        repo.upsertAccount(Account(id, name.ifBlank { "Profile" }, provider = "local", color = palette[(id.hashCode() and 0x7fffffff) % palette.size], created = System.currentTimeMillis()))
        switchAccount(id)
    }

    fun switchAccount(id: String) {
        if (id == repo.activeId.value) return
        saveTabs()
        tabs.toList().forEach { it.destroyWebView() }
        tabs.clear()
        activeId = null
        repo.switchTo(id)
        restoreTabs()
        overlay = Overlay.None
    }

    fun removeAccount(account: Account) {
        if (account.id == Account.LOCAL_ID) return
        if (repo.activeId.value == account.id) switchAccount(Account.LOCAL_ID)
        repo.removeAccount(account.id)
        if (account.provider == "google") viewModelScope.launch { auth.signOut() }
    }

    // ---------------------------------------------------------------- intents

    fun handleIntent(intent: Intent?) {
        intent ?: return
        val data = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString?.takeIf { it.startsWith("http") }
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_WEB_SEARCH -> intent.getStringExtra(SearchManager.QUERY)
            else -> null
        } ?: return
        newTab()
        navigate(data)
    }

    override fun onCleared() {
        tabs.forEach { it.destroyWebView() }
        super.onCleared()
    }
}
