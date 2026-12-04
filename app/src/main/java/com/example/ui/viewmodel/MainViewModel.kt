package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ManOfFajarApplication
import com.example.alarm.AdhanPreviewPlayer
import com.example.alarm.AlarmScheduleResult
import com.example.data.local.entity.FajrCheckInEntity
import com.example.data.local.entity.NotificationHistoryEntity
import com.example.data.local.entity.PrayerAlarmConfigEntity
import com.example.data.local.entity.PrayerLogEntity
import com.example.data.repository.PrayerStatisticsSummary
import com.example.domain.content.IslamicContentRepository
import com.example.domain.model.AccentColorOption
import com.example.domain.model.AlarmSoundSource
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeStyle
import com.example.domain.model.AsrMethod
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CityLocation
import com.example.domain.model.DailyPrayerTimes
import com.example.domain.model.DuaItem
import com.example.domain.model.HadithItem
import com.example.domain.model.HighLatitudeMethod
import com.example.domain.model.HijriDateInfo
import com.example.domain.model.PrayerAdjustment
import com.example.domain.model.PrayerStatus
import com.example.domain.model.PrayerType
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.HijriCalendarCalculator
import com.example.domain.prayer.PrayerTimeCalculator
import com.example.domain.prayer.QiblaCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class MainUiState(
    val preferences: UserPreferences = UserPreferences(),
    val dailyPrayerTimes: DailyPrayerTimes? = null,
    val hijriDate: HijriDateInfo = HijriCalendarCalculator.fromGregorian(Calendar.getInstance()),
    val gregorianDateText: String = "",
    val nowMillis: Long = System.currentTimeMillis(),
    val alarms: List<PrayerAlarmConfigEntity> = emptyList(),
    val todayLogs: Map<PrayerType, PrayerStatus> = emptyMap(),
    val allLogs: List<PrayerLogEntity> = emptyList(),
    val fajrCheckIns: List<FajrCheckInEntity> = emptyList(),
    val statistics: PrayerStatisticsSummary? = null,
    val notificationHistory: List<NotificationHistoryEntity> = emptyList(),
    val qiblaBearingDegrees: Double = 0.0,
    val dailyHadith: HadithItem = IslamicContentRepository.hadiths.first(),
    val dailyDua: DuaItem = IslamicContentRepository.duas.first(),
    val exactAlarmPermitted: Boolean = true,
    val isPreviewPlaying: Boolean = false,
    val activePreviewId: String? = null,
    val statusBannerMessage: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ManOfFajarApplication
    private val repository = app.container.repository
    private val alarmScheduler = app.container.alarmScheduler

    private val tickerMillis = MutableStateFlow(System.currentTimeMillis())
    private val statusMessage = MutableStateFlow<String?>(null)
    private val exactAlarmPermitted = MutableStateFlow(alarmScheduler.canScheduleExactAlarms())

    init {
        viewModelScope.launch {
            repository.ensureDefaultAlarmsSeeded()
            while (true) {
                tickerMillis.value = System.currentTimeMillis()
                exactAlarmPermitted.value = alarmScheduler.canScheduleExactAlarms()
                delay(1000L)
            }
        }
    }

    private val baseDataFlow = combine(
        repository.preferencesFlow,
        repository.alarmsFlow,
        repository.allLogsFlow,
        repository.fajrCheckInsFlow,
        repository.notificationsFlow
    ) { prefs, alarms, allLogs, checkIns, notifications ->
        BaseData(prefs, alarms, allLogs, checkIns, notifications)
    }

    private val audioPreviewFlow = combine(
        AdhanPreviewPlayer.isPlaying,
        AdhanPreviewPlayer.activePreviewId
    ) { playing, id -> playing to id }

    val uiState: StateFlow<MainUiState> = combine(
        baseDataFlow,
        tickerMillis,
        audioPreviewFlow,
        exactAlarmPermitted,
        statusMessage
    ) { base, now, preview, exactAllowed, banner ->
        val prefs = base.prefs
        val tz = TimeZone.getTimeZone(prefs.location.timeZoneId)
        val cal = Calendar.getInstance(tz).apply { timeInMillis = now }

        val daily = PrayerTimeCalculator.calculateForDate(
            calendar = cal,
            location = prefs.location,
            method = prefs.calculationMethod,
            asrMethod = prefs.asrMethod,
            highLatitudeMethod = prefs.highLatitudeMethod,
            adjustments = prefs.adjustments,
            nowMillis = now
        )
        val hijri = HijriCalendarCalculator.fromGregorian(cal, prefs.hijriAdjustmentDays)
        val gregText = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.US).apply { timeZone = tz }.format(Date(now))
        val todayLogsMap = base.allLogs
            .filter { it.dateKey == daily.dateKey }
            .associate {
                PrayerType.fromId(it.prayerId) to (runCatching { PrayerStatus.valueOf(it.status) }.getOrDefault(PrayerStatus.NOT_RECORDED))
            }

        val stats = repository.computeStatistics(base.allLogs, base.checkIns)
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val qibla = QiblaCalculator.calculateQiblaBearing(prefs.location.latitude, prefs.location.longitude)

        MainUiState(
            preferences = prefs,
            dailyPrayerTimes = daily,
            hijriDate = hijri,
            gregorianDateText = gregText,
            nowMillis = now,
            alarms = base.alarms,
            todayLogs = todayLogsMap,
            allLogs = base.allLogs,
            fajrCheckIns = base.checkIns,
            statistics = stats,
            notificationHistory = base.notifications,
            qiblaBearingDegrees = qibla,
            dailyHadith = IslamicContentRepository.dailyHadith(dayOfYear),
            dailyDua = IslamicContentRepository.dailyDua(dayOfYear),
            exactAlarmPermitted = exactAllowed,
            isPreviewPlaying = preview.first,
            activePreviewId = preview.second,
            statusBannerMessage = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    fun clearBannerMessage() {
        statusMessage.value = null
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(onboardingCompleted = true) }
            rescheduleAlarmsInternal()
        }
    }

    fun updateThemeStyle(style: AppThemeStyle) {
        viewModelScope.launch { repository.updatePreferences { it.copy(themeStyle = style) } }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.updatePreferences { it.copy(themeMode = mode) } }
    }

    fun updateAccentColor(accent: AccentColorOption) {
        viewModelScope.launch { repository.updatePreferences { it.copy(accentColor = accent) } }
    }

    fun updateLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.updatePreferences { it.copy(language = language) } }
    }

    fun updateLocation(city: CityLocation) {
        viewModelScope.launch {
            repository.updatePreferences { it.copy(location = city) }
            rescheduleAlarmsInternal()
            statusMessage.value = "Location updated to ${city.name}. Prayer times & alarms refreshed."
        }
    }

    fun updateCalculationSettings(
        method: CalculationMethod? = null,
        asrMethod: AsrMethod? = null,
        highLatitudeMethod: HighLatitudeMethod? = null,
        hijriOffset: Int? = null,
        adjustments: PrayerAdjustment? = null
    ) {
        viewModelScope.launch {
            repository.updatePreferences { prefs ->
                prefs.copy(
                    calculationMethod = method ?: prefs.calculationMethod,
                    asrMethod = asrMethod ?: prefs.asrMethod,
                    highLatitudeMethod = highLatitudeMethod ?: prefs.highLatitudeMethod,
                    hijriAdjustmentDays = hijriOffset ?: prefs.hijriAdjustmentDays,
                    adjustments = adjustments ?: prefs.adjustments
                )
            }
            rescheduleAlarmsInternal()
        }
    }

    fun updateNotificationPrefs(
        prePrayer: Boolean? = null,
        azan: Boolean? = null,
        hadith: Boolean? = null,
        dua: Boolean? = null,
        custom: Boolean? = null
    ) {
        viewModelScope.launch {
            repository.updatePreferences {
                it.copy(
                    notifyPrePrayer = prePrayer ?: it.notifyPrePrayer,
                    notifyAzan = azan ?: it.notifyAzan,
                    notifyDailyHadith = hadith ?: it.notifyDailyHadith,
                    notifyDailyDua = dua ?: it.notifyDailyDua,
                    notifyCustomReminders = custom ?: it.notifyCustomReminders
                )
            }
            rescheduleAlarmsInternal()
        }
    }

    fun updateChallengeGoalDays(days: Int) {
        viewModelScope.launch { repository.updatePreferences { it.copy(activeChallengeDays = days) } }
    }

    fun updateReduceMotion(reduce: Boolean) {
        viewModelScope.launch { repository.updatePreferences { it.copy(reduceMotionOverride = reduce) } }
    }

    fun updatePrivateMode(privateMode: Boolean) {
        viewModelScope.launch { repository.updatePreferences { it.copy(privateMode = privateMode) } }
    }

    fun saveAlarmConfig(alarm: PrayerAlarmConfigEntity) {
        viewModelScope.launch {
            repository.upsertAlarm(alarm)
            val result = rescheduleAlarmsInternal()
            statusMessage.value = if (result.exactAlarmPermitted) {
                "${alarm.label} alarm saved (${result.scheduledCount} active)."
            } else {
                "Alarm saved. Enable 'Alarms & Reminders' in System Settings for exact timing."
            }
        }
    }

    fun addCustomAlarm(label: String, hour: Int, minute: Int, snoozeMinutes: Int, vibration: Boolean, volume: Int) {
        viewModelScope.launch {
            repository.addCustomAlarm(label, hour, minute, snoozeMinutes, vibration, volume)
            rescheduleAlarmsInternal()
            statusMessage.value = "Custom alarm added with Uploaded Adhan default sound."
        }
    }

    fun deleteCustomAlarm(prayerId: String) {
        viewModelScope.launch {
            repository.getAlarmById(prayerId)?.let { alarmScheduler.cancelAlarm(it) }
            repository.deleteCustomAlarm(prayerId)
        }
    }

    fun restoreAllAlarmsToUploadedAdhan() {
        viewModelScope.launch {
            repository.setAllAlarmsSoundToUploadedAdhan()
            rescheduleAlarmsInternal()
            statusMessage.value = "All five prayer alarms set to Default Azan Sound — Uploaded Audio."
        }
    }

    fun togglePreviewSound(context: Context, previewId: String, source: AlarmSoundSource, volume: Int) {
        AdhanPreviewPlayer.togglePreview(context, previewId, source, volume)
    }

    fun stopPreviewSound() {
        AdhanPreviewPlayer.stopPreview()
    }

    fun triggerTestAlarm(alarm: PrayerAlarmConfigEntity) {
        alarmScheduler.triggerTestAlarmNow(alarm)
    }

    fun recordPrayerStatus(prayerType: PrayerType, status: PrayerStatus) {
        viewModelScope.launch {
            val dateKey = uiState.value.dailyPrayerTimes?.dateKey
                ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            repository.recordPrayerStatus(dateKey, prayerType, status)
        }
    }

    fun checkInFajrToday() {
        viewModelScope.launch {
            val dateKey = uiState.value.dailyPrayerTimes?.dateKey
                ?: SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            repository.checkInFajrToday(dateKey)
            statusMessage.value = "MashaAllah! Fajr check-in recorded."
        }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead() }
    }

    fun clearNotificationHistory() {
        viewModelScope.launch { repository.clearNotifications() }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun restoreBackupJson(json: String) {
        viewModelScope.launch {
            val result = repository.restoreFromBackupJson(json)
            result.onSuccess { count ->
                rescheduleAlarmsInternal()
                statusMessage.value = "Restored $count records from local backup."
            }.onFailure {
                statusMessage.value = "Could not restore backup: invalid file format."
            }
        }
    }

    private suspend fun rescheduleAlarmsInternal(): AlarmScheduleResult {
        val prefs = repository.getPreferencesOnce()
        val alarms = repository.getAllAlarmsOnce()
        repository.calculateAndCachePrayerTimes(prefs)
        return alarmScheduler.scheduleAllAlarms(alarms, prefs)
    }

    private data class BaseData(
        val prefs: UserPreferences,
        val alarms: List<PrayerAlarmConfigEntity>,
        val allLogs: List<PrayerLogEntity>,
        val checkIns: List<FajrCheckInEntity>,
        val notifications: List<NotificationHistoryEntity>
    )
}
