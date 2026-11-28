package com.example.domain.model

import android.content.Intent

enum class ShortcutIconType {
    BROWSER,
    PHONE,
    CAMERA,
    EMAIL,
    SETTINGS,
}

data class AppShortcutItem(
    val id: String,
    val label: String,
    val iconType: ShortcutIconType,
    val intent: Intent,
    val isAvailable: Boolean,
)
