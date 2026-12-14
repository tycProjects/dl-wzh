package com.faris.island.island

import com.faris.island.core.motionSpeed

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.faris.island.core.BounceStyle
import com.faris.island.core.Elasticity
import com.faris.island.core.ExpandStyle
import com.faris.island.data.IslandSettings

/*
 * Motion helpers for the island morph. Geometry and jelly deformation are driven by one shared
 * spring progress/velocity; no delayed secondary bounce animation is used.
 */

val ExpoOut = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/** Easing iOS "emphasized" untuk fade non-pegas. */
val IosEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/** Smoothstep pada [edge0, edge1]. Dipakai untuk setiap fade agar kurvanya seragam. */
fun smooth(x: Float, edge0: Float, edge1: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * Kekakuan dasar pegas morph. Jeda antar pantulan = periode osilasi = 2π / √K. Dari 30 ke 42 memperpendek
 * jeda sekitar 15 %. Redaman ζ sengaja tidak diubah, jadi jumlah pantulan yang terlihat dan rasio overshoot
 * tetap sama; yang berubah hanya waktunya, sehingga gerakan terasa lentur, bukan kaku dan menunggu.
 * Nilai speed mengubah respons, bukan titik tujuan.
 */
internal const val MORPH_STIFFNESS = 84f

/** Kekakuan dasar untuk perpindahan geometri (lebar, tinggi, dan posisi). */
private const val GEOMETRY_STIFFNESS = MORPH_STIFFNESS

/** Kapsul tutup: shell berakhir 4 dp lebih kecil (tinggi dan lebar) dan dipusatkan, jadi selalu tertutup kapsul. */
const val MORPH_CLOSE_INSET_DP = 10f

/** Shell tutup berakhir lebih kecil dari kapsul (fraksi) agar diserap kapsul tanpa lompatan. */
const val MORPH_CLOSE_SHRINK = 0.68f

/**
 * Kecepatan default 1,0x (slider). Buka selesai sekitar 0,6 dtk. Shell dan konten memakai pegas yang sama,
 * jadi keduanya tetap selesai bersamaan.
 */
const val DEFAULT_ANIMATION_SPEED = 1f

/** Pengali kekakuan dari kecepatan slider. 1,0 = kekakuan morph dasar (default). */
/**
 * Pengali kekakuan dari kecepatan slider: kuadrat, jadi waktu animasi berbanding terbalik dengan kecepatan.
 * 2,0x = gerak dua kali lebih cepat dari 1,0x; 0,5x = dua kali lebih lambat. Semua animasi memakai fungsi ini.
 */
internal fun speedScale(speed: Float): Float {
    val s = speed.coerceIn(0.05f, 2f)
    return s * s
}

/**
 * Redaman ζ untuk pegas morph. Aturan pegas orde-dua:
 * overshoot = e^(-ζπ/√(1-ζ²)), ζ ≥ 1 tidak overshoot.
 * Catatan: morph buka dan tutup memanggil pegas ini dengan criticallyDamped = true (ζ = 1), jadi shell
 * tidak berosilasi. Pantulan yang terlihat berasal dari lapisan melar bawah (bottomStretch), yang memakai
 * redaman dari bottomStretchDamping. Fungsi ini hanya dipakai bila pemanggil meminta redaman lentur.
 */
fun jellyDamping(elasticity: Elasticity): Float = when (elasticity) {
    Elasticity.NONE -> 1.00f
    // Underdamped, but deliberately not near-zero: the natural envelope decays
    // to sub-pixel motion after roughly three visible rebound cycles.
    Elasticity.LOW -> 0.30f
    Elasticity.MEDIUM -> 0.27f
    Elasticity.HIGH -> 0.24f
}

/** Ruang kosong di tiap sisi layer shell (dp) tempat kontur jelly boleh melar keluar dari badan kartu. */
const val JELLY_MARGIN_DP = 24f

/** Stiffness pegas melar bawah di kecepatan 1,0x. Periode pantulan sekitar 0,5 dtk di default. */
private const val BOTTOM_STRETCH_STIFFNESS = MORPH_STIFFNESS

/**
 * Durasi buka (ms) sampai morph mengendap, dari pegas teredam kritis. Shell mencapai 2 % dari target sekitar
 * 5,8/ω (bukan 4/ω), jadi 5800 dipakai agar pantulan bawah selesai bersamaan dengan shell yang sudah menetap.
 */
fun openSettleMs(settings: IslandSettings): Long {
    val speed = settings.animationSpeed.motionSpeed()
    val k = (MORPH_STIFFNESS * speedScale(speed)).coerceIn(12f, 420f)
    return (5800.0 / kotlin.math.sqrt(k.toDouble())).toLong()
}

/**
 * Pantulan bawah landscape mulai saat 20 % waktu buka, selagi morph masih membesar. Dulu 50 %, dan di
 * kecepatan 1.0 itu baru terasa setelah buka selesai. Hanya dipakai oleh landscape (lihat IslandRoot).
 */
const val BOTTOM_BOUNCE_START_FRACTION = 0.2f

/** Naik pelan melar berlangsung 70 % waktu buka, lewat akhir buka sedikit: transisi buka ke pantulan tidak terasa patah. */
const val BOTTOM_RAMP_FRACTION = 0.7f

fun bottomBounceDelayMs(settings: IslandSettings): Long =
    (openSettleMs(settings) * BOTTOM_BOUNCE_START_FRACTION).toLong()

/** Lama naik pelan melar (ms), dengan kurva EaseInOutSine: mulai dan berakhir dengan kecepatan nol. */
fun bottomRampMs(settings: IslandSettings): Int =
    (openSettleMs(settings) * BOTTOM_RAMP_FRACTION).toInt().coerceAtLeast(1)

/**
 * Tutup 4,2x lebih lambat dari buka (durasi). Kekakuan tutup = kekakuan buka / 4,2², redaman kritis; memberi waktu ekor shell tertinggal dan menyatu tanpa snap.
 * Rasio ini dijaga sampai ke pegas: tidak ada clamp minimum yang memotongnya (lihat islandCloseMorphSpring).
 */
private const val CLOSE_DURATION_RATIO = 4.2f
private const val CLOSE_SLOWDOWN = 1f / (CLOSE_DURATION_RATIO * CLOSE_DURATION_RATIO)

fun islandCloseMorphSpring(settings: IslandSettings): FiniteAnimationSpec<Float> {
    if (settings.expandStyle == ExpandStyle.INSTANT) return snap()
    val speed = settings.animationSpeed.motionSpeed()
    return spring(
        dampingRatio = 1f,
        stiffness = (MORPH_STIFFNESS * speedScale(speed) * CLOSE_SLOWDOWN).coerceIn(0.5f, 420f),
        visibilityThreshold = 0.001f
    )
}


/** Pegas fade konten: 12x kekakuan morph, diturunkan dari kecepatan slider yang sama dengan animasi lain. */
fun islandFadeSpring(settings: IslandSettings): FiniteAnimationSpec<Float> {
    if (settings.expandStyle == ExpandStyle.INSTANT) return snap()
    val speed = settings.animationSpeed.motionSpeed()
    return spring(dampingRatio = 1f, stiffness = (MORPH_STIFFNESS * 12f * speedScale(speed)).coerceIn(12f, 2000f))
}

/**
 * Redaman pantulan bawah. Puncak berturut-turut meluruh sekitar 0,4x per lewatan: lewatan pertama, kedua,
 * dan ketiga terlihat (yang ketiga kecil, sekitar 5 % amplitudo), lalu sub-piksel. NONE = kritis (tanpa pantulan).
 */
fun bottomStretchDamping(elasticity: Elasticity, style: BounceStyle = BounceStyle.SQUASH): Float = when (style) {
    // CLASSIC: redaman v5 (0,30 / 0,27 / 0,24) terlalu cepat meluruh; pantulan ketiga langsung
    // turun di bawah 5 % sehingga ekornya terasa terpotong. Nilai ini sedikit lebih rendah: tetap
    // 3-4 pantulan yang terlihat, dengan ekor yang meluruh lebih halus.
    BounceStyle.CLASSIC -> when (elasticity) {
        Elasticity.NONE -> 1f
        Elasticity.LOW -> 0.26f
        Elasticity.MEDIUM -> 0.23f
        Elasticity.HIGH -> 0.20f
    }
    // SQUASH: nilai v6. Redaman lebih tinggi: pantulan kedua sekitar 10 % amplitudo, satu pantulan lembut.
    BounceStyle.SQUASH -> when (elasticity) {
        Elasticity.NONE -> 1f
        Elasticity.LOW -> 0.45f
        Elasticity.MEDIUM -> 0.38f
        Elasticity.HIGH -> 0.34f
    }
}

/**
 * Seberapa jauh sisi menyempit saat melar bawah dan melebar saat memantul (fraksi, 0..1).
 * CLASSIC selalu 0: hanya memantul vertikal, seperti v5.
 */
fun sideSquashRatio(settings: IslandSettings): Float =
    if (settings.bounceStyle == BounceStyle.CLASSIC) 0f else settings.sideSquash.coerceIn(0f, 1f)

/** Amplitudo melar bawah (fraksi tinggi shell) mengikuti elastisitas. NONE = tanpa melar. */
fun bottomStretchAmplitude(elasticity: Elasticity): Float = jellyStretchGain(elasticity) * 1.25f

/**
 * Pantulan bawah lebih santai dari morph buka: kekakuan dibagi BOUNCE_DURATION_RATIO². Buka tidak terpengaruh.
 * Periode pantulan sekitar 2,2x lebih panjang, sehingga gerakannya lentur dan tenang.
 */
private const val BOUNCE_DURATION_RATIO = 2.2f
private const val BOUNCE_SLOWDOWN = 1f / (BOUNCE_DURATION_RATIO * BOUNCE_DURATION_RATIO)

/** Pegas melar bawah di akhir buka: dari amplitudo ke 0, dengan redaman lentur dan kekakuan pantulan. */
fun bottomStretchSpring(settings: IslandSettings): FiniteAnimationSpec<Float> {
    val speed = settings.animationSpeed.motionSpeed()
    return spring(
        dampingRatio = bottomStretchDamping(settings.elasticity, settings.bounceStyle),
        stiffness = (BOTTOM_STRETCH_STIFFNESS * speedScale(speed) * BOUNCE_SLOWDOWN).coerceIn(0.5f, 420f),
        // Default 0,01 mematikan pantulan terakhir sekaligus (berhenti mendadak). Ambang kecil membiarkan
        // setiap pantulan meluruh sampai sub-piksel.
        visibilityThreshold = 0.0005f
    )
}

/**
 * Kecepatan awal (per detik) agar pegas [bottomStretchSpring] yang mulai dari 0 langsung
 * melar mulus sampai puncak [bottomStretchAmplitude] lalu memantul alami tanpa jeda tween.
 */
fun bottomStretchLaunchVelocity(settings: IslandSettings): Float {
    val amp = bottomStretchAmplitude(settings.elasticity)
    if (amp <= 0f) return 0f
    val zeta = bottomStretchDamping(settings.elasticity, settings.bounceStyle)
    if (zeta >= 1f) return 0f
    val speed = settings.animationSpeed.motionSpeed()
    val k = (BOTTOM_STRETCH_STIFFNESS * speedScale(speed) * BOUNCE_SLOWDOWN).coerceIn(0.5f, 420f)
    val omega = kotlin.math.sqrt(k)
    val sinComp = kotlin.math.sqrt((1f - zeta * zeta).coerceAtLeast(1e-4f))
    val factor = kotlin.math.exp(zeta * kotlin.math.acos(zeta.coerceIn(0f, 0.9999f)) / sinComp)
    return amp * omega * factor
}

/**
 * Jendela denyut kapsul (dalam progress layar). Saat tutup, progress turun: sebelum kontak nilainya lebih besar
 * dari kontak, sesudah kontak lebih kecil. Pukulan dibuat CEPAT (jendela sebelum kontak sempit: kapsul siap),
 * pemulihan lebih PANJANG (jendela sesudah kontak lebar), seperti bola yang memantul.
 */
private const val TUCK_APPROACH_SPAN = 0.05f
private const val TUCK_IMPACT_SPAN = 0.26f
/** Pemulihan setelah pukulan: kapsul sedikit memanjang lagi (lobus negatif), lalu kembali ke bentuk semula. */
private const val TUCK_RECOIL_END = 0.42f
private const val TUCK_RECOIL_AMP = 0.18f

/**
 * Denyut kapsul saat shell masuk (tutup): satu lobus yang berpusat tepat di [contact] (titik kontak, lihat
 * closeContactProgress). Puncak = 1 di kontak, nol di luar jendela. Murni fungsi progress, sehingga membalik
 * tap tidak berkedip dan tidak ada denyut kedua.
 */
fun closeTuckPulse(reveal: Float, contact: Float): Float {
    val x = reveal.coerceIn(0f, 1f) - contact
    // x > 0: shell belum sampai kontak (progress masih di atas kontak). x < 0: shell sudah masuk ke kapsul.
    if (x >= TUCK_APPROACH_SPAN) return 0f
    if (x > 0f) return (0.5 + 0.5 * kotlin.math.cos(Math.PI * x / TUCK_APPROACH_SPAN)).toFloat()
    if (x > -TUCK_IMPACT_SPAN) return (0.5 + 0.5 * kotlin.math.cos(Math.PI * x / TUCK_IMPACT_SPAN)).toFloat()
    if (x > -TUCK_RECOIL_END) {
        // Lobus pemulihan: nol di akhir pukulan, minimum negatif di tengah, nol lagi di ujung jendela.
        val t = (-TUCK_IMPACT_SPAN - x) / (TUCK_RECOIL_END - TUCK_IMPACT_SPAN)
        return (-TUCK_RECOIL_AMP * kotlin.math.sin(Math.PI * t)).toFloat()
    }
    return 0f
}

/**
 * Progress layar saat tepi bawah shell pertama kali menyentuh tepi bawah kapsul: saat kapsul menerima shell.
 * Dihitung dari geometri yang sama dengan render (bukan tebakan), sehingga denyut kapsul selalu pas saat masuk.
 */
fun closeContactProgress(g: CloseGeometry): Float {
    val capB = closeCapsuleBottomDp(g)
    val shellB = g.shellTopDp + g.shellHDp
    if (capB >= g.capHDp) return 0f
    if (shellB <= g.capHDp) return 1f
    var lo = 0f
    var hi = 1f
    repeat(24) {
        val mid = (lo + hi) * 0.5f
        if (closeShellBottomDp(g, mid) > g.capHDp) hi = mid else lo = mid
    }
    return shellLagInverse(lo)
}

/**
 * Pegas morph untuk buka DAN tutup. Kedua arah memakai parameter identik sehingga pembalikan
 * saat disentuh berulang tidak membuat shell mengejar dua target dengan kurva yang berbeda.
 * Root morph opts into the underdamped preset when jelly is enabled. Other callers can
 * request critical damping for content transitions that must not rebound.
 * INSTANT langsung snap.
 */
fun islandMorphSpring(
    settings: IslandSettings,
    criticallyDamped: Boolean = true
): FiniteAnimationSpec<Float> {
    if (settings.expandStyle == ExpandStyle.INSTANT) return snap()
    val speed = settings.animationSpeed.motionSpeed()
    return spring(
        dampingRatio = if (criticallyDamped) 1f else jellyDamping(settings.elasticity),
        stiffness = (MORPH_STIFFNESS * speedScale(speed)).coerceIn(12f, 420f),
        visibilityThreshold = 0.001f
    )
}

/**
 * Spring geometri for independently measured layout values. Kept critically damped
 * by callers so these layout measurements do not create a second set of rebounds;
 * the shared root morph spring owns the visible jelly physics.
 */
fun islandGeometrySpring(
    settings: IslandSettings,
    criticallyDamped: Boolean = true
): FiniteAnimationSpec<Dp> {
    if (settings.expandStyle == ExpandStyle.INSTANT) return snap()
    val speed = settings.animationSpeed.motionSpeed()
    return spring(
        dampingRatio = if (criticallyDamped) 1f else jellyDamping(settings.elasticity),
        stiffness = (GEOMETRY_STIFFNESS * speedScale(speed)).coerceIn(12f, 420f),
        visibilityThreshold = 0.05.dp
    )
}

/** Spring untuk feedback mikro (tekan/tahan) yang tetap berada di dalam batas komponennya. */
fun islandMicroSpring(stiffness: Float = 620f): FiniteAnimationSpec<Float> =
    spring(dampingRatio = 1f, stiffness = stiffness.coerceIn(120f, 1_000f), visibilityThreshold = 0.001f)

/**
 * Pegas elemen di dalam pulau (ikon, teks, gelombang audio). Kekakuan dan redaman sama dengan morph
 * shell, sehingga konten dan shell selesai bersamaan dan tidak saling tarik. Reduced-motion memakai tween pendek.
 */
fun islandSpring(settings: IslandSettings, reducedMotion: Boolean = false): FiniteAnimationSpec<Float> {
    val speed = settings.animationSpeed.motionSpeed()
    if (reducedMotion) {
        return tween(durationMillis = (285 / speed).toInt().coerceIn(190, 360), easing = CubicBezierEasing(0.18f, 0.78f, 0.22f, 1.0f))
    }
    return spring(dampingRatio = 1f, stiffness = (MORPH_STIFFNESS * speedScale(speed)).coerceIn(12f, 420f))
}

/**
 * Opasitas shell saat morph. Shell tetap penuh selama masih jauh lebih besar dari kapsul, lalu menyatu
 * ke kapsul di rentang kecil dekat ukuran kapsul; tidak memudar di tengah udara.
 * Satu kurva untuk kedua arah, sehingga membalik di tengah jalan tidak membuat alpha melompat.
 */
fun morphShellAlpha(progress: Float): Float = smooth(progress.coerceIn(0f, 1f), 0.04f, 0.18f)

/** Opasitas lapisan kaca bagian dalam; mengikuti progress yang sama dalam kedua arah. */
fun morphInnerSurfaceAlpha(reveal: Float): Float = smooth(reveal.coerceIn(0f, 1f), 0.03f, 0.22f)

/** Opasitas kapsul compact adalah komplemen shell, jadi hand-off selalu tepat berpasangan. */
fun compactHandoffAlpha(reveal: Float): Float = 1f - morphShellAlpha(reveal)

/** Kapsul mulai memudar pada progress ini bila tidak ada cover (nilai bawaan / uji). */
const val CAPSULE_FADE_START = 0.20f

/** Lebar rentang pudar kapsul dalam progress. Lebih lebar agar sisa shell di bawah kapsul memudar perlahan. */
const val CAPSULE_FADE_SPAN = 0.45f

/**
 * Opasitas wajah kapsul selama morph. Kapsul tetap opaque sampai shell TERSEBUT sudah sepenuhnya masuk
 * ke dalam kapsul ([coverStart], dari [closeCoverProgress]); baru setelah itu memudar. Dengan begitu tidak
 * ada bagian shell yang hilang di tengah jalan: shell hanya lenyap setelah benar-benar berada di belakang
 * kapsul. Satu kurva untuk buka dan tutup, sehingga membalik tap tidak pernah berkedip.
 */
fun capsuleFaceAlpha(progress: Float, coverStart: Float = CAPSULE_FADE_START): Float {
    val start = coverStart.coerceIn(0f, 1f)
    val end = (start + CAPSULE_FADE_SPAN).coerceAtMost(1f).coerceAtLeast(start + 0.0001f)
    return 1f - smooth(progress.coerceIn(0f, 1f), start, end)
}

/** Rasio respons sisi terhadap tarikan bawah. Sisi menyempit saat bawah melar dan melebar saat recoil. */
const val JELLY_SIDE_RATIO = 0.70f

// jellyBottomPulse/jellySidePulse live in IslandJelly.kt beside the shared spring sampler.

/** Geometri shell yang dibekukan selama satu transisi buka/tutup. */
data class CloseGeometry(
    val shellWDp: Float,
    val shellHDp: Float,
    val shellTopDp: Float,
    val offsetDp: Float,
    val rx: Float,
    val ry: Float,
    val capWDp: Float,
    val capHDp: Float,
    /** Besar melar bawah (fraksi tinggi shell). 0 = tanpa jelly. */
    val bottomGain: Float = 0f,
    /** Besar melar sisi (fraksi lebar shell). 0 = tanpa jelly. */
    val sideGain: Float = 0f
)

/** Skala X akhir shell tutup (fraksi shell). */
// Ujung tutup = 68% kapsul dikurangi 10 dp. [minRatio] adalah batas bawah rasio: potret memakai 0,2 (lebar)
// dan 0,1 (tinggi) seperti sebelumnya; landscape memakai batas kecil agar ujung tidak melewati kapsul
// ketika shell jauh lebih lebar dari kapsul.
fun closeEndScaleX(startWDp: Float, shellWDp: Float, minRatio: Float = 0.2f): Float =
    ((startWDp * MORPH_CLOSE_SHRINK - MORPH_CLOSE_INSET_DP) / shellWDp.coerceAtLeast(1f)).coerceIn(minRatio, 1f)

fun closeEndScaleY(startHDp: Float, shellHDp: Float, minRatio: Float = 0.1f): Float =
    ((startHDp * MORPH_CLOSE_SHRINK - MORPH_CLOSE_INSET_DP) / shellHDp.coerceAtLeast(1f)).coerceIn(minRatio, 1f)

/** Lebar dasar menyusut bersama tinggi; pulse dari spring morph menguncupkan/melepas sisi. */
fun closeShellScaleX(
    m: Float,
    rx: Float,
    sideGain: Float = 0f,
    pulse: Float = 0f,
    sidePulse: Float = jellySidePulse(pulse)
): Float {
    val base = (rx + (1f - rx) * closeBottomEase(m)).coerceAtLeast(0.3f)
    return base * (1f + sideGain * sidePulse)
}

/**
 * Tepi bawah kapsul akhir (dp, koordinat stage). Shell tutup berakhir menempel di TEPI ATAS kapsul (y = 0),
 * di belakangnya, bukan di tengah. Di bawah garis ini shell menjulur sebagai ekor.
 */
fun closeCapsuleBottomDp(g: CloseGeometry): Float = g.ry * g.shellHDp

/**
 * Kurva tepi bawah saat tutup. Tepi bawah turun ke kapsul lebih dulu dan cepat (kubik), sehingga shell
 * memipih dan memendek SEBELUM tepi atasnya masuk. Tepi atas tetap linier. Kurva sama untuk buka dan tutup.
 */
fun closeBottomEase(m: Float): Float {
    val x = m.coerceIn(0f, 1f)
    return x * x * x
}

/** Tepi atas shell tutup (dp, koordinat stage) pada progress [m]: linier dari tepi atas kapsul (y = 0) ke tepi kartu. */
fun closeShellTopDp(g: CloseGeometry, m: Float): Float = g.shellTopDp * m

/** Tepi bawah shell tutup (dp, koordinat stage) pada progress [m], memakai [closeBottomEase]. */
fun closeShellBottomDp(g: CloseGeometry, m: Float, pulse: Float = 0f): Float {
    val capB = closeCapsuleBottomDp(g)
    val shellB = g.shellTopDp + g.shellHDp
    // The top edge remains pinned; only the lower half stretches and recoils.
    // Panjang badan (tepi bawah kartu − tepi bawah kapsul). Overshoot pegas dikalikan panjang ini,
    // sehingga bawah shell bergerak tepat sebesar simpangan pegas: tidak ada gain tebakan.
    val melar = (shellB - capB) * g.bottomGain * jellyBottomPulse(pulse)
    return capB + (shellB - capB) * closeBottomEase(m) + melar
}

/**
 * Apakah shell tutup pada progress [m] sudah sepenuhnya di dalam kapsul di kedua sumbu. Titik tepi
 * dihitung dari posisi yang sama dengan render: pusat X bergeser ke pusat kapsul, tepi atas turun dari
 * tepi kartu ke tepi kapsul, dan pil dipusatkan secara vertikal.
 */
fun closeShellInsideCapsule(g: CloseGeometry, m: Float): Boolean {
    val w = g.shellWDp * closeShellScaleX(m, g.rx, g.sideGain)
    val top = closeShellTopDp(g, m)
    val bottom = closeShellBottomDp(g, m)
    val cx = g.offsetDp * (1f - m)
    val eps = 0.01f
    return cx - w * 0.5f >= g.offsetDp - g.capWDp * 0.5f - eps &&
        cx + w * 0.5f <= g.offsetDp + g.capWDp * 0.5f + eps &&
        top >= -eps &&
        bottom <= g.capHDp + eps
}

private const val COVER_SAMPLES = 200

/** Batas atas cover tutup. Dipakai juga sebagai batas komposisi kapsul (lihat IslandRoot). */
const val CAPSULE_COVER_MAX = 0.5f

/**
 * Progress terbesar sampai shell SELALU berada di dalam kapsul (dari ujung tutup ke atas, tanpa putus).
 * Kapsul tetap opaque sampai progress ini, jadi shell tidak pernah terlihat setelah masuk ke belakang.
 * Dihitung dengan sampling dari ujung tutup, sehingga tidak bergantung pada asumsi monotonik lebar.
 */
fun closeCoverProgress(g: CloseGeometry): Float {
    var cover = 0f
    for (i in 0..COVER_SAMPLES) {
        val m = i / COVER_SAMPLES.toFloat()
        if (!closeShellInsideCapsule(g, m)) break
        cover = m
    }
    return cover.coerceAtMost(CAPSULE_COVER_MAX)
}

/**
 * Waktu kapsul menerima ketukan dipadatkan 2,5x: ketukan selesai pada sekitar 7 % awal buka
 * (bukan menunggu separuh gerakan), jadi kapsul bereaksi bersamaan dengan kartu mulai keluar.
 */
private const val RECEIVER_TIME_SCALE = 2.5f

/** Kompresi kecil kapsul saat menerima kartu (sumbu X dan Y sama). Tidak pernah melebihi 1. */
fun capsuleReceiverScale(reveal: Float): Float {
    val handoff = compactHandoffAlpha((reveal * RECEIVER_TIME_SCALE).coerceIn(0f, 1f))
    return (0.94f + 0.06f * handoff).coerceIn(0.94f, 1f)
}

/** Kedalaman kompresi kapsul saat pukulan kontak saat tutup (fraksi tinggi). */
private const val CLOSE_IMPACT_DEPTH = 0.10f

/**
 * Skala vertikal kapsul: kompresi penerimaan [capsuleReceiverScale] tetap dipakai apa adanya, baik buka maupun tutup.
 * Saat tutup dan elastisitas aktif, kompresi itu dibuat memball: di titik kontak kapsul ditekan lebih dalam
 * (lobus [closeTuckPulse]), lalu memantul sedikit dan kembali ke kurva kompresi semula.
 * Elastisitas NONE: kompresi biasa tanpa pantulan.
 */
fun capsuleImpactScaleY(reveal: Float, contact: Float, closeMix: Float, bouncy: Boolean): Float {
    val open = capsuleReceiverScale(reveal)
    if (!bouncy) return open
    // Tutup: satu pantulan saja. Kompresi penerimaan tidak ikut dikali, supaya tidak ada gerakan kedua
    // (kapsul kembali ke bentuk asli) setelah pantulan.
    val close = 1f - CLOSE_IMPACT_DEPTH * closeTuckPulse(reveal, contact)
    // closeMix (0..1) bergerak mulus mengikuti arah gerak, sehingga membalik animasi di tengah jalan
    // tidak melompat dari satu rumus ke rumus lain. Pada keadaan diam hasilnya sama persis dengan dulu.
    val w = closeMix.coerceIn(0f, 1f)
    return open + (close - open) * w
}

/** Durasi peralihan [closeMix] saat arah gerak berubah. */
const val IMPACT_MIX_MS = 160

/** Bentuk kapsul yang dipilih pengguna. Menentukan bentuk akhir shell saat menyusut ke kapsul. */
enum class CapsuleKind { PILL, NOTCH, SHARP_TOP }

/** Radius sudut (atas, bawah) dalam dp untuk kapsul akhir. Notch dan atas tajam rata di tepi atas layar. */
fun capsuleEndRadiiDp(kind: CapsuleKind, compactHeightDp: Float): Pair<Float, Float> {
    val h = compactHeightDp.coerceAtLeast(0f)
    return when (kind) {
        CapsuleKind.PILL -> h * 0.5f to h * 0.5f
        CapsuleKind.SHARP_TOP -> 0f to h * 0.5f
        CapsuleKind.NOTCH -> 0f to h * 0.55f
    }
}

/**
 * Radius atas dan bawah shell saat morph (dp): dari sudut kartu ke sudut kapsul akhir.
 * Buka dan tutup memakai blend yang sama seperti [islandMorphRadiiDp].
 */
fun islandMorphRadiiDp(
    compactHeightDp: Float,
    expandedCornerRadiusDp: Float,
    reveal: Float,
    kind: CapsuleKind
): Pair<Float, Float> {
    val (topEnd, botEnd) = capsuleEndRadiiDp(kind, compactHeightDp)
    val expanded = expandedCornerRadiusDp.coerceAtLeast(0f)
    // Radius bergerak bersama skala pada satu kurva reversibel.
    val blend = smooth(reveal.coerceIn(0f, 1f), 0f, 1f)
    return (topEnd + (expanded - topEnd) * blend) to (botEnd + (expanded - botEnd) * blend)
}

// ---------------------------------------------------------------------------------------------
// Banner: masuk dan "tuck" ke kapsul memakai satu jalur yang sama (geser ke atas dan timeout).
// ---------------------------------------------------------------------------------------------
const val BANNER_TUCK_MS = 460
val BannerTuckEasing = CubicBezierEasing(0.30f, 0f, 0.15f, 1f)

fun tuckScaleX(e: Float): Float = (1f - 0.54f * e).coerceIn(0.46f, 1f)
fun tuckScaleY(e: Float): Float = (1f - 0.70f * e).coerceIn(0.30f, 1f)

/** Memudar hanya di bagian akhir agar kartu yang menyusut masih terbaca. */
fun tuckAlpha(e: Float): Float {
    val t = ((e - 0.28f) / 0.72f).coerceIn(0f, 1f)
    return 1f - t * t * (3f - 2f * t)
}


/** Progress masuk banner (0 = di dalam kapsul, 1 = di tempat) dari kanal offset -26 dp. */
fun bannerEnterT(offsetDp: Float): Float = (1f - offsetDp / -26f).coerceIn(0f, 1f)

/**
 * Satu catatan penutupan. Cover dihitung sekali untuk kombinasi (geometri, slider sudut, elastisitas);
 * bila salah satunya berubah, catatan lama dibuang dan diganti yang baru. Tutup berikutnya hanya membaca.
 */
object CloseProfileCache {
    // Bentuk kapsul ikut dalam kunci: geometri bisa sama saat pil <-> notch, tapi penutupannya berbeda.
    private data class Key(
        val geo: CloseGeometry,
        val cornerDp: Int,
        val elasticity: com.faris.island.core.Elasticity,
        val kind: CapsuleKind
    )

    private var key: Key? = null
    private var cover: Float = 0f

    fun coverFor(
        geo: CloseGeometry,
        cornerDp: Int,
        elasticity: com.faris.island.core.Elasticity,
        kind: CapsuleKind
    ): Float {
        val k = Key(geo, cornerDp, elasticity, kind)
        if (k != key) {
            cover = closeCoverProgress(geo)
            key = k
        }
        return cover
    }
}
