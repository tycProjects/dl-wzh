package com.example.domain.prayer

import com.example.domain.model.AppLanguage
import com.example.domain.model.AsrMethod
import com.example.domain.model.CalculationMethod
import com.example.domain.model.CityLocation
import com.example.domain.model.DailyPrayerTimes
import com.example.domain.model.HighLatitudeMethod
import com.example.domain.model.HijriDateInfo
import com.example.domain.model.PrayerAdjustment
import com.example.domain.model.PrayerTimeEntry
import com.example.domain.model.PrayerType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

/**
 * Astronomical solar prayer time calculation engine based on Meeus solar equations
 * and PrayTimes standard methodologies. Computes real prayer times for any latitude,
 * longitude, timezone, calculation method, Asr shadow factor, and high-latitude rule.
 */
object PrayerTimeCalculator {

    private fun degToRad(d: Double): Double = d * PI / 180.0
    private fun radToDeg(r: Double): Double = r * 180.0 / PI

    private fun dSin(d: Double): Double = sin(degToRad(d))
    private fun dCos(d: Double): Double = cos(degToRad(d))
    private fun dTan(d: Double): Double = tan(degToRad(d))
    private fun dArcSin(x: Double): Double = radToDeg(asin(x.coerceIn(-1.0, 1.0)))
    private fun dArcCos(x: Double): Double = radToDeg(acos(x.coerceIn(-1.0, 1.0)))
    private fun dArcTan2(y: Double, x: Double): Double = radToDeg(atan2(y, x))
    private fun dArcCot(x: Double): Double = radToDeg(atan(1.0 / x))

    private fun fixAngle(angle: Double): Double {
        var a = angle - 360.0 * floor(angle / 360.0)
        if (a < 0) a += 360.0
        return a
    }

    private fun fixHour(hour: Double): Double {
        var h = hour - 24.0 * floor(hour / 24.0)
        if (h < 0) h += 24.0
        return h
    }

    private fun julianDay(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private data class SunPosition(val declination: Double, val equationOfTime: Double)

    private fun sunPosition(jd: Double): SunPosition {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dSin(g) + 0.020 * dSin(2.0 * g))
        val e = 23.439 - 0.00000036 * d

        val ra = dArcTan2(dCos(e) * dSin(l), dCos(l)) / 15.0
        val eqt = q / 15.0 - fixHour(ra)
        val decl = dArcSin(dSin(e) * dSin(l))
        return SunPosition(declination = decl, equationOfTime = eqt)
    }

    private fun midDay(jd: Double, timeZoneHours: Double, longitude: Double): Double {
        val eqt = sunPosition(jd).equationOfTime
        return fixHour(12.0 - eqt + timeZoneHours - longitude / 15.0)
    }

    private fun sunAngleTime(
        jd: Double,
        angle: Double,
        latitude: Double,
        longitude: Double,
        timeZoneHours: Double,
        afterNoon: Boolean
    ): Double {
        val decl = sunPosition(jd).declination
        val noon = midDay(jd, timeZoneHours, longitude)
        val cosH = (-dSin(angle) - dSin(decl) * dSin(latitude)) / (dCos(decl) * dCos(latitude))
        if (cosH !in -1.0..1.0) return Double.NaN
        val t = dArcCos(cosH) / 15.0
        return noon + if (afterNoon) t else -t
    }

    private fun asrTime(
        jd: Double,
        shadowFactor: Int,
        latitude: Double,
        longitude: Double,
        timeZoneHours: Double
    ): Double {
        val decl = sunPosition(jd).declination
        val angle = -dArcCot(shadowFactor + dTan(kotlin.math.abs(latitude - decl)))
        return sunAngleTime(jd, angle, latitude, longitude, timeZoneHours, afterNoon = true)
    }

