package com.nexplay.launcher.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val Context.store by preferencesDataStore("nexplay_prefs")

data class Site(val id: String, val name: String, val url: String)

/** Perfil visual (modo Portátil). */
data class Profile(val name: String, val color: Int)

/** Todas las preferencias persistentes del launcher. */
data class Prefs(
    val setupDone: Boolean = false,
    val lang: String = "es",
    val theme: String = "violet",
    val bg: String? = null,
    val hidden: Set<String> = emptySet(),   // apps ocultas (por defecto todas visibles)
    val favs: Set<String> = emptySet(),
    val games: Set<String> = emptySet(),
    val emus: Set<String> = emptySet(),
    val sites: List<Site> = emptyList(),
    val lockLandscape: Boolean = true,
    val sortAsc: Boolean = true,
    val iconShape: String = "round",
    val recents: List<String> = emptyList(),
    val profiles: List<Profile> = listOf(Profile("Player 1", 0)),
    val profileIdx: Int = 0,
    val sound: Boolean = true,
)

enum class SetKey(val key: Preferences.Key<Set<String>>) {
    HIDDEN(stringSetPreferencesKey("hidden")),
    FAVS(stringSetPreferencesKey("favs")),
    GAMES(stringSetPreferencesKey("games")),
    EMUS(stringSetPreferencesKey("emus")),
}

class PrefsRepo(private val ctx: Context) {
    private companion object {
        val SETUP = booleanPreferencesKey("setup_done")
        val LANG = stringPreferencesKey("lang")
        val THEME = stringPreferencesKey("theme")
        val BG = stringPreferencesKey("bg")
        val SITES = stringPreferencesKey("sites")
        val LOCK = booleanPreferencesKey("lock_landscape")
        val SORT = booleanPreferencesKey("sort_asc")
        val SHAPE = stringPreferencesKey("icon_shape")
        val RECENTS = stringPreferencesKey("recents")
        val PROFILES = stringPreferencesKey("profiles")
        val PIDX = intPreferencesKey("profile_idx")
        val SOUND = booleanPreferencesKey("sound")
    }

    val flow: Flow<Prefs> = ctx.store.data.map { p ->
        Prefs(
            setupDone = p[SETUP] ?: false,
            lang = p[LANG] ?: if (Locale.getDefault().language == "en") "en" else "es",
            theme = p[THEME] ?: "violet",
            bg = p[BG],
            hidden = p[SetKey.HIDDEN.key] ?: emptySet(),
            favs = p[SetKey.FAVS.key] ?: emptySet(),
            games = p[SetKey.GAMES.key] ?: emptySet(),
            emus = p[SetKey.EMUS.key] ?: emptySet(),
            sites = parseSites(p[SITES]),
            lockLandscape = p[LOCK] ?: true,
            sortAsc = p[SORT] ?: true,
            iconShape = p[SHAPE] ?: "round",
            recents = parseList(p[RECENTS]),
            profiles = parseProfiles(p[PROFILES]),
            profileIdx = p[PIDX] ?: 0,
            sound = p[SOUND] ?: true,
        )
    }

    suspend fun setSetup(v: Boolean) = ctx.store.edit { it[SETUP] = v }
    suspend fun setLang(v: String) = ctx.store.edit { it[LANG] = v }
    suspend fun setTheme(v: String) = ctx.store.edit { it[THEME] = v }
    suspend fun setBg(v: String?) = ctx.store.edit { prefs ->
        if (v == null) { prefs.remove(BG) } else { prefs[BG] = v }
    }
    suspend fun setLock(v: Boolean) = ctx.store.edit { it[LOCK] = v }
    suspend fun setSort(v: Boolean) = ctx.store.edit { it[SORT] = v }
    suspend fun setShape(v: String) = ctx.store.edit { it[SHAPE] = v }

    suspend fun setSound(v: Boolean) = ctx.store.edit { it[SOUND] = v }

    suspend fun touchRecent(pkg: String) = ctx.store.edit {
        val l = parseList(it[RECENTS]).filter { x -> x != pkg }
        it[RECENTS] = JSONArray((listOf(pkg) + l).take(20)).toString()
    }

    suspend fun setProfiles(list: List<Profile>, idx: Int) = ctx.store.edit {
        it[PROFILES] = JSONArray().apply {
            list.forEach { p -> put(JSONObject().put("n", p.name).put("c", p.color)) }
        }.toString()
        it[PIDX] = idx.coerceIn(0, (list.size - 1).coerceAtLeast(0))
    }

    suspend fun toggle(k: SetKey, pkg: String) = ctx.store.edit {
        val cur = it[k.key] ?: emptySet()
        it[k.key] = if (pkg in cur) cur - pkg else cur + pkg
    }

    suspend fun setAll(k: SetKey, pkgs: Set<String>) = ctx.store.edit { it[k.key] = pkgs }

    suspend fun saveSite(site: Site) = ctx.store.edit {
        val list = parseSites(it[SITES]).toMutableList()
        val i = list.indexOfFirst { s -> s.id == site.id }
        if (i >= 0) list[i] = site else list.add(site)
        it[SITES] = encode(list)
    }

    suspend fun deleteSite(id: String) = ctx.store.edit {
        it[SITES] = encode(parseSites(it[SITES]).filter { s -> s.id != id })
    }

    private fun parseList(s: String?): List<String> = runCatching {
        val a = JSONArray(s ?: "[]"); (0 until a.length()).map { a.getString(it) }
    }.getOrDefault(emptyList())

    private fun parseProfiles(s: String?): List<Profile> = runCatching {
        val a = JSONArray(s ?: "[]")
        (0 until a.length()).map { val o = a.getJSONObject(it); Profile(o.getString("n"), o.getInt("c")) }
    }.getOrDefault(emptyList()).ifEmpty { listOf(Profile("Player 1", 0)) }

    private fun parseSites(s: String?): List<Site> = runCatching {
        val a = JSONArray(s ?: "[]")
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Site(o.getString("id"), o.getString("name"), o.getString("url"))
        }
    }.getOrDefault(emptyList())

    private fun encode(l: List<Site>): String = JSONArray().apply {
        l.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url)) }
    }.toString()
}
