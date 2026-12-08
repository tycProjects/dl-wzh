package com.kiwii.browser.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Tiny JSON file store. One file lists the accounts; each account owns a `profile_<id>.json`
 * with its look, settings, engines, extensions, bookmarks and history. Switching account swaps
 * the whole profile, which is what makes every account feel like its own browser.
 */
class Repo(context: Context) {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
        isLenient = true
    }

    private val dir: File = context.filesDir
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var saveJob: Job? = null

    private val _accounts = MutableStateFlow(listOf(Account.local()))
    val accounts: StateFlow<List<Account>> = _accounts.asStateFlow()

    private val _activeId = MutableStateFlow(Account.LOCAL_ID)
    val activeId: StateFlow<String> = _activeId.asStateFlow()

    private val _profile = MutableStateFlow(ProfileData())
    val profile: StateFlow<ProfileData> = _profile.asStateFlow()

    init {
        val file = readAccounts()
        _accounts.value = file.accounts.ifEmpty { listOf(Account.local()) }
        _activeId.value = file.activeId.takeIf { id -> _accounts.value.any { it.id == id } } ?: Account.LOCAL_ID
        _profile.value = readProfile(_activeId.value)
    }

    // ---------------------------------------------------------------- profile access

    fun update(block: (ProfileData) -> ProfileData) {
        _profile.update(block)
        scheduleSave()
    }

    fun customize(block: (Customization) -> Customization) = update { it.copy(customization = block(it.customization)) }
    fun prefs(block: (BrowserPrefs) -> BrowserPrefs) = update { it.copy(prefs = block(it.prefs)) }

    // ---------------------------------------------------------------- accounts

    val activeAccount: Account
        get() = _accounts.value.firstOrNull { it.id == _activeId.value } ?: Account.local()

    /** Adds or refreshes an account. A brand-new account starts with the current look so the UI doesn't jump. */
    fun upsertAccount(account: Account) {
        val existing = _accounts.value.any { it.id == account.id }
        _accounts.update { list -> if (existing) list.map { if (it.id == account.id) account else it } else list + account }
        if (!existing && !File(dir, profileFileName(account.id)).exists()) {
            val seed = _profile.value.copy(bookmarks = emptyList(), history = emptyList(), savedTabs = emptyList(), extStorage = emptyMap())
            writeProfile(account.id, seed)
        }
        writeAccounts()
    }

    fun switchTo(id: String) {
        if (id == _activeId.value || _accounts.value.none { it.id == id }) return
        flush()
        _activeId.value = id
        _profile.value = readProfile(id)
        writeAccounts()
    }

    fun removeAccount(id: String) {
        if (id == Account.LOCAL_ID) return
        if (_activeId.value == id) switchTo(Account.LOCAL_ID)
        _accounts.update { list -> list.filterNot { it.id == id } }
        File(dir, profileFileName(id)).delete()
        writeAccounts()
    }

    // ---------------------------------------------------------------- persistence

    fun flush() {
        saveJob?.cancel()
        writeProfile(_activeId.value, _profile.value)
    }

    private fun scheduleSave() {
        val id = _activeId.value
        val data = _profile.value
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(400)
            writeProfile(id, data)
        }
    }

    private fun profileFileName(id: String) = "profile_${id.filter { it.isLetterOrDigit() || it == '_' }}.json"

    private fun readAccounts(): AccountsFile = runCatching {
        json.decodeFromString<AccountsFile>(File(dir, "accounts.json").readText())
    }.getOrDefault(AccountsFile())

    private fun readProfile(id: String): ProfileData = runCatching {
        json.decodeFromString<ProfileData>(File(dir, profileFileName(id)).readText())
    }.getOrDefault(ProfileData())

    @Synchronized
    private fun writeAccounts() {
        runCatching {
            File(dir, "accounts.json").writeText(json.encodeToString(AccountsFile(_accounts.value, _activeId.value)))
        }
    }

    @Synchronized
    private fun writeProfile(id: String, data: ProfileData) {
        runCatching {
            val tmp = File(dir, profileFileName(id) + ".tmp")
            tmp.writeText(json.encodeToString(data))
            tmp.renameTo(File(dir, profileFileName(id)))
        }
    }
}
