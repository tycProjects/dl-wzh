package com.emoncamera.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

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

    /** Penjernih: 0 = mati, 1 = Lembut, 2 = Standar, 3 = Kuat */
    private val _clarity = mutableIntStateOf(prefs.getInt("clarity", 2))
    var clarity: Int
        get() = _clarity.value
        set(value) {
            _clarity.value = value
            prefs.edit().putInt("clarity", value).apply()
        }

    /** Momen foto di dalam klip Live: 0 = awal, 1 = tengah, 2 = akhir */
    private val _liveMoment = mutableIntStateOf(prefs.getInt("live_moment", 1))
    var liveMoment: Int
        get() = _liveMoment.value
        set(value) {
            _liveMoment.value = value
            prefs.edit().putInt("live_moment", value).apply()
        }

    /** Kekuatan blur latar mode Potret, 0..100 */
    private val _blur = mutableIntStateOf(prefs.getInt("blur", 60))
    var blur: Int
        get() = _blur.value
        set(value) {
            val clamped = value.coerceIn(0, 100)
            _blur.value = clamped
            prefs.edit().putInt("blur", clamped).apply()
        }

    /** Mode Potret: simpan juga foto asli (tanpa blur) agar blur bisa diubah lagi di galeri */
    private val _portraitKeepOriginal = mutableStateOf(prefs.getBoolean("portrait_keep", true))
    var portraitKeepOriginal: Boolean
        get() = _portraitKeepOriginal.value
        set(value) {
            _portraitKeepOriginal.value = value
            prefs.edit().putBoolean("portrait_keep", value).apply()
        }

    /** Selang waktu: jarak antar bingkai (detik) */
    private val _tlInterval = mutableIntStateOf(prefs.getInt("tl_interval", 2))
    var tlInterval: Int
        get() = _tlInterval.value
        set(value) {
            _tlInterval.value = value
            prefs.edit().putInt("tl_interval", value).apply()
        }

    /** Pra-rekam: klip Live ikut merekam SEBELUM tombol rana ditekan (seperti iPhone) */
    private val _livePreroll = mutableStateOf(prefs.getBoolean("live_preroll", true))
    var livePreroll: Boolean
        get() = _livePreroll.value
        set(value) {
            _livePreroll.value = value
            prefs.edit().putBoolean("live_preroll", value).apply()
        }

    /** Putar otomatis Live saat dibuka di galeri */
    private val _liveAutoPlay = mutableStateOf(prefs.getBoolean("live_autoplay", true))
    var liveAutoPlay: Boolean
        get() = _liveAutoPlay.value
        set(value) {
            _liveAutoPlay.value = value
            prefs.edit().putBoolean("live_autoplay", value).apply()
        }

    /** Getar pendek saat Live selesai direkam */
    private val _liveHaptic = mutableStateOf(prefs.getBoolean("live_haptic", true))
    var liveHaptic: Boolean
        get() = _liveHaptic.value
        set(value) {
            _liveHaptic.value = value
            prefs.edit().putBoolean("live_haptic", value).apply()
        }

    /** Simpan juga klip Live sebagai video MP4 terpisah */
    private val _liveSaveClip = mutableStateOf(prefs.getBoolean("live_save_clip", false))
    var liveSaveClip: Boolean
        get() = _liveSaveClip.value
        set(value) {
            _liveSaveClip.value = value
            prefs.edit().putBoolean("live_save_clip", value).apply()
        }

    /** Stabilizer (OIS + EIS) untuk video & Live Photo */
    private val _stabilizer = mutableStateOf(prefs.getBoolean("stabilizer", true))
    var stabilizer: Boolean
        get() = _stabilizer.value
        set(value) {
            _stabilizer.value = value
            prefs.edit().putBoolean("stabilizer", value).apply()
        }

    fun reset() {
        prefs.edit().clear().apply()
        showGrid = false; showLevel = true; maxQuality = true; haptic = true
        sound = true; volumeShutter = true; liveAudio = true; liveSeconds = 3; videoQuality = 1; stabilizer = true
        clarity = 2; liveMoment = 1; livePreroll = true; tlInterval = 2; blur = 60; portraitKeepOriginal = true; liveAutoPlay = true; liveHaptic = true; liveSaveClip = false
    }

    /** Kunci konfigurasi yang butuh kamera di-bind ulang saat berubah. */
    val cameraKey: String get() = "$maxQuality-$videoQuality"
}