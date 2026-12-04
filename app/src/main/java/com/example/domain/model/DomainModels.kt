package com.example.domain.model

enum class PrayerType(
    val id: String,
    val displayNameEn: String,
    val displayNameBn: String,
    val displayNameAr: String,
    val requestCodeBase: Int,
    val isObligatory: Boolean = true
) {
    FAJR("fajr", "Fajr", "ফজর", "الفجر", 1001, true),
    SUNRISE("sunrise", "Sunrise", "সূর্যোদয়", "الشروق", 1000, false),
    DHUHR("dhuhr", "Dhuhr", "যোহর", "الظهر", 1002, true),
    ASR("asr", "Asr", "আসর", "العصر", 1003, true),
    MAGHRIB("maghrib", "Maghrib", "মাগরিব", "المغرب", 1004, true),
    ISHA("isha", "Isha", "এশা", "العشاء", 1005, true);

    fun localizedName(language: AppLanguage): String = when (language) {
        AppLanguage.ENGLISH -> displayNameEn
        AppLanguage.BANGLA -> displayNameBn
        AppLanguage.ARABIC -> displayNameAr
    }

    companion object {
        val fiveDailyPrayers: List<PrayerType> = listOf(FAJR, DHUHR, ASR, MAGHRIB, ISHA)

        fun fromId(id: String): PrayerType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FAJR
    }
}

enum class AppThemeStyle(val label: String) {
    MIDNIGHT_BLACK("Midnight Black"),
    PURE_WHITE("Pure White"),
    ROYAL_RED("Royal Red"),
    EMERALD_GREEN("Emerald Green")
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System")
}

enum class AccentColorOption(val label: String, val hex: Long) {
    GOLD_CRESCENT("Crescent Gold", 0xFFD4AF37),
    EMERALD_NOOR("Emerald Noor", 0xFF10B981),
    ROYAL_CRIMSON("Royal Crimson", 0xFFD92D3A),
    PURE_PLATINUM("Platinum White", 0xFFE5E7EB),
    MINARET_TEAL("Minaret Teal", 0xFF14B8A6)
}

enum class AppLanguage(val code: String, val nativeName: String) {
    ENGLISH("en", "English"),
    BANGLA("bn", "বাংলা"),
    ARABIC("ar", "العربية")
}

enum class CalculationMethod(
    val title: String,
    val fajrAngle: Double,
    val ishaAngle: Double,
    val ishaMinutesAfterMaghrib: Int? = null
) {
    MWL("Muslim World League", 18.0, 17.0),
    ISNA("ISNA (North America)", 15.0, 15.0),
    UMM_AL_QURA("Umm al-Qura (Makkah)", 18.5, 0.0, ishaMinutesAfterMaghrib = 90),
    EGYPT("Egyptian General Authority", 19.5, 17.5),
    KARACHI("Univ. of Islamic Sciences, Karachi", 18.0, 18.0),
    TEHRAN("Institute of Geophysics, Tehran", 17.7, 14.0),
    GULF("Gulf Region", 19.5, 0.0, ishaMinutesAfterMaghrib = 90)
}

enum class AsrMethod(val title: String, val shadowFactor: Int) {
    STANDARD("Standard (Shafi'i, Maliki, Hanbali)", 1),
    HANAFI("Hanafi (2x Shadow)", 2)
}

enum class HighLatitudeMethod(val title: String) {
    MIDDLE_OF_NIGHT("Middle of the Night"),
    ONE_SEVENTH("One-Seventh of Night"),
    ANGLE_BASED("Angle-Based")
}

enum class PrayerStatus {
    NOT_RECORDED,
    COMPLETED,
    MISSED
}

enum class AlarmSoundSource(val label: String) {
    UPLOADED_ADHAN("Default Azan Sound — Uploaded Audio"),
    STANDARD_SYSTEM("Standard System Alarm")
}

data class CityLocation(
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val timeZoneId: String,
    val isGps: Boolean = false
)

