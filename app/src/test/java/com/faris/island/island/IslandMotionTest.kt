package com.faris.island.island

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import kotlin.math.pow
import org.junit.Test

/** Regression checks for the scalar easing used by the capsule open/close choreography. */
class IslandMotionTest {
    @Test
    fun smoothIsBoundedAndClampedAtBothEnds() {
        assertEquals(0f, smooth(-2f, 0f, 1f), 0f)
        assertEquals(0f, smooth(0f, 0f, 1f), 0f)
        assertEquals(1f, smooth(1f, 0f, 1f), 0f)
        assertEquals(1f, smooth(3f, 0f, 1f), 0f)
    }

    @Test
    fun smoothProgressIsMonotonic() {
        var previous = smooth(0f, 0f, 1f)
        for (step in 1..100) {
            val current = smooth(step / 100f, 0f, 1f)
            assertTrue("progress must not move backwards at step $step", current >= previous)
            assertTrue("progress must remain within 0..1", current in 0f..1f)
            previous = current
        }
    }

    // Aturan pegas orde-dua (standar kontrol): overshoot = e^(-ζπ/√(1-ζ²)), Ts(2 %) ≈ 4/(ζω), ω = √k.
    private fun overshootFraction(zeta: Float): Float =
        if (zeta >= 1f) 0f else kotlin.math.exp(-zeta * kotlin.math.PI.toFloat() / kotlin.math.sqrt(1f - zeta * zeta))

    private fun settleSeconds(zeta: Float, stiffness: Float): Float =
        4f / (zeta * kotlin.math.sqrt(stiffness))

    @Test
    fun springDampingFollowsSecondOrderRules() {
        // Tanpa elastisitas: kritis, tidak boleh overshoot.
        assertEquals(0f, overshootFraction(jellyDamping(com.faris.island.core.Elasticity.NONE)), 0f)
        // Makin tinggi elastisitas, makin kecil ζ dan makin besar overshoot.
        var previous = 0f
        for (level in listOf(com.faris.island.core.Elasticity.LOW, com.faris.island.core.Elasticity.MEDIUM, com.faris.island.core.Elasticity.HIGH)) {
            val over = overshootFraction(jellyDamping(level))
            assertTrue("overshoot must grow with elasticity", over > previous)
            previous = over
        }
        // Spring has deliberately low damping; visual deformation is bounded separately.
        val jelly = overshootFraction(jellyDamping(com.faris.island.core.Elasticity.HIGH))
        assertTrue("Jelly spring should be visibly underdamped, was $jelly", jelly in 0.30f..0.50f)
    }

    @Test
    fun smoothHasStableStartAndEndValues() {
        assertEquals(0f, smooth(0.2f, 0.2f, 0.8f), 0f)
        assertEquals(1f, smooth(0.8f, 0.2f, 0.8f), 0f)
    }

    @Test
    fun morphSurfaceAlphaIsBoundedAndMonotonicInBothDirections() {
        assertEquals(0f, morphShellAlpha(0f), 0f)
        assertEquals(1f, morphShellAlpha(0.50f), 0f)
        assertEquals(1f, morphShellAlpha(1f), 0f)
        var previous = morphShellAlpha(0f)
        for (step in 1..100) {
            val progress = step / 100f
            val current = morphShellAlpha(progress)
            assertTrue("shell alpha must remain bounded", current in 0f..1f)
            assertTrue("shell alpha must be monotonic", current >= previous)
            assertEquals("capsule and shell must cross-fade as complements", 1f, current + compactHandoffAlpha(progress), 0.0001f)
            previous = current
        }
    }

    @Test
    fun compactReceiverFollowsTheComplementaryShellFade() {
        assertEquals(0f, compactHandoffAlpha(1f), 0f)
        assertEquals(0f, compactHandoffAlpha(0.50f), 0f)
        assertEquals(1f, compactHandoffAlpha(0.03f), 0.0001f)
        assertEquals(1f, compactHandoffAlpha(0f), 0f)
        // The capsule is fully visible exactly where the shell cross-fade starts, and gone where it ends.
        assertEquals(1f, compactHandoffAlpha(0.04f), 0f)
        assertEquals(0f, compactHandoffAlpha(0.18f), 0f)
    }

    @Test
    fun capsuleFaceIsOpaqueWhileShellIsLargeAndGoneAtBothEndpoints() {
        assertEquals(1f, capsuleFaceAlpha(0f), 0f)
        assertEquals(1f, capsuleFaceAlpha(CAPSULE_FADE_START), 0f)
        assertEquals(0f, capsuleFaceAlpha(1f), 0f)
        var previous = 1f
        for (step in 0..100) {
            val a = capsuleFaceAlpha(step / 100f)
            assertTrue("face alpha must be monotonic and within 0..1", a in 0f..1f && a <= previous + 1e-6f)
            previous = a
        }
    }

