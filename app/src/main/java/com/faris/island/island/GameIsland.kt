package com.faris.island.island

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import kotlin.math.sin
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.faris.island.core.Controls
import com.faris.island.core.IslandActivity
import com.faris.island.core.LyricTiming
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt


/** Lebar minimum panel expand game. Lihat [GameCapsuleSizing.expandedWidthDp]. */
internal const val GAME_EXPANDED_MIN_DP = 576

/** Jari-jari lekukan tajam di kedua sudut atas panel expand game (kesan menjuntai dari tepi atas layar). */
internal const val GAME_EAR_DP = 12

private val GameHeartRed = Color(0xFFFF4D5E)

/** Shared, allocation-light width policy used by both the Compose capsule and WindowManager bounds. */
internal object GameCapsuleSizing {
    private var memoKey: String? = null
    private var memoWidthDp = 0
    private var laneKey: String? = null
    private var laneDpValue = 0
    private var laneSongKey: String? = null
    private const val SHRINK_HYSTERESIS_DP = 24

    /** Faktor pengaman estimasi glyph, hanya untuk frame pertama sebelum lebar terukur tersedia.
     *  shortcut: estimasi dipakai sampai layout pertama; baris yang terpotong (lebar mentok lane) tidak dicatat. */
    private const val TEXT_WIDTH_FACTOR = 1.12f

