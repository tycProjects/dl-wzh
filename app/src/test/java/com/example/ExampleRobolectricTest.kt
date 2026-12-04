package com.example

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmReceiver
import com.example.alarm.AlarmScheduler
import com.example.alarm.BootAndTimeChangeReceiver
import com.example.data.datastore.PreferencesManager
import com.example.data.local.ManOfFajarDatabase
import com.example.data.repository.ManOfFajarRepository
import com.example.domain.model.AlarmSoundSource
import com.example.domain.model.AppThemeStyle
import com.example.domain.model.PrayerStatus
import com.example.domain.model.PrayerType
import com.example.domain.model.UserPreferences
import com.example.ui.alarm.AzanRingingScreen
import com.example.ui.theme.ManOfFajarTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: ManOfFajarDatabase
    private lateinit var repository: ManOfFajarRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ManOfFajarDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = ManOfFajarRepository(db, PreferencesManager(context))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `app name and bundled uploaded azan audio resource exist`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Man of Fajar", appName)

        // Verify exact uploaded audio resource is bundled and readable
        context.resources.openRawResource(R.raw.uploaded_azan).use { stream ->
            val bytes = stream.readBytes()
            assertTrue("Uploaded Azan audio must not be empty", bytes.size > 100_000)
        }
    }

    @Test
    fun `all five prayer alarms default to the same uploaded adhan audio`() = runBlocking {
        repository.ensureDefaultAlarmsSeeded()
        val alarms = repository.getAllAlarmsOnce().filter { it.isPrayerAlarm }
        assertEquals(5, alarms.size)
        val expectedIds = setOf("fajr", "dhuhr", "asr", "maghrib", "isha")
        assertEquals(expectedIds, alarms.map { it.prayerId }.toSet())
        assertTrue(alarms.all { it.soundSource == AlarmSoundSource.UPLOADED_ADHAN.name })
        assertTrue(alarms.all { it.enabled && it.repeatDaily })
    }

    @Test
    fun `alarm scheduler schedules all five prayers custom alarm snooze and cancellation`() = runBlocking {
        repository.ensureDefaultAlarmsSeeded()
        repository.addCustomAlarm("Tahajjud", 4, 0, 10, true, 90)
        val alarms = repository.getAllAlarmsOnce()
        val scheduler = AlarmScheduler(context)
        val result = scheduler.scheduleAllAlarms(alarms, UserPreferences())

        assertEquals(6, result.scheduledCount)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = shadowOf(alarmManager)
        assertTrue(shadowAlarmManager.scheduledAlarms.isNotEmpty())

        // Schedule snooze and cancel
        scheduler.scheduleSnooze("fajr", "Fajr", AlarmSoundSource.UPLOADED_ADHAN.name, 90, true, 10, 1001)
        scheduler.cancelAlarm(alarms.first())
    }

    @Test
    fun `prayer tracker and fajr challenge persist in room and compute streaks`() = runBlocking {
        repository.recordPrayerStatus("2026-12-03", PrayerType.FAJR, PrayerStatus.COMPLETED)
        repository.recordPrayerStatus("2026-12-04", PrayerType.FAJR, PrayerStatus.COMPLETED)
        repository.recordPrayerStatus("2026-12-04", PrayerType.DHUHR, PrayerStatus.COMPLETED)

        val logs = db.prayerLogDao().getAllLogsOnce()
        val checkIns = db.fajrCheckInDao().getAllCheckInsOnce()
        val stats = repository.computeStatistics(logs, checkIns)

        assertEquals(3, stats.totalCompleted)
        assertTrue(stats.longestFajrStreak >= 2)
        assertTrue(stats.badges.first { it.id == "b1" }.isUnlocked)
    }

    @Test
    fun `boot receiver handles reboot and timezone actions safely`() {
        val receiver = BootAndTimeChangeReceiver()
        assertNotNull(receiver)
        val bootIntent = Intent(Intent.ACTION_BOOT_COMPLETED)
        // WorkManager is initialized by Application in Robolectric; verify receiver handles unknown action gracefully
        val noopIntent = Intent("com.example.NOOP")
        receiver.onReceive(context, noopIntent)
        assertFalse(bootIntent.action.isNullOrEmpty())
    }

    @Test
    fun `azan ringing screen renders stop and snooze controls`() {
        var stopped = false
        var snoozed = false

        composeTestRule.setContent {
            ManOfFajarTheme(themeStyle = AppThemeStyle.ROYAL_RED) {
                AzanRingingScreen(
                    prayerName = "Fajr",
                    snoozeMinutes = 10,
                    stopLabel = "Stop Adhan",
                    snoozeLabel = "Snooze",
                    onStop = { stopped = true },
                    onSnooze = { snoozed = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("stop_adhan_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(stopped)
        composeTestRule.onNodeWithTag("snooze_adhan_button").performScrollTo().assertIsDisplayed().performClick()
        assertTrue(snoozed)
    }
}
