package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.example.imaging.BackgroundRemover
import com.example.model.BgRemovalMode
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
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AimForge", appName)
    }

    @Test
    fun `smart auto background remover strips white border and keeps red reticle`() {
        val src = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.WHITE)
        for (x in 20..43) {
            src.setPixel(x, 31, Color.RED)
            src.setPixel(x, 32, Color.RED)
        }
        for (y in 20..43) {
            src.setPixel(31, y, Color.RED)
            src.setPixel(32, y, Color.RED)
        }

        val cleaned = BackgroundRemover.removeBackground(src, BgRemovalMode.SMART_AUTO, threshold = 48)
        assertEquals(0, Color.alpha(cleaned.getPixel(0, 0)))
        val centerAlpha = Color.alpha(cleaned.getPixel(cleaned.width / 2, cleaned.height / 2))
        assertTrue(centerAlpha > 200)
    }

    @Test
    fun `black background remover strips black background and keeps neon cyan reticle`() {
        val src = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.BLACK)
        for (x in 20..43) {
            src.setPixel(x, 31, Color.CYAN)
            src.setPixel(x, 32, Color.CYAN)
        }
        for (y in 20..43) {
            src.setPixel(31, y, Color.CYAN)
            src.setPixel(32, y, Color.CYAN)
        }

        val cleaned = BackgroundRemover.removeBackground(src, BgRemovalMode.BLACK_BG, threshold = 48)
        assertEquals(0, Color.alpha(cleaned.getPixel(0, 0)))
        val centerAlpha = Color.alpha(cleaned.getPixel(cleaned.width / 2, cleaned.height / 2))
        assertTrue(centerAlpha > 200)
    }
}