    /** Lebar teks terukur (dp) per baris, diisi dari layout (TextMeasurer). LRU 64 entri agar RAM tetap kecil. */
    private val measuredDp = object : LinkedHashMap<String, Int>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Int>?) = size > 64
    }
    /** Naik hanya saat nilai terukur berubah, agar kapsul recompose sekali per perubahan lebar. */
    private val measuredTick = androidx.compose.runtime.mutableIntStateOf(0)
    private var needTick = -1

    /** Lagu yang cache-nya sedang dipegang. Ganti lagu = cache lagu lama dikosongkan (bebas RAM). */
    private var measuredSong: String? = null

    @Synchronized
    private fun useSong(id: String?) {
        if (id == measuredSong) return
        measuredSong = id
    }

    /** Sudah terukur untuk lagu ini? Dipakai agar baris yang sama tidak diukur ulang (hemat CPU). */
    @Synchronized
    fun isMeasured(songId: String, line: String, fontSp: Float, codeStyle: Boolean): Boolean =
        songId == measuredSong && measuredDp.containsKey("$codeStyle|$fontSp|$line")

    /** Dipanggil saat mode game mati: kosongkan cache agar tidak ada sisa di memori. */
    @Synchronized
    fun clearMeasured() {
        measuredSong = null
        measuredDp.clear()
    }

    /** Dipanggil dari UI setelah layout: simpan lebar teks sebenarnya (dp) untuk baris ini. */
    @Synchronized
    fun recordMeasured(songId: String, line: String, fontSp: Float, codeStyle: Boolean, textDp: Float) {
        useSong(songId)
        val v = textDp.roundToInt() + 2
        val key = "$codeStyle|$fontSp|$line"
        if (measuredDp[key] == v) return
        measuredDp[key] = v
        measuredTick.intValue++
    }

    /** Cadangan (dp) di atas perhitungan, supaya baris terpanjang tidak pas-pasan lalu terpotong. */
    private const val TEXT_SAFETY_DP = 6
    private const val ADAPTIVE_BASE_RATIO = 0.58f
    private const val MIN_TEXT_BREATHING_DP = 32

    /** Font lirik di kapsul compact (sp). Rumus yang sama dengan innerFont di GameCapsule. */
    fun innerFontSp(compactHeightDp: Float, uiScale: Float): Float =
        (compactHeightDp * 0.46f * uiScale).coerceIn(12f, 24f * uiScale.coerceAtLeast(1f))

    /**
     * Ruang di luar teks dalam kapsul compact (dp): padding kiri-kanan, artwork, dua jarak, dan equalizer.
     * Rumusnya sama dengan GameCapsule, sehingga lebar kapsul selalu menyisakan ruang untuk teks.
     */
    fun chromeDp(compactHeightDp: Float, uiScale: Float): Int {
        val sidePad = (compactHeightDp * 0.66f).coerceIn(12f, 22f)
        val gap = (compactHeightDp * 0.20f).coerceIn(3.5f, 7f)
        val eq = (compactHeightDp * 0.55f).coerceIn(13f, 26f)
        val art = compactArtDp(compactHeightDp, uiScale)
        // Ruang pixel ikut dihitung (sama dengan ukuran pixel di lajur lirik), agar lirik tidak tertimpa.
        val pixel = if (CompanionTuning.pixelEnabled) (compactHeightDp * 0.72f).coerceIn(13f, 22f) * 1.25f + 6f else 0f
        return (2f * sidePad + art + 2f * gap + eq + pixel).toInt() + TEXT_SAFETY_DP
    }

    /** Perkiraan lebar teks (dp) satu baris lirik pada ukuran font [fontSp]. Tanpa TextMeasurer, tanpa alokasi bitmap. */
    fun textNeedDp(line: String, fontSp: Float = 14f): Int {
        var units = 0f
        line.codePoints().forEach { cp ->
            units += when {
                Character.isWhitespace(cp) -> 0.34f
                cp >= 0x2E80 -> 1.0f
                cp in 0x0041..0x005A -> 0.62f
                cp in 0x0061..0x007A -> 0.52f
                cp in 0x0030..0x0039 -> 0.56f
                else -> 0.48f
            }
        }
        return (units * fontSp * TEXT_WIDTH_FACTOR).toInt()
    }

    /** Lebar efektif dasar setelah skala adaptif diterapkan pada nilai slider. */
    fun adaptiveBaseWidthDp(configuredDp: Int): Int =
        (configuredDp.coerceIn(160, 400) * ADAPTIVE_BASE_RATIO).roundToInt().coerceIn(160, 232)

    /** Lebar teks gaya kode: font monospace, 0,6 em per karakter, dari teks yang tampil (termasuk tanda kurung). */
    fun codeTextNeedDp(line: String, fontSp: Float): Int =
        (CodeLyric.display(line).length * 0.6f * fontSp * TEXT_WIDTH_FACTOR).toInt()

    @Synchronized
    fun lineNeedDp(line: String, compactHeightDp: Float, uiScale: Float): Int {
        val font = innerFontSp(compactHeightDp, uiScale)
        val code = CodeLyricStyle.enabled
        val text = measuredDp["$code|$font|$line"]
            ?: if (code) codeTextNeedDp(line, font) else textNeedDp(line, font)
        return text + chromeDp(compactHeightDp, uiScale)
    }

    /** Lebar kapsul adaptif: memakai dasar ringkas, tumbuh mengikuti lirik, dan dibatasi lebar layar. */
    fun widthDp(
        line: String,
        configuredDp: Int,
        screenWidthDp: Int,
        compactHeightDp: Float = 30f,
        uiScale: Float = 1f,
    ): Int {
        val physicalMax = (screenWidthDp - 16).coerceAtLeast(120)
        // The width slider is a comfortable base, not a hard minimum. The old implementation
        // treated 330 dp as a floor, so even a one-word lyric kept a wide capsule. The slider now
        // contributes a compact 58% base; the capsule grows only when the lyric needs more room.
        val configuredBase = adaptiveBaseWidthDp(configuredDp)
        val safeBase = maxOf(configuredBase, chromeDp(compactHeightDp, uiScale) + MIN_TEXT_BREATHING_DP)
        return maxOf(safeBase, lineNeedDp(line, compactHeightDp, uiScale)).coerceAtMost(physicalMax)
    }

    /**
     * Lebar lane (jendela gambar) untuk satu lagu: baris terpanjang lagu itu (termasuk artwork dan
     * equalizer), dibatasi layar. Dihitung sekali per lagu, sehingga lane tidak bergeser saat lirik berganti.
     */
    fun songLaneDp(
        media: IslandActivity.Media?,
        configuredDp: Int,
        screenWidthDp: Int,
        compactHeightDp: Float = 30f,
        uiScale: Float = 1f,
    ): Int {
        useSong(media?.id)
        val base = expandedWidthDp(configuredDp, screenWidthDp)
        val settingsKey = "$configuredDp|$screenWidthDp|$compactHeightDp|$uiScale|${CodeLyricStyle.enabled}|${CompanionTuning.pixelEnabled}"
        if (settingsKey != laneKey) {
            laneKey = settingsKey
            laneSongKey = null
            laneDpValue = base
        }
        if (media == null) return laneDpValue
        // Lane hanya boleh TUMBUH selama pengaturan sama: ganti lagu tidak lagi mengubah ukuran
        // jendela gambar (yang membuat kapsul berkedip). Dihitung ulang saat lirik lagu baru tiba.
        val songKey = "${media.id}|${media.lyrics.size}|${measuredTick.intValue}"
        if (songKey != laneSongKey) {
            laneSongKey = songKey
            var widest = 0
            for (l in media.lyrics) {
                val t = l.text
                if (t.isNotBlank()) widest = maxOf(widest, lineNeedDp(t, compactHeightDp, uiScale))
            }
            laneDpValue = maxOf(laneDpValue, base, minOf(widest, screenWidthDp - 16))
        }
        return laneDpValue
    }

    // Cache baris lirik: lebar hanya dihitung ulang saat indeks baris, lagu, atau pengaturan berubah.
    private var needIdx = -2
    private var needId: String? = null
    private var needLyricCount = -1
    private var needCfg = -1
    private var needScreen = -1
    private var needH = -1f
    private var needScale = -1f
    private var needCodeStyle = false
    private var needPixel = true
    private var needLane = 0

    /**
     * Sumber tunggal posisi putar untuk lebar kapsul: jam live yang juga dipakai UI.
     * UI dan service HARUS memakai sumber yang sama, karena keduanya berbagi cache [widthFor].
     */
    fun livePositionMs(): Long = PlaybackClock.positionState.longValue

    /**
     * Lebar kapsul game untuk posisi putar [positionMs]. Memakai baris aktif DAN berikutnya: kapsul melebar
     * sebelum baris panjang tampil. Naik langsung; turun hanya jika selisihnya minimal [SHRINK_HYSTERESIS_DP],
     * sehingga kembali ke pengaturan setelah baris panjang selesai tanpa bergetar.
     *
     * Pemanggil di UI meneruskan posisi LIVE (PlaybackClock), bukan snapshot media yang bisa tertinggal.
     */
    fun widthFor(
        media: IslandActivity.Media?,
        configuredDp: Int,
        screenWidthDp: Int,
        positionMs: Long = media?.position ?: 0L,
        compactHeightDp: Float = 30f,
        uiScale: Float = 1f,
    ): Int {
        useSong(media?.id)
        if (media == null) return widthDp("", configuredDp, screenWidthDp, compactHeightDp, uiScale)
        val idx = LyricTiming.lineIndexAt(media.lyrics, positionMs)
        val tick = measuredTick.intValue
        if (tick != needTick || idx != needIdx || media.id != needId || media.lyrics.size != needLyricCount ||
            configuredDp != needCfg || screenWidthDp != needScreen || compactHeightDp != needH || uiScale != needScale ||
            CodeLyricStyle.enabled != needCodeStyle || CompanionTuning.pixelEnabled != needPixel
        ) {
            needTick = tick
            needIdx = idx
            needId = media.id
            needLyricCount = media.lyrics.size
            needCfg = configuredDp
            needScreen = screenWidthDp
            needH = compactHeightDp
            needScale = uiScale
            needCodeStyle = CodeLyricStyle.enabled
            needPixel = CompanionTuning.pixelEnabled
            val current = media.lyrics.getOrNull(idx)?.text?.takeIf { it.isNotBlank() } ?: media.title
            val next = media.lyrics.getOrNull(idx + 1)?.text?.takeIf { it.isNotBlank() } ?: current
            val need = maxOf(
                widthDp(current, configuredDp, screenWidthDp, compactHeightDp, uiScale),
                widthDp(next, configuredDp, screenWidthDp, compactHeightDp, uiScale),
            )
            val key = "${media.id}|$configuredDp|$screenWidthDp|$compactHeightDp|$uiScale|${CodeLyricStyle.enabled}|${CompanionTuning.pixelEnabled}"
            if (key != memoKey) {
                memoKey = key
                memoWidthDp = need
            } else if (need > memoWidthDp) {
                memoWidthDp = need
            } else if (need < memoWidthDp - SHRINK_HYSTERESIS_DP) {
                memoWidthDp = need
            }
            // Lane dihitung di sini (bukan tiap tick): hanya berubah saat indeks/lagu/pengaturan berubah.
            needLane = songLaneDp(media, configuredDp, screenWidthDp, compactHeightDp, uiScale)
        }
        return minOf(memoWidthDp, needLane)
    }

    /**
     * Compact game height is an explicit user setting, independent from the device cutout.
     * Both compact shapes use the same vertical control so the setting behaves predictably.
     */
    fun compactHeightDp(configuredHeightDp: Int): Int =
        configuredHeightDp.coerceIn(16, 72)

    /**
     * Diameter foto album bulat di kapsul compact game (dp). Indikator notifikasi memakai angka
     * yang sama persis, jadi keduanya selalu sama besar.
     */
    fun compactArtDp(compactHeightDp: Float, uiScale: Float): Float =
        ((compactHeightDp * 0.90f * uiScale).coerceIn(18f, 64f * uiScale.coerceAtLeast(1f)) - 1f).coerceAtLeast(16f)

    /** Padding kiri-kanan kartu expand game (8 dp tiap sisi) ditambah cadangan kecil. */
    private const val EXPANDED_LYRIC_PAD_DP = 20

    /**
     * Lebar kartu expand agar lirik aktif muat dalam dua baris. Hanya melebar bila lirik tidak muat dua baris
     * pada [baseDp]; saat lirik sudah pendek, kembali ke [baseDp]. Dibatasi lebar layar.
     */
    fun expandedFitWidthDp(
        media: IslandActivity.Media?,
        baseDp: Int,
        screenWidthDp: Int,
        positionMs: Long,
        uiScale: Float,
    ): Int {
        if (media == null) return baseDp
        val line = media.lyrics.getOrNull(LyricTiming.lineIndexAt(media.lyrics, positionMs))
            ?.text?.takeIf { it.isNotBlank() } ?: return baseDp
        val fontSp = (18f * uiScale).coerceIn(13f, 24f * uiScale.coerceAtLeast(1f))
        val oneLineDp = if (CodeLyricStyle.enabled) codeTextNeedDp(line, fontSp) else textNeedDp(line, fontSp)
        val twoLinesDp = (oneLineDp + TEXT_SAFETY_DP + 1) / 2 + EXPANDED_LYRIC_PAD_DP
        return maxOf(baseDp, twoLinesDp).coerceAtMost((screenWidthDp - 24).coerceAtLeast(baseDp))
    }

    /**
     * Expanded game width follows the compact width setting: 1.72x of it. Below
     * [GAME_EXPANDED_MIN_DP] the transport row (5 buttons of 48 dp each, required by the touch-target
     * rule) no longer fits in the left column, so the floor wins over the 1.72x ratio there.
     * The physical display plus 12dp side margins remains the hard limit.
     * Column math: left = (W - 36 pad - 2 divider - 24 wave) / 2 >= 240 dp  =>  W >= 542 dp.
     */
    fun expandedWidthDp(configuredCapsuleWidthDp: Int, screenWidthDp: Int): Int {
        val safeMax = (screenWidthDp - 24).coerceAtLeast(180)
        val scaled = (configuredCapsuleWidthDp.coerceIn(160, 400) * 1.72f).toInt()
        return scaled.coerceAtLeast(GAME_EXPANDED_MIN_DP).coerceAtMost(safeMax)
    }

    /** The expanded card grows proportionally with the configured compact capsule height. */
    fun expandedHeightDp(configuredCompactHeightDp: Int): Int =
        (configuredCompactHeightDp.coerceIn(16, 72) * 2.9f).toInt().coerceIn(136, 210)

    /**
     * Panel game menempel di tepi atas layar, sama seperti kapsul notch. Offset pengaturan portrait
     * tidak berlaku untuk mode game, sehingga tidak ada celah di atas panel.
     */
    @Suppress("UNUSED_PARAMETER")
    fun expandedOffsetDp(configuredOffsetDp: Int): Int = 0
}

