package com.emoncamera.app

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf

/** Pengaturan tersimpan permanen (SharedPreferences) dan reaktif untuk Compose. */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("emoncamera_settings", Context.MODE_PRIVATE)

    private val _showGrid = mutableStateOf(prefs.getBoolean("grid", false))
    var showGrid: Boolean
        get() = _showGrid.value
        set(value) {
            _showGrid.value = value
            prefs.edit().putBoolean("grid", value).apply()
        }

    private val _showLevel = mutableStateOf(prefs.getBoolean("level", true))
    var showLevel: Boolean
        get() = _showLevel.value
        set(value) {
            _showLevel.value = value
            prefs.edit().putBoolean("level", value).apply()
        }

    private val _maxQuality = mutableStateOf(prefs.getBoolean("max_quality", true))
    var maxQuality: Boolean
        get() = _maxQuality.value
        set(value) {
            _maxQuality.value = value
            prefs.edit().putBoolean("max_quality", value).apply()
        }

    private val _haptic = mutableStateOf(prefs.getBoolean("haptic", true))
    var haptic: Boolean
        get() = _haptic.value
        set(value) {
            _haptic.value = value
            prefs.edit().putBoolean("haptic", value).apply()
        }

    private val _sound = mutableStateOf(prefs.getBoolean("sound", true))
    var sound: Boolean
        get() = _sound.value
        set(value) {
            _sound.value = value
            prefs.edit().putBoolean("sound", value).apply()
        }

    private val _volumeShutter = mutableStateOf(prefs.getBoolean("volume_shutter", true))
    var volumeShutter: Boolean
        get() = _volumeShutter.value
        set(value) {
            _volumeShutter.value = value
            prefs.edit().putBoolean("volume_shutter", value).apply()
        }

    /** Ikut merekam suara saat Live Photo */
    private val _liveAudio = mutableStateOf(prefs.getBoolean("live_audio", true))
    var liveAudio: Boolean
        get() = _liveAudio.value
        set(value) {
            _liveAudio.value = value
            prefs.edit().putBoolean("live_audio", value).apply()
        }

    /** Durasi klip Live Photo (detik): 2, 3, 4 */
    private val _liveSeconds = mutableIntStateOf(prefs.getInt("live_sec", 3))
    var liveSeconds: Int
        get() = _liveSeconds.value
        set(value) {
            _liveSeconds.value = value
            prefs.edit().putInt("live_sec", value).apply()
        }

    /** 0 = HD, 1 = Full HD, 2 = 4K */
    private val _videoQuality = mutableIntStateOf(prefs.getInt("video_q", 1))
    var videoQuality: Int
        get() = _videoQuality.value
        set(value) {
            _videoQuality.value = value
            prefs.edit().putInt("video_q", value).apply()
        }

    fun reset() {
        prefs.edit().clear().apply()
        showGrid = false; showLevel = true; maxQuality = true; haptic = true
        sound = true; volumeShutter = true; liveAudio = true; liveSeconds = 3; videoQuality = 1
    }

    /** Kunci konfigurasi yang butuh kamera di-bind ulang saat berubah. */
    val cameraKey: String get() = "$maxQuality-$videoQuality"
}
