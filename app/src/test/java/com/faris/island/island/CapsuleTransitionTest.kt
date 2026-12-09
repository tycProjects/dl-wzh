package com.faris.island.island

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class CapsuleTransitionTest {

    @Test
    fun capsuleIsOpaqueAtStartAndHiddenAtEnd() {
        assertTrue(capsuleFaceAlpha(0f, CAPSULE_FADE_START) > 0.999f)
        assertTrue(capsuleFaceAlpha(1f, CAPSULE_FADE_START) < 0.001f)
    }

    @Test
    fun alphaNeverJumpsBetweenSamples() {
        // Membalik tap di tengah animasi harus mulus: perubahan antar sampel kecil dan tidak pernah meloncat.
        var prev = capsuleFaceAlpha(0f, CAPSULE_FADE_START)
        for (step in 1..1000) {
            val a = capsuleFaceAlpha(step / 1000f, CAPSULE_FADE_START)
            assertTrue("alpha jumped at step $step", abs(a - prev) <= 0.01f)
            prev = a
        }
    }

    @Test
    fun alphaIsMonotonicWhileShellCloses() {
        var prev = 0f
        for (step in 0..1000) {
            val p = 1f - step / 1000f
            val a = capsuleFaceAlpha(p, CAPSULE_FADE_START)
            assertTrue("alpha must rise monotonically while closing", a + 1e-6f >= prev)
            prev = a
        }
    }
}
