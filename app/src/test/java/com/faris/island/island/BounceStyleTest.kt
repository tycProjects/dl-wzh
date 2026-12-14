package com.faris.island.island

import com.faris.island.core.BounceStyle
import com.faris.island.core.Elasticity
import com.faris.island.data.IslandSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BounceStyleTest {

    @Test
    fun defaultIsClassicBounce() {
        assertEquals(BounceStyle.CLASSIC, IslandSettings().bounceStyle)
    }

    @Test
    fun classicNeverSquashesSides() {
        val s = IslandSettings(bounceStyle = BounceStyle.CLASSIC, sideSquash = 1f)
        assertEquals(0f, sideSquashRatio(s), 0f)
    }

    @Test
    fun squashUsesUserStrengthClamped() {
        assertEquals(0.4f, sideSquashRatio(IslandSettings(bounceStyle = BounceStyle.SQUASH, sideSquash = 0.4f)), 1e-6f)
        assertEquals(1f, sideSquashRatio(IslandSettings(bounceStyle = BounceStyle.SQUASH, sideSquash = 3f)), 0f)
        assertEquals(0f, sideSquashRatio(IslandSettings(bounceStyle = BounceStyle.SQUASH, sideSquash = -1f)), 0f)
    }

    @Test
    fun squashKeepsV6DampingAndNoneIsCritical() {
        assertEquals(0.34f, bottomStretchDamping(Elasticity.HIGH, BounceStyle.SQUASH), 1e-6f)
        assertEquals(1f, bottomStretchDamping(Elasticity.NONE, BounceStyle.CLASSIC), 0f)
        assertEquals(1f, bottomStretchDamping(Elasticity.NONE, BounceStyle.SQUASH), 0f)
    }

    @Test
    fun classicShowsThreeToFourRebounds() {
        // Sama seperti IslandJellyTest: puncak = r^k, r = e^(-ζπ/√(1-ζ²)), terlihat bila >= 5 %.
        for (level in listOf(Elasticity.LOW, Elasticity.MEDIUM, Elasticity.HIGH)) {
            val z = bottomStretchDamping(level, BounceStyle.CLASSIC).toDouble()
            val r = Math.exp(-z * Math.PI / Math.sqrt(1.0 - z * z))
            val visible = (1..20).count { Math.pow(r, it.toDouble()) >= 0.05 }
            assertTrue("$level CLASSIC should show 3-4 rebounds, got $visible", visible in 3..4)
        }
    }
}