/**
 * Posisi pemutaran untuk kapsul dan panel mode game.
 *
 * Sejak PlaybackClock, fungsi ini hanya MEMBERLANGGAN jam bersama — tidak ada lagi loop
 * `while(true)` lokal di sini. Dengan begitu kapsul compact game dan panel expanded tidak pernah
 * menjalankan dua ticker paralel saat morph: keduanya membaca State yang sama, dan loop tunggal
 * milik PlaybackClock otomatis mati saat musik dijeda / tidak ada konsumen / layar mati.
 * Bangun tepat di awal baris lirik berikutnya tetap dijamin oleh PlaybackClock.
 */
@Composable
internal fun rememberLivePosition(media: IslandActivity.Media, enabled: Boolean, lineOnly: Boolean = false): State<Long> {
    return com.faris.island.island.rememberPlaybackPosition(
        trackKey = com.faris.island.island.PlaybackClock.trackKeyOf(media),
        playing = enabled && media.isPlaying,
        seedPos = media.position,
        duration = media.duration,
        lyrics = media.lyrics,
        lineOnly = lineOnly,
    )
}

/**
 * One short, clipped text transition shared by compact and expanded game lyrics.
 * It animates only the lyric text layer; no per-frame timer, bitmap, blur, or shader is created.
 */
/**
 * Teks dengan garis hitam tegas di sekeliling huruf: lapisan stroke hitam digambar di bawah lapisan isi.
 * Lebar stroke 2.5 dp (setengahnya keluar dari huruf), sehingga garis terlihat sekitar 1.25 dp.
 */
@Composable
private fun GameOutlinedText(
    text: String,
    color: Color,
    style: TextStyle,
    modifier: Modifier = Modifier,
    outline: Boolean = false,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null,
    fontSize: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    lineHeight: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    onTextLayout: ((androidx.compose.ui.text.TextLayoutResult) -> Unit)? = null,
    /** false = lebar teks mengikuti isinya (dipakai agar pixel bisa menempel di ujung lirik). */
    fillWidth: Boolean = true,
    annotated: androidx.compose.ui.text.AnnotatedString? = null,
) {
    val shown = annotated ?: androidx.compose.ui.text.AnnotatedString(text)
    val strokePx = with(androidx.compose.ui.platform.LocalDensity.current) { 2.5.dp.toPx() }
    val textModifier = if (fillWidth) Modifier.fillMaxWidth() else Modifier
    Box(modifier) {
        if (outline) {
            Text(
                text = androidx.compose.ui.text.AnnotatedString(shown.text),
                modifier = textModifier,
                color = Color.Black,
                maxLines = maxLines,
                overflow = overflow,
                textAlign = textAlign,
                style = style.copy(
                    drawStyle = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = strokePx,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round,
                    ),
                    shadow = null,
                ),
                fontSize = fontSize,
                lineHeight = lineHeight,
                fontWeight = fontWeight,
            )
        }
        Text(
            text = shown,
            modifier = textModifier,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign,
            style = style.copy(shadow = null),
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = fontWeight,
            onTextLayout = onTextLayout ?: {},
        )
    }
}

