package com.emoncamera.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Pengaturan tersimpan permanen (SharedPreferences) dan reaktif untuk Compose. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("emoncamera_settings", Context.MODE_PRIVATE)

    var showGrid by mutableStateOf(prefs.getBoolean("grid", false)); private set
    var showLevel by mutableStateOf(prefs.getBoolean("level", true)); private set
    var maxQuality by mutableStateOf(prefs.getBoolean("max_quality", true)); private set
    var haptic by mutableStateOf(prefs.getBoolean("haptic", true)); private set
    var sound by mutableStateOf(prefs.getBoolean("sound", true)); private set
    var volumeShutter by mutableStateOf(prefs.getBoolean("volume_shutter", true)); private set
    /** Ikut merekam suara saat Live Photo */
    var liveAudio by mutableStateOf(prefs.getBoolean("live_audio", true)); private set
    /** Durasi klip Live Photo (detik): 2, 3, 4 */
    var liveSeconds by mutableIntStateOf(prefs.getInt("live_sec", 3)); private set
    /** 0 = HD, 1 = Full HD, 2 = 4K */
    var videoQuality by mutableIntStateOf(prefs.getInt("video_q", 1)); private set

    fun setGrid(v: Boolean) { showGrid = v; prefs.edit().putBoolean("grid", v).apply() }
    fun setLevel(v: Boolean) { showLevel = v; prefs.edit().putBoolean("level", v).apply() }
    fun setMaxQuality(v: Boolean) { maxQuality = v; prefs.edit().putBoolean("max_quality", v).apply() }
    fun setHaptic(v: Boolean) { haptic = v; prefs.edit().putBoolean("haptic", v).apply() }
    fun setSound(v: Boolean) { sound = v; prefs.edit().putBoolean("sound", v).apply() }
    fun setVolumeShutter(v: Boolean) { volumeShutter = v; prefs.edit().putBoolean("volume_shutter", v).apply() }
    fun setLiveAudio(v: Boolean) { liveAudio = v; prefs.edit().putBoolean("live_audio", v).apply() }
    fun setLiveSeconds(v: Int) { liveSeconds = v; prefs.edit().putInt("live_sec", v).apply() }
    fun setVideoQuality(v: Int) { videoQuality = v; prefs.edit().putInt("video_q", v).apply() }

    fun reset() {
        prefs.edit().clear().apply()
        showGrid = false; showLevel = true; maxQuality = true; haptic = true
        sound = true; volumeShutter = true; liveAudio = true; liveSeconds = 3; videoQuality = 1
    }

    /** Kunci konfigurasi yang butuh kamera di-bind ulang saat berubah. */
    val cameraKey: String get() = "$maxQuality-$videoQuality"
}
