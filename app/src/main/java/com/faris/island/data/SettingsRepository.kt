package com.faris.island.data

import com.faris.island.core.CutoutProfile.Companion.PORTRAIT_HEIGHT_DEFAULT_DP
import com.faris.island.core.CutoutProfile.Companion.PORTRAIT_WIDTH_DEFAULT_DP

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.faris.island.core.CutoutProfile
import com.faris.island.core.BounceStyle
import com.faris.island.core.Elasticity
import com.faris.island.core.ExpandStyle
import com.faris.island.core.MotionEngine
import com.faris.island.core.NewArtworkStyle
import com.faris.island.core.GlassConfig
import com.faris.island.core.TapAction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "island_settings")

class SettingsRepository(
    private val context: Context,
    // Injectable only so a unit test can park the init coroutine and let update() win the race
    // deterministically. Production always uses the default.
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {

    companion object {
        private const val PERSIST_DEBOUNCE_MS = 400L
        private const val FAST_FLAGS_FILE = "island_fast_flags"
        private const val KEY_LOW_END_FAST = "low_end_mode"

        /**
         * Synchronous mirror of [IslandSettings.lowEndMode], read by [com.faris.island.core.DeviceProfile.init]
         * before the first Composable can run. DataStore's `.data.first()` is a suspend/IO read and is too slow
         * to resolve before the overlay's first frame; this tiny single-boolean SharedPreferences file is the
         * same pattern already used for LikedTracks and never introduces blocking disk I/O beyond what the
         * platform already does on first Context-scoped SharedPreferences access.
         *
         * Returns null when no entry has ever been written (fresh install, or an upgrade from a
         * build predating this flag) — NOT false. Callers must not treat a missing entry as a
         * confirmed Normal preference; [com.faris.island.core.DeviceProfile.init] resolves that
         * ambiguity to UNRESOLVED (the safe, Low-End-equivalent state), not to Normal.
         */
        fun readLowEndFastFlag(context: Context): Boolean? {
            val prefs = context.applicationContext.getSharedPreferences(FAST_FLAGS_FILE, Context.MODE_PRIVATE)
            if (!prefs.contains(KEY_LOW_END_FAST)) return null
            return prefs.getBoolean(KEY_LOW_END_FAST, false)
        }

        /** [sync] = commit() instead of apply(): only for callers about to kill the process. */
        private fun writeLowEndFastFlag(context: Context, enabled: Boolean, sync: Boolean = false) {
            val edit = context.applicationContext
                .getSharedPreferences(FAST_FLAGS_FILE, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_LOW_END_FAST, enabled)
            if (sync) edit.commit() else edit.apply()
        }
    }

    /**
     * In-memory source of truth. UI and the accessibility service read from here, so slider
     * changes apply instantly. Disk writes are coalesced: only the latest snapshot is persisted
     * once no further change arrives for [PERSIST_DEBOUNCE_MS].
     */
    private val live = MutableStateFlow<IslandSettings?>(null)
    private val mutex = Mutex()
    private var persistJob: Job? = null

    init {
        scope.launch {
            mutex.withLock {
                // update() may have won the mutex first and already performed (and resolved) the first
                // authoritative read. live.value is only ever null before that read, and only
                // changes under this mutex, so exactly one of init / update() / resetAll() resolves.
                if (live.value == null) {
                    val loaded = readAuthoritative()
                    live.value = loaded
                    com.faris.island.core.Lang.english = loaded.appEnglish
                    resolveLowEnd(loaded.lowEndMode)
                }
            }
        }
    }

    /** First authoritative read: defaults migration, then DataStore. Caller must hold [mutex]. */
    private suspend fun readAuthoritative(): IslandSettings {
        migrateDefaults()
        return read(context.dataStore.data.first()).also { com.faris.island.core.Lang.english = it.appEnglish }
    }

    /**
     * Resolves DeviceProfile out of UNRESOLVED (or applies a real transition) and keeps the
     * synchronous fast flag in step. Caller must hold [mutex].
     *
     * Resolution happens the moment the authoritative value is known, rather than waiting for
     * IslandRoot to compose (which only happens once an overlay is shown — a notification could
     * otherwise sit on the UNRESOLVED/safe renderer indefinitely). setLowEnd is a no-op when
     * DeviceProfile.init() already resolved the same value from a valid fast flag. The flag write
     * backfills an upgrade from a build that predates it (or a cleared file), and is made
     * synchronously (apply(), off the debounced DataStore write) so the next DeviceProfile.init()
     * can resolve before the first frame.
     */
    private fun resolveLowEnd(enabled: Boolean) {
        com.faris.island.core.DeviceProfile.setLowEnd(enabled)
        writeLowEndFastFlag(context, enabled)
    }

    /**
     * One-time defaults migrations. Runs as part of the first authoritative read (see [readAuthoritative])
     * so that whichever of init / [update] performs that read sees the migrated values.
     */
    private suspend fun migrateDefaults() {
        context.dataStore.edit { prefs ->
            // Remove retired visual features once; they have no renderer or settings control anymore.
            prefs.remove(floatPreferencesKey("glass_refraction"))
            prefs.remove(floatPreferencesKey("glass_frost"))
            prefs.remove(booleanPreferencesKey("clear_glass_migration_v1"))
            prefs.remove(booleanPreferencesKey("glass_look_v2"))
            prefs.remove(booleanPreferencesKey("lyric_shine_enabled"))
            prefs.remove(floatPreferencesKey("lyric_shine_speed"))
            prefs.remove(floatPreferencesKey("lyric_shine_intensity"))
            prefs.remove(booleanPreferencesKey("game_capsule_default_migrated"))
            prefs.remove(booleanPreferencesKey("game_capsule_height_v30_migrated"))

            // Migrate the old seconds-based banner value into the live milliseconds setting once.
            if (prefs[Keys.WHATSAPP_BANNER_MS] == null) {
                val oldSeconds = prefs[intPreferencesKey("whatsapp_banner_duration")]
                prefs[Keys.WHATSAPP_BANNER_MS] = oldSeconds?.times(1000) ?: 8000
            }
            prefs.remove(intPreferencesKey("whatsapp_banner_duration"))

            // The former SMOOTH option duplicated SPRING's implementation. Normalize saved values
            // once so retired enum values do not remain in the settings store.
            if (prefs[Keys.EXPAND_STYLE] == "SMOOTH") {
                prefs[Keys.EXPAND_STYLE] = "SPRING"
            }

            // Keep one-time migrations only for settings that are still active.
            if (prefs[Keys.GLASS_LOOK_V3] != true) {
                prefs[Keys.EDGE_LENS_STRENGTH] = 0.7f
                prefs[Keys.GLASS_LOOK_V3] = true
            }
            if (prefs[Keys.DEFAULTS_V4] != true) {
                prefs[Keys.GLASS_SURFACE_OPACITY] = 0f
                prefs[Keys.GLASS_SWEEP_DURATION] = 800
                prefs[Keys.LYRIC_FONT_SIZE] = 15
                prefs[Keys.EXPANDED_CORNER_RADIUS] = 35
                prefs[Keys.DEFAULTS_V4] = true
            }
        }
    }

    private object Keys {
        val ENABLED = booleanPreferencesKey("enabled")
        val OFFSET_X = intPreferencesKey("offset_x")
        val OFFSET_Y = intPreferencesKey("offset_y")
        val GLASS_TRANSPARENCY = floatPreferencesKey("glass_transparency")
        val GLASS_AMBIENT = floatPreferencesKey("glass_ambient")
        val GLASS_WHITE = floatPreferencesKey("glass_white")
        val GLASS_LOOK_V3 = booleanPreferencesKey("glass_look_v3")
        val DEFAULTS_V4 = booleanPreferencesKey("defaults_v4")
        val ANIMATION_SPEED = floatPreferencesKey("animation_speed")
        val LANDSCAPE_ANIMATION_SPEED = floatPreferencesKey("landscape_animation_speed")
        val SHOW_LYRICS = booleanPreferencesKey("show_lyrics")
        val TAP_ACTION = stringPreferencesKey("tap_action")
        val DOUBLE_TAP_ACTION = stringPreferencesKey("double_tap_action")
        val LONG_PRESS_ACTION = stringPreferencesKey("long_press_action")
        val SWIPE_TRACKS = booleanPreferencesKey("swipe_tracks")
        val SWIPE_EXPAND = booleanPreferencesKey("swipe_expand")
        val EXPAND_STYLE = stringPreferencesKey("expand_style")
        val MOTION_ENGINE = stringPreferencesKey("motion_engine")
        val ELASTICITY = stringPreferencesKey("elasticity")
        val BOUNCE_STYLE = stringPreferencesKey("bounce_style")
        val SIDE_SQUASH = floatPreferencesKey("side_squash")
        val SHARP_NOTCH = booleanPreferencesKey("sharp_notch")
        val IPHONE_NOTCH_ENABLED = booleanPreferencesKey("iphone_notch_enabled")
        val IPHONE_NOTCH_WIDTH = intPreferencesKey("iphone_notch_width")
        val IPHONE_NOTCH_HEIGHT = intPreferencesKey("iphone_notch_height")
        val CUTOUT_PROFILE = stringPreferencesKey("cutout_profile")
        val HIDE_NOTCH_WHEN_IDLE = booleanPreferencesKey("hide_notch_when_idle")
        val IDLE_EYES = booleanPreferencesKey("idle_eyes")
        val MUSIC_ONLY = booleanPreferencesKey("music_only")
        val MUSIC_WAVE = booleanPreferencesKey("music_wave")
        val PROGRESS_WAVE = booleanPreferencesKey("progress_wave")
        val CAT_COMPANION = booleanPreferencesKey("cat_companion")
        val PIXEL_COMPANION = booleanPreferencesKey("pixel_companion")
        val CODE_LYRIC_STYLE = booleanPreferencesKey("code_lyric_style")
        val EXPANDED_OFFSET_Y = intPreferencesKey("expanded_offset_y")
        val EXPANDED_WIDTH = intPreferencesKey("expanded_width")
        val EXPANDED_MIN_HEIGHT = intPreferencesKey("expanded_min_height")
        val SHOW_ALBUM_BG = booleanPreferencesKey("show_album_bg")
        val COMPACT_BANNER = booleanPreferencesKey("compact_banner")
        val COMPACT_BANNER_WIDTH = intPreferencesKey("compact_banner_width")
        val COMPACT_BANNER_HEIGHT = intPreferencesKey("compact_banner_height")
        val STANDARD_BANNER_WIDTH = intPreferencesKey("standard_banner_width")
        val GAME_CAPSULE_WIDTH = intPreferencesKey("game_capsule_width")
        val GAME_CAPSULE_HEIGHT = intPreferencesKey("game_capsule_height")
        val GAME_UI_SCALE_PCT = intPreferencesKey("game_ui_scale_pct")
        val GAME_CAPSULE_HEIGHT_V28_MIGRATED = booleanPreferencesKey("game_capsule_height_v28_migrated")
        val GAME_CAPSULE_WIDTH_V330_MIGRATED = booleanPreferencesKey("game_capsule_width_v330_migrated")
        val GAME_EXPANDED_STYLE = stringPreferencesKey("game_expanded_style")
        val STANDARD_BANNER_HEIGHT = intPreferencesKey("standard_banner_height")
        /** Duration in milliseconds. */
        val WHATSAPP_BANNER_MS = intPreferencesKey("whatsapp_banner_ms")
        val BANNER_FONT_SIZE = intPreferencesKey("banner_font_size")
        val BANNER_FONT_WEIGHT = intPreferencesKey("banner_font_weight")
        val LYRIC_FONT_SIZE = intPreferencesKey("lyric_font_size")
        val LYRIC_FONT_WEIGHT = intPreferencesKey("lyric_font_weight")
        val GLASS_SWEEP_ENABLED = booleanPreferencesKey("glass_sweep_enabled")
        val NEW_MUSIC_STYLE = booleanPreferencesKey("new_music_style")
        val NEW_STYLE_DEPTH = intPreferencesKey("new_style_depth")
        val NEW_PLAYER_WAVES = booleanPreferencesKey("new_player_waves")
        val NEW_PLAYER_GRADIENT = booleanPreferencesKey("new_player_gradient")
        val NEW_ARTWORK_RECORD = booleanPreferencesKey("new_artwork_record")
        val NEW_ARTWORK_STYLE = stringPreferencesKey("new_artwork_style")
        val NEW_CARD_TINT = longPreferencesKey("new_card_tint")
        val NEW_CARD_OUTLINE_DP = intPreferencesKey("new_card_outline_dp")
        val NEW_CARD_OUTLINE_OPACITY = intPreferencesKey("new_card_outline_opacity")
        val NEW_STYLE_BLUR = intPreferencesKey("new_style_blur")
        val NEW_STYLE_TINT = intPreferencesKey("new_style_tint")
        val GLASS_SWEEP_OPACITY = floatPreferencesKey("glass_sweep_opacity")
        val GLASS_SWEEP_DURATION = intPreferencesKey("glass_sweep_duration_ms")
        val BACKGROUND_OPACITY = floatPreferencesKey("background_opacity_v2")
        val EDGE_LENS_STRENGTH = floatPreferencesKey("edge_lens_strength")
        val LOW_END_MODE = booleanPreferencesKey("low_end_mode")
        val APP_ENGLISH = booleanPreferencesKey("app_english")
        val GLASS_SURFACE_OPACITY = floatPreferencesKey("glass_surface_opacity")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val WHATSAPP_INDICATOR_LEFT = booleanPreferencesKey("whatsapp_indicator_left")
        val HIDE_STATUS_ICONS = booleanPreferencesKey("hide_status_icons")
        val DIAGNOSTICS_ENABLED = booleanPreferencesKey("diagnostics_enabled")
        val LIQUID_EXPAND = booleanPreferencesKey("liquid_expand")
        val EXPANDED_CORNER_RADIUS = intPreferencesKey("expanded_corner_radius")
        val ISLAND_THEME = stringPreferencesKey("island_theme")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val AI_PROVIDER = stringPreferencesKey("ai_provider")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_BRAVE_SEARCH_KEY = stringPreferencesKey("ai_brave_search_key")
        val AI_BRAVE_SEARCH_KEY_ENC = stringPreferencesKey("ai_brave_search_key_enc")
        val AI_API_KEY = stringPreferencesKey("ai_api_key")
        val AI_EXTRA_KEYS = stringPreferencesKey("ai_extra_keys")
        val AI_API_KEY_ENC = stringPreferencesKey("ai_api_key_enc")
        val AI_EXTRA_KEYS_ENC = stringPreferencesKey("ai_extra_keys_enc")
        val AI_FALLBACK_APIS_ENC = stringPreferencesKey("ai_fallback_apis_enc")
        val AI_FALLBACK_APIS = stringPreferencesKey("ai_fallback_apis")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val AI_TEMPERATURE = floatPreferencesKey("ai_temperature")
        val AI_MAX_TOKENS = intPreferencesKey("ai_max_tokens")
        val AI_PANEL_MIN_HEIGHT = intPreferencesKey("ai_panel_min_height")
        val AI_SYSTEM_PROMPT = stringPreferencesKey("ai_system_prompt")
        val AI_BASE_PROMPT = stringPreferencesKey("ai_base_prompt")
        val AI_SCREEN_ANALYSIS = booleanPreferencesKey("ai_screen_analysis")
        val AI_STREAMING = booleanPreferencesKey("ai_streaming")
        val AI_MEMORY_ENABLED = booleanPreferencesKey("ai_memory_enabled")
    }

    private fun read(prefs: Preferences): IslandSettings = IslandSettings(
        enabled = prefs[Keys.ENABLED] ?: true,
        offsetX = prefs[Keys.OFFSET_X] ?: 0,
        offsetY = prefs[Keys.OFFSET_Y] ?: 0,
        glassConfig = GlassConfig(
            transparency = prefs[Keys.GLASS_TRANSPARENCY] ?: 0.62f,
            ambientReflection = prefs[Keys.GLASS_AMBIENT] ?: 0.72f,
            whiteOpacity = prefs[Keys.GLASS_WHITE] ?: 0.14f,
        ),
        animationSpeed = prefs[Keys.ANIMATION_SPEED] ?: 1f,
        landscapeAnimationSpeed = prefs[Keys.LANDSCAPE_ANIMATION_SPEED] ?: 1f,
        showLyrics = prefs[Keys.SHOW_LYRICS] ?: true,
        tapAction = runCatching { TapAction.valueOf(prefs[Keys.TAP_ACTION] ?: "EXPAND") }.getOrDefault(TapAction.EXPAND),
        doubleTapAction = runCatching { TapAction.valueOf(prefs[Keys.DOUBLE_TAP_ACTION] ?: "PLAY_PAUSE") }.getOrDefault(TapAction.PLAY_PAUSE),
        longPressAction = runCatching { TapAction.valueOf(prefs[Keys.LONG_PRESS_ACTION] ?: "OPEN_APP") }.getOrDefault(TapAction.OPEN_APP),
        swipeTracks = prefs[Keys.SWIPE_TRACKS] ?: true,
        swipeExpand = prefs[Keys.SWIPE_EXPAND] ?: true,
        expandStyle = runCatching { ExpandStyle.valueOf(prefs[Keys.EXPAND_STYLE] ?: "SPRING") }.getOrDefault(ExpandStyle.SPRING),
        motionEngine = runCatching { MotionEngine.valueOf(prefs[Keys.MOTION_ENGINE] ?: "BUILTIN") }.getOrDefault(MotionEngine.BUILTIN),
        elasticity = runCatching { Elasticity.valueOf(prefs[Keys.ELASTICITY] ?: "HIGH") }.getOrDefault(Elasticity.HIGH),
        bounceStyle = runCatching { BounceStyle.valueOf(prefs[Keys.BOUNCE_STYLE] ?: "CLASSIC") }.getOrDefault(BounceStyle.CLASSIC),
        sideSquash = (prefs[Keys.SIDE_SQUASH] ?: 0.70f).coerceIn(0f, 1f),
        sharpNotch = prefs[Keys.SHARP_NOTCH] ?: true,
        iphoneNotchEnabled = prefs[Keys.IPHONE_NOTCH_ENABLED] ?: true,
        iphoneNotchWidth = prefs[Keys.IPHONE_NOTCH_WIDTH] ?: PORTRAIT_WIDTH_DEFAULT_DP,
        iphoneNotchHeight = prefs[Keys.IPHONE_NOTCH_HEIGHT] ?: PORTRAIT_HEIGHT_DEFAULT_DP,
        cutoutProfile = CutoutProfile.fromName(prefs[Keys.CUTOUT_PROFILE] ?: "IPHONE"),
        hideNotchWhenIdle = prefs[Keys.HIDE_NOTCH_WHEN_IDLE] ?: true,
        idleEyes = prefs[Keys.IDLE_EYES] ?: false,
        musicOnly = prefs[Keys.MUSIC_ONLY] ?: true,
        musicWave = prefs[Keys.MUSIC_WAVE] ?: true,
        progressWave = prefs[Keys.PROGRESS_WAVE] ?: true,
        catCompanion = prefs[Keys.CAT_COMPANION] ?: false,
        pixelCompanion = prefs[Keys.PIXEL_COMPANION] ?: false,
        codeLyricStyle = prefs[Keys.CODE_LYRIC_STYLE] ?: false,
        expandedOffsetY = prefs[Keys.EXPANDED_OFFSET_Y] ?: 0,
        expandedWidth = prefs[Keys.EXPANDED_WIDTH] ?: 360,
        expandedMinHeight = prefs[Keys.EXPANDED_MIN_HEIGHT] ?: 0,
        showAlbumBackground = prefs[Keys.SHOW_ALBUM_BG] ?: true,
        compactBanner = prefs[Keys.COMPACT_BANNER] ?: false,
        compactBannerWidth = prefs[Keys.COMPACT_BANNER_WIDTH] ?: 376,
        compactBannerHeight = prefs[Keys.COMPACT_BANNER_HEIGHT] ?: 60,
        standardBannerWidth = prefs[Keys.STANDARD_BANNER_WIDTH] ?: 376,
        // Bawaan 330 dp. Migrasi sekali: nilai bawaan lama (190/380) yang belum pernah diubah
        // pengguna menjadi 330; nilai pilihan pengguna lain dipertahankan.
        gameCapsuleWidth = (prefs[Keys.GAME_CAPSULE_WIDTH] ?: GAME_CAPSULE_WIDTH_DEFAULT_DP).let { w ->
            if (prefs[Keys.GAME_CAPSULE_WIDTH_V330_MIGRATED] != true && (w == 190 || w == 380)) GAME_CAPSULE_WIDTH_DEFAULT_DP else w
        },
        gameUiScalePct = (prefs[Keys.GAME_UI_SCALE_PCT] ?: 90).coerceIn(80, 130),
        gameExpandedStyle = prefs[Keys.GAME_EXPANDED_STYLE] ?: "NOTCH",
        gameCapsuleHeight = if (prefs[Keys.GAME_CAPSULE_HEIGHT_V28_MIGRATED] == true) {
            (prefs[Keys.GAME_CAPSULE_HEIGHT] ?: GAME_CAPSULE_HEIGHT_DEFAULT_DP)
        } else {
            // Migrasi sekali ke bawaan 28 dp: nilai bawaan lama (null, 52, 30, 25) ikut berpindah.
            val old = prefs[Keys.GAME_CAPSULE_HEIGHT]
            if (old == null || old == 52 || old == 30 || old == 25) GAME_CAPSULE_HEIGHT_DEFAULT_DP else old
        }.coerceIn(GAME_CAPSULE_HEIGHT_MIN_DP, GAME_CAPSULE_HEIGHT_MAX_DP),
        standardBannerHeight = prefs[Keys.STANDARD_BANNER_HEIGHT] ?: 88,
        // Migrasi: nilai lama dalam detik (bawaan 8) diubah ke milidetik.
        whatsAppBannerMs = prefs[Keys.WHATSAPP_BANNER_MS] ?: 8000,
        bannerFontSize = (prefs[Keys.BANNER_FONT_SIZE] ?: 17).coerceIn(10, 20),
        bannerFontWeight = prefs[Keys.BANNER_FONT_WEIGHT] ?: 600,
        lyricFontSize = prefs[Keys.LYRIC_FONT_SIZE] ?: 15,
        lyricFontWeight = prefs[Keys.LYRIC_FONT_WEIGHT] ?: 500,
        glassSweepEnabled = prefs[Keys.GLASS_SWEEP_ENABLED] ?: false,
        newMusicStyle = prefs[Keys.NEW_MUSIC_STYLE] ?: false,
        newStyleDepth = (prefs[Keys.NEW_STYLE_DEPTH] ?: 60).coerceIn(0, 100),
        newPlayerWaves = prefs[Keys.NEW_PLAYER_WAVES] ?: false,
        newPlayerGradient = prefs[Keys.NEW_PLAYER_GRADIENT] ?: false,
        newArtworkStyle = NewArtworkStyle.fromSaved(prefs[Keys.NEW_ARTWORK_STYLE], prefs[Keys.NEW_ARTWORK_RECORD] ?: false),
        newCardTint = prefs[Keys.NEW_CARD_TINT] ?: 0xFFFFFFFFL,
        newCardOutlineDp = (prefs[Keys.NEW_CARD_OUTLINE_DP] ?: 0).coerceIn(0, 4),
        newCardOutlineOpacity = (prefs[Keys.NEW_CARD_OUTLINE_OPACITY] ?: 60).coerceIn(0, 100),
        newStyleBlurStrength = (prefs[Keys.NEW_STYLE_BLUR] ?: 50).coerceIn(0, 100),
        newStyleTintOpacity = (prefs[Keys.NEW_STYLE_TINT] ?: 60).coerceIn(20, 100),
        hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
        glassSweepOpacity = prefs[Keys.GLASS_SWEEP_OPACITY] ?: 0.70f,
        glassSweepDurationMs = prefs[Keys.GLASS_SWEEP_DURATION] ?: 800,
        backgroundOpacity = (prefs[Keys.BACKGROUND_OPACITY] ?: 0.60f).coerceIn(0f, 1f),
        edgeLensStrength = (prefs[Keys.EDGE_LENS_STRENGTH] ?: 0.7f).coerceIn(0f, 1f),
        lowEndMode = prefs[Keys.LOW_END_MODE] ?: false,
        appEnglish = prefs[Keys.APP_ENGLISH] ?: true,
        glassSurfaceOpacity = (prefs[Keys.GLASS_SURFACE_OPACITY] ?: 0f).coerceIn(0f, 1f),
        whatsAppIndicatorLeft = prefs[Keys.WHATSAPP_INDICATOR_LEFT] ?: true,
        hideStatusIcons = prefs[Keys.HIDE_STATUS_ICONS] ?: true,
        diagnosticsEnabled = prefs[Keys.DIAGNOSTICS_ENABLED] ?: false,
        liquidExpand = prefs[Keys.LIQUID_EXPAND] ?: true,
        expandedCornerRadius = prefs[Keys.EXPANDED_CORNER_RADIUS] ?: 35,
        islandTheme = runCatching {
            when (prefs[Keys.ISLAND_THEME] ?: "WHITE") {
                "LIGHT", "NATIVE_WHITE", "WHITE" -> IslandThemeMode.WHITE
                "DARK", "NATIVE_BLACK", "BLACK" -> IslandThemeMode.BLACK
                "OUTLINE" -> IslandThemeMode.OUTLINE
                else -> IslandThemeMode.ADAPTIVE
            }
        }.getOrDefault(IslandThemeMode.WHITE),
        aiEnabled = prefs[Keys.AI_ENABLED] ?: false,
        aiProvider = prefs[Keys.AI_PROVIDER] ?: "openai",
        aiBaseUrl = (prefs[Keys.AI_BASE_URL] ?: "https://api.openai.com/v1/chat/completions").trim(),
        aiApiKey = secretFrom(prefs, Keys.AI_API_KEY_ENC, Keys.AI_API_KEY),
        aiBraveSearchKey = secretFrom(prefs, Keys.AI_BRAVE_SEARCH_KEY_ENC, Keys.AI_BRAVE_SEARCH_KEY),
        aiExtraKeys = secretFrom(prefs, Keys.AI_EXTRA_KEYS_ENC, Keys.AI_EXTRA_KEYS),
        aiFallbackApis = secretFrom(prefs, Keys.AI_FALLBACK_APIS_ENC, Keys.AI_FALLBACK_APIS),
        aiModel = (prefs[Keys.AI_MODEL] ?: "").trim(),
        aiTemperature = prefs[Keys.AI_TEMPERATURE] ?: 0.7f,
        // provider output cap. doSend additionally floors the effective budget at 8192.
        aiMaxTokens = (prefs[Keys.AI_MAX_TOKENS] ?: 8192).coerceIn(1024, 32768),
        aiPanelMinHeight = (prefs[Keys.AI_PANEL_MIN_HEIGHT] ?: 520).coerceIn(320, 880),
        aiSystemPrompt = prefs[Keys.AI_SYSTEM_PROMPT] ?: "",
        aiBasePrompt = prefs[Keys.AI_BASE_PROMPT] ?: "",
        aiScreenAnalysis = prefs[Keys.AI_SCREEN_ANALYSIS] ?: true,
        aiStreaming = prefs[Keys.AI_STREAMING] ?: true,
        aiMemoryEnabled = prefs[Keys.AI_MEMORY_ENABLED] ?: false
    )

    val settings: Flow<IslandSettings> = live.filterNotNull()

    /** Latest in-memory settings, or null only before the very first read finished. Never blocks. */
    val snapshot: IslandSettings? get() = live.value

    suspend fun update(transform: (IslandSettings) -> IslandSettings) {
        mutex.withLock {
            // If init has not run yet, this IS the first authoritative read and must resolve
            // DeviceProfile and the fast flag itself — the init coroutine will see live != null and skip.
            val firstRead = live.value == null
            val base = live.value ?: readAuthoritative()
            val next = transform(base).normalized()
            live.value = next
            com.faris.island.core.Lang.english = next.appEnglish
            schedulePersist(next)
            // Resolve to the post-transform value in one step, so a first-ever Low-End toggle goes
            // UNRESOLVED -> final tier without passing through the other tier.
            if (firstRead || next.lowEndMode != base.lowEndMode) resolveLowEnd(next.lowEndMode)
        }
    }

    private fun schedulePersist(snapshot: IslandSettings) {
        persistJob?.cancel()
        persistJob = scope.launch {
            delay(PERSIST_DEBOUNCE_MS)
            context.dataStore.edit { prefs -> writeSettings(prefs, snapshot) }
        }
    }

    /**
     * Writes the latest in-memory snapshot to DataStore and the fast flag to disk right now, skipping
     * the [PERSIST_DEBOUNCE_MS] wait and apply()'s async write. Call before deliberately killing the
     * process (Shizuku force-stop restart), otherwise a just-changed Low-End mode could be lost.
     * Serialized through the same mutex as update()/resetAll(). No-op before the first read.
     */
    suspend fun flush() {
        mutex.withLock {
            val snapshot = live.value ?: return
            persistJob?.cancel()
            context.dataStore.edit { prefs -> writeSettings(prefs, snapshot) }
            writeLowEndFastFlag(context, snapshot.lowEndMode, sync = true)
        }
    }

    suspend fun resetAll() {
        mutex.withLock {
            persistJob?.cancel()
            context.dataStore.edit { it.clear() }
            val reset = read(emptyPreferences())
            live.value = reset
            com.faris.island.core.Lang.english = reset.appEnglish
            resolveLowEnd(reset.lowEndMode)
        }
    }

    /** Clamps applied on write, mirrored in memory so the live value matches what is persisted. */
    private fun IslandSettings.normalized(): IslandSettings = copy(
        expandedWidth = expandedWidth.coerceIn(180, 1200),
        standardBannerWidth = standardBannerWidth.coerceIn(200, 900),
        standardBannerHeight = standardBannerHeight.coerceIn(64, 180),
        whatsAppBannerMs = whatsAppBannerMs.coerceIn(1500, 10000),
        bannerFontSize = bannerFontSize.coerceIn(10, 20),
        bannerFontWeight = bannerFontWeight.coerceIn(300, 900),
        lyricFontSize = lyricFontSize.coerceIn(9, 22),
        lyricFontWeight = lyricFontWeight.coerceIn(300, 900),
        glassSweepOpacity = glassSweepOpacity.coerceIn(0f, 1f),
        glassSweepDurationMs = glassSweepDurationMs.coerceIn(500, 2600),
        backgroundOpacity = backgroundOpacity.coerceIn(0f, 1f),
        edgeLensStrength = edgeLensStrength.coerceIn(0f, 1f),
        glassSurfaceOpacity = glassSurfaceOpacity.coerceIn(0f, 1f),
        expandedCornerRadius = expandedCornerRadius.coerceIn(8, 48),
        aiTemperature = aiTemperature.coerceIn(0f, 2f),
        aiMaxTokens = aiMaxTokens.coerceIn(1024, 32768)
    )

    private fun writeSettings(prefs: MutablePreferences, next: IslandSettings) {
        prefs[Keys.ENABLED] = next.enabled
        prefs[Keys.OFFSET_X] = next.offsetX
        prefs[Keys.OFFSET_Y] = next.offsetY
        prefs[Keys.GLASS_TRANSPARENCY] = next.glassConfig.transparency
        prefs[Keys.GLASS_AMBIENT] = next.glassConfig.ambientReflection
        prefs[Keys.GLASS_WHITE] = next.glassConfig.whiteOpacity
        prefs[Keys.ANIMATION_SPEED] = next.animationSpeed
        prefs[Keys.LANDSCAPE_ANIMATION_SPEED] = next.landscapeAnimationSpeed
        prefs[Keys.SHOW_LYRICS] = next.showLyrics
        prefs[Keys.TAP_ACTION] = next.tapAction.name
        prefs[Keys.DOUBLE_TAP_ACTION] = next.doubleTapAction.name
        prefs[Keys.LONG_PRESS_ACTION] = next.longPressAction.name
        prefs[Keys.SWIPE_TRACKS] = next.swipeTracks
        prefs[Keys.SWIPE_EXPAND] = next.swipeExpand
        prefs[Keys.EXPAND_STYLE] = next.expandStyle.name
        prefs[Keys.MOTION_ENGINE] = next.motionEngine.name
        prefs[Keys.ELASTICITY] = next.elasticity.name
        prefs[Keys.BOUNCE_STYLE] = next.bounceStyle.name
        prefs[Keys.SIDE_SQUASH] = next.sideSquash.coerceIn(0f, 1f)
        prefs[Keys.SHARP_NOTCH] = next.sharpNotch
        prefs[Keys.IPHONE_NOTCH_ENABLED] = next.iphoneNotchEnabled
        prefs[Keys.IPHONE_NOTCH_WIDTH] = next.iphoneNotchWidth
        prefs[Keys.IPHONE_NOTCH_HEIGHT] = next.iphoneNotchHeight
        prefs[Keys.CUTOUT_PROFILE] = next.cutoutProfile.name
        prefs[Keys.HIDE_NOTCH_WHEN_IDLE] = next.hideNotchWhenIdle
        prefs[Keys.IDLE_EYES] = next.idleEyes
        prefs[Keys.MUSIC_ONLY] = next.musicOnly
        prefs[Keys.MUSIC_WAVE] = next.musicWave
        prefs[Keys.PROGRESS_WAVE] = next.progressWave
        prefs[Keys.CAT_COMPANION] = next.catCompanion
        prefs[Keys.PIXEL_COMPANION] = next.pixelCompanion
        prefs[Keys.CODE_LYRIC_STYLE] = next.codeLyricStyle
        prefs[Keys.EXPANDED_OFFSET_Y] = next.expandedOffsetY
        prefs[Keys.EXPANDED_WIDTH] = next.expandedWidth.coerceIn(180, 1200)
        prefs[Keys.EXPANDED_MIN_HEIGHT] = next.expandedMinHeight
        prefs[Keys.SHOW_ALBUM_BG] = next.showAlbumBackground
        prefs[Keys.COMPACT_BANNER] = next.compactBanner
        prefs[Keys.COMPACT_BANNER_WIDTH] = next.compactBannerWidth
        prefs[Keys.COMPACT_BANNER_HEIGHT] = next.compactBannerHeight
        prefs[Keys.STANDARD_BANNER_WIDTH] = next.standardBannerWidth.coerceIn(200, 900)
        prefs[Keys.GAME_CAPSULE_WIDTH] = next.gameCapsuleWidth.coerceIn(GAME_CAPSULE_MIN_DP, GAME_CAPSULE_MAX_DP)
        prefs[Keys.GAME_CAPSULE_HEIGHT] = next.gameCapsuleHeight.coerceIn(GAME_CAPSULE_HEIGHT_MIN_DP, GAME_CAPSULE_HEIGHT_MAX_DP)
        prefs[Keys.GAME_UI_SCALE_PCT] = next.gameUiScalePct.coerceIn(80, 130)
        prefs[Keys.GAME_CAPSULE_HEIGHT_V28_MIGRATED] = true
        prefs[Keys.GAME_CAPSULE_WIDTH_V330_MIGRATED] = true
        prefs[Keys.GAME_EXPANDED_STYLE] = next.gameExpandedStyle.takeIf { it == "NOTCH" || it == "CAPSULE" } ?: "NOTCH"
        prefs[Keys.STANDARD_BANNER_HEIGHT] = next.standardBannerHeight.coerceIn(64, 180)
        prefs[Keys.WHATSAPP_BANNER_MS] = next.whatsAppBannerMs.coerceIn(1500, 10000)
        prefs[Keys.BANNER_FONT_SIZE] = next.bannerFontSize.coerceIn(10, 20)
        prefs[Keys.BANNER_FONT_WEIGHT] = next.bannerFontWeight.coerceIn(300, 900)
        prefs[Keys.LYRIC_FONT_SIZE] = next.lyricFontSize.coerceIn(9, 22)
        prefs[Keys.LYRIC_FONT_WEIGHT] = next.lyricFontWeight.coerceIn(300, 900)
        prefs[Keys.GLASS_SWEEP_ENABLED] = next.glassSweepEnabled
        prefs[Keys.NEW_MUSIC_STYLE] = next.newMusicStyle
        prefs[Keys.NEW_STYLE_DEPTH] = next.newStyleDepth.coerceIn(0, 100)
        prefs[Keys.NEW_PLAYER_WAVES] = next.newPlayerWaves
        prefs[Keys.NEW_PLAYER_GRADIENT] = next.newPlayerGradient
        prefs[Keys.NEW_ARTWORK_STYLE] = next.newArtworkStyle.name
        prefs[Keys.NEW_CARD_TINT] = next.newCardTint
        prefs[Keys.NEW_CARD_OUTLINE_DP] = next.newCardOutlineDp.coerceIn(0, 4)
        prefs[Keys.NEW_CARD_OUTLINE_OPACITY] = next.newCardOutlineOpacity.coerceIn(0, 100)
        prefs[Keys.NEW_STYLE_BLUR] = next.newStyleBlurStrength.coerceIn(0, 100)
        prefs[Keys.NEW_STYLE_TINT] = next.newStyleTintOpacity.coerceIn(20, 100)
        prefs[Keys.HAPTICS_ENABLED] = next.hapticsEnabled
        prefs[Keys.GLASS_SWEEP_OPACITY] = next.glassSweepOpacity.coerceIn(0f, 1f)
        prefs[Keys.GLASS_SWEEP_DURATION] = next.glassSweepDurationMs.coerceIn(500, 2600)
        prefs[Keys.BACKGROUND_OPACITY] = next.backgroundOpacity.coerceIn(0f, 1f)
        prefs[Keys.EDGE_LENS_STRENGTH] = next.edgeLensStrength.coerceIn(0f, 1f)
        prefs[Keys.LOW_END_MODE] = next.lowEndMode
        prefs[Keys.APP_ENGLISH] = next.appEnglish
        prefs[Keys.GLASS_SURFACE_OPACITY] = next.glassSurfaceOpacity.coerceIn(0f, 1f)
        prefs[Keys.WHATSAPP_INDICATOR_LEFT] = next.whatsAppIndicatorLeft
        prefs[Keys.HIDE_STATUS_ICONS] = next.hideStatusIcons
        prefs[Keys.DIAGNOSTICS_ENABLED] = next.diagnosticsEnabled
        prefs[Keys.LIQUID_EXPAND] = next.liquidExpand
        prefs[Keys.EXPANDED_CORNER_RADIUS] = next.expandedCornerRadius.coerceIn(8, 48)
        prefs[Keys.ISLAND_THEME] = next.islandTheme.name
        prefs[Keys.AI_ENABLED] = next.aiEnabled
        prefs[Keys.AI_PROVIDER] = next.aiProvider
        prefs[Keys.AI_BASE_URL] = next.aiBaseUrl.trim()
        prefs.remove(stringPreferencesKey("ai_brightdata_token"))
        prefs.remove(stringPreferencesKey("ai_brightdata_token_enc"))
        prefs.remove(stringPreferencesKey("ai_brightdata_zone"))
        prefs.remove(stringPreferencesKey("ai_brightdata_zone_enc"))
        writeSecret(prefs, Keys.AI_API_KEY_ENC, Keys.AI_API_KEY, next.aiApiKey)
        writeSecret(prefs, Keys.AI_BRAVE_SEARCH_KEY_ENC, Keys.AI_BRAVE_SEARCH_KEY, next.aiBraveSearchKey)
        writeSecret(prefs, Keys.AI_EXTRA_KEYS_ENC, Keys.AI_EXTRA_KEYS, next.aiExtraKeys)
        writeSecret(prefs, Keys.AI_FALLBACK_APIS_ENC, Keys.AI_FALLBACK_APIS, next.aiFallbackApis)
        prefs[Keys.AI_MODEL] = next.aiModel.trim()
        prefs[Keys.AI_TEMPERATURE] = next.aiTemperature.coerceIn(0f, 2f)
        prefs[Keys.AI_MAX_TOKENS] = next.aiMaxTokens.coerceIn(1024, 32768)
        prefs[Keys.AI_PANEL_MIN_HEIGHT] = next.aiPanelMinHeight.coerceIn(320, 880)
        prefs[Keys.AI_SYSTEM_PROMPT] = next.aiSystemPrompt
        prefs[Keys.AI_BASE_PROMPT] = next.aiBasePrompt
        prefs[Keys.AI_SCREEN_ANALYSIS] = next.aiScreenAnalysis
        prefs[Keys.AI_STREAMING] = next.aiStreaming
        prefs[Keys.AI_MEMORY_ENABLED] = next.aiMemoryEnabled
    }
}


/** Visual palette used by the floating island, separate from the app settings screen theme. */
enum class IslandThemeMode { ADAPTIVE, WHITE, BLACK, OUTLINE }

data class IslandSettings(
    val enabled: Boolean = true,
    val offsetX: Int = 0,
    val offsetY: Int = 0,
    val glassConfig: GlassConfig = GlassConfig(),
    val animationSpeed: Float = 1f,
    /** Kecepatan animasi buka/tutup khusus landscape, terpisah dari potret. */
    val landscapeAnimationSpeed: Float = 1f,
    val showLyrics: Boolean = true,
    val tapAction: TapAction = TapAction.EXPAND,
    val doubleTapAction: TapAction = TapAction.PLAY_PAUSE,
    val longPressAction: TapAction = TapAction.OPEN_APP,
    val swipeTracks: Boolean = true,
    val swipeExpand: Boolean = true,
    val expandStyle: ExpandStyle = ExpandStyle.SPRING,
    /** Mesin animasi: BUILTIN (bawaan) atau SIMPLE (motion/simple). */
    val motionEngine: MotionEngine = MotionEngine.BUILTIN,
    val elasticity: Elasticity = Elasticity.HIGH,
    /** Gaya pantulan: CLASSIC (v5) atau SQUASH (v6). */
    val bounceStyle: BounceStyle = BounceStyle.CLASSIC,
    /** Kekuatan sisi menyempit/melebar untuk SQUASH, 0..1. Diabaikan oleh CLASSIC. */
    val sideSquash: Float = 0.70f,
    val sharpNotch: Boolean = true,
    /** Persistent iPhone-style top notch overlay for waterdrop/punch-hole displays. */
    val iphoneNotchEnabled: Boolean = true,
    val iphoneNotchWidth: Int = PORTRAIT_WIDTH_DEFAULT_DP,
    val iphoneNotchHeight: Int = PORTRAIT_HEIGHT_DEFAULT_DP,
    /** Profil bentuk cutout. AUTO mengikuti deteksi layar. */
    val cutoutProfile: CutoutProfile = CutoutProfile.IPHONE,
    /** Hide the idle notch overlay when there is no active island content. */
    val hideNotchWhenIdle: Boolean = true,
    val idleEyes: Boolean = false,
    /** Island hanya tampil saat ada musik (termasuk musik yang dijeda). Window dilepas saat tidak ada musik. Default: aktif. */
    val musicOnly: Boolean = true,
    /** Ombak musik: ombak tiga jalur di kapsul potret dan gradasi bergelombang di latar landscape. */
    val musicWave: Boolean = true,
    /** Progres panel berbentuk ombak. Berdiri sendiri, tidak bergantung Gaya Baru. */
    val progressWave: Boolean = true,
    /** Kucing headphone di balik sampul album (panel expand potret). */
    val catCompanion: Boolean = false,
    /** Pixel slime di kapsul dan panel expand landscape. */
    val pixelCompanion: Boolean = false,
    /** Lirik tampil seperti kode VS Code: nama fungsi, argumen, dan tanda kurung berwarna. */
    val codeLyricStyle: Boolean = false,
    /** Experimental: shrink the drawing window to the capsule height while the capsule idles. Off by default. */
    val expandedOffsetY: Int = 0,
    val expandedWidth: Int = 360,
    val expandedMinHeight: Int = 0,
    val showAlbumBackground: Boolean = true,
    val compactBanner: Boolean = false,
    val compactBannerWidth: Int = 376,
    val compactBannerHeight: Int = 60,
    val standardBannerWidth: Int = 376,
    /** Lebar kapsul saat mode game (landscape + game di depan), dalam dp. */
    val gameCapsuleWidth: Int = GAME_CAPSULE_WIDTH_DEFAULT_DP,
    /** Compact game capsule height; the expanded card height scales from this value. */
    val gameCapsuleHeight: Int = GAME_CAPSULE_HEIGHT_DEFAULT_DP,
    val gameUiScalePct: Int = 90,
    /** Compact presentation while a game is active in landscape: NOTCH or CAPSULE. */
    val gameExpandedStyle: String = "NOTCH",
    val standardBannerHeight: Int = 88,
    /** How long a WhatsApp notification banner stays visible (ms), same default as Dynamic Island: 2,5 s. */
    val whatsAppBannerMs: Int = 8000,
    val bannerFontSize: Int = 17,
    val bannerFontWeight: Int = 600,
    val lyricFontSize: Int = 15,
    val lyricFontWeight: Int = 500,
    val glassSweepEnabled: Boolean = false,
    /** Gaya Baru kartu musik: kaca optik dan pantulan mengikuti kemiringan HP. Mati = gaya sekarang. */
    val newMusicStyle: Boolean = false,
    /** Gaya Baru · kedalaman tepi kaca 0..100. */
    val newStyleDepth: Int = 60,
    /** Gaya Baru · gelombang sebagai gaya pemutar. */
    val newPlayerWaves: Boolean = false,
    /** Gaya Baru · gradien pemutar, termasuk cahaya yang mengikuti sentuhan. */
    val newPlayerGradient: Boolean = false,
    /** Gaya Baru · bentuk sampul: biasa, berputar, atau piringan hitam. */
    val newArtworkStyle: NewArtworkStyle = NewArtworkStyle.STANDARD,
    /** Gaya Baru · warna kaca (ARGB). Putih = kaca bening. */
    val newCardTint: Long = 0xFFFFFFFFL,
    /** Gaya Baru · lebar garis tepi kartu dalam dp, 0 = mati. */
    val newCardOutlineDp: Int = 0,
    /** Gaya Baru · opasitas garis tepi kartu, 0..100. */
    val newCardOutlineOpacity: Int = 60,
    /** Blur latar belakang gaya baru, 0..100 (0 = tanpa blur). */
    val newStyleBlurStrength: Int = 50,
    /** Kepekatan kaca gaya baru, 20..100. */
    val newStyleTintOpacity: Int = 60,
    /** Light haptic tick on island controls (seek, play/pause, like, expand). */
    val hapticsEnabled: Boolean = true,
    val glassSweepOpacity: Float = 0.70f,
    val glassSweepDurationMs: Int = 800,
    /** Opacity of the album-art backdrop and its dark base (0.35 = clearly see-through, 1 = solid). */
    val backgroundOpacity: Float = 0.60f,
    /** Strength of the magnifier-style refraction rim along the glass edge (0 = off). */
    val edgeLensStrength: Float = 0.7f,
    /** Opt-in lighter rendering for low-end or mid-range phones. Off = full effects. */
    val lowEndMode: Boolean = false,
    /** App language: false = Indonesian (default), true = English. */
    val appEnglish: Boolean = true,
    /** Opacity of the glass body behind cards and the stack (0 = clear). */
    val glassSurfaceOpacity: Float = 0f,
    /** Place the unread WhatsApp marker on the left (default) or right of the capsule. */
    val whatsAppIndicatorLeft: Boolean = true,
    val hideStatusIcons: Boolean = true,
    val diagnosticsEnabled: Boolean = false,
    /** New content grows out of the previous shape (liquid expansion). */
    val liquidExpand: Boolean = true,
    val expandedCornerRadius: Int = 35,
    val islandTheme: IslandThemeMode = IslandThemeMode.WHITE,
    // ---- Asisten AI (OpenAI-compatible chat completions) ----
    /** Master switch: AI chat card inside the expanded island. */
    val aiEnabled: Boolean = false,
    /**
     * Provider id driving both the request format and the settings-screen presets:
     * "openai" (OpenAI-compatible: OpenAI, OpenRouter, Groq, Ollama/LM Studio, kustom),
     * or "gemini" (Google AI Studio OpenAI-compatible Chat Completions adapter).
     */
    val aiProvider: String = "openai",
    /** Ready-to-use endpoint (OpenAI-compatible: .../v1/chat/completions; Gemini: .../v1beta/openai/chat/completions). */
    val aiBaseUrl: String = "https://api.openai.com/v1/chat/completions",
    /** Secret key stored in DataStore on device only; sent only to the configured endpoint. */
    val aiApiKey: String = "",
    /** Optional Brave LLM Context key; encrypted with Android Keystore and used only for web search. */
    val aiBraveSearchKey: String = "",
    /** Backup keys, one per line. Up to 4 more after the primary key. */
    val aiExtraKeys: String = "",
    /** Cross-provider failover profiles: provider|baseUrl|model|apiKey, encrypted at rest. */
    val aiFallbackApis: String = "",
    val aiModel: String = "",
    val aiTemperature: Float = 0.7f,
    val aiMaxTokens: Int = 4096,
    /** Tinggi minimum (dp) panel AI saat terbuka; isi chat lebih tinggi tetap mengikuti isi. */
    val aiPanelMinHeight: Int = 520,
    /** Optional persona/instruction prefix composed with the built-in island instructions. */
    val aiSystemPrompt: String = "",
    /** Editable built-in chat rules. Blank means AiBasePrompt.DEFAULT. */
    val aiBasePrompt: String = "",
    /** Allow the AI to read the visible screen (foreground app + text) only when explicitly asked. */
    val aiScreenAnalysis: Boolean = true,
    /** Stream tokens as they arrive (SSE). Turn off for endpoints that mishandle streaming. */
    val aiStreaming: Boolean = true,
    /** Explicit opt-in: encrypted, local-only facts the user asks the assistant to remember. */
    val aiMemoryEnabled: Boolean = false
)

/** Reads an encrypted secret; falls back to the old plain-text key so existing installs migrate on next save. */
private fun secretFrom(prefs: Preferences, enc: Preferences.Key<String>, legacy: Preferences.Key<String>): String =
    prefs[enc]?.let { com.faris.island.ai.SecretVault.decrypt(it) } ?: prefs[legacy].orEmpty()

/** Writes a secret encrypted and removes the plain-text copy. Never stores plain text as a fallback. */
private fun writeSecret(prefs: MutablePreferences, enc: Preferences.Key<String>, legacy: Preferences.Key<String>, value: String) {
    val blob = com.faris.island.ai.SecretVault.encrypt(value)
    prefs.remove(legacy)
    if (blob != null) {
        prefs[enc] = blob
    } else {
        prefs.remove(enc)
        com.faris.island.util.IslandDiagnostics.recordLazy("AI_KEY_NOT_SAVED") { "Keystore tidak tersedia; API key tidak disimpan" }
    }
}

const val GAME_CAPSULE_MIN_DP = 160
const val GAME_CAPSULE_WIDTH_DEFAULT_DP = 330
const val GAME_CAPSULE_MAX_DP = 400
const val GAME_CAPSULE_HEIGHT_MIN_DP = 16
const val GAME_CAPSULE_HEIGHT_MAX_DP = 72
const val GAME_CAPSULE_HEIGHT_DEFAULT_DP = 28
