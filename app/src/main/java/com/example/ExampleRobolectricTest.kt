package com.example

import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [Build.VERSION_CODES.V])
class ExampleRobolectricTest {

    @Test
    fun testEnvironment() {
        // Memastikan lingkungan pengujian Robolectric berjalan dengan baik
        val expected = 4
        val actual = 2 + 2
        assertEquals(expected, actual)
    }
}
