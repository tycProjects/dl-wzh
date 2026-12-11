package com.faris.island.island

import com.faris.island.core.Elasticity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.exp
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sqrt

class IslandJellyTest {
    private fun firstPeak(zeta: Float): Double =
        exp(-zeta * PI / sqrt(1.0 - zeta * zeta))

    private fun cycleDecay(zeta: Float): Double =
        exp(-2.0 * PI * zeta / sqrt(1.0 - zeta * zeta))

    private fun visiblePeakCount(zeta: Float, threshold: Double = 0.001): Int {
        if (zeta >= 1f) return 0
        var peak = firstPeak(zeta)
        var count = 0
        while (peak >= threshold && count < 20) {
            count++
            peak *= cycleDecay(zeta)
        }
        return count
    }

    @Test
    fun bottomBounceHasThreeVisibleReboundsThenSettles() {
        // Setiap puncak = r kali puncak sebelumnya (r = e^(-ζπ/√(1-ζ²))). Tiga puncak ≥ 5 % amplitudo, puncak keempat di bawahnya.
        for (level in listOf(Elasticity.LOW, Elasticity.MEDIUM, Elasticity.HIGH)) {
            val z = bottomStretchDamping(level).toDouble()
            val r = exp(-z * PI / sqrt(1.0 - z * z))
            val peaks = (1..4).map { r.pow(it) }
            assertEquals("$level: three rebounds of at least 5 % amplitude", 3, peaks.count { it >= 0.05 })
            assertTrue("$level: fourth rebound must be below 5 %", peaks[3] < 0.05)
        }
    }

    @Test
    fun selectedDampingProducesAtMostFourVisibleNaturalRebounds() {
        assertEquals(0, visiblePeakCount(jellyDamping(Elasticity.NONE)))
        for (level in listOf(Elasticity.LOW, Elasticity.MEDIUM, Elasticity.HIGH)) {
            val count = visiblePeakCount(jellyDamping(level))
            assertTrue("$level should have 3 or 4 visible peaks, got $count", count in 3..4)
        }
    }

    }
