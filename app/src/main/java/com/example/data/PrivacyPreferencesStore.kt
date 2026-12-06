package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.privacyDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "prime_family_privacy")

class PrivacyPreferencesStore(private val context: Context) {
  private object Keys {
    val FACE_LOCK = booleanPreferencesKey("face_lock_enabled")
    val FINGERPRINT_LOCK = booleanPreferencesKey("fingerprint_lock_enabled")
    val HIDE_CHATS_VAULT = booleanPreferencesKey("hide_chats_vault_enabled")
    val SELF_DESTRUCT_TIMER = booleanPreferencesKey("self_destruct_timer_enabled")
    val GHOST_MODE = booleanPreferencesKey("ghost_mode_enabled")
    val SCREENSHOT_BLOCK = booleanPreferencesKey("screenshot_block_enabled")
    val APP_LOCK = booleanPreferencesKey("app_lock_enabled")
    val PRAYER_ALERTS = booleanPreferencesKey("prayer_alerts_enabled")
    val ACTIVE_CHAT_THEME = stringPreferencesKey("active_chat_theme")
  }

  val preferencesFlow: Flow<PrivacyPreferences> =
    context.privacyDataStore.data.map { prefs ->
      PrivacyPreferences(
        faceLockEnabled = prefs[Keys.FACE_LOCK] ?: false,
        fingerprintLockEnabled = prefs[Keys.FINGERPRINT_LOCK] ?: false,
        hideChatsVaultEnabled = prefs[Keys.HIDE_CHATS_VAULT] ?: true,
        selfDestructTimerEnabled = prefs[Keys.SELF_DESTRUCT_TIMER] ?: true,
        ghostModeEnabled = prefs[Keys.GHOST_MODE] ?: false,
        screenshotBlockEnabled = prefs[Keys.SCREENSHOT_BLOCK] ?: false,
        appLockEnabled = prefs[Keys.APP_LOCK] ?: false,
        prayerAlertsEnabled = prefs[Keys.PRAYER_ALERTS] ?: true,
        activeChatTheme = prefs[Keys.ACTIVE_CHAT_THEME] ?: "OBSIDIAN_GOLD",
      )
    }

  suspend fun updateFaceLock(enabled: Boolean) {
    context.privacyDataStore.edit { it[Keys.FACE_LOCK] = enabled }
  }

  suspend fun updateFingerprintLock(enabled: Boolean) {
    context.privacyDataStore.edit { it[Keys.FINGERPRINT_LOCK] = enabled }
  }

  suspend fun updateHideChatsVault(enabled: Boolean) {
    context.privacyDataStore.edit { it[Keys.HIDE_CHATS_VAULT] = enabled }
  }

  suspend fun updateSelfDestructTimer(enabled: Boolean) {
    context.privacyDataStore.edit { it[Keys.SELF_DESTRUCT_TIMER] = enabled }
  }

  suspend fun updateGhostMode(enabled: Boolean) {
    context.privacyDataStore.edit { it[Keys.GHOST_MODE] = enabled }
  }

  suspend fun updateScreenshotBlock(enabled: Boolean) {
    context.privacyDataStore.edit { it[Keys.SCREENSHOT_BLOCK] = enabled }
  }

  suspend fun updateAppLock(enabled: Boolean) {
    context.privacyDataStore.edit { it[Keys.APP_LOCK] = enabled }
  }

  suspend fun updatePrayerAlerts(enabled: Boolean) {
    context.privacyDataStore.edit { it[Keys.PRAYER_ALERTS] = enabled }
  }

  suspend fun updateChatTheme(themeId: String) {
    context.privacyDataStore.edit { it[Keys.ACTIVE_CHAT_THEME] = themeId }
  }
}
