package com.faris.island.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Mode game = HP landscape DAN ada sesi musik (diputar ATAU dijeda). Tidak perlu aplikasi game di depan.
 *
 * Sengaja memakai KEBERADAAN sesi musik, bukan status putar: pause, buffering, atau ganti lagu hanya
 * mengubah isPlaying sesaat, dan itu dulu membuat kapsul/panel game hilang atau berkedip lalu
 * jatuh ke layout potret. Sekarang mode game tetap aktif selama sesi musiknya ada.
 *
 * Murni event-driven: orientasi datang dari onConfigurationChanged, keberadaan sesi dari IslandBus.
 * Tidak ada polling dan tidak ada cache paket.
 */
object GameMode {
    private var landscape = false
    private var mediaPresent = false

    private val _landscape = MutableStateFlow(false)
    /** True while the phone is held landscape. Portrait capsule must never show then. */
    val landscapeState: StateFlow<Boolean> = _landscape.asStateFlow()

    private val _capsuleHidden = MutableStateFlow(false)
    /** Kapsul game landscape sedang disembunyikan dengan tekan-lama. Dibaca UI dan penangan sentuhan. */
    val capsuleHidden: StateFlow<Boolean> = _capsuleHidden.asStateFlow()

    fun setCapsuleHidden(hidden: Boolean) {
        if (_capsuleHidden.value != hidden) _capsuleHidden.value = hidden
    }

    fun toggleCapsuleHidden() {
        _capsuleHidden.value = !_capsuleHidden.value
    }

    private val _active = MutableStateFlow(false)
    /** True while the phone is landscape and a music session exists (playing or paused). */
    val active: StateFlow<Boolean> = _active.asStateFlow()

    @Synchronized
    fun onOrientation(isLandscape: Boolean) {
        if (landscape == isLandscape) return
        landscape = isLandscape
        _landscape.value = isLandscape
        recompute()
    }

    /** Dipanggil saat sesi musik muncul atau hilang (bukan saat play/pause/ganti lagu). */
    @Synchronized
    fun onMediaPresent(present: Boolean) {
        if (mediaPresent == present) return
        mediaPresent = present
        recompute()
    }

    private fun recompute() {
        val next = landscape && mediaPresent
        // Mode game mati: kosongkan cache lebar lirik kapsul game (lihat GameCapsuleSizing.clearMeasured).
        if (!next && _active.value) com.faris.island.island.GameCapsuleSizing.clearMeasured()
        _active.value = next
    }
}
