package com.kozuo.shader;

/**
 * All SharedPreferences keys and app-wide constants for Kozuo Shader.
 */
public final class Constants {

    private Constants() {}

    public static final String PREFS_NAME = "kozuo_shader_prefs";
    public static final String APP_NAME   = "Kozuo Shader";

    // ── Core toggle ──────────────────────────────────────────────────────────
    public static final String KEY_SHADER_ON       = "shader_on";

    // ── Dim ──────────────────────────────────────────────────────────────────
    public static final String KEY_DIM             = "dim";             // int 0-127

    // ── Tint ─────────────────────────────────────────────────────────────────
    public static final String KEY_TINT_HUE        = "tint_hue";       // int 0-360
    public static final String KEY_TINT_STRENGTH   = "tint_strength";  // int 0-100

    // ── Haze ─────────────────────────────────────────────────────────────────
    public static final String KEY_HAZE            = "haze";           // boolean
    public static final String KEY_HAZE_AMOUNT     = "haze_amount";    // int 0-80

    // ── Film Grain ───────────────────────────────────────────────────────────
    public static final String KEY_GRAIN           = "grain";          // boolean
    public static final String KEY_GRAIN_INTENSITY = "grain_intensity";// int 0-100
    public static final String KEY_GRAIN_ANIMATED  = "grain_animated"; // boolean

    // ── Vignette ─────────────────────────────────────────────────────────────
    public static final String KEY_VIGNETTE        = "vignette";       // boolean
    public static final String KEY_VIGNETTE_SIZE   = "vignette_size";  // int 0-100
    public static final String KEY_VIGNETTE_BREATHE= "vignette_breathe";// boolean

    // ── Cinematic Bars ───────────────────────────────────────────────────────
    public static final String KEY_CINEMA_BARS     = "cinema_bars";    // boolean
    public static final String KEY_BAR_SIZE        = "bar_size";       // int 0-20

    // ── Color Matrix ─────────────────────────────────────────────────────────
    public static final String KEY_CONTRAST        = "contrast";       // float 0.5-2.0
    public static final String KEY_SATURATION      = "saturation";     // float 0.0-2.0
    public static final String KEY_TEMPERATURE     = "temperature";    // float -1.0 to 1.0

    // ── Presets ──────────────────────────────────────────────────────────────
    public static final String KEY_ACTIVE_PRESET   = "active_preset";
    public static final String KEY_CUSTOM_PRESETS  = "custom_presets_json";

    // ── Schedule ─────────────────────────────────────────────────────────────
    public static final String KEY_SCHEDULE_ON     = "schedule_on";    // boolean
    public static final String KEY_SCHEDULE_ON_H   = "schedule_on_h";  // int hour
    public static final String KEY_SCHEDULE_ON_M   = "schedule_on_m";  // int minute
    public static final String KEY_SCHEDULE_OFF_H  = "schedule_off_h"; // int hour
    public static final String KEY_SCHEDULE_OFF_M  = "schedule_off_m"; // int minute
    public static final String KEY_NIGHT_PRESET    = "night_preset";   // String preset name

    // ── Per-app profiles ─────────────────────────────────────────────────────
    public static final String KEY_PER_APP_ON      = "per_app_on";     // boolean
    public static final String KEY_APP_PROFILES    = "app_profiles_json";

    // ── Floating button ──────────────────────────────────────────────────────
    public static final String KEY_BTN_X           = "btn_x";
    public static final String KEY_BTN_Y           = "btn_y";

    // ── Intent actions ───────────────────────────────────────────────────────
    public static final String ACTION_SHADER_ON    = "com.kozuo.shader.ACTION_ON";
    public static final String ACTION_SHADER_OFF   = "com.kozuo.shader.ACTION_OFF";
    public static final String ACTION_APPLY_PRESET = "com.kozuo.shader.ACTION_PRESET";

    // ── Preset names ─────────────────────────────────────────────────────────
    public static final String PRESET_CINEMATIC    = "Cinematic";
    public static final String PRESET_MIDNIGHT     = "Midnight";
    public static final String PRESET_GOLDEN_HOUR  = "Golden Hour";
    public static final String PRESET_COLD_FILM    = "Cold Film";
    public static final String PRESET_CLEAN        = "Clean";

    // ── Notification ─────────────────────────────────────────────────────────
    public static final String NOTIF_CHANNEL_ID    = "kozuo_shader_service";
    public static final int    NOTIF_ID            = 1001;
}
