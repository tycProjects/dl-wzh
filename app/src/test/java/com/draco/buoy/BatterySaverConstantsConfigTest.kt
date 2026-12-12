package com.draco.buoy

import com.draco.buoy.models.BatterySaverConstantsConfig
import com.draco.buoy.repositories.constants.PowerManagerLocationModes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatterySaverConstantsConfigTest {
    @Test
    fun importParsesKnownBooleanValues() {
        val config = BatterySaverConstantsConfig()

        config.import("advertise_is_enabled=false,animation_disabled=true")

        assertFalse(config.advertiseIsEnabled)
        assertTrue(config.animationDisabled)
    }

    @Test
    fun importAcceptsAndroid12LocationModeAlias() {
        val config = BatterySaverConstantsConfig()

        config.import("location_mode=4")

        assertEquals(PowerManagerLocationModes.THROTTLE_SCREEN_OFF, config.gpsMode)
    }

    @Test
    fun importIgnoresMalformedAndOutOfRangeValues() {
        val config = BatterySaverConstantsConfig()
        val originalGpsMode = config.gpsMode
        val originalBrightnessFactor = config.adjustBrightnessFactor

        config.import("broken-entry,advertise_is_enabled=maybe,gps_mode=99,adjust_brightness_factor=2.5")

        assertTrue(config.advertiseIsEnabled)
        assertEquals(originalGpsMode, config.gpsMode)
        assertEquals(originalBrightnessFactor, config.adjustBrightnessFactor)
    }

    @Test
    fun importDoesNotThrowOnEmptyOrUnexpectedInput() {
        val config = BatterySaverConstantsConfig()

        config.import("")
        config.import("=value,unknown_key=value,adjust_brightness_factor=not-a-number")

        assertTrue(config.advertiseIsEnabled)
    }
}