@Composable
private fun GameLyricText(
    text: String,
    modifier: Modifier = Modifier,
    /** Efek ketik ala VS Code (hanya untuk gaya lirik kode). Dimatikan untuk baris yang sudah lewat. */
    typeIn: Boolean = false,
    /** Tinggi slot tetap. Tanpa ini, baris yang berganti jumlah barisnya menggeser baris lain. */
    slotHeight: androidx.compose.ui.unit.Dp? = null,
    /** Auto-fit: ukuran awal (sp). Font turun sampai muat, teks dibungkus, tidak pernah dipotong. */
    fitBaseSp: Float? = null,
    fitMinSp: Float = 12f,
    color: Color = Color.White,
    maxLines: Int = 1,
    textAlign: TextAlign = TextAlign.Center,
    style: TextStyle = MaterialTheme.typography.bodyMedium,
    fontSize: androidx.compose.ui.unit.TextUnit = androidx.compose.ui.unit.TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    /** Cahaya lembut di sekitar huruf (warna aksen). Statis: digambar bersama teks, tanpa animasi. */
    glow: Color? = null,
    letterSpacingSp: Float = 0f,
    /** Garis hitam tipis menggantikan glow agar huruf putih tetap terbaca. */
    outline: Boolean = false,
    /** false = lebar teks mengikuti isinya, bukan mengisi lajur. */
    fillWidth: Boolean = true,
    /** Dipanggil dengan lebar teks yang sebenarnya (px) setiap hasil layout berubah. */
    onLineWidth: ((Float) -> Unit)? = null,
) {
    // Gulir ke atas dan dipotong di slot (clipToBounds), jadi baris lama dan baru tidak menumpuk.
    AnimatedContent(
        targetState = text,
        modifier = (if (slotHeight != null) modifier.height(slotHeight) else modifier).clipToBounds(),
        contentAlignment = Alignment.Center,
        transitionSpec = {
            // Gulir ke atas: baris baru masuk dari bawah, baris lama keluar ke atas, di tempat yang sama.
            (slideInVertically(islandTween(280, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(islandTween(280))) togetherWith
                (slideOutVertically(islandTween(280, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(islandTween(200)))
        },
        label = "gameLyricTransition",
    ) { line ->
        val base = fitBaseSp ?: 14f
        val codeMode = CodeLyricStyle.enabled
        // Ukur dengan lebar penuh + sel kursor, jadi font tidak mengecil saat kursor muncul.
        val annotatedLine = remember(line, codeMode) { if (codeMode) withCaretCell(CodeLyric.annotate(line)) else null }
        val typedLine = rememberCodeTypedLine(line, enabled = codeMode && typeIn)
        // Gaya kode selalu memakai bobot 400 (Normal), di semua tempat: capsule, panel expand, dan
        // lirik sebelum/sesudah. Bobot ExtraBold/SemiBold hanya berlaku untuk lirik biasa.
        val effWeight: FontWeight? = if (codeMode) FontWeight.Normal else fontWeight
        val resolvedStyle = remember(style, outline, glow, letterSpacingSp, codeMode, effWeight) {
            style.copy(
                shadow = if (outline || glow == null || com.faris.island.core.DeviceProfile.lowEndRender) null
                    else androidx.compose.ui.graphics.Shadow(color = glow.copy(alpha = 0.40f), offset = Offset(0f, 1f), blurRadius = 4f),
                letterSpacing = letterSpacingSp.sp,
                fontFamily = if (codeMode) androidx.compose.ui.text.font.FontFamily.Monospace else style.fontFamily,
                fontWeight = effWeight ?: style.fontWeight,
            )
        }
        val textMeasurer = androidx.compose.ui.text.rememberTextMeasurer()
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            val maxW = constraints.maxWidth
            val maxH = constraints.maxHeight
            val fittedSp = remember(line, annotatedLine, base, fitMinSp, maxLines, maxW, maxH, resolvedStyle) {
                if (maxW <= 0) base
                else {
                    var candidate = base
                    val boxConstraints = androidx.compose.ui.unit.Constraints(
                        maxWidth = maxW,
                        maxHeight = if (maxH > 0 && maxH != androidx.compose.ui.unit.Constraints.Infinity) maxH else androidx.compose.ui.unit.Constraints.Infinity
                    )
                    while (candidate > fitMinSp) {
                        val res = if (annotatedLine != null) {
                            textMeasurer.measure(
                                text = annotatedLine,
                                style = resolvedStyle.copy(fontSize = candidate.sp, lineHeight = (candidate * 1.28f).sp),
                                maxLines = maxLines,
                                overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
                                constraints = boxConstraints
                            )
                        } else {
                            textMeasurer.measure(
                                text = line,
                                style = resolvedStyle.copy(fontSize = candidate.sp, lineHeight = (candidate * 1.28f).sp),
                                maxLines = maxLines,
                                overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
                                constraints = boxConstraints
                            )
                        }
                        if (!res.didOverflowHeight && !res.didOverflowWidth) break
                        candidate = (candidate - 0.5f).coerceAtLeast(fitMinSp)
                    }
                    candidate
                }
            }
            GameOutlinedText(
                text = line,
                annotated = typedLine ?: annotatedLine,
                color = color,
                style = resolvedStyle,
                outline = outline,
                maxLines = maxLines,
                overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
                textAlign = textAlign,
                fontSize = fittedSp.sp,
                lineHeight = (fittedSp * 1.28f).sp,
                fontWeight = effWeight,
                fillWidth = fillWidth,
                onTextLayout = { r ->
                    if (r.lineCount > 0) onLineWidth?.invoke(r.getLineRight(0) - r.getLineLeft(0))
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * Kapsul mode game: pil OLED-black solid, satu baris lirik di tengah, ikon kecil di kiri, equalizer di kanan.
 * Judul lagu tidak ditampilkan di sini; judul ada di panel expand.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun GameCapsule(
    media: IslandActivity.Media,
    widthDp: Dp,
    heightDp: Dp,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    /** Tekan dua kali = pause/putar lagu. Tap tunggal tetap membuka panel expand. */
    onDoubleTap: (() -> Unit)? = null,
    /** Geser horizontal di kapsul: true = lagu berikutnya, false = sebelumnya. */
    onSwipeTrack: ((Boolean) -> Unit)? = null,
    uiScale: Float = 1f,
) {
    // Posisi hanya dibaca di dalam derivedStateOf: kapsul hanya recompose saat baris lirik berganti,
    // bukan setiap tick posisi.
    val posState = rememberLivePosition(media, enabled = media.isPlaying, lineOnly = true)
    val line by remember(media.lyrics, media.title, media.artist) {
        androidx.compose.runtime.derivedStateOf {
            val idx = LyricTiming.lineIndexAt(media.lyrics, posState.value)
            media.lyrics.getOrNull(idx)?.text?.takeIf { it.isNotBlank() } ?: media.title
        }
    }
    // Baris berikutnya: lebarnya diukur di awal agar kapsul sudah melebar sebelum baris panjang tampil.
    val nextLine by remember(media.lyrics, media.title, media.artist) {
        androidx.compose.runtime.derivedStateOf {
            val idx = LyricTiming.lineIndexAt(media.lyrics, posState.value)
            media.lyrics.getOrNull(idx + 1)?.text?.takeIf { it.isNotBlank() }.orEmpty()
        }
    }
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    val measureDensity = androidx.compose.ui.platform.LocalDensity.current.density
    val codeNow = CodeLyricStyle.enabled
    val fontNow = GameCapsuleSizing.innerFontSp(heightDp.value, uiScale)
    // Ukur tanpa batas lebar (tidak terpotong), sama gaya dengan lirik di kapsul.
    androidx.compose.runtime.LaunchedEffect(media.id, line, nextLine, fontNow, codeNow) {
        for (t in listOf(line, nextLine)) {
            if (t.isBlank()) continue
            if (GameCapsuleSizing.isMeasured(media.id, t, fontNow, codeNow)) continue
            val shown = if (codeNow) CodeLyric.display(t) else t
            val style = androidx.compose.ui.text.TextStyle(
                fontSize = fontNow.sp,
                letterSpacing = 0.2.sp,
                fontWeight = if (codeNow) FontWeight.Normal else FontWeight.SemiBold,
                fontFamily = if (codeNow) androidx.compose.ui.text.font.FontFamily.Monospace else null,
            )
            val w = measurer.measure(androidx.compose.ui.text.AnnotatedString(shown), style).size.width
            GameCapsuleSizing.recordMeasured(media.id, t, fontNow, codeNow, w / measureDensity)
        }
    }
    val gameWave = media.isPlaying && WaveTuning.enabled
    val bgPhase = rememberWavePhase(active = gameWave)
    val accent by animateColorAsState(
        targetValue = media.accentColor ?: Color(0xFF1F5FFF),
        animationSpec = islandTween(260),
        label = "gameCapsuleAccent",
    )
    // Semua ukuran di dalam kapsul mengikuti tinggi kapsul: font, artwork, padding dan radius.
    // Tidak ada alokasi tambahan; hanya perhitungan ringan saat tinggi berubah.
    val h = heightDp.value
    val innerFont = GameCapsuleSizing.innerFontSp(h, uiScale).sp
    val artSize = GameCapsuleSizing.compactArtDp(h, uiScale).dp
    val latestOnTap by rememberUpdatedState(onTap)
    val latestOnLongPress by rememberUpdatedState(onLongPress)
    val latestOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val latestOnSwipeTrack by rememberUpdatedState(onSwipeTrack)
    // Jarak dari tepi lebih lega agar artwork dan equalizer tidak mepet ke sisi kapsul.
    val sidePad = (h * 0.66f).coerceIn(12f, 22f).dp
    // Bentuk notch menjuntai seperti iPhone lama: telinga cekung di tepi atas, sudut bawah kecil.
    val hangDp = (h * 0.4f).coerceIn(6f, 12f).dp
    var pressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = islandMicroSpringBoosted(850f),
        label = "gameCapsulePress",
    )
    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .width(widthDp)
            .height(heightDp)
            .clip(HangingNotchShape(GAME_EAR_DP.dp, hangDp))
            .gameAlbumBackground(accent, bgPhase, gameWave)
            .pointerInput(media.id, onDoubleTap != null, onLongPress != null) {
                // Callback dibaca lewat rememberUpdatedState: perubahan callback/ukuran/lirik
                // tidak membatalkan pointerInput di tengah long-press.
                if (onDoubleTap == null) {
                    detectTapGestures(
                        onPress = {
                            pressed = true
                            try { tryAwaitRelease() } finally { pressed = false }
                        },
                        onTap = { latestOnTap() },
                        onLongPress = if (latestOnLongPress != null) ({ _ -> latestOnLongPress?.invoke() }) else null,
                    )
                } else {
                    // Pola yang sama dengan CompactIsland: tap tunggal langsung, jendela double tap 200 ms saja.
                    awaitEachGesture {
                        awaitCapsuleGesture(
                            onPressChange = { down -> pressed = down },
                            onTap = { latestOnTap() },
                            onDoubleTap = { latestOnDoubleTap?.invoke() },
                            onLongPress = if (latestOnLongPress != null) ({ latestOnLongPress?.invoke() }) else null,
                            onSwipeTrack = if (onSwipeTrack != null) ({ next: Boolean -> latestOnSwipeTrack?.invoke(next) }) else null,
                        )
                    }
                }
            }
            .padding(horizontal = sidePad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((h * 0.20f).coerceIn(3.5f, 7f).dp),
    ) {
        Box(Modifier.size(artSize), contentAlignment = Alignment.Center) {
            Crossfade(targetState = media.artwork, animationSpec = islandTween(260), label = "gameCapsuleArt") { art ->
                art?.takeIf { !it.isRecycled }?.let {
                    Image(
                        // Crossfade; kini di-remember per bitmap.
                        painter = rememberSafeBitmapPainter(it),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(artSize).clip(CircleShape),
                    )
                }
            }
        }
        // Pixel berada di slot tetap di ujung kanan lajur, dan lirik diberi padding kanan selebar slot itu.
        // Dengan begitu lirik tidak pernah bisa masuk ke area pixel, tidak peduli kapan lebarnya diukur.
        val pixDp = (h * 0.72f).coerceIn(13f, 22f).dp
        val pixGapDp = 3.dp
        val pixSlotDp = if (CompanionTuning.pixelEnabled) pixDp * 1.25f + pixGapDp * 2f else 0.dp
        Box(Modifier.weight(1f)) {
            GameLyricText(
                text = line,
                typeIn = true,
                modifier = Modifier.fillMaxWidth().padding(end = pixSlotDp),
                color = Color.White,
                maxLines = 1,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = innerFont,
                fitBaseSp = innerFont.value,
                fontWeight = if (CodeLyricStyle.enabled) FontWeight.Normal else FontWeight.SemiBold,
                glow = accent,
                letterSpacingSp = 0.2f,
            )
            if (CompanionTuning.pixelEnabled) {
                PixelCompanion(
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = pixGapDp)
                        .size(width = pixDp * 1.25f, height = pixDp),
                    playing = media.isPlaying,
                    color = accent,
                    lineKey = line,
                    liked = media.userLiked == true,
                    songMood = rememberSongMood(media),
                )
            }
        }
        // Equalizer ikut tinggi kapsul; pada tinggi 30 dp ukurannya sekitar 16.5 x 11.4 dp.
        MiniWaveform(
            playing = media.isPlaying, color = accent, trackKey = PlaybackClock.trackKeyOf(media),
            width = (h * 0.55f).coerceIn(13f, 26f).dp,
            height = (h * 0.38f).coerceIn(9f, 16f).dp,
        )
    }
}

/**
 * Bentuk panel expand game: sisi atas rata dengan tepi layar, tetapi kedua sudut atasnya melengkung
 * KELUAR (lekukan cekung tajam, seperti notch iPhone lama) sehingga panel tampak menjuntai dari atas.
 * Sudut bawah membulat biasa. Lebar total [size].width sudah termasuk kedua "telinga" selebar [earDp].
 * Path dibuat sekali per ukuran oleh Compose; tidak ada blur, shader, atau animasi.
 */
private class HangingNotchShape(private val earDp: Dp, private val bottomDp: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val w = size.width
        val h = size.height
        val e = with(density) { earDp.toPx() }.coerceAtMost(h / 2f).coerceAtMost(w / 4f).coerceAtLeast(0f)
        val b = with(density) { bottomDp.toPx() }.coerceAtMost((w - 2f * e) / 2f).coerceAtMost(h - e).coerceAtLeast(0f)
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            // Telinga kanan: cekung, dari tepi atas turun ke sisi vertikal.
            arcTo(Rect(w - e, 0f, w + e, 2f * e), 270f, -90f, false)
            lineTo(w - e, h - b)
            arcTo(Rect(w - e - 2f * b, h - 2f * b, w - e, h), 0f, 90f, false)
            lineTo(e + b, h)
            arcTo(Rect(e, h - 2f * b, e + 2f * b, h), 90f, 90f, false)
            lineTo(e, e)
            // Telinga kiri.
            arcTo(Rect(-e, 0f, e, 2f * e), 0f, -90f, false)
            close()
        }
        return Outline.Generic(path)
    }
}

/**
 * Geser ke atas pada panel expand game = tutup dan kembali menjadi kapsul compact.
 * Hanya gestur vertikal; geser horizontal (seek progres) dan tap tombol tidak terganggu.
 */
@Composable
private fun Modifier.swipeUpToCollapse(onCollapse: () -> Unit): Modifier {
    val latest = rememberUpdatedState(onCollapse)
    return this.pointerInput(Unit) {
        var total = 0f
        val threshold = 24.dp.toPx()
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onVerticalDrag = { _, dy -> total += dy },
            onDragEnd = { if (total < -threshold) latest.value(); total = 0f },
            onDragCancel = { total = 0f },
        )
    }
}

/**
 * Baris kontrol bersama untuk kedua bentuk panel. Shuffle hanya tampil bila pemutar mendukungnya;
 * slotnya tetap ada supaya kontrol lain tidak bergeser.
 */
@Composable
private fun GameTransport(
    isPlaying: Boolean,
    shuffleSupported: Boolean,
    shuffleOn: Boolean,
    repeatOn: Boolean,
    repeatSupported: Boolean,
    iconDp: Dp,
    playDp: Dp,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    val shuffleTint by animateColorAsState(
        if (shuffleOn) Color.White else Color.White.copy(alpha = 0.45f), islandTween(180), label = "gameShuffleTint",
    )
    val repeatTint by animateColorAsState(
        if (repeatOn) Color.White else Color.White.copy(alpha = 0.45f), islandTween(180), label = "gameRepeatTint",
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
        Box(Modifier.size(iconDp), contentAlignment = Alignment.Center) {
            if (shuffleSupported) {
                IconButton(onClick = onShuffle, modifier = Modifier.size(iconDp)) {
                    Icon(Icons.Rounded.Shuffle, null, tint = shuffleTint)
                }
            }
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(iconDp)) {
            Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White)
        }
        IconButton(onClick = onPlayPause, modifier = Modifier.size(playDp)) {
          Box(Modifier.size(playDp * 0.82f).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    fadeIn(islandTween(140)) togetherWith fadeOut(islandTween(100))
                },
                label = "gamePlayPauseIcon",
            ) { playing ->
                Icon(
                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    null,
                    tint = Color(0xFF0B0B12),
                    modifier = Modifier.size(playDp * 0.55f),
                )
            }
          }
        }
        IconButton(onClick = onNext, modifier = Modifier.size(iconDp)) {
            Icon(Icons.Rounded.SkipNext, null, tint = Color.White)
        }
        if (repeatSupported) IconButton(onClick = onRepeat, modifier = Modifier.size(iconDp)) {
            Icon(if (repeatOn) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, null, tint = repeatTint)
        }
    }
}

