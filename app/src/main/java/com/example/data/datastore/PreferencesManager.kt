package com.example.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AccentColorOption
import com.example.domain.model.AppLanguage
import com.example.domain.model.AppThemeStyle
import com.example.domain.model.AsrMethod
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CityLocation
import com.example.domain.model.HighLatitudeMethod
import com.example.domain.model.PrayerAdjustment
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "man_of_fajar_prefs")

class PreferencesManager(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val LANGUAGE = stringPreferencesKey("language")
        val CITY_NAME = stringPreferencesKey("city_name")
        val COUNTRY_NAME = stringPreferencesKey("country_name")
        val LATITUDE = doublePreferencesKey("latitude")
        val LONGITUDE = doublePreferencesKey("longitude")
        val TIMEZONE_ID = stringPreferencesKey("timezone_id")
        val IS_GPS = booleanPreferencesKey("is_gps")
        val CALC_METHOD = stringPreferencesKey("calc_method")
        val ASR_METHOD = stringPreferencesKey("asr_method")
        val HIGH_LAT_METHOD = stringPreferencesKey("high_lat_method")
        val HIJRI_ADJUST = intPreferencesKey("hijri_adjust")
        val ADJ_FAJR = intPreferencesKey("adj_fajr")
        val ADJ_SUNRISE = intPreferencesKey("adj_sunrise")
        val ADJ_DHUHR = intPreferencesKey("adj_dhuhr")
        val ADJ_ASR = intPreferencesKey("adj_asr")
        val ADJ_MAGHRIB = intPreferencesKey("adj_maghrib")
        val ADJ_ISHA = intPreferencesKey("adj_isha")
        val ACTIVE_CHALLENGE_DAYS = intPreferencesKey("active_challenge_days")
        val NOTIFY_PRE_PRAYER = booleanPreferencesKey("notify_pre_prayer")
        val NOTIFY_AZAN = booleanPreferencesKey("notify_azan")
        val NOTIFY_DAILY_HADITH = booleanPreferencesKey("notify_daily_hadith")
        val NOTIFY_DAILY_DUA = booleanPreferencesKey("notify_daily_dua")
        val NOTIFY_CUSTOM = booleanPreferencesKey("notify_custom")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val PRIVATE_MODE = booleanPreferencesKey("private_mode")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            themeStyle = prefs[Keys.THEME_STYLE]?.let {
                runCatching { AppThemeStyle.valueOf(it) }.getOrNull()
            } ?: AppThemeStyle.MIDNIGHT_BLACK,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.DARK,
            accentColor = prefs[Keys.ACCENT_COLOR]?.let {
                runCatching { AccentColorOption.valueOf(it) }.getOrNull()
            } ?: AccentColorOption.GOLD_CRESCENT,
            language = prefs[Keys.LANGUAGE]?.let {
                runCatching { AppLanguage.valueOf(it) }.getOrNull()
            } ?: AppLanguage.ENGLISH,
            location = CityLocation(
                name = prefs[Keys.CITY_NAME] ?: "Dhaka",
                country = prefs[Keys.COUNTRY_NAME] ?: "Bangladesh",
                latitude = prefs[Keys.LATITUDE] ?: 23.8103,
                longitude = prefs[Keys.LONGITUDE] ?: 90.4125,
                timeZoneId = prefs[Keys.TIMEZONE_ID] ?: "Asia/Dhaka",
                isGps = prefs[Keys.IS_GPS] ?: false
            ),
            calculationMethod = prefs[Keys.CALC_METHOD]?.let {
                runCatching { CalculationMethod.valueOf(it) }.getOrNull()
            } ?: CalculationMethod.KARACHI,
            asrMethod = prefs[Keys.ASR_METHOD]?.let {
                runCatching { AsrMethod.valueOf(it) }.getOrNull()
            } ?: AsrMethod.STANDARD,
            highLatitudeMethod = prefs[Keys.HIGH_LAT_METHOD]?.let {
                runCatching { HighLatitudeMethod.valueOf(it) }.getOrNull()
            } ?: HighLatitudeMethod.ANGLE_BASED,
            hijriAdjustmentDays = prefs[Keys.HIJRI_ADJUST] ?: 0,
            adjustments = PrayerAdjustment(
                fajrMin = prefs[Keys.ADJ_FAJR] ?: 0,
                sunriseMin = prefs[Keys.ADJ_SUNRISE] ?: 0,
                dhuhrMin = prefs[Keys.ADJ_DHUHR] ?: 0,
                asrMin = prefs[Keys.ADJ_ASR] ?: 0,
                maghribMin = prefs[Keys.ADJ_MAGHRIB] ?: 0,
                ishaMin = prefs[Keys.ADJ_ISHA] ?: 0
            ),
            activeChallengeDays = prefs[Keys.ACTIVE_CHALLENGE_DAYS] ?: 30,
            notifyPrePrayer = prefs[Keys.NOTIFY_PRE_PRAYER] ?: true,
            notifyAzan = prefs[Keys.NOTIFY_AZAN] ?: true,
            notifyDailyHadith = prefs[Keys.NOTIFY_DAILY_HADITH] ?: true,
            notifyDailyDua = prefs[Keys.NOTIFY_DAILY_DUA] ?: true,
            notifyCustomReminders = prefs[Keys.NOTIFY_CUSTOM] ?: true,
            reduceMotionOverride = prefs[Keys.REDUCE_MOTION] ?: false,
            privateMode = prefs[Keys.PRIVATE_MODE] ?: true
        )
    }

    suspend fun getPreferencesOnce(): UserPreferences = preferencesFlow.first()

    suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        context.dataStore.edit { prefs ->
            val current = UserPreferences(
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
                themeStyle = prefs[Keys.THEME_STYLE]?.let { runCatching { AppThemeStyle.valueOf(it) }.getOrNull() } ?: AppThemeStyle.MIDNIGHT_BLACK,
                themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK,
                accentColor = prefs[Keys.ACCENT_COLOR]?.let { runCatching { AccentColorOption.valueOf(it) }.getOrNull() } ?: AccentColorOption.GOLD_CRESCENT,
                language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.ENGLISH,
                location = CityLocation(
                    name = prefs[Keys.CITY_NAME] ?: "Dhaka",
                    country = prefs[Keys.COUNTRY_NAME] ?: "Bangladesh",
                    latitude = prefs[Keys.LATITUDE] ?: 23.8103,
                    longitude = prefs[Keys.LONGITUDE] ?: 90.4125,
                    timeZoneId = prefs[Keys.TIMEZONE_ID] ?: "Asia/Dhaka",
                    isGps = prefs[Keys.IS_GPS] ?: false
                ),
                calculationMethod = prefs[Keys.CALC_METHOD]?.let { runCatching { CalculationMethod.valueOf(it) }.getOrNull() } ?: CalculationMethod.KARACHI,
                asrMethod = prefs[Keys.ASR_METHOD]?.let { runCatching { AsrMethod.valueOf(it) }.getOrNull() } ?: AsrMethod.STANDARD,
                highLatitudeMethod = prefs[Keys.HIGH_LAT_METHOD]?.let { runCatching { HighLatitudeMethod.valueOf(it) }.getOrNull() } ?: HighLatitudeMethod.ANGLE_BASED,
                hijriAdjustmentDays = prefs[Keys.HIJRI_ADJUST] ?: 0,
                adjustments = PrayerAdjustment(
                    fajrMin = prefs[Keys.ADJ_FAJR] ?: 0,
                    sunriseMin = prefs[Keys.ADJ_SUNRISE] ?: 0,
                    dhuhrMin = prefs[Keys.ADJ_DHUHR] ?: 0,
                    asrMin = prefs[Keys.ADJ_ASR] ?: 0,
                    maghribMin = prefs[Keys.ADJ_MAGHRIB] ?: 0,
                    ishaMin = prefs[Keys.ADJ_ISHA] ?: 0
                ),
                activeChallengeDays = prefs[Keys.ACTIVE_CHALLENGE_DAYS] ?: 30,
                notifyPrePrayer = prefs[Keys.NOTIFY_PRE_PRAYER] ?: true,
                notifyAzan = prefs[Keys.NOTIFY_AZAN] ?: true,
                notifyDailyHadith = prefs[Keys.NOTIFY_DAILY_HADITH] ?: true,
                notifyDailyDua = prefs[Keys.NOTIFY_DAILY_DUA] ?: true,
                notifyCustomReminders = prefs[Keys.NOTIFY_CUSTOM] ?: true,
                reduceMotionOverride = prefs[Keys.REDUCE_MOTION] ?: false,
                privateMode = prefs[Keys.PRIVATE_MODE] ?: true
            )
            val updated = transform(current)
            prefs[Keys.ONBOARDING_COMPLETED] = updated.onboardingCompleted
            prefs[Keys.THEME_STYLE] = updated.themeStyle.name
            prefs[Keys.THEME_MODE] = updated.themeMode.name
            prefs[Keys.ACCENT_COLOR] = updated.accentColor.name
            prefs[Keys.LANGUAGE] = updated.language.name
            prefs[Keys.CITY_NAME] = updated.location.name
            prefs[Keys.COUNTRY_NAME] = updated.location.country
            prefs[Keys.LATITUDE] = updated.location.latitude
            prefs[Keys.LONGITUDE] = updated.location.longitude
            prefs[Keys.TIMEZONE_ID] = updated.location.timeZoneId
            prefs[Keys.IS_GPS] = updated.location.isGps
            prefs[Keys.CALC_METHOD] = updated.calculationMethod.name
            prefs[Keys.ASR_METHOD] = updated.asrMethod.name
            prefs[Keys.HIGH_LAT_METHOD] = updated.highLatitudeMethod.name
            prefs[Keys.HIJRI_ADJUST] = updated.hijriAdjustmentDays
            prefs[Keys.ADJ_FAJR] = updated.adjustments.fajrMin
            prefs[Keys.ADJ_SUNRISE] = updated.adjustments.sunriseMin
            prefs[Keys.ADJ_DHUHR] = updated.adjustments.dhuhrMin
            prefs[Keys.ADJ_ASR] = updated.adjustments.asrMin
            prefs[Keys.ADJ_MAGHRIB] = updated.adjustments.maghribMin
            prefs[Keys.ADJ_ISHA] = updated.adjustments.ishaMin
            prefs[Keys.ACTIVE_CHALLENGE_DAYS] = updated.activeChallengeDays
            prefs[Keys.NOTIFY_PRE_PRAYER] = updated.notifyPrePrayer
            prefs[Keys.NOTIFY_AZAN] = updated.notifyAzan
            prefs[Keys.NOTIFY_DAILY_HADITH] = updated.notifyDailyHadith
            prefs[Keys.NOTIFY_DAILY_DUA] = updated.notifyDailyDua
            prefs[Keys.NOTIFY_CUSTOM] = updated.notifyCustomReminders
            prefs[Keys.REDUCE_MOTION] = updated.reduceMotionOverride
            prefs[Keys.PRIVATE_MODE] = updated.privateMode
        }
    }
}
