package com.faris.island.island

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableLongStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.faris.island.core.Controls
import com.faris.island.core.DeviceProfile
import com.faris.island.core.IslandActivity
import com.faris.island.core.LyricLine
import com.faris.island.core.LyricTiming
import com.faris.island.core.ScreenState

/**
 * SATU sumber posisi pemutaran untuk seluruh komponen (panel expanded, kapsul compact, panel game).
 *
 * Sebelumnya setiap Composable menjalankan ticker `while(true)` miliknya sendiri — ExpandedIsland
 * dan GameIsland punya dua implementasi paralel yang sama-sama aktif saat morph, dan ticker
 * di-restart pada setiap push bus (kunci `media.position`). Sekarang:
 *
 *  1. Hanya ada satu ticker untuk satu sesi pemutaran, berbasis reference counting: komponen yang
 *     masuk Composition memanggil [rememberPlaybackPosition] (acquire), yang keluar melepasnya
 *     (release). Saat dua permukaan overlap di transisi, keduanya membaca State yang SAMA dan
 *     hanya satu loop yang hidup.
 *  2. Jangkar (anchor) dibaca SEKALI dari `PlaybackState` pemutar; setiap tick setelahnya adalah
 *     aritmetika biasa (tanpa panggilan Binder per tick).
 *  3. Push bus dengan posisi yang masih dekat dengan nilai hidup TIDAK me-restart apa pun
 *     (drift gate). Seek/pause/track-change langsung meng-anchor ulang.
 *  4. Pembaruan dijadwalkan tepat pada batas baris lirik berikutnya, jadi lirik tetap presisi
 *     tanpa polling cepat — strategi yang sama dengan ticker lama, kini dipakai bersama.
 *  5. Konsumen `lineOnly` (kapsul compact) tidak menambah pekerjaan: mereka hanya membaca State
 *     yang sama; loop berhenti total bila hanya tersisa konsumen lineOnly dan tidak ada baris
 *     lirik berikutnya.
 *
 * Loop mati saat: tidak ada konsumen, musik dijeda, layar mati ([ScreenState.awaitVisible]).
 */
object PlaybackClock {

    /** Posisi hidup (ms) yang dibagikan. Ditulis hanya dari main thread oleh ticker/seek. */
    private val pos = mutableLongStateOf(0L)

    /** State publik: konsumen membaca `.longValue` di dalam derivedStateOf/draw phase. */
    val positionState: LongState = pos

    /** Sesikunci lagu aktif (pemilik anchor). Berubah saat lagu berganti. */
    private var trackKey: String? = null
    private var basePos = 0L
    private var baseAt = 0L
    private var speed = 1f
    private var cap = Long.MAX_VALUE
    private var lyrics: List<LyricLine> = emptyList()
    private var duration = 0L

    /** Jumlah konsumen yang masih di Composition, dan bentuk kebutuhannya. */
    private var refs = 0
    private var fullRefs = 0
    private var playingRefs = 0

    private var job: Job? = null
    // Diagnostics are edge-triggered: repeated re-anchor calls with the same player
    // state must not generate log I/O at animation/recomposition frequency.
    private var lastLoggedAnchorPosition = Long.MIN_VALUE
    private var lastLoggedAnchorAt = 0L
    private var lastLoggedAnchorSpeed = Float.NaN
    private val scope by lazy { CoroutineScope(Dispatchers.Main.immediate + SupervisorJob() + kotlinx.coroutines.CoroutineExceptionHandler { _, e -> com.faris.island.util.IslandDiagnostics.recordError("PlaybackClock", "coroutine", e) }) }

    /** Pergeseran (ms) yang dianggap seek: di bawah ini push bus diabaikan (aritmetika cukup akurat). */
    private const val DRIFT_MS = 1_200L

    /** Seek UI yang belum dikonfirmasi pemutar. Selama aktif, posisi lama dari bus tidak boleh menimpanya. */
    private const val SEEK_HOLD_MS = 4_000L
    private var seekHoldTarget = -1L
    private var seekHoldFrom = -1L
    private var seekHoldUntil = 0L

