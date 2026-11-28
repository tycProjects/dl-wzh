package com.example.data

import android.content.Context

class JarvisContainer(
    context: Context,
    val telemetryRepository: DeviceTelemetryRepository = AndroidDeviceTelemetryRepository(context.applicationContext),
    val appLauncherRepository: AppLauncherRepository = AndroidAppLauncherRepository(context.applicationContext),
    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(context.applicationContext),
    val apiConfigRepository: ApiConfigRepository = DataStoreApiConfigRepository(context.applicationContext),
    val geminiService: GeminiService = OkHttpGeminiService(),
    val elevenLabsService: ElevenLabsService = OkHttpElevenLabsService(context.applicationContext),
    val sessionStore: JarvisSessionStore = JarvisSessionStore(),
)
