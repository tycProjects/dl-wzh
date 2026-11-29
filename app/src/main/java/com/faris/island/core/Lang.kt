package com.faris.island.core

/**
 * App language, shared by composables and services. Set from the settings (appEnglish) in SettingsRepository.
 * Use [tr] for every user-visible string that is translated: tr(id = "Indonesian", en = "English").
 */
object Lang {
    @Volatile var english: Boolean = false

    fun tr(id: String, en: String): String = if (english) en else id

    /** Translation for section headers, keyed by the Indonesian text. Unknown keys fall back to the Indonesian. */
    fun t(id: String): String = if (english) (UiTexts.en[id] ?: sectionsEn[id] ?: id) else id

    private val sectionsEn = mapOf(
        "Izin · Akses sistem" to "Permissions · System access",
        "Kustomisasi · Warna teks, progress & tombol" to "Customize · Text, progress & buttons",
        "Kustomisasi · Tampilan" to "Customize · Appearance",
        "Sistem · Performa & baterai" to "System · Performance & battery",
        "Kustomisasi · Capsule & posisi" to "Customize · Capsule & position",
        "Kustomisasi · Ukuran expanded" to "Customize · Expanded size",
        "Kustomisasi · Banner WhatsApp" to "Customize · WhatsApp banner",
        "Kustomisasi · Mode game (landscape)" to "Customize · Game mode (landscape)",
        "Tampilan · Status bar" to "Display · Status bar",
        "Kustomisasi · Efek liquid" to "Customize · Liquid effect",
        "Kustomisasi · Material glass" to "Customize · Glass material",
        "Kustomisasi · Animasi" to "Customize · Animation",
        "Haptik" to "Haptics",
        "Glass Sweep · Sapuan kaca" to "Glass Sweep · Sweep effect",
        "Efek · Preview & demo" to "Effects · Preview & demo",
        "Kontrol · Gesture" to "Controls · Gestures",
        "Sistem · Cakupan" to "System · Scope",
        "Asisten AI · Eksperimental" to "AI assistant · Experimental",
        "Pemulihan" to "Recovery",
    )
}