    /** Kunci sesi kanonik untuk satu lagu. Dipakai semua pemanggil agar transisi antar-panel
     *  (portrait expanded ↔ game) tidak pernah dianggap "ganti lagu". */
    fun trackKeyOf(media: IslandActivity.Media): String =
        "${media.packageName}|${media.title}|${media.artist}|${media.album}|${media.duration}"

    /**
     * Posisi hidup saat ini bila sesi clock sedang berjalan (ada konsumen UI yang berlangganan),
     * atau null bila idle. Dipakai pemilik non-Compose (mis. service untuk one-shot batas baris
     * lirik) sebagai SATU-SATUNYA sumber posisi: null berarti jam idle — pemanggil menunda tugas
     * berbasis posisi, bukan menghitung posisi dengan estimator `position + (now - timestamp)`
     * lama (estimator itu sudah dihapus).
     */
    @Synchronized
    fun peekLivePosition(): Long? = if (refs > 0) pos.longValue else null

    /** Seed sinkron saat clock sedang kosong, agar frame pertama komponen baru tidak menampilkan
     *  posisi/lirik lagu sebelumnya. Tidak menulis saat sesi lain sedang berjalan. */
    @Synchronized
    fun peekSeed(key: String, seedPos: Long) {
        if (refs == 0 && trackKey != key) {
            trackKey = key
            pos.longValue = seedPos.coerceAtLeast(0L)
        }
    }

    /** Konsumen masuk Composition. [playing] = apakah pemutar sedang memutar (konsumen ini). */
    @Synchronized
    fun acquire(key: String, playing: Boolean, lineOnly: Boolean) {
        if (trackKey != key) {
            // Lagu baru (atau sesi pertama): anchor ulang dari pemutar.
            trackKey = key
            baseAt = 0L
        }
        refs++
        if (!lineOnly) fullRefs++
        if (playing) {
            playingRefs++
            startTicker()
        }
    }

    /** Konsumen keluar Composition. Ticker mati saat konsumen terakhir (atau konsumen "playing"
     *  terakhir) pergi. */
    @Synchronized
    fun release(playing: Boolean, lineOnly: Boolean) {
        refs = (refs - 1).coerceAtLeast(0)
        if (!lineOnly) fullRefs = (fullRefs - 1).coerceAtLeast(0)
        if (playing) {
            playingRefs = (playingRefs - 1).coerceAtLeast(0)
            if (playingRefs == 0) stopTicker()
        }
        if (refs == 0) {
            stopTicker()
            // The final Compose consumer has left. Do not retain the previous track's
            // timestamped lyric list (which can be large) for the lifetime of the process.
            // Keep only the last scalar position; the next consumer seeds the clock from
            // the current media session before subscribing.
            trackKey = null
            lyrics = emptyList()
            duration = 0L
            cap = Long.MAX_VALUE
            basePos = pos.longValue.coerceAtLeast(0L)
            baseAt = SystemClock.elapsedRealtime()
            speed = 1f
        }
    }

