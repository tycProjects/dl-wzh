package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.ai.IqEditPrompts
import com.example.domain.model.UserPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    assertEquals("IQ Edit", appName)
  }

  @Test
  fun `system prompt enforces IQ Edit creator identity`() {
    val prompt = IqEditPrompts.buildSystemPrompt(UserPreferences())
    assertTrue(prompt.contains("I was created by IQ Edit."))
    assertTrue(prompt.contains("Bengali and English"))
  }
}
