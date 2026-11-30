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
    /** Penjernih: 0 = mati, 1 = Lembut, 2 = Standar, 3 = Kuat */
    var clarity by mutableIntStateOf(prefs.getInt("clarity", 2)); private set
    /** Momen foto di dalam klip Live: 0 = awal, 1 = tengah, 2 = akhir */
    var liveMoment by mutableIntStateOf(prefs.getInt("live_moment", 1)); private set
    /** Kekuatan blur latar mode Potret, 0..100 */
    var blur by mutableIntStateOf(prefs.getInt("blur", 60)); private set
    /** Mode Potret: simpan juga foto asli (tanpa blur) agar blur bisa diubah lagi di galeri */
    var portraitKeepOriginal by mutableStateOf(prefs.getBoolean("portrait_keep", true)); private set
    /** Selang waktu: jarak antar bingkai (detik) */
    var tlInterval by mutableIntStateOf(prefs.getInt("tl_interval", 2)); private set
    /** Pra-rekam: klip Live ikut merekam SEBELUM tombol rana ditekan (seperti iPhone) */
    var livePreroll by mutableStateOf(prefs.getBoolean("live_preroll", true)); private set
    /** Putar otomatis Live saat dibuka di galeri */
    var liveAutoPlay by mutableStateOf(prefs.getBoolean("live_autoplay", true)); private set
    /** Getar pendek saat Live selesai direkam */
    var liveHaptic by mutableStateOf(prefs.getBoolean("live_haptic", true)); private set
    /** Simpan juga klip Live sebagai video MP4 terpisah */
    var liveSaveClip by mutableStateOf(prefs.getBoolean("live_save_clip", false)); private set
    /** Stabilizer (OIS + EIS) untuk video & Live Photo */
    var stabilizer by mutableStateOf(prefs.getBoolean("stabilizer", true)); private set

    fun setGrid(v: Boolean) { showGrid = v; prefs.edit().putBoolean("grid", v).apply() }
    fun setLevel(v: Boolean) { showLevel = v; prefs.edit().putBoolean("level", v).apply() }
    fun setMaxQuality(v: Boolean) { maxQuality = v; prefs.edit().putBoolean("max_quality", v).apply() }
    fun setHaptic(v: Boolean) { haptic = v; prefs.edit().putBoolean("haptic", v).apply() }
    fun setSound(v: Boolean) { sound = v; prefs.edit().putBoolean("sound", v).apply() }
    fun setVolumeShutter(v: Boolean) { volumeShutter = v; prefs.edit().putBoolean("volume_shutter", v).apply() }
    fun setLiveAudio(v: Boolean) { liveAudio = v; prefs.edit().putBoolean("live_audio", v).apply() }
    fun setLiveSeconds(v: Int) { liveSeconds = v; prefs.edit().putInt("live_sec", v).apply() }
    fun setVideoQuality(v: Int) { videoQuality = v; prefs.edit().putInt("video_q", v).apply() }
    fun setClarity(v: Int) { clarity = v; prefs.edit().putInt("clarity", v).apply() }
    fun setLiveMoment(v: Int) { liveMoment = v; prefs.edit().putInt("live_moment", v).apply() }
    fun setBlur(v: Int) { blur = v.coerceIn(0, 100); prefs.edit().putInt("blur", blur).apply() }
    fun setPortraitKeepOriginal(v: Boolean) { portraitKeepOriginal = v; prefs.edit().putBoolean("portrait_keep", v).apply() }
    fun setTlInterval(v: Int) { tlInterval = v; prefs.edit().putInt("tl_interval", v).apply() }
    fun setLivePreroll(v: Boolean) { livePreroll = v; prefs.edit().putBoolean("live_preroll", v).apply() }
    fun setLiveAutoPlay(v: Boolean) { liveAutoPlay = v; prefs.edit().putBoolean("live_autoplay", v).apply() }
    fun setLiveHaptic(v: Boolean) { liveHaptic = v; prefs.edit().putBoolean("live_haptic", v).apply() }
    fun setLiveSaveClip(v: Boolean) { liveSaveClip = v; prefs.edit().putBoolean("live_save_clip", v).apply() }
    fun setStabilizer(v: Boolean) { stabilizer = v; prefs.edit().putBoolean("stabilizer", v).apply() }

    fun reset() {
        prefs.edit().clear().apply()
        showGrid = false; showLevel = true; maxQuality = true; haptic = true
        sound = true; volumeShutter = true; liveAudio = true; liveSeconds = 3; videoQuality = 1; stabilizer = true
        clarity = 2; liveMoment = 1; livePreroll = true; tlInterval = 2; blur = 60; portraitKeepOriginal = true; liveAutoPlay = true; liveHaptic = true; liveSaveClip = false
    }

    /** Kunci konfigurasi yang butuh kamera di-bind ulang saat berubah. */
    val cameraKey: String get() = "$maxQuality-$videoQuality"
}