    /** Refresh parameter pada setiap recomposition: lirik/durasi baru, seed posisi baru.
     *  Panggilan ini murah dan hanya bekerja saat ada perubahan nyata. */
    @Synchronized
    fun updateParams(key: String, seedPos: Long, durationMs: Long, lines: List<LyricLine>) {
        if (trackKey != key) {
            // Ganti lagu di tengah jalan (mis. konsumen lama belum sempat lepas): seed langsung.
            trackKey = key
            lyrics = lines
            duration = durationMs
            cap = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
            basePos = seedPos.coerceAtLeast(0L)
            baseAt = SystemClock.elapsedRealtime()
            pos.longValue = basePos
            job?.cancel()
            job = null
            if (playingRefs > 0 && refs > 0) startTicker()
            return
        }
        if (seekHoldTarget >= 0L) {
            val now = SystemClock.elapsedRealtime()
            // Pemutar sudah sampai di target, sudah bergerak dari posisi sebelum seek (ia melapor sendiri),
            // atau batas waktu habis: kembali ke sinkronisasi biasa dengan posisi dari pemutar.
            val reached = kotlin.math.abs(seedPos - seekHoldTarget) <= DRIFT_MS
            val moved = kotlin.math.abs(seedPos - seekHoldFrom) > DRIFT_MS
            if (now >= seekHoldUntil || reached || moved) {
                seekHoldTarget = -1L
            } else {
                // Posisi bus masih posisi lama. Tahan: bar tetap di target seek, tidak melompat balik.
                lyrics = lines
                duration = durationMs
                cap = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
                return
            }
        }
        val lyricsChanged = lines != lyrics
        lyrics = lines
        duration = durationMs
        cap = durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        if (playingRefs == 0) {
            // Paused: bus adalah satu-satunya sumber kebenaran, tulis persis (murah, jarang).
            if (seedPos != pos.longValue) pos.longValue = seedPos.coerceAtLeast(0L)
        } else {
            if (kotlin.math.abs(seedPos - pos.longValue) > DRIFT_MS) {
                // Seek (dari notifikasi/pemutar) atau ganti lagu saat clock masih hidup (morph):
                // anchor ulang DAN tulis posisi sekarang, agar frame pertama tidak menampilkan
                // posisi lagu/posisi lama (dulu efek lama selalu seed `livePos = media.position`).
                reanchor(seedPos)
                pos.longValue = basePos
                rearmTicker()
            }
            // Rekonsiliasi: ticker lineOnly yang sudah selesai (break karena lirik habis) harus
            // hidup lagi bila ada seek mundur / lirik baru tiba.
            if (job?.isActive != true) {
                // Ticker sudah berhenti (mis. lirik masih kosong saat lagu mulai, lalu lirik tiba).
                // Anchor ulang dari posisi bus. Tanpa ini ticker lanjut dari basePos lama, sehingga
                // baris lirik tertinggal dari posisi sebenarnya sampai ada seek.
                reanchor(seedPos)
                pos.longValue = basePos
                startTicker()
            } else if (lyricsChanged) {
                // Lirik baru tiba saat ticker sedang tidur menunggu baris lama: bangunkan ulang.
                rearmTicker()
            }
        }
    }

    /** Seek dari UI (scrub/tap progres). Posisi tampil instan, ticker melanjutkan dari titik baru. */
    @Synchronized
    fun seek(ms: Long) {
        seekHoldFrom = pos.longValue
        pos.longValue = ms.coerceAtLeast(0L)
        seekHoldTarget = pos.longValue
        seekHoldUntil = SystemClock.elapsedRealtime() + SEEK_HOLD_MS
        if (job?.isActive == true) {
            basePos = pos.longValue
            baseAt = SystemClock.elapsedRealtime()
            rearmTicker()
        }
    }

    /** Baca satu anchor dari clock pemutar (satu panggilan Binder per re-anchor, bukan per tick).
     *  Tanpa anchor hidup: [seedPos] dipakai bila diberikan (>= 0), kalau tidak, anchor lama
     *  dipertahankan dan hanya timestamp reset — posisi tidak pernah melompat ke 0. */
    private fun reanchor(seedPos: Long = -1L) {
        val anchor = Controls.cachedPlaybackState()
            ?.takeIf { it.state == android.media.session.PlaybackState.STATE_PLAYING }
        if (anchor != null) {
            basePos = anchor.position
            baseAt = anchor.lastPositionUpdateTime
            speed = anchor.playbackSpeed.takeIf { it > 0f } ?: 1f
            // Catat hanya anchor yang benar-benar berubah secara material, maksimal sekali
            // per 5 detik. Posisi live per frame bukan peristiwa diagnostik.
            val now = SystemClock.elapsedRealtime()
            val changed = lastLoggedAnchorPosition == Long.MIN_VALUE ||
                kotlin.math.abs(anchor.position - lastLoggedAnchorPosition) >= 1_000L ||
                anchor.playbackSpeed != lastLoggedAnchorSpeed
            if (changed && now - lastLoggedAnchorAt >= 5_000L) {
                lastLoggedAnchorPosition = anchor.position
                lastLoggedAnchorSpeed = anchor.playbackSpeed
                lastLoggedAnchorAt = now
                com.faris.island.util.IslandDiagnostics.recordLazy("LYRIC_ANCHOR") {
                    "pos=${anchor.position} mod1000=${anchor.position % 1000} seedPos=$seedPos speed=$speed"
                }
            }
        } else if (seedPos >= 0L) {
            basePos = seedPos.coerceAtLeast(0L)
            baseAt = SystemClock.elapsedRealtime()
            speed = 1f
        } else {
            baseAt = SystemClock.elapsedRealtime()
        }
    }

