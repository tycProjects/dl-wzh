package com.faris.island.island

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.layout.widthIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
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

    /** Perkiraan lebar teks (dp) satu baris lirik. Tanpa TextMeasurer, tanpa alokasi bitmap. */
    fun textNeedDp(line: String): Int {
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
        return (units * 14f + 116f).toInt()
    }

    /** Lebar kapsul untuk satu baris: minimal pengaturan, melebar kalau teks lebih panjang, maksimal layar. */
    fun widthDp(line: String, configuredDp: Int, screenWidthDp: Int): Int {
        val physicalMax = (screenWidthDp - 16).coerceAtLeast(120)
        val minWidth = configuredDp.coerceIn(160, 400).coerceAtMost(physicalMax)
        return maxOf(minWidth, textNeedDp(line)).coerceAtMost(physicalMax)
    }

    /**
     * Lebar lane (jendela gambar) untuk satu lagu: baris terpanjang lagu itu, dibatasi layar.
     * Dihitung sekali per lagu (bukan per baris), sehingga lane tidak bergeser saat lirik berganti.
     */
    fun songLaneDp(media: IslandActivity.Media?, configuredDp: Int, screenWidthDp: Int): Int {
        val base = expandedWidthDp(configuredDp, screenWidthDp)
        val settingsKey = "$configuredDp|$screenWidthDp"
        if (settingsKey != laneKey) {
            laneKey = settingsKey
            laneSongKey = null
            laneDpValue = base
        }
        if (media == null) return laneDpValue
        // Lane hanya boleh TUMBUH selama pengaturan sama: ganti lagu tidak lagi mengubah ukuran
        // jendela gambar (yang membuat kapsul berkedip). Dihitung ulang saat lirik lagu baru tiba.
        val songKey = "${media.id}|${media.lyrics.size}"
        if (songKey != laneSongKey) {
            laneSongKey = songKey
            var widest = 0
            for (l in media.lyrics) {
                val t = l.text
                if (t.isNotBlank()) widest = maxOf(widest, textNeedDp(t))
            }
            laneDpValue = maxOf(laneDpValue, base, minOf(widest, screenWidthDp - 16))
        }
        return laneDpValue
    }

    /**
     * Lebar kapsul game untuk lagu ini. Memakai lirik aktif DAN berikutnya: kapsul melebar sebelum
     * baris panjang tampil. Naik langsung; turun hanya jika selisihnya minimal [SHRINK_HYSTERESIS_DP],
     * sehingga kembali ke pengaturan setelah baris panjang selesai tanpa bergetar.
     */
    fun widthFor(media: IslandActivity.Media?, configuredDp: Int, screenWidthDp: Int): Int {
        if (media == null) return widthDp("", configuredDp, screenWidthDp)
        val idx = LyricTiming.lineIndexAt(media.lyrics, media.position)
        val current = media.lyrics.getOrNull(idx)?.text?.takeIf { it.isNotBlank() } ?: media.title
        val next = media.lyrics.getOrNull(idx + 1)?.text?.takeIf { it.isNotBlank() } ?: current
        val need = maxOf(
            widthDp(current, configuredDp, screenWidthDp),
            widthDp(next, configuredDp, screenWidthDp),
        )
        val key = "${media.id}|$configuredDp|$screenWidthDp"
        if (key != memoKey) {
            memoKey = key
            memoWidthDp = need
        } else if (need > memoWidthDp) {
            memoWidthDp = need
        } else if (need < memoWidthDp - SHRINK_HYSTERESIS_DP) {
            memoWidthDp = need
        }
        return minOf(memoWidthDp, songLaneDp(media, configuredDp, screenWidthDp))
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
) {
    val strokePx = with(androidx.compose.ui.platform.LocalDensity.current) { 2.5.dp.toPx() }
    Box(modifier) {
        if (outline) {
            Text(
                text = text,
                modifier = Modifier.fillMaxWidth(),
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
            text = text,
            modifier = Modifier.fillMaxWidth(),
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = textAlign,
            style = style.copy(shadow = null),
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = fontWeight,
            onTextLayout = onTextLayout,
        )
    }
}

@Composable
private fun GameLyricText(
    text: String,
    modifier: Modifier = Modifier,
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
) {
    // Gulir ke atas dan dipotong di slot (clipToBounds), jadi baris lama dan baru tidak menumpuk.
    AnimatedContent(
        targetState = text,
        modifier = (if (slotHeight != null) modifier.height(slotHeight) else modifier).clipToBounds(),
        contentAlignment = Alignment.Center,
        transitionSpec = {
            // Gulir ke atas: baris baru masuk dari bawah, baris lama keluar ke atas, di tempat yang sama.
            (slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(280))) togetherWith
                (slideOutVertically(tween(280, easing = FastOutSlowInEasing)) { -it / 2 } + fadeOut(tween(200)))
        },
        label = "gameLyricTransition",
    ) { line ->
        val base = fitBaseSp ?: 14f
        // Auto-fit: hitung ulang saat lirik berganti (bukan tiap frame). Font turun setengah sp
        // sampai teks muat dalam [maxLines] baris; setelah batas minimum tercapai teks diberi
        // elipsis (bukan membungkus terus dan mendorong baris lain keluar dari slot).
        var sizeSp by remember(line, base) { mutableStateOf(base) }
        GameOutlinedText(
            text = line,
            color = color,
            style = style.copy(
                shadow = if (outline || glow == null) null else androidx.compose.ui.graphics.Shadow(color = glow.copy(alpha = 0.55f), offset = Offset(0f, 1f), blurRadius = 10f),
                letterSpacing = letterSpacingSp.sp,
            ),
            outline = outline,
            maxLines = maxLines,
            overflow = if (maxLines == 1) TextOverflow.Ellipsis else TextOverflow.Clip,
            textAlign = textAlign,
            fontSize = sizeSp.sp,
            lineHeight = (sizeSp * 1.28f).sp,
            fontWeight = fontWeight,
            onTextLayout = { r ->
                if ((r.didOverflowHeight || r.didOverflowWidth) && sizeSp > fitMinSp) {
                    sizeSp = (sizeSp - 0.5f).coerceAtLeast(fitMinSp)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * Kapsul mode game: pil hitam solid, satu baris lirik di tengah, ikon kecil di kiri, equalizer di kanan.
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
    val accent by animateColorAsState(
        targetValue = media.accentColor ?: Color(0xFF1F5FFF),
        animationSpec = tween(260),
        label = "gameCapsuleAccent",
    )
    // Semua ukuran di dalam kapsul mengikuti tinggi kapsul: font, artwork, padding dan radius.
    // Tidak ada alokasi tambahan; hanya perhitungan ringan saat tinggi berubah.
    val h = heightDp.value
    val innerFont = (h * 0.46f * uiScale).coerceIn(12f, 24f * uiScale.coerceAtLeast(1f)).sp
    val artSize = GameCapsuleSizing.compactArtDp(h, uiScale).dp
    // Jarak dari tepi lebih lega agar artwork dan equalizer tidak mepet ke sisi kapsul.
    val sidePad = (h * 0.8f).coerceIn(14f, 26f).dp
    // Bentuk notch menjuntai seperti iPhone lama: telinga cekung di tepi atas, sudut bawah kecil.
    val hangDp = (h * 0.4f).coerceIn(6f, 12f).dp
    var pressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 900f),
        label = "gameCapsulePress",
    )
    Row(
        modifier = Modifier
            .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
            .width(widthDp)
            .height(heightDp)
            .clip(HangingNotchShape(GAME_EAR_DP.dp, hangDp))
            .background(
                // FIX PERF: brush sebelumnya dibuat ulang pada tiap recomposition kapsul;
                // kini di-remember per warna accent (rebuild hanya selama animasi accent 260 ms).
                remember(accent) {
                    Brush.verticalGradient(
                        0f to Color.Black,
                        0.5f to Color.Black,
                        1f to accent.copy(alpha = 0.9f),
                    )
                }
            )
            .pointerInput(onTap, onLongPress, onDoubleTap) {
                // Tekan = skala turun sedikit (animasi sendiri). Lepas = kembali. Tidak memakai
                // indikator bawaan, supaya bentuk kapsul tetap bersih.
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onTap() },
                    onDoubleTap = onDoubleTap?.let { cb -> { _ -> cb() } },
                    onLongPress = onLongPress?.let { cb -> { _ -> cb() } },
                )
            }
            .padding(horizontal = sidePad),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy((h * 0.25f).coerceIn(4f, 8f).dp),
    ) {
        Box(Modifier.size(artSize), contentAlignment = Alignment.Center) {
            Crossfade(targetState = media.artwork, animationSpec = tween(260), label = "gameCapsuleArt") { art ->
                art?.takeIf { !it.isRecycled }?.let {
                    Image(
                        // Dulu wrapper ImageBitmap baru dibuat pada tiap recomposition di dalam
                        // Crossfade; kini di-remember per bitmap.
                        painter = rememberSafeBitmapPainter(it),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(artSize).clip(CircleShape),
                    )
                }
            }
        }
        GameLyricText(
            text = line,
            modifier = Modifier.weight(1f),
            color = Color.White,
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyMedium,
            fontSize = innerFont,
            fitBaseSp = innerFont.value,
            fontWeight = FontWeight.ExtraBold,
            glow = accent,
            letterSpacingSp = 0.2f,
        )
        // Equalizer ikut tinggi kapsul; di tinggi default 30 dp ukurannya tetap 18x12 dp.
        MiniWaveform(
            playing = media.isPlaying, color = accent, trackKey = media.id,
            width = (h * 0.6f).coerceIn(14f, 28f).dp,
            height = (h * 0.4f).coerceIn(10f, 18f).dp,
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
    iconDp: Dp,
    playDp: Dp,
    onShuffle: () -> Unit,
    onRepeat: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
) {
    val shuffleTint by animateColorAsState(
        if (shuffleOn) Color.White else Color.White.copy(alpha = 0.45f), tween(180), label = "gameShuffleTint",
    )
    val repeatTint by animateColorAsState(
        if (repeatOn) Color.White else Color.White.copy(alpha = 0.45f), tween(180), label = "gameRepeatTint",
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
                    fadeIn(tween(140)) + androidx.compose.animation.scaleIn(tween(180), initialScale = 0.72f) togetherWith
                        fadeOut(tween(100)) + androidx.compose.animation.scaleOut(tween(140), targetScale = 0.72f)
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
        IconButton(onClick = onRepeat, modifier = Modifier.size(iconDp)) {
            Icon(if (repeatOn) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat, null, tint = repeatTint)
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
        AnimatedContent(targetState = formatMs(posState.value), transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(90)) },
            label = "gameTimeNow") { t ->
            Text(t, color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.labelMedium)
        }
        AnimatedContent(targetState = formatMs(media.duration), transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(90)) },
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
) {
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
    // Masuk sekali saat kartu dibuka: fade + geser kecil. Berhenti setelah 320 ms, tanpa loop.
    val lyricEnter = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { lyricEnter.animateTo(1f, tween(320)) }
    // Artwork springs in once when the card opens (Low-End: no motion). Not repeated, not looped.
    val artEnter = remember { androidx.compose.animation.core.Animatable(0.9f) }
    LaunchedEffect(Unit) {
        if (com.faris.island.core.DeviceProfile.staticGlass) artEnter.snapTo(1f)
        else artEnter.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.55f, stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow))
    }
    val accent by animateColorAsState(
        targetValue = media.accentColor ?: Color(0xFF1F5FFF), animationSpec = tween(260), label = "gameExpandedAccent",
    )
    // Garis hitam tipis selalu aktif di expand landscape agar teks putih terbaca di latar apa pun.
    val outline = false
    val shuffleSupported by Controls.shuffleSupported.collectAsState()
    val shuffleOn by Controls.shuffle.collectAsState()
    val repeatOn by Controls.repeatOne.collectAsState()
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
            .background(remember(accent) {
                Brush.verticalGradient(0f to Color.Black, 0.48f to Color.Black, 1f to accent.copy(alpha = 0.90f))
            })
            .swipeUpToCollapse(onCollapse)
            .padding(horizontal = padH + GAME_EAR_DP.dp, vertical = padV),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1.5f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(artSize).graphicsLayer { scaleX = artEnter.value; scaleY = artEnter.value }, contentAlignment = Alignment.Center) {
                    Crossfade(targetState = media.artwork, animationSpec = tween(320), label = "gameNotchArt") { art ->
                        art?.takeIf { !it.isRecycled }?.let {
                            Image(painter = rememberSafeBitmapPainter(it), contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(artSize).clip(RoundedCornerShape(14.dp)))
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    AnimatedContent(
                        targetState = metadata,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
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
                repeatOn = repeatOn, iconDp = iconDp, playDp = playDp,
                onShuffle = { Controls.setShuffle(!shuffleOn) },
                onRepeat = { Controls.setRepeatOne(!repeatOn) },
                onPrevious = onPrevious, onPlayPause = onPlayPause, onNext = onNext,
            )
        }
        GameDivider()
        Box(
            modifier = Modifier.weight(1.5f).fillMaxHeight().padding(horizontal = 14.dp).graphicsLayer {
                alpha = lyricEnter.value
                translationY = (1f - lyricEnter.value) * 6f * density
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
                GameLyricText(outline = outline, text = curLine, slotHeight = null, fitBaseSp = 18f * uiScale, fitMinSp = 13f,
                    modifier = Modifier.fillMaxWidth(), color = Color.White, maxLines = 2,
                    style = MaterialTheme.typography.bodyLarge, fontSize = (18f * uiScale).sp, fontWeight = FontWeight.ExtraBold,
                    glow = accent, letterSpacingSp = 0.2f)
            }
            GameLyricText(outline = outline, text = nextLine, slotHeight = 18.dp, fitBaseSp = 14f * uiScale,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(), color = Color.White.copy(alpha = 0.48f),
                maxLines = 1, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
        GameDivider()
        Box(Modifier.width(24.dp).fillMaxHeight(), contentAlignment = Alignment.Center) {
            MiniWaveform(playing = media.isPlaying, color = accent, trackKey = media.id)
        }
    }
}

/**
 * Panel expand kapsul: pil panjang yang tetap menempel di tepi atas. Artwork bulat di kiri,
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
) {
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
    val accent by animateColorAsState(
        targetValue = media.accentColor ?: Color(0xFF1F5FFF), animationSpec = tween(260), label = "gameCapsuleExpandedAccent",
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
            .clip(HangingNotchShape(GAME_EAR_DP.dp, radius))
            .border(1.dp, Color.White.copy(alpha = 0.14f), HangingNotchShape(GAME_EAR_DP.dp, radius))
            .background(remember(accent) {
                // Warna bawah sedikit diangkat ke putih agar tetap terlihat di album yang gelap.
                val lift = androidx.compose.ui.graphics.lerp(accent.textSafeTint(), Color.White, 0.15f)
                Brush.verticalGradient(0f to Color.Black, 0.5f to Color.Black, 1f to lift.copy(alpha = 0.95f))
            })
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
                Crossfade(targetState = media.artwork, animationSpec = tween(320), label = "gameCapsuleExpandedArt") { art ->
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
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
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
                    MiniWaveform(playing = media.isPlaying, color = accent, trackKey = media.id, width = 14.dp, height = 12.dp)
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
            contentDescription = if (liked) "Hapus dari favorit" else "Tambah ke favorit",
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

