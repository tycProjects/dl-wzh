package com.kiwii.browser.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kiwii.browser.data.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.kiwiiDataStore by preferencesDataStore(name = "kiwii_browser_prefs")

class KiWiiRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private object Keys {
        val CUSTOMIZATION = stringPreferencesKey("customization_config")
        val SEARCH_ENGINES = stringPreferencesKey("search_engines")
        val ACTIVE_ENGINE_ID = stringPreferencesKey("active_engine_id")
        val EXTENSIONS = stringPreferencesKey("extensions")
        val BOOKMARKS = stringPreferencesKey("bookmarks")
        val HISTORY = stringPreferencesKey("history")
        val DOWNLOADS = stringPreferencesKey("downloads")
        val ACCOUNT_STATE = stringPreferencesKey("account_state")
    }

    val customizationFlow: Flow<CustomizationConfig> = context.kiwiiDataStore.data.map { prefs ->
        prefs[Keys.CUSTOMIZATION]?.let {
            runCatching { json.decodeFromString<CustomizationConfig>(it) }.getOrNull()
        } ?: CustomizationConfig()
    }

    val searchEnginesFlow: Flow<List<SearchEngine>> = context.kiwiiDataStore.data.map { prefs ->
        prefs[Keys.SEARCH_ENGINES]?.let {
            runCatching { json.decodeFromString<List<SearchEngine>>(it) }.getOrNull()
        } ?: SearchEngine.defaults
    }

    val activeEngineIdFlow: Flow<String> = context.kiwiiDataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_ENGINE_ID] ?: "google"
    }

    val extensionsFlow: Flow<List<ExtensionItem>> = context.kiwiiDataStore.data.map { prefs ->
        prefs[Keys.EXTENSIONS]?.let {
            runCatching { json.decodeFromString<List<ExtensionItem>>(it) }.getOrNull()
        } ?: ExtensionItem.builtInExtensions
    }

    val bookmarksFlow: Flow<List<BookmarkItem>> = context.kiwiiDataStore.data.map { prefs ->
        prefs[Keys.BOOKMARKS]?.let {
            runCatching { json.decodeFromString<List<BookmarkItem>>(it) }.getOrNull()
        } ?: listOf(
            BookmarkItem(title = "Google", url = "https://www.google.com"),
            BookmarkItem(title = "Wikipedia", url = "https://en.wikipedia.org"),
            BookmarkItem(title = "GitHub", url = "https://github.com"),
            BookmarkItem(title = "Material 3", url = "https://m3.material.io")
        )
    }

    val historyFlow: Flow<List<HistoryItem>> = context.kiwiiDataStore.data.map { prefs ->
        prefs[Keys.HISTORY]?.let {
            runCatching { json.decodeFromString<List<HistoryItem>>(it) }.getOrNull()
        } ?: emptyList()
    }

    val downloadsFlow: Flow<List<DownloadItem>> = context.kiwiiDataStore.data.map { prefs ->
        prefs[Keys.DOWNLOADS]?.let {
            runCatching { json.decodeFromString<List<DownloadItem>>(it) }.getOrNull()
        } ?: emptyList()
    }

    val accountStateFlow: Flow<AccountState> = context.kiwiiDataStore.data.map { prefs ->
        prefs[Keys.ACCOUNT_STATE]?.let {
            runCatching { json.decodeFromString<AccountState>(it) }.getOrNull()
        } ?: AccountState()
    }

    suspend fun saveCustomization(config: CustomizationConfig) {
        context.kiwiiDataStore.edit { it[Keys.CUSTOMIZATION] = json.encodeToString(config) }
    }

    fun exportCustomizationJson(config: CustomizationConfig): String = json.encodeToString(config)

    fun importCustomizationJson(raw: String): CustomizationConfig? =
        runCatching { json.decodeFromString<CustomizationConfig>(raw) }.getOrNull()

    suspend fun saveSearchEngines(engines: List<SearchEngine>) {
        context.kiwiiDataStore.edit { it[Keys.SEARCH_ENGINES] = json.encodeToString(engines) }
    }

    suspend fun setActiveEngineId(id: String) {
        context.kiwiiDataStore.edit { it[Keys.ACTIVE_ENGINE_ID] = id }
    }

    suspend fun saveExtensions(items: List<ExtensionItem>) {
        context.kiwiiDataStore.edit { it[Keys.EXTENSIONS] = json.encodeToString(items) }
    }

    suspend fun saveBookmarks(items: List<BookmarkItem>) {
        context.kiwiiDataStore.edit { it[Keys.BOOKMARKS] = json.encodeToString(items) }
    }

    suspend fun saveHistory(items: List<HistoryItem>) {
        context.kiwiiDataStore.edit { it[Keys.HISTORY] = json.encodeToString(items.take(250)) }
    }

    suspend fun saveDownloads(items: List<DownloadItem>) {
        context.kiwiiDataStore.edit { it[Keys.DOWNLOADS] = json.encodeToString(items) }
    }

    suspend fun saveAccountState(state: AccountState) {
        context.kiwiiDataStore.edit { it[Keys.ACCOUNT_STATE] = json.encodeToString(state) }
    }
}
