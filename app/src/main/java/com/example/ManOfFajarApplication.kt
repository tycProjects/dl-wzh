package com.example

import android.app.Application
import androidx.work.Configuration
import com.example.alarm.AlarmRescheduleWorker
import com.example.alarm.AlarmScheduler
import com.example.alarm.NotificationHelper
import com.example.data.datastore.PreferencesManager
import com.example.data.local.ManOfFajarDatabase
import com.example.data.repository.ManOfFajarRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    private val database: ManOfFajarDatabase = ManOfFajarDatabase.getInstance(application)
    private val prefsManager: PreferencesManager = PreferencesManager(application)
    val repository: ManOfFajarRepository = ManOfFajarRepository(database, prefsManager)
    val alarmScheduler: AlarmScheduler = AlarmScheduler(application)
}

class ManOfFajarApplication : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(android.util.Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createNotificationChannels(this)

        appScope.launch {
            container.repository.ensureDefaultAlarmsSeeded()
            val prefs = container.repository.getPreferencesOnce()
            val alarms = container.repository.getAllAlarmsOnce()
            container.repository.calculateAndCachePrayerTimes(prefs)
            container.alarmScheduler.scheduleAllAlarms(alarms, prefs)
        }
        runCatching {
            AlarmRescheduleWorker.scheduleDailyPeriodicRefresh(this)
        }
    }
}
