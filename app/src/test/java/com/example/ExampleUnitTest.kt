package com.example

import com.example.data.PrivacyPreferences
import com.example.ui.components.computeDailyPrayerTimes
import com.example.ui.state.AppDestination
import com.example.ui.state.PrimeFamilyViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun splashAndPhoneValidation_transitionsToMemberPass() {
    val viewModel = PrimeFamilyViewModel()
    assertEquals(AppDestination.Splash, viewModel.uiState.value.destination)

    viewModel.onSplashFinished()
    assertEquals(AppDestination.Login, viewModel.uiState.value.destination)

    viewModel.onNextClicked()
    assertNotNull(viewModel.uiState.value.phoneErrorRes)

    viewModel.onPhoneNumberChanged("555 123 4567")
    viewModel.onNextClicked()
    assertNull(viewModel.uiState.value.phoneErrorRes)
    assertEquals(AppDestination.MemberPass, viewModel.uiState.value.destination)
  }

  @Test
  fun computeDailyPrayerTimes_returnsFivePrayersWithOneNext() {
    val prayers = computeDailyPrayerTimes(24.8607, 67.0011)
    assertEquals(5, prayers.size)
    assertEquals(listOf("Fajr", "Dhuhr", "Asr", "Maghrib", "Isha"), prayers.map { it.name })
    assertEquals(1, prayers.count { it.isNext })
    assertTrue(prayers.all { it.timeFormatted.isNotBlank() })
  }

  @Test
  fun privacyPreferences_defaultsAreSecureAndSensible() {
    val defaults = PrivacyPreferences()
    assertTrue(defaults.hideChatsVaultEnabled)
    assertTrue(defaults.selfDestructTimerEnabled)
    assertTrue(defaults.prayerAlertsEnabled)
    assertFalse(defaults.ghostModeEnabled)
    assertFalse(defaults.screenshotBlockEnabled)
    assertEquals("OBSIDIAN_GOLD", defaults.activeChatTheme)
  }
}