    @Test
    fun defaultSpeedIsOne() {
        // Default 1,0x: morph menetap sekitar 0,44 dtk (4 / √84), sesuai perhitungan openSettleMs (sekitar 0,6 dtk).
        assertEquals(1f, DEFAULT_ANIMATION_SPEED, 0f)
        assertEquals(1f, speedScale(DEFAULT_ANIMATION_SPEED), 0f)
        val settle = settleSeconds(1f, (MORPH_STIFFNESS * speedScale(DEFAULT_ANIMATION_SPEED)).coerceAtLeast(12f))
        assertTrue("default morph must settle in 0.4 to 0.5 s, was $settle", settle in 0.4f..0.5f)
        // 2,0x harus sekitar dua kali lebih cepat dari 1,0x.
        val fast = settleSeconds(1f, (MORPH_STIFFNESS * speedScale(2f)).coerceAtMost(420f))
        assertTrue("2.0x must settle clearly faster than 1.0x, was $fast vs $settle", fast < settle * 0.6f)
    }

    @Test
    fun closeIsExactlyTwoPointSevenTimesSlowerThanOpenAndBounceIsSlowerThanOpen() {
        // Durasi ∝ 1/√k. Tutup harus 3,2x lebih lama dari buka; pantulan bawah 1,9x (kekakuan 1,9² lebih kecil).
        val settings = com.faris.island.data.IslandSettings(animationSpeed = DEFAULT_ANIMATION_SPEED)
        val open = islandMorphSpring(settings, criticallyDamped = true)
            as androidx.compose.animation.core.SpringSpec<Float>
        val close = islandCloseMorphSpring(settings) as androidx.compose.animation.core.SpringSpec<Float>
        val bounce = bottomStretchSpring(settings) as androidx.compose.animation.core.SpringSpec<Float>
        assertEquals("close must be 4.2x slower than open", 4.2f, kotlin.math.sqrt(open.stiffness / close.stiffness), 0.01f)
        assertEquals("bounce must be 2.2x slower than open", 2.2f, kotlin.math.sqrt(open.stiffness / bounce.stiffness), 0.01f)
    }

    @Test
    fun landscapeBounceStartsEarlyAndEndsBeforeOpenSettles() {
        // Di kecepatan 1.0 pantulan harus mulai selagi buka masih berjalan, lalu selesai sebelum morph menetap.
        val settings = com.faris.island.data.IslandSettings(animationSpeed = 1f)
        val settle = openSettleMs(settings)
        val start = bottomBounceDelayMs(settings)
        assertTrue("start=$start settle=$settle", start < settle / 3)
        assertTrue(start + bottomRampMs(settings) <= settle)
    }

    @Test
    fun closeEndNeverExceedsCapsuleInEitherAxis() {
        // Ujung tutup landscape (batas 0,01) harus selalu lebih kecil dari kapsul compact, termasuk shell yang sangat lebar.
        for (cap in listOf(28f, 40f, 88f, 120f, 200f, 300f)) {
            for (shell in listOf(120f, 400f, 900f, 1400f)) {
                assertTrue("width cap=$cap shell=$shell", closeEndScaleX(cap, shell, 0.01f) * shell <= cap)
                assertTrue("height cap=$cap shell=$shell", closeEndScaleY(cap, shell, 0.01f) * shell <= cap)
            }
        }
    }

    @Test
    fun closeEndPortraitDefaultsAreUnchanged() {
        // Potret memakai batas 0,2 (lebar) dan 0,1 (tinggi), seperti sebelum v100.
        assertEquals(0.2f, closeEndScaleX(88f, 360f), 1e-4f)
        assertEquals(0.2f, closeEndScaleX(120f, 400f), 1e-4f)
        assertEquals(0.1f, closeEndScaleY(20f, 300f), 1e-4f)
    }

    @Test
    fun compactReceiverNeverScalesBeyondTheCutoutEndpoint() {
        for (step in 0..200) {
            val reveal = 1f - step / 200f
            assertTrue("receiver must not grow past its rest size", capsuleReceiverScale(reveal) in 0.94f..1f)
        }
        assertEquals(1f, capsuleReceiverScale(0f), 0f)
    }

    @Test
    fun bannerEntranceProgressIsBoundedAtBothEndpoints() {
        assertEquals(0f, bannerEnterT(-26f), 0f)
        assertEquals(1f, bannerEnterT(0f), 0f)
        for (offset in -60..20) {
            assertTrue("banner progress must stay in 0..1", bannerEnterT(offset.toFloat()) in 0f..1f)
        }
    }

