package com.faris.island.core

/**
 * Pencarian baris lirik berdasarkan posisi pemutaran. Fungsi murni: tanpa state, tanpa Android API.
 * Dipakai oleh kapsul mode game. Daftar `lines` harus terurut menurut `timeMs` (urutan LRC / TTML).
 *
 * Catatan: panel expanded masih memakai logikanya sendiri di ExpandedIsland.lyricSlot. Menyatukannya ke sini
 * adalah langkah berikutnya (lihat LYRIC-CAPSULE-DESIGN.md bagian 4).
 */
object LyricTiming {
    /** Indeks baris terakhir yang mulainya <= [positionMs], atau -1 bila belum ada baris yang mulai. */
    fun lineIndexAt(lines: List<LyricLine>, positionMs: Long): Int {
        var lo = 0
        var hi = lines.size - 1
        var found = -1
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                found = mid
                lo = mid + 1
            } else {
                hi = mid - 1
            }
        }
        return found
    }

    /** Posisi (ms) saat baris berikutnya dimulai, atau null bila tidak ada baris setelah [positionMs]. */
    fun nextChangeAt(lines: List<LyricLine>, positionMs: Long): Long? {
        val next = lineIndexAt(lines, positionMs) + 1
        return lines.getOrNull(next)?.timeMs
    }
}