/**
 * Latar hitam dengan gradasi bawah warna dominan album (sama dengan panel portrait).
 * Brush dibuat di drawWithCache dan dipakai ulang selama warna tidak berubah: tanpa bitmap dan tanpa hitung ulang per frame.
 */
private fun Modifier.gameAlbumBackground(accent: Color, phase: MutableFloatState, animate: Boolean): Modifier = this.drawWithCache {
    val tintColor = accent.textSafeTint()
    val staticTint = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color.Transparent,
            0.48f to Color.Transparent,
            1.00f to tintColor.copy(alpha = 0.70f),
        ),
        startY = 0f,
        endY = size.height,
    )
    onDrawBehind {
        drawRect(Color.Black)
        if (!animate) {
            drawRect(staticTint)
        } else {
            // Satu warna (warna lagu) yang bergerak seperti ombak: batas awal dan titik tengah gradasi
            // naik-turun bergantian. Tidak ada bentuk baru; hanya posisi stop gradasi yang bergeser.
            val t = phase.floatValue
            val a = 0.48f + 0.08f * sin(t)
            val b = 0.74f + 0.08f * sin(t + 1.6f)
            drawRect(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to tintColor.copy(alpha = 0f),
                        a to tintColor.copy(alpha = 0f),
                        b to tintColor.copy(alpha = 0.38f),
                        1.00f to tintColor.copy(alpha = 0.70f),
                    ),
                    startY = 0f,
                    endY = size.height,
                )
            )
        }
    }
}

