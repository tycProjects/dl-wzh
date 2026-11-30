package com.emoncamera.app

import android.content.Context
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf

/**
 * Pengaturan tersimpan permanen (SharedPreferences) dan reaktif untuk Compose.
 * Setiap pengaturan = state privat + `val` pembaca + `fun setX(...)` penulis. Sengaja TIDAK memakai
 * `var x ... private set` karena namanya bentrok dengan `fun setX` di sebagian compiler.
 */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("emoncamera_settings", Context.MODE_PRIVATE)

    private val _showGrid = mutableStateOf(prefs.getBoolean("grid", false))
    val showGrid: Boolean get() = _showGrid.value
    private val _showLevel = mutableStateOf(prefs.getBoolean("level", true))
    val showLevel: Boolean get() = _showLevel.value
    private val _maxQuality = mutableStateOf(prefs.getBoolean("max_quality", true))
    val maxQuality: Boolean get() = _maxQuality.value
    private val _haptic = mutableStateOf(prefs.getBoolean("haptic", true))
    val haptic: Boolean get() = _haptic.value
    private val _sound = mutableStateOf(prefs.getBoolean("sound", true))
    val sound: Boolean get() = _sound.value
    private val _volumeShutter = mutableStateOf(prefs.getBoolean("volume_shutter", true))
    val volumeShutter: Boolean get() = _volumeShutter.value

    /** Ikut merekam suara saat Live Photo */
    private val _liveAudio = mutableStateOf(prefs.getBoolean("live_audio", true))
    val liveAudio: Boolean get() = _liveAudio.value

    /** Mode Potret: simpan juga foto asli (tanpa blur) */
    private val _portraitKeepOriginal = mutableStateOf(prefs.getBoolean("portrait_keep", true))
    val portraitKeepOriginal: Boolean get() = _portraitKeepOriginal.value

    /** Pra-rekam: klip Live ikut merekam SEBELUM rana ditekan */
    private val _livePreroll = mutableStateOf(prefs.getBoolean("live_preroll", true))
    val livePreroll: Boolean get() = _livePreroll.value

    /** Putar otomatis Live saat dibuka di galeri */
    private val _liveAutoPlay = mutableStateOf(prefs.getBoolean("live_autoplay", true))
    val liveAutoPlay: Boolean get() = _liveAutoPlay.value

    /** Getar pendek saat Live selesai direkam */
    private val _liveHaptic = mutableStateOf(prefs.getBoolean("live_haptic", true))
    val liveHaptic: Boolean get() = _liveHaptic.value

    /** Simpan juga klip Live sebagai video MP4 terpisah */
    private val _liveSaveClip = mutableStateOf(prefs.getBoolean("live_save_clip", false))
    val liveSaveClip: Boolean get() = _liveSaveClip.value

    /** Stabilizer (OIS + EIS) untuk video dan Live Photo */
    private val _stabilizer = mutableStateOf(prefs.getBoolean("stabilizer", true))
    val stabilizer: Boolean get() = _stabilizer.value

    /** Durasi klip Live Photo (detik): 2 sampai 5 */
    private val _liveSeconds = mutableIntStateOf(prefs.getInt("live_sec", 3))
    val liveSeconds: Int get() = _liveSeconds.intValue

    /** 0 = HD, 1 = Full HD, 2 = 4K */
    private val _videoQuality = mutableIntStateOf(prefs.getInt("video_q", 1))
    val videoQuality: Int get() = _videoQuality.intValue

    /** Penjernih: 0 = mati, 1 = Lembut, 2 = Standar, 3 = Kuat */
    private val _clarity = mutableIntStateOf(prefs.getInt("clarity", 2))
    val clarity: Int get() = _clarity.intValue

    /** Momen foto di dalam klip Live: 0 = awal, 1 = tengah, 2 = akhir */
    private val _liveMoment = mutableIntStateOf(prefs.getInt("live_moment", 1))
    val liveMoment: Int get() = _liveMoment.intValue

    /** Kekuatan blur latar mode Potret, 0..100 */
    private val _blur = mutableIntStateOf(prefs.getInt("blur", 60))
    val blur: Int get() = _blur.intValue

    /** Selang waktu: jarak antar bingkai (detik) */
    private val _tlInterval = mutableIntStateOf(prefs.getInt("tl_interval", 2))
    val tlInterval: Int get() = _tlInterval.intValue

    fun setGrid(v: Boolean) { _showGrid.value = v; prefs.edit().putBoolean("grid", v).apply() }
    fun setLevel(v: Boolean) { _showLevel.value = v; prefs.edit().putBoolean("level", v).apply() }
    fun setMaxQuality(v: Boolean) { _maxQuality.value = v; prefs.edit().putBoolean("max_quality", v).apply() }
    fun setHaptic(v: Boolean) { _haptic.value = v; prefs.edit().putBoolean("haptic", v).apply() }
    fun setSound(v: Boolean) { _sound.value = v; prefs.edit().putBoolean("sound", v).apply() }
    fun setVolumeShutter(v: Boolean) { _volumeShutter.value = v; prefs.edit().putBoolean("volume_shutter", v).apply() }
    fun setLiveAudio(v: Boolean) { _liveAudio.value = v; prefs.edit().putBoolean("live_audio", v).apply() }
    fun setPortraitKeepOriginal(v: Boolean) { _portraitKeepOriginal.value = v; prefs.edit().putBoolean("portrait_keep", v).apply() }
    fun setLivePreroll(v: Boolean) { _livePreroll.value = v; prefs.edit().putBoolean("live_preroll", v).apply() }
    fun setLiveAutoPlay(v: Boolean) { _liveAutoPlay.value = v; prefs.edit().putBoolean("live_autoplay", v).apply() }
    fun setLiveHaptic(v: Boolean) { _liveHaptic.value = v; prefs.edit().putBoolean("live_haptic", v).apply() }
    fun setLiveSaveClip(v: Boolean) { _liveSaveClip.value = v; prefs.edit().putBoolean("live_save_clip", v).apply() }
    fun setStabilizer(v: Boolean) { _stabilizer.value = v; prefs.edit().putBoolean("stabilizer", v).apply() }
    fun setLiveSeconds(v: Int) { _liveSeconds.intValue = v; prefs.edit().putInt("live_sec", v).apply() }
    fun setVideoQuality(v: Int) { _videoQuality.intValue = v; prefs.edit().putInt("video_q", v).apply() }
    fun setClarity(v: Int) { _clarity.intValue = v; prefs.edit().putInt("clarity", v).apply() }
    fun setLiveMoment(v: Int) { _liveMoment.intValue = v; prefs.edit().putInt("live_moment", v).apply() }
    fun setBlur(v: Int) { val c = v.coerceIn(0, 100); _blur.intValue = c; prefs.edit().putInt("blur", c).apply() }
    fun setTlInterval(v: Int) { _tlInterval.intValue = v; prefs.edit().putInt("tl_interval", v).apply() }

    fun reset() {
        prefs.edit().clear().apply()
        _showGrid.value = false
        _showLevel.value = true
        _maxQuality.value = true
        _haptic.value = true
        _sound.value = true
        _volumeShutter.value = true
        _liveAudio.value = true
        _portraitKeepOriginal.value = true
        _livePreroll.value = true
        _liveAutoPlay.value = true
        _liveHaptic.value = true
        _liveSaveClip.value = false
        _stabilizer.value = true
        _liveSeconds.intValue = 3
        _videoQuality.intValue = 1
        _clarity.intValue = 2
        _liveMoment.intValue = 1
        _blur.intValue = 60
        _tlInterval.intValue = 2
    }

    /** Kunci konfigurasi yang butuh kamera di-bind ulang saat berubah. */
    val cameraKey: String get() = "$maxQuality-$videoQuality"
}