    private fun adjustHighLatitude(
        time: Double,
        base: Double,
        nightDuration: Double,
        angle: Double,
        method: HighLatitudeMethod,
        isFajr: Boolean
    ): Double {
        if (!time.isNaN()) return time
        val portion = when (method) {
            HighLatitudeMethod.MIDDLE_OF_NIGHT -> 0.5 * nightDuration
            HighLatitudeMethod.ONE_SEVENTH -> (1.0 / 7.0) * nightDuration
            HighLatitudeMethod.ANGLE_BASED -> (angle / 60.0) * nightDuration
        }
        return if (isFajr) base - portion else base + portion
    }

    fun calculateForDate(
        calendar: Calendar,
        location: CityLocation,
        method: CalculationMethod,
        asrMethod: AsrMethod,
        highLatitudeMethod: HighLatitudeMethod,
        adjustments: PrayerAdjustment,
        nowMillis: Long = System.currentTimeMillis()
    ): DailyPrayerTimes {
        val tz = TimeZone.getTimeZone(location.timeZoneId)
        val dayCal = (calendar.clone() as Calendar).apply {
            timeZone = tz
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val year = dayCal.get(Calendar.YEAR)
        val month = dayCal.get(Calendar.MONTH) + 1
        val day = dayCal.get(Calendar.DAY_OF_MONTH)
        val tzOffsetHours = tz.getOffset(dayCal.timeInMillis) / 3_600_000.0

        val jd = julianDay(year, month, day) - location.longitude / (15.0 * 24.0)

        val dhuhr = midDay(jd + 0.5, tzOffsetHours, location.longitude)
        val sunrise = sunAngleTime(jd + 0.25, 0.833, location.latitude, location.longitude, tzOffsetHours, afterNoon = false)
        val maghrib = sunAngleTime(jd + 0.75, 0.833, location.latitude, location.longitude, tzOffsetHours, afterNoon = true)

        val rawFajr = sunAngleTime(jd + 0.2, method.fajrAngle, location.latitude, location.longitude, tzOffsetHours, afterNoon = false)
        val nightDuration = fixHour(sunrise - maghrib)
        val fajr = adjustHighLatitude(rawFajr, sunrise, nightDuration, method.fajrAngle, highLatitudeMethod, isFajr = true)

        val asr = asrTime(jd + 0.65, asrMethod.shadowFactor, location.latitude, location.longitude, tzOffsetHours)

        val isha = if (method.ishaMinutesAfterMaghrib != null) {
            maghrib + method.ishaMinutesAfterMaghrib / 60.0
        } else {
            val rawIsha = sunAngleTime(jd + 0.8, method.ishaAngle, location.latitude, location.longitude, tzOffsetHours, afterNoon = true)
            adjustHighLatitude(rawIsha, maghrib, nightDuration, method.ishaAngle, highLatitudeMethod, isFajr = false)
        }

        val rawHours = mapOf(
            PrayerType.FAJR to fajr + adjustments.fajrMin / 60.0,
            PrayerType.SUNRISE to sunrise + adjustments.sunriseMin / 60.0,
            PrayerType.DHUHR to dhuhr + adjustments.dhuhrMin / 60.0,
            PrayerType.ASR to asr + adjustments.asrMin / 60.0,
            PrayerType.MAGHRIB to maghrib + adjustments.maghribMin / 60.0,
            PrayerType.ISHA to isha + adjustments.ishaMin / 60.0
        )

        val formatter = SimpleDateFormat("hh:mm a", Locale.US).apply { timeZone = tz }
        val baseMidnight = dayCal.timeInMillis

        val entries = rawHours.mapValues { (type, hours) ->
            val clamped = fixHour(hours)
            val totalMinutes = (clamped * 60.0).roundToInt()
            val epochMillis = baseMidnight + totalMinutes * 60_000L
            PrayerTimeEntry(
                prayerType = type,
                epochMillis = epochMillis,
                formattedTime = formatter.format(Date(epochMillis))
            )
        }

        val dateKey = String.format(Locale.US, "%04d-%02d-%02d", year, month, day)

        // Determine current & next obligatory prayer
        val obligatoryEntries = PrayerType.fiveDailyPrayers.mapNotNull { entries[it] }
        val nextToday = obligatoryEntries.firstOrNull { it.epochMillis > nowMillis }

        val currentPrayer: PrayerType?
        val nextPrayer: PrayerType
        val nextPrayerEpochMillis: Long

        if (nextToday != null) {
            nextPrayer = nextToday.prayerType
            nextPrayerEpochMillis = nextToday.epochMillis
            val nextIdx = obligatoryEntries.indexOfFirst { it.prayerType == nextPrayer }
            currentPrayer = if (nextIdx > 0) obligatoryEntries[nextIdx - 1].prayerType else PrayerType.ISHA
        } else {
            // After Isha -> current is Isha, next is tomorrow's Fajr
            currentPrayer = PrayerType.ISHA
            val tomorrowCal = (dayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }
            val tomorrowFajr = calculateFajrOnly(tomorrowCal, location, method, highLatitudeMethod, adjustments)
            nextPrayer = PrayerType.FAJR
            nextPrayerEpochMillis = tomorrowFajr
        }

        return DailyPrayerTimes(
            dateKey = dateKey,
            entries = entries,
            currentPrayer = currentPrayer,
            nextPrayer = nextPrayer,
            nextPrayerEpochMillis = nextPrayerEpochMillis
        )
    }

    private fun calculateFajrOnly(
        dayCal: Calendar,
        location: CityLocation,
        method: CalculationMethod,
        highLatitudeMethod: HighLatitudeMethod,
        adjustments: PrayerAdjustment
    ): Long {
        val tz = TimeZone.getTimeZone(location.timeZoneId)
        val cal = (dayCal.clone() as Calendar).apply {
            timeZone = tz
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val tzOffsetHours = tz.getOffset(cal.timeInMillis) / 3_600_000.0
        val jd = julianDay(year, month, day) - location.longitude / (15.0 * 24.0)
        val sunrise = sunAngleTime(jd + 0.25, 0.833, location.latitude, location.longitude, tzOffsetHours, afterNoon = false)
        val maghrib = sunAngleTime(jd + 0.75, 0.833, location.latitude, location.longitude, tzOffsetHours, afterNoon = true)
        val rawFajr = sunAngleTime(jd + 0.2, method.fajrAngle, location.latitude, location.longitude, tzOffsetHours, afterNoon = false)
        val nightDuration = fixHour(sunrise - maghrib)
        val fajr = adjustHighLatitude(rawFajr, sunrise, nightDuration, method.fajrAngle, highLatitudeMethod, isFajr = true)
        val totalMinutes = (fixHour(fajr + adjustments.fajrMin / 60.0) * 60.0).roundToInt()
        return cal.timeInMillis + totalMinutes * 60_000L
    }
}

object HijriCalendarCalculator {
    private val monthsEn = listOf(
        "Muharram", "Safar", "Rabi' al-Awwal", "Rabi' al-Thani",
        "Jumada al-Ula", "Jumada al-Akhirah", "Rajab", "Sha'ban",
        "Ramadan", "Shawwal", "Dhu al-Qi'dah", "Dhu al-Hijjah"
    )
    private val monthsAr = listOf(
        "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
        "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
        "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
    )
    private val monthsBn = listOf(
        "মুহররম", "সফর", "রবিউল আউয়াল", "রবিউস সানি",
        "জুমাদাল উলা", "জুমাদাস সানি", "রজব", "শাবান",
        "রমজান", "শাওয়াল", "জিলকদ", "জিলহজ"
    )

    fun fromGregorian(calendar: Calendar, adjustmentDays: Int = 0): HijriDateInfo {
        val cal = (calendar.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, adjustmentDays)
        }
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val month = cal.get(Calendar.MONTH) + 1
        val year = cal.get(Calendar.YEAR)

        val jd = if (year > 1582 || (year == 1582 && month > 10) || (year == 1582 && month == 10 && day > 14)) {
            ((1461 * (year + 4800 + (month - 14) / 12)) / 4 +
                (367 * (month - 2 - 12 * ((month - 14) / 12))) / 12 -
                (3 * ((year + 4900 + (month - 14) / 12) / 100)) / 4 +
                day - 32075)
        } else {
            367 * year - (7 * (year + 5001 + (month - 9) / 7)) / 4 + (275 * month) / 9 + day + 1729777
        }

        val l = jd - 1948440 + 10632
        val n = (l - 1) / 10631
        val l2 = l - 10631 * n + 354
        val j = ((10985 - l2) / 5316) * ((50 * l2) / 17719) + (l2 / 5670) * ((43 * l2) / 15238)
        val l3 = l2 - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val hMonth = ((24 * l3) / 709).coerceIn(1, 12)
        val hDay = (l3 - (709 * hMonth) / 24).coerceIn(1, 30)
        val hYear = 30 * n + j - 30

        return HijriDateInfo(
            day = hDay,
            month = hMonth,
            year = hYear,
            monthNameEn = monthsEn[hMonth - 1],
            monthNameAr = monthsAr[hMonth - 1],
            monthNameBn = monthsBn[hMonth - 1]
        )
    }
}

object QiblaCalculator {
    private const val KAABA_LAT = 21.422487
    private const val KAABA_LON = 39.826206

