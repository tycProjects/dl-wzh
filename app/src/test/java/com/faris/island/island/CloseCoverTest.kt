package com.faris.island.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloseCoverTest {

    /** Kapsul pil, kartu di bawah kapsul seperti pada layar sebenarnya. */
    private fun pillGeometry(): CloseGeometry = CloseGeometry(
        shellWDp = 360f,
        shellHDp = 180f,
        shellTopDp = 42f,
        offsetDp = 0f,
        rx = closeEndScaleX(startWDp = 120f, shellWDp = 360f),
        ry = closeEndScaleY(startHDp = 37f, shellHDp = 180f),
        capWDp = 120f,
        capHDp = 37f
    )

    @Test
    fun jellyDoesNotBreakCoverOrEndpoints() {
        val g = pillGeometry().copy(bottomGain = 0.18f, sideGain = 0.11f)
        assertEquals(180f, closeShellBottomDp(g, 1f) - closeShellTopDp(g, 1f), 1e-3f)
        assertEquals(g.ry * 180f, closeShellBottomDp(g, 0f) - closeShellTopDp(g, 0f), 1e-3f)
        val cover = closeCoverProgress(g)
        for (step in 0..200) {
            assertTrue(closeShellInsideCapsule(g, cover * step / 200f))
        }
    }

    @Test
    fun jellyStretchIsZeroWithoutElasticity() {
        assertEquals(0f, jellyStretchGain(com.faris.island.core.Elasticity.NONE), 0f)
    }

    @Test
    fun recoilReturnsTheBottomAndWidensTheSides() {
        val g = pillGeometry().copy(bottomGain = 0.10f, sideGain = 0.06f)
        val baseWidth = closeShellScaleX(0.65f, g.rx, g.sideGain)
        assertTrue("recoil must widen the sides again", closeShellScaleX(0.65f, g.rx, g.sideGain, -0.4f) > baseWidth)
        assertTrue("recoil must lift the lower edge above rest", closeShellBottomDp(g, 0.65f, -0.4f) < closeShellBottomDp(g, 0.65f))
    }

    @Test
    fun springImpulseOnlyStretchesTheLowerEdgeAndSides() {
        val g = pillGeometry().copy(bottomGain = 0.10f, sideGain = 0.06f)
        val baseBottom = closeShellBottomDp(g, 0.65f)
        val stretchedBottom = closeShellBottomDp(g, 0.65f, 1f)
        assertTrue("jelly impulse must pull the lower edge down", stretchedBottom > baseBottom)
        assertTrue("the impulse must be zero at rest", closeShellBottomDp(g, 0.65f, 0f) == baseBottom)
        val baseWidth = closeShellScaleX(0.65f, g.rx, g.sideGain)
        val stretchedWidth = closeShellScaleX(0.65f, g.rx, g.sideGain, 1f)
        assertTrue("the sides should contract while the lower edge stretches", stretchedWidth < baseWidth)
    }

    @Test
    fun closeShellMatchesCardAtOpenAndCapsuleEndAtClosed() {
        val g = pillGeometry()
        val cardHeight = closeShellBottomDp(g, 1f) - closeShellTopDp(g, 1f)
        val endHeight = closeShellBottomDp(g, 0f) - closeShellTopDp(g, 0f)
        assertEquals(180f, cardHeight, 1e-3f)
        assertEquals(g.ry * 180f, endHeight, 1e-3f)
        assertEquals(42f, closeShellTopDp(g, 1f), 1e-3f)
    }

    @Test
    fun shellIsInsideCapsuleForEveryProgressUpToCover() {
        val g = pillGeometry()
        val cover = closeCoverProgress(g)
        assertTrue("cover must be reachable and bounded", cover in 0.05f..0.6f)
        for (step in 0..200) {
            assertTrue(closeShellInsideCapsule(g, cover * step / 200f))
        }
    }

    @Test
    fun coverIsTightOutsideJustAboveIt() {
        val g = pillGeometry()
        val cover = closeCoverProgress(g)
        assertFalse("shell must still stick out just above cover", closeShellInsideCapsule(g, cover + 0.02f))
    }

    @Test
    fun shellFlattensBeforeItEntersCapsule() {
        // Tepi bawah harus sudah sejajar dengan kapsul sebelum tepi atas menyentuh pusat kapsul.
        val g = pillGeometry()
        val bottomAtCapsuleLine = closeShellBottomDp(g, 0.3f)
        assertTrue("bottom edge should be near capsule bottom at m=0.3", bottomAtCapsuleLine <= 37f + 1f)
    }

    @Test
    fun topEdgeStaysPinnedInGameLandscape() {
        // Mode game: tepi atas di tepi layar (0) dan tidak dipusatkan, jadi tidak boleh bergerak selama morph.
        val g = pillGeometry().copy(shellTopDp = 0f, bottomGain = 0.18f, sideGain = 0.11f)
        for (step in 0..200) {
            assertEquals(0f, closeShellTopDp(g, step / 200f), 1e-3f)
        }
    }

    @Test
    fun closeEndsAtTheCapsuleTopEdgeAndInsideIt() {
        // Titik akhir shell tutup = tepi atas kapsul (y = 0), dan ukuran akhirnya lebih kecil dari kapsul.
        val g = pillGeometry()
        assertEquals(0f, closeShellTopDp(g, 0f), 1e-3f)
        assertTrue("end width must be smaller than capsule", g.shellWDp * g.rx < g.capWDp)
        assertTrue("end height must be smaller than capsule", g.ry * g.shellHDp < g.capHDp)
    }

    @Test
    fun shellIsSmallerThanCapsuleAtContact() {
        // Saat tepi bawah shell menyentuh kapsul, ukuran shell harus sudah lebih kecil dari kapsul.
        val g = pillGeometry()
        val m = shellLagProgress(closeContactProgress(g))
        val w = g.shellWDp * closeShellScaleX(m, g.rx, g.sideGain)
        val h = closeShellBottomDp(g, m) - closeShellTopDp(g, m)
        assertTrue("width at contact must fit inside capsule", w < g.capWDp)
        assertTrue("height at contact must fit inside capsule", h < g.capHDp)
    }

    @Test
    fun tuckPulseLandsOnContactAndIsOneLobe() {
        val g = pillGeometry()
        val c = closeContactProgress(g)
        assertEquals(1f, closeTuckPulse(c, c), 1e-6f)
        assertEquals(0f, closeTuckPulse(c + 0.3f, c), 1e-5f)
        assertEquals(0f, closeTuckPulse(c - 0.5f, c), 1e-5f)
        // Sebelum kontak: jendela sempit, naik mulus dan monoton ke kontak.
        assertEquals(0f, closeTuckPulse(c + 0.05f, c), 1e-5f)
        assertTrue(closeTuckPulse(c + 0.01f, c) > closeTuckPulse(c + 0.03f, c))
        // Sesudah kontak: pemulihan lebih panjang, meluruh mulus dan monoton.
        assertTrue(closeTuckPulse(c - 0.02f, c) > closeTuckPulse(c - 0.12f, c))
        // Pantulan lambat: masih menekan di tengah jendela, lalu sedikit memanjang (nilai negatif), dan kembali ke nol.
        assertTrue(closeTuckPulse(c - 0.2f, c) > 0f)
        assertTrue(closeTuckPulse(c - 0.34f, c) < 0f)
        assertEquals(0f, closeTuckPulse(c - 0.5f, c), 1e-5f)
    }

    @Test
    fun capsuleFaceStaysOpaqueUntilCoverThenFades() {
        val g = pillGeometry()
        val cover = closeCoverProgress(g)
        assertEquals(1f, capsuleFaceAlpha(cover, cover), 1e-6f)
        assertEquals(0f, capsuleFaceAlpha(cover + CAPSULE_FADE_SPAN, cover), 1e-6f)
    }

    }