/** Garis pemisah zona: memudar di ujung dan diberi jarak dari konten. Brush statis dibuat SEKALI
 *  (immutable) — dulu satu Brush.verticalGradient baru per recomposition per pemisah. */
private val GameDividerBrush = Brush.verticalGradient(
    0f to Color.Transparent,
    0.5f to Color.White.copy(alpha = 0.22f),
    1f to Color.Transparent,
)

@Composable
private fun GameDivider() {
    Box(
        Modifier
            .fillMaxHeight()
            .padding(vertical = 14.dp)
            .width(1.dp)
            .background(GameDividerBrush)
    )
}

/** Judul/artis: SATU baris dengan elipsis "…". Tanpa loop auto-fit: jauh lebih ringan (nol re-layout
 *  berulang) dan paling penting, teks panjang tidak pernah membungkus ke baris lain, sehingga bar
 *  progres di bawahnya tidak pernah terdorong keluar dari panel. */
@Composable
private fun GameFitText(
    text: String,
    color: Color,
    fontWeight: FontWeight? = null,
    style: TextStyle,
    modifier: Modifier = Modifier,
    uiScale: Float = 1f,
    outline: Boolean = false,
) {
    val baseSp = (if (style.fontSize != androidx.compose.ui.unit.TextUnit.Unspecified) style.fontSize.value else 14f) * uiScale
    GameOutlinedText(
        text = text,
        color = color,
        style = style,
        modifier = modifier,
        outline = outline,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        fontSize = baseSp.sp,
        fontWeight = fontWeight,
    )
}

/** Progres tipis dengan label waktu, sama untuk kedua bentuk panel.
 *
 *  Posisi diterima sebagai State: garis terisi digambar di draw phase (drawBehind), jadi tick
 *  posisi tidak lagi merecompose Box ini (dulu `fillMaxWidth(shown)` membuat layout ulang tiap
 *  tick). Label waktu tetap AnimatedContent 1 Hz — visual tidak berubah. */
