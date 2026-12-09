package com.kiwii.browser.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kiwii.browser.auth.GoogleAccountManager
import com.kiwii.browser.auth.GoogleAuthResult
import com.kiwii.browser.data.model.*
import com.kiwii.browser.data.repository.KiWiiRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class KiWiiViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = KiWiiRepository(application)
    private val authManager = GoogleAccountManager(application)

    val customization: StateFlow<CustomizationConfig> = repo.customizationFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, CustomizationConfig())

    val searchEngines: StateFlow<List<SearchEngine>> = repo.searchEnginesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SearchEngine.defaults)

    val activeEngineId: StateFlow<String> = repo.activeEngineIdFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, "google")

    val activeSearchEngine: StateFlow<SearchEngine> = combine(searchEngines, activeEngineId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.first()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SearchEngine.defaults.first())

    val extensions: StateFlow<List<ExtensionItem>> = repo.extensionsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, ExtensionItem.builtInExtensions)

    val bookmarks: StateFlow<List<BookmarkItem>> = repo.bookmarksFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val history: StateFlow<List<HistoryItem>> = repo.historyFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val downloads: StateFlow<List<DownloadItem>> = repo.downloadsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val accountState: StateFlow<AccountState> = repo.accountStateFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AccountState())

    private val _tabs = MutableStateFlow(listOf(BrowserTab()))
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _activeTabIndex = MutableStateFlow(0)
    val activeTabIndex: StateFlow<Int> = _activeTabIndex.asStateFlow()

    val activeTab: StateFlow<BrowserTab> = combine(_tabs, _activeTabIndex) { list, idx ->
        list.getOrElse(idx.coerceIn(0, (list.size - 1).coerceAtLeast(0))) { BrowserTab() }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, BrowserTab())

    private val _authStatusMessage = MutableStateFlow<String?>(null)
    val authStatusMessage: StateFlow<String?> = _authStatusMessage.asStateFlow()

    fun newTab(url: String = "kiwii://newtab", incognito: Boolean = false) {
        val tab = BrowserTab(url = url, title = if (incognito) "Incognito Tab" else "New Tab", isIncognito = incognito)
        _tabs.update { it + tab }
        _activeTabIndex.value = _tabs.value.lastIndex
    }

    fun selectTab(index: Int) {
        if (index in _tabs.value.indices) _activeTabIndex.value = index
    }

    fun closeTab(index: Int) {
        _tabs.update { list ->
            if (list.size <= 1) listOf(BrowserTab())
            else list.filterIndexed { i, _ -> i != index }
        }
        _activeTabIndex.update { it.coerceIn(0, _tabs.value.lastIndex) }
    }

    fun updateActiveTab(transform: (BrowserTab) -> BrowserTab) {
        val idx = _activeTabIndex.value
        _tabs.update { list ->
            list.mapIndexed { i, tab -> if (i == idx) transform(tab) else tab }
        }
    }

    fun navigateToInput(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        val parts = trimmed.split(" ", limit = 2)
        val bangEngine = if (parts.size == 2) {
            searchEngines.value.firstOrNull { it.bangShortcut.equals(parts[0], ignoreCase = true) }
        } else null

        val targetUrl = when {
            bangEngine != null -> bangEngine.buildUrl(parts[1])
            trimmed.startsWith("http://") || trimmed.startsWith("https://") || trimmed.startsWith("kiwii://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> activeSearchEngine.value.buildUrl(trimmed)
        }
        updateActiveTab { it.copy(url = targetUrl, isLoading = true, progress = 10) }
    }

    fun updateCustomization(transform: (CustomizationConfig) -> CustomizationConfig) {
        viewModelScope.launch {
            repo.saveCustomization(transform(customization.value))
        }
    }

    fun applyCustomizationPreset(preset: CustomizationConfig) {
        viewModelScope.launch { repo.saveCustomization(preset) }
    }

    fun exportThemeJson(): String = repo.exportCustomizationJson(customization.value)

    fun importThemeJson(raw: String): Boolean {
        val parsed = repo.importCustomizationJson(raw) ?: return false
        viewModelScope.launch { repo.saveCustomization(parsed) }
        return true
    }

    fun selectSearchEngine(id: String) {
        viewModelScope.launch { repo.setActiveEngineId(id) }
    }

    fun addCustomSearchEngine(name: String, template: String, bang: String) {
        val engine = SearchEngine(
            id = "custom_${System.currentTimeMillis()}",
            name = name.trim(),
            searchUrlTemplate = template.trim(),
            bangShortcut = bang.trim().ifEmpty { "!c" },
            description = "Custom search engine",
            isCustom = true
        )
        viewModelScope.launch { repo.saveSearchEngines(searchEngines.value + engine) }
    }

    fun removeSearchEngine(id: String) {
        viewModelScope.launch {
            val updated = searchEngines.value.filterNot { it.id == id && it.isCustom }
            repo.saveSearchEngines(updated)
            if (activeEngineId.value == id) repo.setActiveEngineId("google")
        }
    }

    fun toggleExtension(id: String) {
        viewModelScope.launch {
            val updated = extensions.value.map {
                if (it.id == id) it.copy(enabled = !it.enabled) else it
            }
            repo.saveExtensions(updated)
        }
    }

    fun addCustomExtension(name: String, matchPattern: String, jsCode: String, cssCode: String) {
        val item = ExtensionItem(
            id = "ext_${System.currentTimeMillis()}",
            name = name.trim(),
            version = "1.0.0",
            author = "You",
            description = "Custom UserScript / Style",
            enabled = true,
            matchPattern = matchPattern.trim().ifEmpty { "*://*/*" },
            jsPayload = jsCode,
            cssPayload = cssCode,
            isBuiltIn = false
        )
        viewModelScope.launch { repo.saveExtensions(extensions.value + item) }
    }

    fun deleteExtension(id: String) {
        viewModelScope.launch {
            repo.saveExtensions(extensions.value.filterNot { it.id == id && !it.isBuiltIn })
        }
    }

    fun toggleBookmarkForCurrentPage() {
        val tab = activeTab.value
        if (tab.url.startsWith("kiwii://")) return
        viewModelScope.launch {
            val existing = bookmarks.value.any { it.url == tab.url }
            val updated = if (existing) {
                bookmarks.value.filterNot { it.url == tab.url }
            } else {
                listOf(BookmarkItem(title = tab.title.ifBlank { tab.url }, url = tab.url)) + bookmarks.value
            }
            repo.saveBookmarks(updated)
        }
    }

    fun recordHistory(title: String, url: String) {
        if (activeTab.value.isIncognito || url.startsWith("kiwii://")) return
        viewModelScope.launch {
            val entry = HistoryItem(title = title.ifBlank { url }, url = url)
            repo.saveHistory(listOf(entry) + history.value.filterNot { it.url == url })
        }
    }

    fun clearHistory() {
        viewModelScope.launch { repo.saveHistory(emptyList()) }
    }

    fun recordDownload(fileName: String, url: String, mimeType: String) {
        viewModelScope.launch {
            val item = DownloadItem(fileName = fileName, url = url, mimeType = mimeType)
            repo.saveDownloads(listOf(item) + downloads.value)
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        viewModelScope.launch {
            when (val res = authManager.signInWithGoogle(activityContext)) {
                is GoogleAuthResult.Success -> {
                    addOrActivateGoogleAccount(res.profile)
                    _authStatusMessage.value = "Signed in as ${res.profile.email}"
                }
                is GoogleAuthResult.Error -> {
                    _authStatusMessage.value = res.message
                }
            }
        }
    }

    fun addDemoGoogleAccount(email: String, displayName: String) {
        val profile = GoogleAccountProfile(
            id = "google_${email.hashCode()}",
            email = email,
            displayName = displayName,
            givenName = displayName.substringBefore(" "),
            idTokenPreview = "eyJhbGciOiJSUzI1Ni..."
        )
        viewModelScope.launch {
            addOrActivateGoogleAccount(profile)
            _authStatusMessage.value = "Added $email for quick sign-in"
        }
    }

    private suspend fun addOrActivateGoogleAccount(profile: GoogleAccountProfile) {
        val current = accountState.value
        val filtered = current.accounts.filterNot { it.email == profile.email }
        repo.saveAccountState(
            current.copy(
                activeAccountId = profile.id,
                accounts = listOf(profile) + filtered
            )
        )
    }

    fun switchGoogleAccount(accountId: String) {
        viewModelScope.launch {
            repo.saveAccountState(accountState.value.copy(activeAccountId = accountId))
        }
    }

    fun removeGoogleAccount(accountId: String) {
        viewModelScope.launch {
            val remaining = accountState.value.accounts.filterNot { it.id == accountId }
            val newActive = if (accountState.value.activeAccountId == accountId) remaining.firstOrNull()?.id else accountState.value.activeAccountId
            if (remaining.isEmpty()) authManager.signOut()
            repo.saveAccountState(accountState.value.copy(activeAccountId = newActive, accounts = remaining))
        }
    }

    fun updateAccountPreferences(quickGoogleLogin: Boolean? = null, passkeyPrompt: Boolean? = null) {
        viewModelScope.launch {
            val cur = accountState.value
            repo.saveAccountState(
                cur.copy(
                    quickGoogleLoginOnWebsites = quickGoogleLogin ?: cur.quickGoogleLoginOnWebsites,
                    passwordlessPasskeyPrompt = passkeyPrompt ?: cur.passwordlessPasskeyPrompt
                )
            )
        }
    }
}
