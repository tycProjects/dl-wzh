package com.faris.island.motion.simple

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SimpleMotionTest {

    /** Jalankan morph dengan langkah 1/60 dtk sampai diam. Mengembalikan puncak dan waktu diam (dtk). */
    private fun runToRest(morph: SimpleMorph, speed: Float = 1f): Pair<Float, Float> {
        var peak = morph.value
        var t = 0f
        val dt = 1f / 60f
        while (!morph.isSettled && t < 10f) {
            morph.advance(dt, speed)
            peak = maxOf(peak, morph.value)
            t += dt
        }
        return peak to t
    }

    @Test
    fun opening_overshootsAboutTwoPercent_thenSettlesAtOne() {
        val m = SimpleMorph()
        m.setOpen(true)
        val (peak, settleSec) = runToRest(m)
        val overshoot = peak - 1f
        assertTrue("overshoot harus ada tapi kecil, dapat $overshoot", overshoot > 0.015f && overshoot < 0.025f)
        assertEquals(1f, m.value, 0f)
        assertTrue("harus diam dalam 1,5 dtk, dapat $settleSec", settleSec < 1.5f)
    }

    @Test
    fun closing_hasNoOvershoot() {
        val m = SimpleMorph()
        m.snapTo(1f)
        m.setOpen(false)
        val (peak, _) = runToRest(m)
        assertTrue("tutup critically damped, peak=$peak", peak <= 1f + 1e-4f)
        assertEquals(0f, m.value, 0f)
    }

    @Test
    fun speedTwoX_settlesInAboutHalfTheTime() {
        val normal = SimpleMorph().apply { setOpen(true) }
        val fast = SimpleMorph().apply { setOpen(true) }
        val (_, tNormal) = runToRest(normal, speed = 1f)
        val (_, tFast) = runToRest(fast, speed = 2f)
        val ratio = tNormal / tFast
        assertTrue("rasio waktu harus sekitar 2, dapat $ratio", ratio > 1.8f && ratio < 2.2f)
    }

    @Test
    fun retargetMidFlight_isContinuous_noJumpNoReset() {
        val m = SimpleMorph()
        m.setOpen(true)
        var lastDelta = 0f
        repeat(6) {
            val a = m.value
            m.advance(1f / 60f)
            lastDelta = m.value - a
        }
        val before = m.value
        m.setOpen(false)
        // Langkah nol tidak boleh mengubah posisi, berapa pun target barunya.
        m.advance(0f)
        assertEquals(before, m.value, 0f)
        // Frame pertama setelah membalik: gerak kecil searah momentum, tidak lompat ke target lama.
        val a = m.value
        m.advance(1f / 60f)
        val reversedDelta = m.value - a
        assertTrue("langkah tidak boleh lebih besar dari langkah buka terakhir, $reversedDelta vs $lastDelta",
            abs(reversedDelta) <= abs(lastDelta))
        assertTrue("posisi tidak boleh direset ke 0", m.value > 0.3f)
    }

    @Test
    fun hugeDt_isClampedToMaxStep() {
        val a = SimpleMorph().apply { setOpen(true) }
        val b = SimpleMorph().apply { setOpen(true) }
        a.advance(10f)
        b.advance(SimpleMotionDefaults.MAX_DT_SEC)
        assertEquals(b.value, a.value, 0f)
    }

    @Test
    fun snapTo_zeroesVelocity_soNoDriftAfterwards() {
        val m = SimpleMorph().apply { setOpen(true) }
        repeat(4) { m.advance(1f / 60f) }
        m.snapTo(0.5f)
        assertEquals(0.5f, m.value, 0f)
        assertTrue(m.isSettled)
        m.advance(1f / 60f)
        assertEquals(0.5f, m.value, 0f)
    }

    @Test
    fun capsuleAlpha_isOneAtStart_andZeroAfterFadeWindow() {
        assertEquals(1f, SimpleGeometry.capsuleAlpha(0f), 0f)
        assertEquals(0f, SimpleGeometry.capsuleAlpha(0.22f), 1e-6f)
        assertEquals(0f, SimpleGeometry.capsuleAlpha(1f), 0f)
    }

    @Test
    fun capsuleAlpha_isMonotonicDecreasing() {
        var prev = Float.MAX_VALUE
        for (i in 0..100) {
            val a = SimpleGeometry.capsuleAlpha(i / 100f)
            assertTrue(a <= prev + 1e-6f)
            prev = a
        }
    }

    @Test
    fun panel_fadesInAfterShellGrows_andRisesToZero() {
        assertEquals(0f, SimpleGeometry.panelAlpha(0.32f), 1e-6f)
        assertEquals(1f, SimpleGeometry.panelAlpha(0.9f), 1e-6f)
        assertEquals(-8f, SimpleGeometry.panelOffsetDp(0f), 1e-6f)
        assertEquals(0f, SimpleGeometry.panelOffsetDp(1f), 1e-6f)
    }

    @Test
    fun shell_interpolatesSizeAndRadius() {
        assertEquals(126f, SimpleGeometry.shellWidthDp(0f, 126f, 344f), 0f)
        assertEquals(344f, SimpleGeometry.shellWidthDp(1f, 126f, 344f), 0f)
        assertEquals(18.5f, SimpleGeometry.shellRadiusDp(0f, 37f, 30f), 1e-6f)
        assertEquals(30f, SimpleGeometry.shellRadiusDp(1f, 37f, 30f), 1e-6f)
        // Radius dijepit ke 0..1 pada input, sehingga tidak keluar dari rentang kapsul-panel.
        assertEquals(30f, SimpleGeometry.shellRadiusDp(5f, 37f, 30f), 1e-6f)
    }

    @Test
    fun settleCheck_matchesDemoThresholds() {
        val s = SimpleSpring()
        s.retarget(1f, opening = true)
        assertFalse(s.isSettled)
        s.jumpTo(1f)
        assertTrue(s.isSettled)
    }
}
