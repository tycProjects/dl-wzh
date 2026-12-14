package com.faris.island.core

import com.faris.island.data.IslandSettings

/**
 * Pengali kecepatan animasi island. Nilai pengaturan 1.0 dijalankan setara 1.4x.
 * Nilai yang tampil dan tersimpan di pengaturan tidak berubah; hanya kecepatan yang dipakai animasi.
 */
const val ANIMATION_SPEED_BOOST = 1.4f

/** Kecepatan animasi efektif dari nilai pengaturan. Batas atas 2.8 supaya pengaturan 2.0 tetap bisa dijalankan penuh. */
fun Float.motionSpeed(): Float = (this * ANIMATION_SPEED_BOOST).coerceIn(0.05f, 2.8f)

/** Pengaturan untuk gerak morph: landscape memakai kecepatan landscape sendiri, potret kecepatan island. */
fun IslandSettings.morphSpeedSettings(landscape: Boolean): IslandSettings =
    if (landscape) copy(animationSpeed = landscapeAnimationSpeed) else this
