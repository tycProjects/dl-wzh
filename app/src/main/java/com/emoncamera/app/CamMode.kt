package com.emoncamera.app

/** Mode kamera. Urutan = urutan tampil di pemilih mode. */
enum class CamMode(val label: String) {
    FOTO("FOTO"),
    POTRET("POTRET"),
    VIDEO("VIDEO"),
    PRO("PRO"),
    SELANG("SELANG WAKTU"),
    PANORAMA("PANORAMA"),
    GANDA("VIDEO GANDA")
}
