package com.example.domain.model

data class JarvisSettings(
    val darkThemeEnabled: Boolean = true,
    val voiceFeedbackEnabled: Boolean = true,
    val hudAnimationsEnabled: Boolean = true,
    val confirmBeforeActions: Boolean = true,
)
