package com.roapkziper

/**
 * Сборка APK из Android-проекта выполняется Gradle/Android SDK.
 * Само приложение не может безопасно заменить компилятор одним переименованием ZIP.
 * Этот класс оставлен точкой подключения локального build-engine в следующих версиях.
 */
object BuildInfo {
    const val PRODUCT_NAME = "ROapkZIPER"
    const val VERSION = "1.0"
    const val BUILD_ENGINE_READY = false
}
