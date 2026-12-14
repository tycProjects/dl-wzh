package com.faris.island.motion.simple

import kotlin.math.abs

/*
 * Mesin animasi "sederhana". Sengaja terpisah dari island/IslandMotion.kt (bawaan): tidak ada
 * import ke sana, tidak ada Compose di sini, sehingga seluruh file ini bisa diuji di JVM.
 *
 * Port dari demo omni-island:
 *  - satu pegas untuk buka dan tutup (kekakuan 210; redaman 22 saat buka, 30 saat tutup)
 *  - shell tumbuh dari ukuran kapsul ke ukuran panel dengan lerp linear
 *  - kapsul memudar cepat di awal, panel muncul belakangan dan sedikit naik
 *
 * Yang TIDAK ikut: jelly/melar bawah, ekor shell, denyut kapsul, dan cover geometri bawaan.
 */

object SimpleMotionDefaults {
    /** Kekakuan pegas (ω² dalam rad/dtk²). Periode osilasi ~0,43 dtk. */
    const val STIFFNESS = 210f

    /** Redaman saat buka: ζ ≈ 0,76, overshoot ≈ 2 %. */
    const val DAMPING_OPEN = 22f

    /** Redaman saat tutup: ζ ≈ 1,04, tanpa overshoot. */
    const val DAMPING_CLOSE = 30f

    /** Ambang diam: posisi dan kecepatan di bawah nilai ini dianggap selesai. */
    const val SETTLE_POSITION = 0.0008f
    const val SETTLE_VELOCITY = 0.002f

    /** Langkah waktu maksimum per frame, agar pegas tidak meledak saat frame terlambat. */
    const val MAX_DT_SEC = 0.032f

    /** Sub-langkah integrasi per frame (semi-implicit Euler). */
    const val SUBSTEPS = 4

    /** Rentang kecepatan yang diterima dari pengaturan animationSpeed. */
    const val SPEED_MIN = 0.05f
    const val SPEED_MAX = 4f
}

/** Pegas orde-dua satu dimensi. Posisi awal dan kecepatan dibawa saat target berubah. */
class SimpleSpring {
    var x: Float = 0f
        private set
    var v: Float = 0f
        private set
    var target: Float = 0f
        private set
    private var damping: Float = SimpleMotionDefaults.DAMPING_CLOSE

    /** Ganti target. Posisi dan kecepatan tidak disentuh, jadi membalik di tengah jalan tidak melompat. */
    fun retarget(newTarget: Float, opening: Boolean) {
        target = newTarget
        damping = if (opening) SimpleMotionDefaults.DAMPING_OPEN else SimpleMotionDefaults.DAMPING_CLOSE
    }

    /** Sinkronkan posisi dengan nilai yang sedang tampil (kecepatan tetap). */
    fun syncPosition(value: Float) {
        x = value
    }

    /** Lompat tanpa gerak: posisi dan target = [value], kecepatan nol. */
    fun jumpTo(value: Float) {
        x = value
        target = value
        v = 0f
    }

    /** Diam bila sudah dekat target dan hampir tanpa kecepatan. */
    val isSettled: Boolean
        get() = abs(x - target) < SimpleMotionDefaults.SETTLE_POSITION &&
            abs(v) < SimpleMotionDefaults.SETTLE_VELOCITY

    /** Majukan simulasi sebesar [dtSec] detik. Langkah dibatasi [SimpleMotionDefaults.MAX_DT_SEC]. */
    fun step(dtSec: Float) {
        val dt = dtSec.coerceIn(0f, SimpleMotionDefaults.MAX_DT_SEC)
        val h = dt / SimpleMotionDefaults.SUBSTEPS
        repeat(SimpleMotionDefaults.SUBSTEPS) {
            val a = -SimpleMotionDefaults.STIFFNESS * (x - target) - damping * v
            v += a * h
            x += v * h
        }
        if (isSettled) {
            x = target
            v = 0f
        }
    }
}

/** Progres morph 0 (kapsul) sampai 1 (panel). Nilai boleh sedikit lebih dari 1 saat memantul. */
class SimpleMorph {
    internal val spring = SimpleSpring()

    val value: Float get() = spring.x
    val target: Float get() = spring.target
    val isSettled: Boolean get() = spring.isSettled

    /** Arahkan ke buka (true) atau tutup (false). */
    fun setOpen(open: Boolean) {
        spring.retarget(if (open) 1f else 0f, open)
    }

    /** Lompat langsung ke [value] tanpa gerak (dipakai untuk reduced motion). */
    fun snapTo(value: Float) {
        spring.jumpTo(value)
    }

    /** Maju [dtSec] detik, dikali [speed] (1,0 = normal, 1,5 = 1,5x lebih cepat). Mengembalikan progres baru. */
    fun advance(dtSec: Float, speed: Float = 1f): Float {
        val s = speed.coerceIn(SimpleMotionDefaults.SPEED_MIN, SimpleMotionDefaults.SPEED_MAX)
        spring.step(dtSec * s)
        return spring.x
    }
}

/** Fungsi murni untuk geometri dan opasitas. Semua input progres diasumsikan dalam kisaran wajar. */
object SimpleGeometry {
    const val CAPSULE_FADE_START = 0.02f
    const val CAPSULE_FADE_END = 0.22f

    fun smoothStep(x: Float, edge0: Float, edge1: Float): Float {
        val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Opasitas kapsul: 1 saat tertutup, 0 setelah shell cukup besar. */
    fun capsuleAlpha(progress: Float): Float =
        1f - smoothStep(progress, CAPSULE_FADE_START, CAPSULE_FADE_END)

}
