package com.faris.island.core

/**
 * Saklar kebijakan build. Satu tempat untuk hal yang menyangkut lisensi.
 */
object BuildPolicy {
    /**
     * Lirik online (LRCLIB, Kugou, NetEase, BetterLyrics) aktif. Sumber-sumber ini tidak memiliki
     * lisensi tertulis untuk penggunaan komersial. Pemilik proyek memutuskan untuk tetap memakainya;
     * ubah ke false untuk mematikannya di build yang dijual.
     */
    const val ONLINE_LYRICS: Boolean = true
}
