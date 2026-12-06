package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.state.AppDestination
import com.example.ui.state.PrimeFamilyViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Prime Family", appName)
  }

  @Test
  fun `splash to login and phone validation flow works`() {
    val viewModel = PrimeFamilyViewModel()
    assertEquals(AppDestination.Splash, viewModel.uiState.value.destination)

    viewModel.onSplashFinished()
    assertEquals(AppDestination.Login, viewModel.uiState.value.destination)

    viewModel.onNextClicked()
    assertNotNull(viewModel.uiState.value.phoneErrorRes)
    assertEquals(AppDestination.Login, viewModel.uiState.value.destination)

    viewModel.onPhoneNumberChanged("555 123 4567")
    viewModel.onNextClicked()
    assertNull(viewModel.uiState.value.phoneErrorRes)
    assertEquals(AppDestination.MemberPass, viewModel.uiState.value.destination)
  }
}
