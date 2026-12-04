package com.example

import com.example.domain.model.AsrMethod
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CityLocation
import com.example.domain.model.HighLatitudeMethod
import com.example.domain.model.PrayerAdjustment
import com.example.domain.model.PrayerType
import com.example.domain.prayer.HijriCalendarCalculator
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.QiblaCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class PrayerEngineUnitTest {

    @Test
    fun `astronomical prayer times follow chronological daily order`() {
        val dhaka = CityLocation("Dhaka", "Bangladesh", 23.8103, 90.4125, "Asia/Dhaka")
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka")).apply {
            set(2026, Calendar.DECEMBER, 4, 0, 0, 0)
        }
        val daily = PrayerTimeCalculator.calculateForDate(
            calendar = cal,
            location = dhaka,
            method = CalculationMethod.KARACHI,
            asrMethod = AsrMethod.STANDARD,
            highLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
            adjustments = PrayerAdjustment(),
            nowMillis = cal.timeInMillis
        )

        val fajr = daily.entries[PrayerType.FAJR]!!.epochMillis
        val sunrise = daily.entries[PrayerType.SUNRISE]!!.epochMillis
        val dhuhr = daily.entries[PrayerType.DHUHR]!!.epochMillis
        val asr = daily.entries[PrayerType.ASR]!!.epochMillis
        val maghrib = daily.entries[PrayerType.MAGHRIB]!!.epochMillis
        val isha = daily.entries[PrayerType.ISHA]!!.epochMillis

        assertTrue(fajr < sunrise)
        assertTrue(sunrise < dhuhr)
        assertTrue(dhuhr < asr)
        assertTrue(asr < maghrib)
        assertTrue(maghrib < isha)
    }

    @Test
    fun `hanafi asr time is later than standard shafii asr time`() {
        val makkah = CityLocation("Makkah", "Saudi Arabia", 21.4225, 39.8262, "Asia/Riyadh")
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Riyadh")).apply {
            set(2026, Calendar.JUNE, 15, 0, 0, 0)
        }
        val standard = PrayerTimeCalculator.calculateForDate(
            cal, makkah, CalculationMethod.UMM_AL_QURA, AsrMethod.STANDARD, HighLatitudeMethod.ANGLE_BASED, PrayerAdjustment(), cal.timeInMillis
        )
        val hanafi = PrayerTimeCalculator.calculateForDate(
            cal, makkah, CalculationMethod.UMM_AL_QURA, AsrMethod.HANAFI, HighLatitudeMethod.ANGLE_BASED, PrayerAdjustment(), cal.timeInMillis
        )

        assertTrue(hanafi.entries[PrayerType.ASR]!!.epochMillis > standard.entries[PrayerType.ASR]!!.epochMillis)
    }

    @Test
    fun `qibla bearing for dhaka points northwest around 277 degrees`() {
        val bearing = QiblaCalculator.calculateQiblaBearing(23.8103, 90.4125)
        assertTrue("Expected bearing ~277.6, got $bearing", bearing in 275.0..280.0)
    }

    @Test
    fun `hijri calendar produces valid month and year`() {
        val cal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 4) }
        val hijri = HijriCalendarCalculator.fromGregorian(cal, 0)
        assertTrue(hijri.year >= 1447)
        assertTrue(hijri.month in 1..12)
        assertTrue(hijri.day in 1..30)
        assertEquals(hijri.monthNameEn.isNotBlank(), true)
    }
}