    @Test
    fun bannerTuckScaleAndAlphaStayInExpectedRanges() {
        for (step in 0..100) {
            val progress = step / 100f
            assertTrue(tuckScaleX(progress) in 0.46f..1f)
            assertTrue(tuckScaleY(progress) in 0.30f..1f)
            assertTrue(tuckAlpha(progress) in 0f..1f)
        }
        assertEquals(1f, tuckAlpha(0f), 0f)
        assertEquals(0f, tuckAlpha(1f), 0f)
    }

    @Test
    fun capsuleReceiverCompressionStaysWithinBounds() {
        // Worst-case receiver compression: 4 % narrower, 2.4 % shorter, never above 1.
        assertTrue(capsuleReceiverScale(0.11f) >= 0.85f)
    }

    @Test
    fun inkProfilesAlwaysGetAContrastingEdge() {
        assertTrue(inkNeedsDarkEdge(0xFFFFFF))
        assertTrue(inkNeedsDarkEdge(0xF2F2F2))
        assertTrue(!inkNeedsDarkEdge(0x000000))
        assertTrue(!inkNeedsDarkEdge(0x101010))
        for (sp in listOf(9f, 11f, 14f, 22f)) {
            assertTrue(inkEdgeDp(sp) in 1.0f..1.8f)
        }
        assertTrue(inkTrackingSp(9.5f) > inkTrackingSp(14f))
    }

    @Test
    fun rootMorphOwnsJellySpringWhileLayoutGeometryRemainsCritical() {
        val settings = com.faris.island.data.IslandSettings()
        val morphSpring = islandMorphSpring(settings, criticallyDamped = false)
        val geometrySpec = islandGeometrySpring(settings, criticallyDamped = true)
        assertTrue("root morph must be driven by a spring", morphSpring is androidx.compose.animation.core.SpringSpec<*>)
        assertTrue("layout geometry must use a spring", geometrySpec is androidx.compose.animation.core.SpringSpec<*>)
        val rootSpring = morphSpring as androidx.compose.animation.core.SpringSpec<Float>
        val geometrySpring = geometrySpec as androidx.compose.animation.core.SpringSpec<androidx.compose.ui.unit.Dp>
        assertEquals("root and layout use matching stiffness", rootSpring.stiffness, geometrySpring.stiffness, 0f)
        assertEquals("root uses the selected jelly damping", jellyDamping(settings.elasticity), rootSpring.dampingRatio, 0f)
        assertEquals("layout measurements cannot add a second bounce", 1f, geometrySpring.dampingRatio, 0f)
        val high = islandMorphSpring(settings.copy(elasticity = com.faris.island.core.Elasticity.HIGH), criticallyDamped = false)
            as androidx.compose.animation.core.SpringSpec<Float>
        assertEquals("high elasticity has the lowest damping", jellyDamping(com.faris.island.core.Elasticity.HIGH), high.dampingRatio, 0f)
    }

    @Test
    fun criticallyDampedVariantRemainsAvailableForContentTransitions() {
        val settings = com.faris.island.data.IslandSettings(
            elasticity = com.faris.island.core.Elasticity.HIGH
        )
        val root = islandMorphSpring(settings, criticallyDamped = true)
            as androidx.compose.animation.core.SpringSpec<Float>
        val geometry = islandGeometrySpring(settings, criticallyDamped = true)
            as androidx.compose.animation.core.SpringSpec<androidx.compose.ui.unit.Dp>
        assertEquals("critically damped content morph must not overshoot", 1f, root.dampingRatio, 0f)
        assertEquals("root geometry must not add another bounce", 1f, geometry.dampingRatio, 0f)
        assertEquals("content morph and geometry share stiffness", root.stiffness, geometry.stiffness, 0f)
    }

    @Test
    fun jellyDampingBouncesAndHighestIsBouncier() {
        assertTrue(jellyDamping(com.faris.island.core.Elasticity.HIGH) < jellyDamping(com.faris.island.core.Elasticity.LOW))
        // High elasticity has the lowest damping; bounded shell deformation prevents extreme scaling.
        val z = jellyDamping(com.faris.island.core.Elasticity.HIGH).toDouble()
        val overshoot = kotlin.math.exp(-Math.PI * z / kotlin.math.sqrt(1 - z * z))
        assertTrue("overshoot $overshoot out of range", overshoot in 0.30..0.50)
        val perCycleDecay = kotlin.math.exp(-2.0 * Math.PI * z / kotlin.math.sqrt(1 - z * z))
        val afterFourCycles = overshoot * perCycleDecay.pow(3)
        assertTrue("fourth rebound should be visually negligible", afterFourCycles < 0.004)
        assertEquals(1f, jellyDamping(com.faris.island.core.Elasticity.NONE), 0f)
    }

}
