package com.faris.island.island

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Spacer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.draw.drawBehind
import kotlinx.coroutines.launch
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.faris.island.system.TouchStream
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import com.faris.island.core.ScreenState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/** Sakelar karakter dari Settings. IslandRoot menyalinnya setiap perubahan pengaturan. */
object CompanionTuning {
    var catEnabled: Boolean by mutableStateOf(false)
    var pixelEnabled: Boolean by mutableStateOf(false)
}

// ---------------------------------------------------------------------------------------------
// Suasana lagu. Metadata genre tidak tersedia dari sesi media, jadi jenis lagu ditebak dari kata
// kunci di judul, artis, dan lirik. Ini perkiraan, bukan kepastian.
// ---------------------------------------------------------------------------------------------

enum class SongMood { CALM, SAD, DANCE, RELIGIOUS }

object SongMoodClassifier {
    private val religious = listOf(
        "nasyid", "nasheed", "quran", "qur'an", "murottal", "murrotal", "tilawah", "sholawat",
        "shalawat", "hadroh", "hadrah", "surah", "zikir", "dzikir", "azan", "adzan", "sholat", "islami"
    )
    private val sad = listOf(
        "sedih", "nangis", "menangis", "sad", "patah hati", "air mata", "tangis", "cry",
        "pedih", "hancur", "luka", "broken", "sorry"
    )
    private val dance = listOf(
        "hip hop", "hiphop", "hip-hop", "rap", "trap", "drill", "dugem", "remix", "edm",
        "dance", "joget", "dangdut", "party", "funky", "house", "techno", "bounce"
    )

    private fun hits(text: String, words: List<String>): Int = words.count { w ->
        Regex("(?<!\\p{L})" + Regex.escape(w) + "(?!\\p{L})").containsMatchIn(text)
    }

    private val genreReligious = listOf(
        "nasheed", "nasyid", "religious", "islamic", "quran", "qur'an", "sholawat", "shalawat", "worship", "zikir", "dzikir"
    )
    private val genreSad = listOf("sad", "melancholy", "melancholic", "heartbreak", "sorrow", "emo")
    private val genreDance = listOf(
        "hip hop", "hip-hop", "hiphop", "rap", "trap", "drill", "dance", "edm", "electronic",
        "house", "techno", "dancehall", "reggaeton", "dangdut"
    )

    /** Genre dari pemutar, bila cocok dengan salah satu kategori. Null bila kosong atau tidak cocok. */
    private fun fromGenre(genre: String?): SongMood? {
        val g = genre?.trim()?.lowercase().orEmpty()
        if (g.isEmpty()) return null
        return when {
            hits(g, genreReligious) > 0 -> SongMood.RELIGIOUS
            hits(g, genreSad) > 0 -> SongMood.SAD
            hits(g, genreDance) > 0 -> SongMood.DANCE
            else -> null
        }
    }

    /**
     * Genre dari metadata pemutar lebih dipercaya. Bila genre kosong atau tidak cocok, dipakai perkiraan
     * dari kata kunci di judul, artis, dan lirik.
     */
    /** Judul atau artis memakai huruf Arab: langsung dianggap nasyid atau Quran. */
    fun hasArabicScript(text: String): Boolean = text.any { c ->
        c.code in 0x0600..0x06FF || c.code in 0x0750..0x077F || c.code in 0xFB50..0xFDFF || c.code in 0xFE70..0xFEFF
    }

