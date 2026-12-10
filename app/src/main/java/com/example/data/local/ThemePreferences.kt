package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppearanceStyle
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "alun_prefs")

class ThemePreferences(private val context: Context) {
  private val keyStyle = stringPreferencesKey("appearance_style")
  private val keyThemeMode = stringPreferencesKey("theme_mode")
  private val keyGlassBlurDp = floatPreferencesKey("glass_blur_dp")
  private val keyGlassBlurPercent = floatPreferencesKey("glass_blur_percent")
  private val keyIsGuestMode = booleanPreferencesKey("is_guest_mode")
  private val keyYtMusicConnected = booleanPreferencesKey("yt_music_connected")
  private val keyFavoritesCleanV1 = booleanPreferencesKey("favorites_clean_v1")
  private val keySpotifyCleanV2 = booleanPreferencesKey("spotify_clean_v2")
  private val keySpotifyAudioRefreshV3 = booleanPreferencesKey("spotify_audio_refresh_v3")
  private val keyAudiusCatalogV4 = booleanPreferencesKey("audius_catalog_v4")
  private val keyIndonesiaCatalog10kV1 = booleanPreferencesKey("indonesia_catalog_10k_v1")
  private val keyFavoriteOwner = stringPreferencesKey("favorite_owner_key")
  private val keyAppLanguage = stringPreferencesKey("app_language")
  private val keyGradientBackgroundEnabled = booleanPreferencesKey("gradient_background_enabled")

  val appearanceStyle: Flow<AppearanceStyle> =
    context.dataStore.data.map { prefs ->
      val raw = prefs[keyStyle]
      AppearanceStyle.entries.find { it.name == raw } ?: AppearanceStyle.LIQUID_GLASS
    }

  val themeMode: Flow<ThemeMode> =
    context.dataStore.data.map { prefs ->
      val raw = prefs[keyThemeMode]
      ThemeMode.entries.find { it.name == raw } ?: ThemeMode.DARK
    }

  val appLanguage: Flow<AppLanguage> =
    context.dataStore.data.map { prefs ->
      val raw = prefs[keyAppLanguage]
      AppLanguage.entries.find { it.name == raw } ?: AppLanguage.INDONESIAN
    }

  val glassBlurPercent: Flow<Float> =
    context.dataStore.data.map { prefs ->
      val pct = prefs[keyGlassBlurPercent]
      if (pct != null) {
        pct.coerceIn(0f, 100f)
      } else {
        val legacyDp = prefs[keyGlassBlurDp]
        if (legacyDp != null) ((legacyDp - 10f) / 34f * 100f).coerceIn(0f, 100f)
        else 65f
      }
    }

  val isGuestMode: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[keyIsGuestMode] ?: false }

  val gradientBackgroundEnabled: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[keyGradientBackgroundEnabled] ?: true }

  val ytMusicConnected: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[keyYtMusicConnected] ?: false }

  val favoritesCleanV1: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[keyFavoritesCleanV1] ?: false }

  val spotifyCleanV2: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[keySpotifyCleanV2] ?: false }

  val spotifyAudioRefreshV3: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[keySpotifyAudioRefreshV3] ?: false }

  val audiusCatalogV4: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[keyAudiusCatalogV4] ?: false }

  val indonesiaCatalog10kV1: Flow<Boolean> =
    context.dataStore.data.map { prefs -> prefs[keyIndonesiaCatalog10kV1] ?: false }

  val favoriteOwner: Flow<String?> =
    context.dataStore.data.map { prefs -> prefs[keyFavoriteOwner] }

  suspend fun setAppearanceStyle(style: AppearanceStyle) {
    context.dataStore.edit { it[keyStyle] = style.name }
  }

  suspend fun setThemeMode(mode: ThemeMode) {
    context.dataStore.edit { it[keyThemeMode] = mode.name }
  }

  suspend fun setAppLanguage(language: AppLanguage) {
    context.dataStore.edit { it[keyAppLanguage] = language.name }
  }

  suspend fun setGlassBlurPercent(percent: Float) {
    context.dataStore.edit { it[keyGlassBlurPercent] = percent.coerceIn(0f, 100f) }
  }

  suspend fun setGradientBackgroundEnabled(enabled: Boolean) {
    context.dataStore.edit { it[keyGradientBackgroundEnabled] = enabled }
  }

  suspend fun setGuestMode(isGuest: Boolean) {
    context.dataStore.edit { it[keyIsGuestMode] = isGuest }
  }

  suspend fun setYtMusicConnected(connected: Boolean) {
    context.dataStore.edit { it[keyYtMusicConnected] = connected }
  }

  suspend fun markFavoritesCleanV1() {
    context.dataStore.edit { it[keyFavoritesCleanV1] = true }
  }

  suspend fun markSpotifyCleanV2() {
    context.dataStore.edit { it[keySpotifyCleanV2] = true }
  }

  suspend fun markSpotifyAudioRefreshV3() {
    context.dataStore.edit { it[keySpotifyAudioRefreshV3] = true }
  }

  suspend fun markAudiusCatalogV4() {
    context.dataStore.edit { it[keyAudiusCatalogV4] = true }
  }

  suspend fun markIndonesiaCatalog10kV1() {
    context.dataStore.edit { it[keyIndonesiaCatalog10kV1] = true }
  }

  suspend fun setFavoriteOwner(ownerKey: String?) {
    context.dataStore.edit { prefs ->
      if (ownerKey == null) prefs.remove(keyFavoriteOwner)
      else prefs[keyFavoriteOwner] = ownerKey
    }
  }
}