    private fun startTicker(anchor: Boolean = true) {
        if (job?.isActive == true || refs <= 0 || playingRefs <= 0) return
        if (anchor) reanchor()
        // LAZY ensures `job` is assigned before the coroutine can reach its first suspension.
        // The explicit ref guards are a second line of defence if lifecycle cancellation races
        // with a visibility wake-up.
        val ticker = scope.launch(start = CoroutineStart.LAZY) {
            try {
                while (refs > 0 && playingRefs > 0) {
                    ScreenState.awaitVisible()
                    if (refs <= 0 || playingRefs <= 0) break
                val elapsed = (SystemClock.elapsedRealtime() - baseAt).coerceAtLeast(0L)
                val newPos = (basePos + (elapsed * speed).toLong()).coerceIn(0L, cap)
                if (newPos != pos.longValue) pos.longValue = newPos
                val nextLineAt = LyricTiming.nextChangeAt(lyrics, newPos)
                if (fullRefs == 0) {
                    // Hanya konsumen lineOnly yang tersisa: bangun hanya di batas baris berikutnya,
                    // dan berhenti total bila tidak ada baris lagi (tanpa loop kosong).
                    if (nextLineAt == null) break
                    delay(((nextLineAt - newPos) / speed).toLong().coerceAtLeast(50L))
                    continue
                }
                // Teks waktu berubah tiap detik dan bar progres <= 2 px per detik: tidur sampai
                // detik berikutnya ATAU baris lirik berikutnya, mana yang lebih dulu.
                val toSecond = ((1000L - newPos % 1000L) / speed).toLong()
                val untilLine = if (nextLineAt != null) ((nextLineAt - newPos) / speed).toLong() else Long.MAX_VALUE
                    // Posisi diperbarui tiap 500 ms (tidak lebih lambat), atau lebih cepat bila detik/lirik berikutnya.
                    delay(minOf(toSecond, untilLine, DeviceProfile.positionTickMs).coerceAtLeast(50L))
                }
            } finally {
                if (job === currentCoroutineContext()[Job]) job = null
            }
        }
        job = ticker
        ticker.start()
    }

    /** Bangunkan ulang ticker. Ticker lineOnly tidur sampai baris lirik berikutnya; tanpa dibangunkan
     *  ulang, seek atau lirik yang baru tiba baru terlihat setelah tidur itu habis (bisa puluhan detik). */
    private fun rearmTicker() {
        job?.cancel()
        job = null
        startTicker(anchor = false)
    }

    private fun stopTicker() {
        job?.cancel()
        job = null
    }
}

/**
 * Satu-satunya cara Composable membaca posisi pemutaran. Mengembalikan State bersama;
 * jangan membuat ticker sendiri di Composable lain.
 *
 * Kunci efek sengaja TIDAK memuat `seedPos`: push posisi bus (tiap ~1,5 s) hanya me-refresh
 * parameter lewat [PlaybackClock.updateParams] (drift-gated), bukan me-restart loop.
 */
@Composable
fun rememberPlaybackPosition(
    trackKey: String,
    playing: Boolean,
    seedPos: Long,
    duration: Long,
    lyrics: List<LyricLine>,
    lineOnly: Boolean,
): LongState {
    PlaybackClock.peekSeed(trackKey, seedPos)
    DisposableEffect(trackKey, playing, lineOnly) {
        PlaybackClock.acquire(trackKey, playing, lineOnly)
        onDispose { PlaybackClock.release(playing, lineOnly) }
    }
    SideEffect { PlaybackClock.updateParams(trackKey, seedPos, duration, lyrics) }
    return PlaybackClock.positionState
}