    /**
     * Returns Qibla bearing in degrees clockwise from true North (0..360).
     */
    fun calculateQiblaBearing(latitude: Double, longitude: Double): Double {
        val phiK = Math.toRadians(KAABA_LAT)
        val lambdaK = Math.toRadians(KAABA_LON)
        val phi = Math.toRadians(latitude)
        val lambda = Math.toRadians(longitude)

        val deltaLambda = lambdaK - lambda
        val y = sin(deltaLambda)
        val x = cos(phi) * tan(phiK) - sin(phi) * cos(deltaLambda)
        val bearing = Math.toDegrees(atan2(y, x))
        return (bearing + 360.0) % 360.0
    }
}

object CityDirectory {
    val cities: List<CityLocation> = listOf(
        CityLocation("Dhaka", "Bangladesh", 23.8103, 90.4125, "Asia/Dhaka"),
        CityLocation("Chattogram", "Bangladesh", 22.3569, 91.7832, "Asia/Dhaka"),
        CityLocation("Sylhet", "Bangladesh", 24.8949, 91.8687, "Asia/Dhaka"),
        CityLocation("Makkah", "Saudi Arabia", 21.4225, 39.8262, "Asia/Riyadh"),
        CityLocation("Madinah", "Saudi Arabia", 24.4672, 39.6111, "Asia/Riyadh"),
        CityLocation("Riyadh", "Saudi Arabia", 24.7136, 46.6753, "Asia/Riyadh"),
        CityLocation("Dubai", "UAE", 25.2048, 55.2708, "Asia/Dubai"),
        CityLocation("Cairo", "Egypt", 30.0444, 31.2357, "Africa/Cairo"),
        CityLocation("Istanbul", "Turkey", 41.0082, 28.9784, "Europe/Istanbul"),
        CityLocation("London", "United Kingdom", 51.5072, -0.1276, "Europe/London"),
        CityLocation("New York", "United States", 40.7128, -74.0060, "America/New_York"),
        CityLocation("Toronto", "Canada", 43.6532, -79.3832, "America/Toronto"),
        CityLocation("Kuala Lumpur", "Malaysia", 3.1390, 101.6869, "Asia/Kuala_Lumpur"),
        CityLocation("Jakarta", "Indonesia", -6.2088, 106.8456, "Asia/Jakarta"),
        CityLocation("Karachi", "Pakistan", 24.8607, 67.0011, "Asia/Karachi"),
        CityLocation("Lahore", "Pakistan", 31.5204, 74.3587, "Asia/Karachi"),
        CityLocation("Paris", "France", 48.8566, 2.3522, "Europe/Paris"),
        CityLocation("Berlin", "Germany", 52.5200, 13.4050, "Europe/Berlin"),
        CityLocation("Sydney", "Australia", -33.8688, 151.2093, "Australia/Sydney"),
        CityLocation("Singapore", "Singapore", 1.3521, 103.8198, "Asia/Singapore")
    )
}
