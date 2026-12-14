package com.faris.island.system

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeIslandKeyTest {
    @Test
    fun matchesIslandAndLiveAlertKeys() {
        assertTrue(NativeIslandController.isIslandKey("now_bar_enabled"))
        assertTrue(NativeIslandController.isIslandKey("miui_dynamic_island"))
        assertTrue(NativeIslandController.isIslandKey("capsule_enabled"))
        assertTrue(NativeIslandController.isIslandKey("live_alert_enabled"))
        assertTrue(NativeIslandController.isIslandKey("liveAlert"))
    }

    @Test
    fun rejectsUnrelatedKeys() {
        assertFalse(NativeIslandController.isIslandKey("live_wallpaper_enabled"))
        assertFalse(NativeIslandController.isIslandKey("dynamic_refresh_rate"))
        assertFalse(NativeIslandController.isIslandKey("live_alert_sound"))
        assertFalse(NativeIslandController.isIslandKey("island_icon_blacklist"))
        assertFalse(NativeIslandController.isIslandKey("icon_blacklist"))
    }

    @Test
    fun rejectsKeysUnsafeForShellInterpolation() {
        assertFalse(NativeIslandController.isIslandKey("island; rm -rf /"))
        assertFalse(NativeIslandController.isIslandKey("island\$(id)"))
    }

    @Test
    fun hideOnlyWhenAllRequirementsHold() {
        val c = NativeIslandController
        assertTrue(c.shouldHide(musicOnly = true, hideIcons = true, mediaPlaying = true, locked = false))
        assertFalse(c.shouldHide(musicOnly = false, hideIcons = true, mediaPlaying = true, locked = false))
        assertFalse(c.shouldHide(musicOnly = true, hideIcons = false, mediaPlaying = true, locked = false))
        assertFalse(c.shouldHide(musicOnly = true, hideIcons = true, mediaPlaying = false, locked = false))
        assertFalse(c.shouldHide(musicOnly = true, hideIcons = true, mediaPlaying = true, locked = true))
    }

    private fun e(ns: String, key: String) = NativeIslandController.Entry(ns, key, "1")

    @Test
    fun knownMusicKeyWinsAndMasterIsNeverChosen() {
        val chosen = NativeIslandController.choose(
            listOf(
                e("system", "island_weather"),
                e("system", "now_bar_enabled"),
                e("system", "key_now_bar_servicebox_music")
            )
        )
        assertTrue(chosen.map { it.key } == listOf("key_now_bar_servicebox_music"))
    }

    @Test
    fun singleUnknownCandidateIsUsed() {
        assertTrue(NativeIslandController.choose(listOf(e("secure", "live_alert_enabled"))).size == 1)
    }

    @Test
    fun ambiguousUnknownCandidatesChooseNothing() {
        val chosen = NativeIslandController.choose(
            listOf(e("secure", "live_alert_enabled"), e("system", "island_weather"))
        )
        assertTrue(chosen.isEmpty())
    }

    @Test
    fun noCandidatesChooseNothing() {
        assertTrue(NativeIslandController.choose(emptyList()).isEmpty())
    }

    @Test
    fun mergeKeepsOriginalValueAndDropsDuplicates() {
        val existing = listOf(NativeIslandController.Entry("system", "now_bar_enabled", "1"))
        val added = listOf(
            NativeIslandController.Entry("system", "now_bar_enabled", "0"),
            NativeIslandController.Entry("secure", "live_alert_enabled", "1")
        )
        val merged = NativeIslandController.mergeEntries(existing, added)
        assertTrue(merged.size == 2)
        assertTrue(merged.first { it.key == "now_bar_enabled" }.original == "1")
    }

    @Test
    fun onlyValidSettingWritesAreAllowed() {
        assertTrue(NativeIslandController.isValidSetting("system", "now_bar_enabled", "0"))
        assertTrue(NativeIslandController.isValidSetting("secure", "live_alert_enabled", "1"))
        assertFalse(NativeIslandController.isValidSetting("system", "now_bar_enabled", "1;rm -rf /"))
        assertFalse(NativeIslandController.isValidSetting("root", "now_bar_enabled", "0"))
        assertFalse(NativeIslandController.isValidSetting("system", "a b", "0"))
        assertFalse(NativeIslandController.isValidSetting("system", "now_bar_enabled", "2"))
    }

    @Test
    fun matchesLiveAlertSpellingsWithEnabledSuffix() {
        assertTrue(NativeIslandController.isIslandKey("live_alert_enabled"))
        assertTrue(NativeIslandController.isIslandKey("live_allert_enabled"))
        assertTrue(NativeIslandController.isIslandKey("live_allert"))
        assertFalse(NativeIslandController.isIslandKey("live_allert_sound_enabled"))
    }

    @Test
    fun fallbackNeverPicksPerAppOrAodKeys() {
        assertTrue(NativeIslandController.choose(listOf(e("system", "key_now_bar_flash_light"))).isEmpty())
        assertTrue(NativeIslandController.choose(listOf(e("system", "now_bar_aod_enabled"))).isEmpty())
        assertTrue(NativeIslandController.choose(listOf(e("secure", "live_alert_enabled"))).size == 1)
    }

    @Test
    fun fallbackNeverPicksMasterNowBar() {
        assertTrue(NativeIslandController.choose(listOf(e("system", "now_bar_enabled"))).isEmpty())
    }
}