    fun of(title: String, artist: String, lyrics: List<String>, genre: String? = null): SongMood {
        if (hasArabicScript(title) || hasArabicScript(artist)) return SongMood.RELIGIOUS
        fromGenre(genre)?.let { return it }
        val head = "$title $artist".lowercase()
        val body = lyrics.take(80).joinToString(" ").lowercase()
        return when {
            hits(head, religious) > 0 || hits(body, religious) > 0 -> SongMood.RELIGIOUS
            hits(head, sad) > 0 || hits(body, sad) >= 2 -> SongMood.SAD
            hits(head, dance) > 0 -> SongMood.DANCE
            // Genre tidak dikenali: berjoget seperti biasa.
            else -> SongMood.DANCE
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Kucing headphone. Desain dalam satuan 22 x 22. Diletakkan di sisi kanan panel expand potret.
// ---------------------------------------------------------------------------------------------

enum class CatMood { HAPPY, SLEEPY, SURPRISED, WINK, LOVE, SMUG, CRY }

private val CAT_PLAYING_MOODS = listOf(CatMood.HAPPY, CatMood.WINK, CatMood.SMUG, CatMood.SURPRISED)

private fun baseCatMood(playing: Boolean, songMood: SongMood): CatMood = when {
    !playing -> CatMood.SLEEPY
    songMood == SongMood.SAD -> CatMood.CRY
    else -> CatMood.HAPPY
}

/**
 * Kucing yang diam di tempatnya. Perilakunya mengikuti suasana lagu:
 * - sedih: menunduk dan menangis (air mata menetes dari mata)
 * - hip hop atau dance: berjoget dengan beberapa gerakan yang bergantian
 * - nasyid atau Quran: memakai sorban, tidak berjoget, hanya tersenyum
 * - lainnya: goyang pelan; saat dijeda ia tidur sambil bernapas.
 * Ketuk kepalanya untuk ganti ekspresi. Saat lagu disukai, matanya berbentuk hati.
 */
@Composable
fun CatCompanion(
    modifier: Modifier,
    playing: Boolean,
    trackKey: Any?,
    songMood: SongMood,
    liked: Boolean,
) {
    val interactive by com.faris.island.core.ScreenState.interactive.collectAsState()
    val beat = rememberWavePhase(active = playing && interactive)
    var mood by remember { mutableStateOf(baseCatMood(playing, songMood)) }
    var blink by remember { mutableStateOf(false) }

    LaunchedEffect(trackKey, playing, songMood, liked) {
        mood = CatMood.SURPRISED
        delay(700)
        mood = baseCatMood(playing, songMood)
        // Disukai: mata hati hanya 2,5 detik, lalu kembali ke ekspresi biasa.
        if (playing && liked) {
            mood = CatMood.LOVE
            delay(2_500)
            mood = baseCatMood(playing, songMood)
        }
        val calm = songMood == SongMood.CALM || songMood == SongMood.DANCE
        if (!playing || !calm) return@LaunchedEffect
        while (true) {
            ScreenState.awaitVisible()
            delay(Random.nextLong(5_000, 9_000))
            ScreenState.awaitVisible()
            mood = CAT_PLAYING_MOODS[Random.nextInt(CAT_PLAYING_MOODS.size)]
        }
    }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        while (true) {
            ScreenState.awaitVisible()
            delay(Random.nextLong(2_200, 4_800))
            ScreenState.awaitVisible()
            blink = true
            delay(120)
            blink = false
        }
    }

    Canvas(
        modifier.pointerInput(Unit) {
            detectTapGestures(onTap = {
                val all = CatMood.values()
                mood = all[(mood.ordinal + 1) % all.size]
            })
        }
    ) {
        drawCat(beat.floatValue, mood, blink, playing, songMood)
    }
}

private fun DrawScope.drawCat(beat: Float, mood: CatMood, blink: Boolean, playing: Boolean, songMood: SongMood) {
    val s = size.width / 22f
    val k = floor(beat / PI.toFloat()).toInt() and 3
    val wave = sin(beat)
    var tilt = 0f
    var bob = 0f
    var dx = 0f
    var pawL = 0f
    var pawR = 0f
    var pawsOn = false
    if (playing) {
        when (songMood) {
            SongMood.DANCE -> {
                pawsOn = true
                when (k) {
                    // Gerakan 1: kepala naik-turun, kedua kaki terangkat bergantian.
                    0 -> { bob = 1.6f * abs(wave); pawL = (wave + 1f) / 2f; pawR = 1f - pawL }
                    // Gerakan 2: goyang ke samping dengan kepala miring.
                    1 -> { tilt = 12f * wave; dx = 0.8f * wave }
                    // Gerakan 3: lompat cepat dua kali per ketukan, kedua kaki terangkat.
                    2 -> { bob = 2.4f * abs(sin(beat * 2f)); pawL = 1f; pawR = 1f }
                    // Gerakan 4: melambai dengan satu kaki.
                    else -> { tilt = 4f * sin(beat * 2f); pawR = (sin(beat * 2f) + 1f) / 2f }
                }
            }
            SongMood.CALM -> tilt = 3f * sin(beat * 0.5f)
            else -> Unit
        }
    } else {
        // Saat tidur, kepala naik-turun pelan seperti sedang bernapas.
        bob = 0.6f * abs(sin(beat * 0.3f))
    }
    if (songMood == SongMood.SAD) tilt = -6f
    val tearT = (beat * 0.25f) % 1f

    val orange = Color(0xFFF4A261)
    val inner = Color(0xFFF7C7A0)
    val blue = Color(0xFF3A6EA5)
    val ink = Color(0xFF2B2B2B)
    val pink = Color(0xFFF28B82)
    val pivot = Offset(11f * s, 13f * s)

    withTransform({
        translate(dx * s, -bob * s)
        rotate(tilt, pivot)
    }) {
        if (pawsOn) {
            drawCircle(orange, 1.5f * s, Offset(2.2f * s, (8f - 2.5f * pawL) * s))
            drawCircle(orange, 1.5f * s, Offset(19.8f * s, (8f - 2.5f * pawR) * s))
        }
        drawPath(Path().apply { moveTo(4.5f * s, 10f * s); lineTo(5f * s, 2f * s); lineTo(10f * s, 6.5f * s); close() }, orange)
        drawPath(Path().apply { moveTo(17.5f * s, 10f * s); lineTo(17f * s, 2f * s); lineTo(12f * s, 6.5f * s); close() }, orange)
        drawPath(Path().apply { moveTo(6f * s, 8.5f * s); lineTo(6.2f * s, 4.2f * s); lineTo(9f * s, 6.8f * s); close() }, inner)
        drawPath(Path().apply { moveTo(16f * s, 8.5f * s); lineTo(15.8f * s, 4.2f * s); lineTo(13f * s, 6.8f * s); close() }, inner)
        drawCircle(orange, 7.5f * s, pivot)

        if (songMood == SongMood.RELIGIOUS) drawSorban(s)

        drawPath(
            Path().apply {
                moveTo(3.5f * s, 11f * s)
                cubicTo(3.5f * s, 0.5f * s, 18.5f * s, 0.5f * s, 18.5f * s, 11f * s)
            },
            blue,
            style = Stroke(width = 1.4f * s, cap = StrokeCap.Round)
        )
        drawRoundRect(blue, Offset(1.8f * s, 10f * s), Size(3f * s, 5.5f * s), CornerRadius(1.4f * s))
        drawRoundRect(blue, Offset(17.2f * s, 10f * s), Size(3f * s, 5.5f * s), CornerRadius(1.4f * s))

        if (mood == CatMood.HAPPY || mood == CatMood.LOVE) {
            drawCircle(pink.copy(alpha = 0.55f), 1.2f * s, Offset(5.4f * s, 15.2f * s))
            drawCircle(pink.copy(alpha = 0.55f), 1.2f * s, Offset(16.6f * s, 15.2f * s))
        }
        drawCatEye(Offset(8f * s, 12.6f * s), s, ink, pink, mood, blink, left = true)
        drawCatEye(Offset(14f * s, 12.6f * s), s, ink, pink, mood, blink, left = false)
        drawCatMouth(s, ink, mood)

        // Air mata hanya saat lagu benar-benar diputar; saat dijeda kucing tidur tanpa menangis.
        if (playing && songMood == SongMood.SAD) drawCatTears(s, tearT)
    }
}

/** Sorban putih dengan garis emas di atas kepala. */
private fun DrawScope.drawSorban(s: Float) {
    drawRoundRect(Color(0xFFF5F5F5), Offset(3.8f * s, 3.6f * s), Size(14.4f * s, 4.8f * s), CornerRadius(2.4f * s))
    drawRoundRect(Color(0xFFD4A437), Offset(3.8f * s, 6.6f * s), Size(14.4f * s, 1.1f * s))
}

/** Air mata yang menetes dari kedua mata, berulang. */
private fun DrawScope.drawCatTears(s: Float, t: Float) {
    val y = (14.6f + t * 5f) * s
    val a = 1f - t * 0.6f
    val tear = Color(0xFF7FC8F8).copy(alpha = a)
    drawCircle(tear, 0.7f * s, Offset(8f * s, y))
    drawCircle(tear, 0.7f * s, Offset(14f * s, y))
}

private fun DrawScope.drawCatEye(
    c: Offset, s: Float, ink: Color, pink: Color, mood: CatMood, blink: Boolean, left: Boolean
) {
    val flat = { drawLine(ink, Offset(c.x - 1.3f * s, c.y), Offset(c.x + 1.3f * s, c.y), 1.3f * s, StrokeCap.Round) }
    if (blink && mood != CatMood.CRY) { flat(); return }
    val arc = Path().apply {
        moveTo(c.x - 1.6f * s, c.y + 0.6f * s)
        quadraticBezierTo(c.x, c.y - 1.6f * s, c.x + 1.6f * s, c.y + 0.6f * s)
    }
    val sadArc = Path().apply {
        moveTo(c.x - 1.5f * s, c.y - 0.4f * s)
        quadraticBezierTo(c.x, c.y + 1.0f * s, c.x + 1.5f * s, c.y - 0.4f * s)
    }
    val shine = Offset(c.x + 0.5f * s, c.y - 0.5f * s)
    when (mood) {
        CatMood.HAPPY -> drawPath(arc, ink, style = Stroke(1.3f * s, cap = StrokeCap.Round))
        CatMood.SLEEPY -> flat()
        CatMood.SURPRISED -> { drawCircle(ink, 1.9f * s, c); drawCircle(Color.White, 0.6f * s, shine) }
        CatMood.WINK -> if (left) {
            drawCircle(ink, 1.5f * s, c); drawCircle(Color.White, 0.5f * s, shine)
        } else {
            drawPath(arc, ink, style = Stroke(1.3f * s, cap = StrokeCap.Round))
        }
        CatMood.LOVE -> { drawCircle(pink, 1.6f * s, c); drawCircle(Color.White, 0.5f * s, shine) }
        CatMood.SMUG -> {
            drawLine(ink, Offset(c.x - 1.4f * s, c.y - 0.6f * s), Offset(c.x + 1.4f * s, c.y - 0.6f * s), 1.1f * s, StrokeCap.Round)
            drawCircle(ink, 1f * s, Offset(c.x, c.y + 0.5f * s))
        }
        CatMood.CRY -> drawPath(sadArc, ink, style = Stroke(1.3f * s, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawCatMouth(s: Float, ink: Color, mood: CatMood) {
    when (mood) {
        CatMood.SURPRISED -> drawCircle(ink, 1.1f * s, Offset(11f * s, 16.4f * s))
        CatMood.SLEEPY, CatMood.SMUG -> drawLine(ink, Offset(10.2f * s, 16f * s), Offset(11.8f * s, 16f * s), 0.7f * s, StrokeCap.Round)
        CatMood.CRY -> drawPath(
            Path().apply {
                moveTo(9.4f * s, 17.2f * s)
                quadraticBezierTo(11f * s, 15.2f * s, 12.6f * s, 17.2f * s)
            },
            ink,
            style = Stroke(0.7f * s, cap = StrokeCap.Round)
        )
        else -> drawPath(
            Path().apply {
                moveTo(9.4f * s, 15.4f * s)
                quadraticBezierTo(11f * s, 17.6f * s, 12.6f * s, 15.4f * s)
            },
            ink,
            style = Stroke(0.7f * s, cap = StrokeCap.Round)
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Pixel slime. Grid 10 x 8 sel. Di kapsul compact landscape (di ujung lirik) dan expand landscape.
// ---------------------------------------------------------------------------------------------

enum class PixelFace { NORMAL, HAPPY, SLEEPY, WOW, LOVE, SAD }

/** Tubuh slime, 'X' = sel tubuh. Baris 0..6, kolom 0..9. */
// Sprite invader gaya pixel: dua cakar di atas, tubuh lebar, kaki di bawah.
private val SLIME_BODY = listOf(
    "X........X",
    "XX.XXXX.XX",
    "XXXXXXXXXX",
    "XXXXXXXXXX",
    "XXXXXXXXXX",
    ".XXXXXXXX.",
    "X.X....X.X",
    ".X......X."
)

/** Sorban: 'w' putih, 'g' emas. Dipasang di atas tubuh saat lagu nasyid atau Quran. */
private val TURBAN = listOf(
    "..wwwwww..",
    "..gggggg.."
)

/** Wajah per ekspresi: 'k' = gelap, 'p' = merah muda, '.' = biarkan warna tubuh. */
private val FACE_NORMAL = listOf("..........", "..........", "...k..k...", "..........", "....kk....", "..........", "..........")
private val FACE_HAPPY = listOf("..........", "...k..k...", "..k.kk.k..", "..........", "...k..k...", "....kk....", "..........")
private val FACE_SLEEPY = listOf("..........", "..........", "..........", "..kk..kk..", "....kk....", "..........", "..........")
private val FACE_WOW = listOf("..........", "..........", "..kk..kk..", "..kk..kk..", "....kk....", "....kk....", "..........")
private val FACE_LOVE = listOf("..........", "..........", "..p.pp.p..", "..pppppp..", "...k..k...", "....kk....", "..........")
private val FACE_SAD = listOf("..........", "..........", "...k..k...", "..........", "....kk....", "...k..k...", "..........")

private fun faceRows(f: PixelFace): List<String> = when (f) {
    PixelFace.NORMAL -> FACE_NORMAL
    PixelFace.HAPPY -> FACE_HAPPY
    PixelFace.SLEEPY -> FACE_SLEEPY
    PixelFace.WOW -> FACE_WOW
    PixelFace.LOVE -> FACE_LOVE
    PixelFace.SAD -> FACE_SAD
}

private fun basePixelFace(playing: Boolean, songMood: SongMood): PixelFace = when {
    !playing -> PixelFace.SLEEPY
    songMood == SongMood.SAD -> PixelFace.SAD
    else -> PixelFace.HAPPY
}

/**
 * Pixel slime, perilakunya sama dengan kucing mengikuti suasana lagu. Di lagu sedih ia menangis, di
 * hip hop atau dance ia berjoget dengan gerakan bergantian, di nasyid atau Quran ia memakai sorban dan
 * tersenyum tanpa berjoget. Setiap lirik berganti ia kaget sebentar (lagu ceria saja).
 */
@Composable
fun PixelCompanion(
    modifier: Modifier,
    playing: Boolean,
    color: Color,
    lineKey: Any?,
    songMood: SongMood = SongMood.CALM,
    liked: Boolean = false,
) {
    val interactive by com.faris.island.core.ScreenState.interactive.collectAsState()
    val beat = rememberWavePhase(active = playing && interactive)
    var face by remember { mutableStateOf(basePixelFace(playing, songMood)) }

    LaunchedEffect(playing, songMood, liked) {
        face = basePixelFace(playing, songMood)
        if (playing && liked) {
            face = PixelFace.LOVE
            delay(2_500)
            face = basePixelFace(playing, songMood)
        }
        val calm = songMood == SongMood.CALM || songMood == SongMood.DANCE
        if (!playing || !calm) return@LaunchedEffect
        while (true) {
            ScreenState.awaitVisible()
            delay(Random.nextLong(6_000, 10_000))
            ScreenState.awaitVisible()
            face = if (Random.nextBoolean()) PixelFace.LOVE else PixelFace.HAPPY
        }
    }
    LaunchedEffect(lineKey, playing, songMood, liked) {
        val calm = songMood == SongMood.CALM || songMood == SongMood.DANCE
        // Saat disukai, mata hati tetap 2,5 detik penuh; kaget baris baru dilewati.
        if (playing && calm && !liked) {
            face = PixelFace.WOW
            delay(450)
            face = basePixelFace(playing, songMood)
        }
    }

    Canvas(modifier) {
        drawPixelSlime(beat.floatValue, color, face, playing, songMood)
    }
}

private fun DrawScope.drawPixelSlime(
    phase: Float,
    color: Color,
    expression: PixelFace,
    playing: Boolean,
    songMood: SongMood,
) {
    val cols = 10
    val rows = 8
    // One full cell of breathing room keeps every pixel visible during the dance sway and hop.
    // The sprite remains large enough for the compact capsule, but no longer touches Canvas edges.
    val cell = min(size.width / 12f, size.height / 10f)
    val ox = (size.width - cell * cols) / 2f
    val oy = (size.height - cell * rows) / 2f
    val dark = Color(0xFF1B1B1B)
    val pink = Color(0xFFF28B82)
    val tearBlue = Color(0xFF7FC8F8)
    val white = Color(0xFFF5F5F5)
    val gold = Color(0xFFD4A437)

    // WaveClock already ticks at a bounded 30 Hz. A 2x pose phase makes the character visibly
    // change dance poses about twice as often without adding another timer or animation loop.
    val motionPhase = phase * 2f
    val pose = floor(motionPhase / PI.toFloat()).toInt() and 3
    var shiftX = 0f
    var shiftY = 0f
    var armL = -1
    var armR = -1

    if (playing && songMood == SongMood.DANCE) {
        // A readable side-to-side groove and a short hop. The full-cell canvas margin keeps
        // the expanded face cells and outer arms safely inside the drawing bounds.
        shiftX = sin(motionPhase * 0.5f) * cell * 0.38f
        shiftY = -abs(sin(motionPhase * 0.5f)) * cell * 0.62f
        when (pose) {
            0 -> { armL = 1; armR = 1 }
            1 -> { armL = 2; armR = 2 }
            2 -> { armL = 1; armR = 3 }
            else -> { armL = 3; armR = 1 }
        }
    } else if (playing && songMood == SongMood.CALM) {
        shiftX = sin(phase * 0.65f) * cell * 0.10f
        shiftY = -sin(phase * 0.75f) * cell * 0.10f
    } else if (!playing) {
        // A very small breathing motion while paused; no idle movement loop is created here.
        shiftY = -sin(phase * 0.30f) * cell * 0.06f
    }

    val tearRow = 3 + (((phase * 0.25f) % 1f) * 3f).toInt()

    fun cellAt(r: Int, c: Int, col: Color) {
        if (c < 0 || c >= cols || r < 0 || r >= rows) return
        drawRect(
            col,
            Offset(ox + c * cell + shiftX, oy + r * cell + shiftY),
            Size(cell, cell)
        )
    }

    // Keep the slight face-cell expansion, but preserve the new outer safety margin.
    fun faceCell(r: Int, c: Int, col: Color) {
        if (c < 0 || c >= cols || r < 0 || r >= rows) return
        val pad = cell * 0.12f
        drawRect(
            col,
            Offset(ox + c * cell - pad + shiftX, oy + r * cell - pad + shiftY),
            Size(cell + 2 * pad, cell + 2 * pad)
        )
    }

    fun rawCell(r: Int, c: Int, col: Color) = cellAt(r, c, col)

    for (r in SLIME_BODY.indices) {
        val line = SLIME_BODY[r]
        for (c in 0 until cols) if (line[c] == 'X') cellAt(r, c, color)
    }
    if (songMood == SongMood.RELIGIOUS) {
        for (r in TURBAN.indices) {
            val line = TURBAN[r]
            for (c in 0 until cols) {
                when (line[c]) {
                    'w' -> cellAt(r, c, white)
                    'g' -> cellAt(r, c, gold)
                }
            }
        }
    }
    val face = faceRows(expression)
    for (r in face.indices) {
        val line = face[r]
        for (c in 0 until cols) {
            when (line[c]) {
                'k' -> faceCell(r, c, dark)
                'p' -> faceCell(r, c, pink)
            }
        }
    }
    if (playing && songMood == SongMood.SAD) {
        cellAt(tearRow, 2, tearBlue)
        cellAt(tearRow, 7, tearBlue)
    }
    if (playing && songMood == SongMood.DANCE) {
        if (armL >= 0) rawCell(armL, 0, color)
        if (armR >= 0) rawCell(armR, cols - 1, color)
    }
}

/**
 * Mata untuk capsule idle: dua bola putih dengan pupil gelap. Pupil hanya melirik ke jari yang menyentuh
 * kapsul (posisi di dalam area ini), lalu kembali ke tengah saat jari lepas. Tidak berkedip, tidak mengubah aksi.
 * Pupil digambar di fase draw (drawBehind), jadi perubahan posisi tidak memicu recompose.
 */
@Composable
fun IdleEyes(modifier: Modifier) {
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val density = LocalDensity.current.density
    val screenW = config.screenWidthDp * density
    val screenH = config.screenHeightDp * density
    // Stream jari seluruh layar hidup selama mata ini tampil (yang hanya tampil bila pengaturan aktif).
    DisposableEffect(screenW, screenH) {
        TouchStream.acquire(screenW, screenH)
        onDispose { TouchStream.release() }
    }
    val px = remember { Animatable(0f) }
    val py = remember { Animatable(0f) }
    val spec = speedSpring<Float>(dampingRatio = 0.9f, stiffness = 180f)
    fun look(tx: Float, ty: Float) {
        scope.launch { px.animateTo(tx, spec) }
        scope.launch { py.animateTo(ty, spec) }
    }
    // Satu lirikan saat mata muncul, lalu diam. Sengaja tanpa loop: tidak ada timer latar belakang.
    LaunchedEffect(Unit) {
        look(0.75f, -0.1f)
        delay(650)
        look(-0.6f, 0.15f)
        delay(800)
        look(0f, 0f)
    }
    // Jari di seluruh layar (bila Shizuku aktif): pupil mengarah ke posisi jari relatif ke capsule.
    // Dikumpulkan lewat coroutine, bukan collectAsState: sampel 30 Hz tidak memicu recompose composable ini.
    LaunchedEffect(Unit) {
        TouchStream.target.collect { f ->
            if (!TouchStream.isLive) return@collect
            if (f == null) look(0f, 0f)
            else look(
                ((f.x - screenW / 2f) / (screenW * 0.3f)).coerceIn(-1f, 1f),
                (f.y / (screenH * 0.3f)).coerceIn(-1f, 1f),
            )
        }
    }
    Spacer(
        modifier
            .pointerInput(Unit) {
                val w = size.width.toFloat().coerceAtLeast(1f)
                val h = size.height.toFloat().coerceAtLeast(1f)
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull() ?: continue
                        // Sentuhan lokal dipakai hanya bila stream seluruh layar tidak aktif.
                        if (TouchStream.isLive) continue
                        if (ch.pressed) {
                            look(((ch.position.x / w) * 2f - 1f).coerceIn(-1f, 1f), ((ch.position.y / h) * 2f - 1f).coerceIn(-1f, 1f))
                        } else {
                            look(0f, 0f)
                        }
                    }
                }
            }
            .drawBehind {
                val r = size.height * 0.24f
                val cy = size.height / 2f
                drawAnimeEye(size.width * 0.36f, cy, r, px.value, py.value)
                drawAnimeEye(size.width * 0.64f, cy, r, px.value, py.value)
            }
    )
}

/**
 * Mata gaya anime: sklera putih oval tegak, iris biru bergradasi, pupil gelap, dua kilau putih,
 * dan kelopak atas tebal. Iris bergeser mengikuti lirikan (px, py dalam -1..1).
 */
private fun DrawScope.drawAnimeEye(cx: Float, cy: Float, r: Float, px: Float, py: Float) {
    val ew = r * 0.9f
    val eh = r * 1.12f
    val eye = Path().apply { addOval(Rect(cx - ew, cy - eh, cx + ew, cy + eh)) }
    drawPath(eye, Color.White)
    clipPath(eye) {
        val ix = cx + px * r * 0.36f
        val iy = cy + py * r * 0.26f
        val irisR = r * 0.86f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFF7CC4FF), Color(0xFF2456B8), Color(0xFF0B1B45)),
                center = Offset(ix, iy),
                radius = irisR,
            ),
            radius = irisR,
            center = Offset(ix, iy),
        )
        drawCircle(color = Color(0xFF05050A), radius = r * 0.46f, center = Offset(ix, iy))
        drawCircle(color = Color.White, radius = r * 0.27f, center = Offset(ix + r * 0.3f, iy - r * 0.32f))
        drawCircle(color = Color.White.copy(alpha = 0.9f), radius = r * 0.11f, center = Offset(ix - r * 0.26f, iy + r * 0.3f))
    }
    // Kelopak atas: garis tebal melengkung di tepi atas mata.
    drawArc(
        color = Color(0xFF05050A),
        startAngle = 180f,
        sweepAngle = 180f,
        useCenter = false,
        topLeft = Offset(cx - ew, cy - eh),
        size = Size(ew * 2f, eh * 2f),
        style = Stroke(width = r * 0.2f, cap = StrokeCap.Round),
    )
}