@Composable
private fun GameProgressWithTime(
    media: IslandActivity.Media,
    posState: State<Long>,
    progressState: State<Float>,
) {
    var dragFraction by remember(media.id) { mutableStateOf<Float?>(null) }
    val seekFraction: (Float) -> Unit = { f ->
        if (media.duration > 0L) com.faris.island.core.Controls.seekTo((f.coerceIn(0f, 1f) * media.duration).toLong())
    }
    // Area sentuh 28 dp, garis visual tetap 3 dp. Tap melompat, geser mengikuti jari.
    Box(
        Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(media.id, media.duration) {
                detectTapGestures { o -> seekFraction(o.x / size.width) }
            }
            .pointerInput(media.id, media.duration) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragFraction = (o.x / size.width).coerceIn(0f, 1f) },
                    onHorizontalDrag = { change, _ -> dragFraction = (change.position.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { dragFraction?.let { seekFraction(it) }; dragFraction = null },
                    onDragCancel = { dragFraction = null },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color.White.copy(alpha = 0.24f)).drawBehind {
            // Isi digambar di draw phase: drag dan tick posisi tidak memicu re-layout.
            val shown = dragFraction ?: progressState.value
            drawRect(Color.White, size = androidx.compose.ui.geometry.Size(size.width * shown.coerceIn(0f, 1f), size.height))
        })
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        AnimatedContent(targetState = formatMs(posState.value), transitionSpec = { fadeIn(islandTween(120)) togetherWith fadeOut(islandTween(90)) },
            label = "gameTimeNow") { t ->
            Text(t, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
        }
        AnimatedContent(targetState = formatMs(media.duration), transitionSpec = { fadeIn(islandTween(120)) togetherWith fadeOut(islandTween(90)) },
            label = "gameTimeTotal") { t ->
            Text(t, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
        }
    }
}

/** Panel expand notch: artwork besar, info, progres, kontrol di kiri; lirik di tengah; equalizer di kanan. */
@Composable
fun GameNotchExpandedCard(
    media: IslandActivity.Media,
    widthDp: Dp,
    heightDp: Dp,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCollapse: () -> Unit = {},
    uiScale: Float = 1f,
    openProgress: () -> Float = { 1f },
    touchLight: Boolean = false,
) {
    val touchLightState = rememberTouchLight(enabled = touchLight)
    val posState = rememberLivePosition(media, enabled = true)
    // Posisi TIDAK dibaca langsung di composition (dulu recompose seluruh kartu tiap tick ~1 Hz,
    // termasuk AnimatedContent metadata dan transport). Baris lirik dan progres kini derived state:
    // kartu hanya recompose saat baris berganti / detik berganti, bukan tiap pembaruan posisi.
    val lyricWindow by remember(media.lyrics, media.title, media.artist) {
        androidx.compose.runtime.derivedStateOf {
            val p = posState.value
            val idx = LyricTiming.lineIndexAt(media.lyrics, p)
            Triple(
                media.lyrics.getOrNull(idx - 1)?.text.orEmpty(),
                media.lyrics.getOrNull(idx)?.text?.takeIf { it.isNotBlank() } ?: media.title,
                media.lyrics.getOrNull(idx + 1)?.text.orEmpty(),
            )
        }
    }
    val (prevLine, curLine, nextLine) = lyricWindow
    // Artwork dan lirik mengikuti progress morph utama, bukan jam intro terpisah.
    // Dengan demikian panel tidak menampilkan konten yang mendahului atau tertinggal dari shell.
    val gameWave = media.isPlaying && WaveTuning.enabled
    val bgPhase = rememberWavePhase(active = gameWave)
    val accent by animateColorAsState(
        targetValue = media.accentColor ?: Color(0xFF1F5FFF), animationSpec = islandTween(260), label = "gameExpandedAccent",
    )
    // Garis hitam tipis selalu aktif di expand landscape agar teks putih terbaca di latar apa pun.
    val outline = false
    val shuffleSupported by Controls.shuffleSupported.collectAsState()
    val shuffleOn by Controls.shuffle.collectAsState()
    val repeatOn by Controls.repeatOne.collectAsState()
    val repeatSupported by Controls.repeatSupported.collectAsState()
    val metadata = remember(media.title, media.artist) { media.title to media.artist }
    val progressState = remember(media.duration) {
        androidx.compose.runtime.derivedStateOf {
            if (media.duration > 0L) (posState.value.toFloat() / media.duration).coerceIn(0f, 1f) else 0f
        }
    }
    // Tanpa animasi: tween 220 ms yang diulang tiap tick membuat jendela menggambar frame terus-menerus.
    val progress = progressState.value
    // Semua ukuran mengikuti tinggi panel. Tidak ada alokasi tambahan.
    val h = heightDp.value
    // Android touch target minimum is 48dp; the visual circle inside stays smaller.
    val artSize = (h * 0.45f * uiScale).coerceIn(36f, 64f * uiScale.coerceAtLeast(1f)).dp
    val iconDp = 48.dp
    val playDp = 48.dp
    val padH = (h * 0.12f).coerceIn(10f, 18f).dp
    val padV = (h * 0.08f).coerceIn(6f, 12f).dp

    // Menempel di tepi atas layar seperti notch: sudut atas datar, sudut bawah melengkung.
    Row(
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
            .clip(HangingNotchShape(GAME_EAR_DP.dp, 30.dp))
            .border(1.dp, Color.White.copy(alpha = 0.14f), HangingNotchShape(GAME_EAR_DP.dp, 30.dp))
            .gameAlbumBackground(accent, bgPhase, gameWave)
            .touchLightLayers(touchLightState, accent)
            .onGloballyPositioned { ExpandedTouchGate.cardRect = it.boundsInWindow() }
            .pointerInput(Unit) {
                // Hanya mengamati (Initial pass, tidak mengonsumsi sentuhan).
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Press) ExpandedTouchGate.cardDown = true
                    }
                }
            }
            .swipeUpToCollapse(onCollapse)
            .padding(horizontal = padH + GAME_EAR_DP.dp, vertical = padV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1.5f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(artSize).graphicsLayer {
                    val t = smooth(openProgress(), 0.04f, 0.48f)
                    val scale = 0.90f + 0.10f * t
                    scaleX = scale
                    scaleY = scale
                    alpha = t
                }, contentAlignment = Alignment.Center) {
                    Crossfade(targetState = media.artwork, animationSpec = islandTween(320), label = "gameNotchArt") { art ->
                        art?.takeIf { !it.isRecycled }?.let {
                            Image(painter = rememberSafeBitmapPainter(it), contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(artSize).clip(RoundedCornerShape(14.dp)))
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    AnimatedContent(
                        targetState = metadata,
                        transitionSpec = { fadeIn(islandTween(180)) togetherWith fadeOut(islandTween(130)) },
                        label = "gameTrackMetadata",
                    ) { track ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            GameFitText(outline = outline, text = track.first, color = Color.White, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall, uiScale = uiScale)
                            GameFitText(outline = outline, text = track.second, color = Color.White.copy(alpha = 0.68f), style = MaterialTheme.typography.labelMedium, uiScale = uiScale)
                        }
                    }
                    GameProgressWithTime(media = media, posState = posState, progressState = progressState)
                }
                GameHeart(media, 18.dp, touchSize = 40.dp)
            }
            GameTransport(
                isPlaying = media.isPlaying, shuffleSupported = shuffleSupported, shuffleOn = shuffleOn,
                repeatOn = repeatOn, repeatSupported = repeatSupported, iconDp = iconDp, playDp = playDp,
                onShuffle = { Controls.setShuffle(!shuffleOn) },
                onRepeat = { Controls.setRepeatOne(!repeatOn) },
                onPrevious = onPrevious, onPlayPause = onPlayPause, onNext = onNext,
            )
        }
        GameDivider()
        Box(
            modifier = Modifier.weight(1.5f).fillMaxHeight().padding(horizontal = 14.dp).graphicsLayer {
                val t = smooth(openProgress(), 0.10f, 0.62f)
                alpha = t
                translationY = (1f - t) * 6f * density
            },
        ) {
            // Prev and next are pinned to the top and bottom edges. The active line is centred in the full
            // height, so one line sits exactly in the middle and two lines grow symmetrically around it.
            GameLyricText(outline = outline, text = prevLine, fitBaseSp = 14f * uiScale, slotHeight = 18.dp,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth(), color = Color.White.copy(alpha = 0.48f),
                maxLines = 1, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            // The active line lives in a box that fills the whole lyric height and centres its content, so one
            // line is exactly in the middle regardless of how the lyric slot itself is aligned or animated.
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                // Padding kanan disediakan untuk pixel, sehingga teks lirik tidak tertimpa.
                GameLyricText(outline = outline, text = curLine, slotHeight = null, fitBaseSp = 18f * uiScale, fitMinSp = 13f, typeIn = true,
                    modifier = Modifier.fillMaxWidth().padding(end = if (CompanionTuning.pixelEnabled) 26.dp else 0.dp),
                    color = Color.White, maxLines = 2,
                    style = MaterialTheme.typography.bodyLarge, fontSize = (18f * uiScale).sp, fontWeight = FontWeight.ExtraBold,
                    glow = accent, letterSpacingSp = 0.2f)
                if (CompanionTuning.pixelEnabled) {
                    PixelCompanion(
                        Modifier.align(Alignment.CenterEnd).size(width = 26.dp, height = 22.dp),
                        playing = media.isPlaying,
                        color = accent,
                        lineKey = curLine,
                        liked = media.userLiked == true,
                        songMood = rememberSongMood(media),
                    )
                }
            }
            GameLyricText(outline = outline, text = nextLine, slotHeight = 18.dp, fitBaseSp = 14f * uiScale,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(), color = Color.White.copy(alpha = 0.48f),
                maxLines = 1, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
        GameDivider()
        Box(Modifier.width(24.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            MiniWaveform(playing = media.isPlaying, color = accent, trackKey = PlaybackClock.trackKeyOf(media))
        }
    }
}

/**
 * Panel expand kapsul: pil OLED-black solid yang tetap menempel di tepi atas. Artwork bulat di kiri,
 * lirik di tengah, kontrol dan equalizer di kanan.
 */
@Composable
fun GameCapsuleExpandedCard(
    media: IslandActivity.Media,
    widthDp: Dp,
    heightDp: Dp,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onCollapse: () -> Unit = {},
    uiScale: Float = 1f,
    openProgress: () -> Float = { 1f },
    touchLight: Boolean = false,
) {
    val touchLightState = rememberTouchLight(enabled = touchLight)
    // Sama seperti GameNotchExpandedCard: derived state, bukan pembacaan posisi di composition.
    // Tick penuh (bukan lineOnly) karena bar progres butuh posisi tiap detik. Progres hanya dibaca
    // di draw phase, dan baris lirik hanya recompose saat berganti.
    val posState = rememberLivePosition(media, enabled = true)
    val progressState = remember(media.duration) {
        androidx.compose.runtime.derivedStateOf {
            if (media.duration > 0L) (posState.value.toFloat() / media.duration).coerceIn(0f, 1f) else 0f
        }
    }
    val lyricWindow by remember(media.lyrics, media.title, media.artist) {
        androidx.compose.runtime.derivedStateOf {
            val p = posState.value
            val idx = LyricTiming.lineIndexAt(media.lyrics, p)
            Triple(
                media.lyrics.getOrNull(idx - 1)?.text.orEmpty(),
                media.lyrics.getOrNull(idx)?.text?.takeIf { it.isNotBlank() } ?: media.title,
                media.lyrics.getOrNull(idx + 1)?.text.orEmpty(),
            )
        }
    }
    val (_, curLine, nextLine) = lyricWindow
    val gameWave = media.isPlaying && WaveTuning.enabled
    val bgPhase = rememberWavePhase(active = gameWave)
    val accent by animateColorAsState(
        targetValue = media.accentColor ?: Color(0xFF1F5FFF), animationSpec = islandTween(260), label = "gameCapsuleExpandedAccent",
    )
    // Garis hitam tipis selalu aktif di expand landscape agar teks putih terbaca di latar apa pun.
    val outline = false
    // Landscape capsule uses two intentional lanes: a compact transport/metadata row above,
    // and a full-width lyric lane below. A single horizontal row made the lyric column collapse
    // to a few dp once artwork, heart, transport controls and dividers were measured.
    val h = heightDp.value
    val artSize = (h * 0.28f * uiScale).coerceIn(32f, 38f).dp
    val padH = 8.dp
    val radius = (h * 0.5f).coerceIn(14f, 60f).dp

    Column(
        modifier = Modifier
            .width(widthDp)
            .height(heightDp)
            .graphicsLayer { alpha = smooth(openProgress(), 0.08f, 0.54f) }
            .clip(HangingNotchShape(GAME_EAR_DP.dp, radius))
            .border(1.dp, Color.White.copy(alpha = 0.14f), HangingNotchShape(GAME_EAR_DP.dp, radius))
            .gameAlbumBackground(accent, bgPhase, gameWave)
            .touchLightLayers(touchLightState, accent)
            .onGloballyPositioned { ExpandedTouchGate.cardRect = it.boundsInWindow() }
            .pointerInput(Unit) {
                // Hanya mengamati (Initial pass, tidak mengonsumsi sentuhan).
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        if (ev.type == PointerEventType.Press) ExpandedTouchGate.cardDown = true
                    }
                }
            }
            .swipeUpToCollapse(onCollapse)
            .padding(horizontal = padH, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(
            // Baris atas dipisah dari telinga (GAME_EAR_DP) di sudut atas kapsul; tanpa inset ini
            // artwork, hati, dan tombol di sudut bisa terpotong oleh bentuk kapsul.
            modifier = Modifier.fillMaxWidth().height(48.dp).padding(horizontal = (GAME_EAR_DP + 4).dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Box(Modifier.size(artSize), contentAlignment = Alignment.Center) {
                Crossfade(targetState = media.artwork, animationSpec = islandTween(320), label = "gameCapsuleExpandedArt") { art ->
                    art?.takeIf { !it.isRecycled }?.let {
                        Image(painter = rememberSafeBitmapPainter(it), contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.size(artSize).clip(CircleShape))
                    }
                }
            }
            // Judul & artis mengisi sisa lebar (weight), bukan lebar tetap 40–78 dp yang memotong teks.
            AnimatedContent(
                targetState = media.title to media.artist,
                modifier = Modifier.weight(1f),
                transitionSpec = { fadeIn(islandTween(180)) togetherWith fadeOut(islandTween(130)) },
                label = "gameCapsuleTrack",
            ) { track ->
                Column {
                    GameFitText(outline = outline, text = track.first, color = Color.White, fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge, uiScale = uiScale)
                    GameFitText(outline = outline, text = track.second, color = Color.White.copy(alpha = 0.68f),
                        style = MaterialTheme.typography.labelMedium, uiScale = uiScale)
                }
            }
            GameHeart(media, 22.dp, touchSize = 48.dp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(0.dp)) {
                IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipPrevious, null, tint = Color.White)
                }
                IconButton(onClick = onPlayPause, modifier = Modifier.size(48.dp).clip(CircleShape).background(Color.White)) {
                    Icon(if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                        tint = Color(0xFF0B0B12), modifier = Modifier.size(26.dp))
                }
                IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.SkipNext, null, tint = Color.White)
                }
                Box(Modifier.width(14.dp), contentAlignment = Alignment.Center) {
                    MiniWaveform(playing = media.isPlaying, color = accent, trackKey = PlaybackClock.trackKeyOf(media), width = 14.dp, height = 12.dp)
                }
            }
        }
        GameCapsuleProgressBar(media = media, progressState = progressState, sideDp = (GAME_EAR_DP + 4))
        // Lajur lirik mengisi sisa tinggi (weight), tanpa slot tinggi tetap: tidak ada yang menimpa
        // baris di atas atau bawah saat kapsul pendek.
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            GameLyricText(
                outline = outline,
                text = curLine,
                typeIn = true,
                fitBaseSp = 18f * uiScale,
                fitMinSp = 13f,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                color = Color.White,
                maxLines = 2,
                style = MaterialTheme.typography.bodyLarge,
                fontSize = (18f * uiScale).sp,
                fontWeight = FontWeight.ExtraBold,
                glow = accent,
                letterSpacingSp = 0.2f,
            )
            GameLyricText(
                outline = outline,
                text = nextLine,
                slotHeight = 18.dp,
                fitBaseSp = 12f * uiScale,
                modifier = Modifier.fillMaxWidth(),
                color = Color.White.copy(alpha = 0.48f),
                maxLines = 1,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}