data class HijriDateInfo(
    val day: Int,
    val month: Int,
    val year: Int,
    val monthNameEn: String,
    val monthNameAr: String,
    val monthNameBn: String
) {
    fun formatted(language: AppLanguage): String {
        val monthLabel = when (language) {
            AppLanguage.ENGLISH -> monthNameEn
            AppLanguage.BANGLA -> monthNameBn
            AppLanguage.ARABIC -> monthNameAr
        }
        return "$day $monthLabel $year AH"
    }
}

data class PrayerTimeEntry(
    val prayerType: PrayerType,
    val epochMillis: Long,
    val formattedTime: String
)

data class DailyPrayerTimes(
    val dateKey: String,
    val entries: Map<PrayerType, PrayerTimeEntry>,
    val currentPrayer: PrayerType?,
    val nextPrayer: PrayerType,
    val nextPrayerEpochMillis: Long
)

data class PrayerAdjustment(
    val fajrMin: Int = 0,
    val sunriseMin: Int = 0,
    val dhuhrMin: Int = 0,
    val asrMin: Int = 0,
    val maghribMin: Int = 0,
    val ishaMin: Int = 0
) {
    fun forPrayer(type: PrayerType): Int = when (type) {
        PrayerType.FAJR -> fajrMin
        PrayerType.SUNRISE -> sunriseMin
        PrayerType.DHUHR -> dhuhrMin
        PrayerType.ASR -> asrMin
        PrayerType.MAGHRIB -> maghribMin
        PrayerType.ISHA -> ishaMin
    }
}

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val themeStyle: AppThemeStyle = AppThemeStyle.MIDNIGHT_BLACK,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentColor: AccentColorOption = AccentColorOption.GOLD_CRESCENT,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val location: CityLocation = CityLocation(
        name = "Dhaka",
        country = "Bangladesh",
        latitude = 23.8103,
        longitude = 90.4125,
        timeZoneId = "Asia/Dhaka",
        isGps = false
    ),
    val calculationMethod: CalculationMethod = CalculationMethod.KARACHI,
    val asrMethod: AsrMethod = AsrMethod.STANDARD,
    val highLatitudeMethod: HighLatitudeMethod = HighLatitudeMethod.ANGLE_BASED,
    val hijriAdjustmentDays: Int = 0,
    val adjustments: PrayerAdjustment = PrayerAdjustment(),
    val activeChallengeDays: Int = 30,
    val notifyPrePrayer: Boolean = true,
    val notifyAzan: Boolean = true,
    val notifyDailyHadith: Boolean = true,
    val notifyDailyDua: Boolean = true,
    val notifyCustomReminders: Boolean = true,
    val reduceMotionOverride: Boolean = false,
    val privateMode: Boolean = true
)

data class HadithItem(
    val id: String,
    val arabic: String,
    val english: String,
    val bangla: String,
    val source: String,
    val narrator: String
)

data class DuaItem(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val titleAr: String,
    val arabic: String,
    val transliteration: String,
    val english: String,
    val bangla: String,
    val reference: String
)

data class DhikrItem(
    val id: String,
    val category: String, // "Morning" or "Evening"
    val arabic: String,
    val transliteration: String,
    val english: String,
    val bangla: String,
    val targetCount: Int,
    val reference: String
)

data class AllahNameItem(
    val number: Int,
    val arabic: String,
    val transliteration: String,
    val englishMeaning: String,
    val banglaMeaning: String
)

data class QuranSurahSection(
    val number: Int,
    val nameArabic: String,
    val nameEnglish: String,
    val nameBangla: String,
    val revelationPlace: String,
    val ayahs: List<QuranAyah>
)

data class QuranAyah(
    val numberInSurah: Int,
    val arabic: String,
    val transliteration: String,
    val english: String,
    val bangla: String
)

data class AchievementBadge(
    val id: String,
    val titleEn: String,
    val titleBn: String,
    val titleAr: String,
    val description: String,
    val requiredStreak: Int,
    val isUnlocked: Boolean
)
