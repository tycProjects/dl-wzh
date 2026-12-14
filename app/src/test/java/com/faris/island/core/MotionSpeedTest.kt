package com.faris.island.core

import com.faris.island.data.IslandSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class MotionSpeedTest {
    private val eps = 1e-4f

    @Test fun defaultSettingRunsAsOnePointFourX() {
        assertEquals(1.4f, 1.0f.motionSpeed(), eps)
    }

    @Test fun boostIsMultiplicativeAndLinear() {
        assertEquals(0.7f, 0.5f.motionSpeed(), eps)
        assertEquals(2.1f, 1.5f.motionSpeed(), eps)
    }

    @Test fun clampsToSafeRange() {
        assertEquals(0.05f, 0.0f.motionSpeed(), eps)
        assertEquals(2.8f, 2.0f.motionSpeed(), eps)
    }

    @Test fun boostConstantIsOnePointFour() {
        assertEquals(1.4f, ANIMATION_SPEED_BOOST, eps)
    }

    @Test fun landscapeSpeedAppliesOnlyInLandscape() {
        val settings = IslandSettings(animationSpeed = 1f, landscapeAnimationSpeed = 0.5f)
        assertEquals(0.5f, settings.morphSpeedSettings(true).animationSpeed, eps)
        assertEquals(1f, settings.morphSpeedSettings(false).animationSpeed, eps)
    }
}
