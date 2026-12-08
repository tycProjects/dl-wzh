package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.AiCreditMath
import com.example.ai.AiQuotaPlanMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "forge_prefs")

enum class ForgeThemeStyle(val title: String, val subtitle: String) {
    OBSIDIAN_PRO("Obsidian Minimal", "Gelap bersih kontras tinggi bergaya studio modern"),
    LIQUID_GLASS("Liquid Glass", "Kaca transparan bercahaya & refleksi halus"),
    AURORA_LIGHT("Aurora Frosted", "Kaca terang minimalis bernuansa mutiara"),
    CYBER_AMETHYST("Cyber Glass", "Kaca neon ungu-sian futuristik")
}

data class PersistedAiCreditStats(
    val planMode: AiQuotaPlanMode = AiQuotaPlanMode.UNLIMITED,
    val dailyCreditLimit: Double = 200.0,
    val todayDateKey: String = AiCreditMath.currentDateKey(),
    val todayTokens: Long = 0L,
    val todayRequests: Int = 0,
    val allTimeTokens: Long = 0L,
    val allTimeRequests: Int = 0
)

class ForgePreferences(private val context: Context) {

    private val KEY_DARK_THEME = booleanPreferencesKey("dark_theme")
    private val KEY_THEME_STYLE = stringPreferencesKey("theme_style")
    private val KEY_DEFAULT_PKG_PREFIX = stringPreferencesKey("default_pkg_prefix")
    private val KEY_STORE_LAST_SYNC = longPreferencesKey("store_last_sync_millis")

    private val KEY_AI_QUOTA_MODE = stringPreferencesKey("ai_quota_mode")
    private val KEY_AI_DAILY_LIMIT = doublePreferencesKey("ai_daily_credit_limit")
    private val KEY_AI_TODAY_DATE = stringPreferencesKey("ai_today_date")
    private val KEY_AI_TODAY_TOKENS = longPreferencesKey("ai_today_tokens")
    private val KEY_AI_TODAY_REQUESTS = intPreferencesKey("ai_today_requests")
    private val KEY_AI_ALLTIME_TOKENS = longPreferencesKey("ai_alltime_tokens")
    private val KEY_AI_ALLTIME_REQUESTS = intPreferencesKey("ai_alltime_requests")

    val themeStyle: Flow<ForgeThemeStyle> = context.dataStore.data.map { prefs ->
        val saved = prefs[KEY_THEME_STYLE]
        if (saved != null) {
            runCatching { ForgeThemeStyle.valueOf(saved) }.getOrDefault(ForgeThemeStyle.OBSIDIAN_PRO)
        } else {
            if (prefs[KEY_DARK_THEME] == false) ForgeThemeStyle.AURORA_LIGHT else ForgeThemeStyle.OBSIDIAN_PRO
        }
    }

    val isDarkTheme: Flow<Boolean> = themeStyle.map { it != ForgeThemeStyle.AURORA_LIGHT }

    val defaultPackagePrefix: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_DEFAULT_PKG_PREFIX] ?: "com.forge"
    }

    val storeLastSyncMillis: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[KEY_STORE_LAST_SYNC] ?: 0L
    }

    val aiCreditStats: Flow<PersistedAiCreditStats> = context.dataStore.data.map { prefs ->
        val currentDay = AiCreditMath.currentDateKey()
        val storedDay = prefs[KEY_AI_TODAY_DATE] ?: currentDay
        val isSameDay = storedDay == currentDay
        val mode = prefs[KEY_AI_QUOTA_MODE]?.let {
            runCatching { AiQuotaPlanMode.valueOf(it) }.getOrNull()
        } ?: AiQuotaPlanMode.UNLIMITED
        val limit = (prefs[KEY_AI_DAILY_LIMIT] ?: 200.0).coerceAtLeast(1.0)
        PersistedAiCreditStats(
            planMode = mode,
            dailyCreditLimit = limit,
            todayDateKey = currentDay,
            todayTokens = if (isSameDay) (prefs[KEY_AI_TODAY_TOKENS] ?: 0L) else 0L,
            todayRequests = if (isSameDay) (prefs[KEY_AI_TODAY_REQUESTS] ?: 0) else 0,
            allTimeTokens = prefs[KEY_AI_ALLTIME_TOKENS] ?: 0L,
            allTimeRequests = prefs[KEY_AI_ALLTIME_REQUESTS] ?: 0
        )
    }

    suspend fun getStoreLastSyncMillisOnce(): Long {
        return context.dataStore.data.first()[KEY_STORE_LAST_SYNC] ?: 0L
    }

    suspend fun setStoreLastSyncMillis(millis: Long) {
        context.dataStore.edit { it[KEY_STORE_LAST_SYNC] = millis }
    }

    suspend fun setThemeStyle(style: ForgeThemeStyle) {
        context.dataStore.edit {
            it[KEY_THEME_STYLE] = style.name
            it[KEY_DARK_THEME] = (style != ForgeThemeStyle.AURORA_LIGHT)
        }
    }

    suspend fun setDefaultPackagePrefix(prefix: String) {
        context.dataStore.edit { it[KEY_DEFAULT_PKG_PREFIX] = prefix }
    }

    suspend fun setAiQuotaPlan(mode: AiQuotaPlanMode, dailyCreditLimit: Double) {
        context.dataStore.edit {
            it[KEY_AI_QUOTA_MODE] = mode.name
            it[KEY_AI_DAILY_LIMIT] = dailyCreditLimit.coerceAtLeast(1.0)
        }
    }

    suspend fun recordAiTokensIncrement(deltaTokens: Long, isNewRequestStart: Boolean) {
        if (deltaTokens <= 0L && !isNewRequestStart) return
        val currentDay = AiCreditMath.currentDateKey()
        context.dataStore.edit { prefs ->
            val storedDay = prefs[KEY_AI_TODAY_DATE]
            val baseTodayTokens = if (storedDay == currentDay) (prefs[KEY_AI_TODAY_TOKENS] ?: 0L) else 0L
            val baseTodayRequests = if (storedDay == currentDay) (prefs[KEY_AI_TODAY_REQUESTS] ?: 0) else 0
            val addReq = if (isNewRequestStart) 1 else 0
            val addTok = deltaTokens.coerceAtLeast(0L)

            prefs[KEY_AI_TODAY_DATE] = currentDay
            prefs[KEY_AI_TODAY_TOKENS] = baseTodayTokens + addTok
            prefs[KEY_AI_TODAY_REQUESTS] = baseTodayRequests + addReq
            prefs[KEY_AI_ALLTIME_TOKENS] = (prefs[KEY_AI_ALLTIME_TOKENS] ?: 0L) + addTok
            prefs[KEY_AI_ALLTIME_REQUESTS] = (prefs[KEY_AI_ALLTIME_REQUESTS] ?: 0) + addReq
        }
    }

    suspend fun resetTodayAiCredits() {
        val currentDay = AiCreditMath.currentDateKey()
        context.dataStore.edit { prefs ->
            prefs[KEY_AI_TODAY_DATE] = currentDay
            prefs[KEY_AI_TODAY_TOKENS] = 0L
            prefs[KEY_AI_TODAY_REQUESTS] = 0
        }
    }
}