/**
 * Bar progres untuk panel expand landscape (kapsul). Garis 3 dp dengan area sentuh 14 dp: ketuk untuk
 * melompat, geser mengikuti jari. Nilai hanya dibaca di draw phase, sehingga tiap detik tidak
 * me-recompose kartu.
 */
@Composable
private fun GameCapsuleProgressBar(
    media: IslandActivity.Media,
    progressState: State<Float>,
    sideDp: Int,
) {
    var dragFraction by remember(media.id) { mutableStateOf<Float?>(null) }
    val seekFraction: (Float) -> Unit = { f ->
        if (media.duration > 0L) com.faris.island.core.Controls.seekTo((f.coerceIn(0f, 1f) * media.duration).toLong())
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = sideDp.dp)
            .height(14.dp)
            .pointerInput(media.id, media.duration) {
                detectTapGestures { o -> seekFraction(o.x / size.width) }
            }
            .pointerInput(media.id, media.duration) {
                detectHorizontalDragGestures(
                    onDragStart = { o -> dragFraction = (o.x / size.width).coerceIn(0f, 1f) },
                    onHorizontalDrag = { change, _ -> dragFraction = (change.position.x / size.width).coerceIn(0f, 1f) },
                    onDragEnd = { dragFraction?.let { seekFraction(it) }; dragFraction = null },
                    onDragCancel = { dragFraction = null },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(Color.White.copy(alpha = 0.24f))
                .drawBehind {
                    val shown = dragFraction ?: progressState.value
                    drawRect(Color.White, size = androidx.compose.ui.geometry.Size(size.width * shown.coerceIn(0f, 1f), size.height))
                }
        )
    }
}

/**
 * Tombol heart (favorit) untuk panel expand game. Status dari pemutar bila melaporkan, jika tidak dari
 * simpanan lokal. Tanpa timer dan tanpa animasi berulang: recompose hanya saat diketuk atau lagu/status berganti.
 */
@Composable
private fun GameHeart(media: IslandActivity.Media, sizeDp: Dp, touchSize: Dp = 48.dp) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var liked by remember(media.id, media.title, media.artist, media.userLiked) {
        LikedTracks.init(ctx)
        mutableStateOf(media.userLiked ?: LikedTracks.isLiked(media.id, media.title, media.artist))
    }
    Box(
        Modifier.size(touchSize).clickable(
            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
            indication = null,
        ) {
            val next = !liked
            liked = next
            LikedTracks.setLiked(media.id, media.title, media.artist, next)
            Controls.toggleFavorite(next)
        },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (liked) com.faris.island.core.Lang.t("Hapus dari favorit") else com.faris.island.core.Lang.t("Tambah ke favorit"),
            tint = if (liked) GameHeartRed else Color.White.copy(alpha = 0.75f),
            modifier = Modifier.size(sizeDp),
        )
    }
}

/** Format waktu mm:ss untuk progres panel game. */
private fun formatMs(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0L)
    return "%02d:%02d".format(total / 60, total % 60)
}

