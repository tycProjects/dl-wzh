package com.faris.island.util

import java.io.IOException
import java.net.HttpURLConnection
import java.util.concurrent.ConcurrentHashMap

/**
 * STAGE224 (Bagian 4): registry koneksi HTTP aktif + deadline total.
 *
 * Masalah yang diselesaikan: pembatalan coroutine TIDAK memutus operasi I/O
 * HttpURLConnection yang sedang blokir (socket java.net bukan interruptible
 * channel, jadi thread interrupt dan coroutine cancellation sama-sama tidak
 * menghentikan read() yang menunggu data). Satu-satunya pemutus yang andal
 * adalah [HttpURLConnection.disconnect] terhadap koneksi yang sedang dipakai.
 *
 * Kontrak pemakaian:
 *  1. Setiap koneksi dibuat -> [track] sebelum request dikirim.
 *  2. finally -> [untrack] + disconnect (semua jalur sukses/gagal/batal).
 *  3. Loop baca memanggil [checkDeadline] tiap iterasi dengan deadline dari
 *     [newDeadline] — read timeout per-read BUKAN pengganti deadline total.
 *  4. Pembatalan pekerjaan (tombol Berhenti, hapus sesi, request baru) memanggil
 *     [cancelAll] -> disconnect semua koneksi terdaftar -> read yang blokir langsung
 *     melempar IOException dan coroutine keluar tanpa menunggu timeout normal.
 */
object HttpGate {

    private val active = ConcurrentHashMap.newKeySet<HttpURLConnection>()

    /** Daftarkan koneksi agar bisa diputus saat pekerjaan dibatalkan. */
    fun track(conn: HttpURLConnection) {
        active.add(conn)
    }

    /** Lepaskan koneksi dari registry (panggil di finally, sebelum/sesudah disconnect). */
    fun untrack(conn: HttpURLConnection) {
        active.remove(conn)
    }

    /**
     * Putuskan SEMUA koneksi yang sedang berjalan. Dipanggil ketika pekerjaan
     * pemiliknya dibatalkan (berhenti chat / hentikan agent / reset sesi).
     * Aman dipanggil berulang dan dari thread mana pun.
     */
    fun cancelAll() {
        val snapshot = active.toList()
        active.clear()
        for (conn in snapshot) {
            runCatching { conn.disconnect() }
        }
    }

    /** Deadline total baru (ms dari sekarang). */
    fun newDeadline(msFromNow: Long): Long = android.os.SystemClock.elapsedRealtime() + msFromNow

    /** Lempar [IOException] bila deadline total sudah terlewati. Dipanggil di loop baca. */
    fun checkDeadline(deadlineMs: Long) {
        if (deadlineMs > 0 && android.os.SystemClock.elapsedRealtime() > deadlineMs) {
            throw IOException("Deadline total permintaan tercapai.")
        }
    }
}
