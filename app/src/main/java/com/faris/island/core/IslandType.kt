package com.faris.island.core

import androidx.compose.ui.text.font.FontFamily

/**
 * Satu-satunya keluarga huruf di seluruh UI: font sistem (bawaan, sudah ada di perangkat, tanpa
 * memuat berkas font tambahan ke RAM). Tampilan penanda kecil diatur lewat ukuran, bobot, dan jarak huruf.
 */
object IslandType {
    val Body: FontFamily = FontFamily.Default
}
