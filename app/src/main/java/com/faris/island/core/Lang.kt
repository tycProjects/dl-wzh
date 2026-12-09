package com.faris.island.core

/**
 * App language, shared by composables and services. Set from the settings (appEnglish) in SettingsRepository.
 * Use [tr] for every user-visible string that is translated: tr(id = "Indonesian", en = "English").
 */
object Lang {
    @Volatile var english: Boolean = false

    fun tr(id: String, en: String): String = if (english) en else id

    /** Unknown keys intentionally fall back to Indonesian instead of displaying a blank label. */
    fun t(id: String): String = if (english) (UiTexts.en[id] ?: id) else id

}
