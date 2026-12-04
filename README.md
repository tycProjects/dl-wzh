# MAN OF FAJAR™ — Islamic Lifestyle & Smart Azan Alarm

**Rise With Faith. Live With Purpose.**  
**Designed & Developed by ANVEX™ (Developer: ANAN)**

## Overview
MAN OF FAJAR™ is an offline-first Android application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room**, **DataStore**, **WorkManager**, **Navigation Compose**, and **Android AlarmManager**.

## Key Features
- **Single Bundled Uploaded Adhan Audio (`res/raw/uploaded_azan.mp3`)**: Automatically configured as the default alarm sound for all five daily prayers (`Fajr`, `Dhuhr`, `Asr`, `Maghrib`, `Isha`) and custom alarms.
- **Native Smart Azan Alarm System**:
  - `AlarmManager` scheduling with `AlarmClockInfo` / `setExactAndAllowWhileIdle`
  - `AzanForegroundService` (`foregroundServiceType="mediaPlayback"`) for background & screen-off playback
  - `AzanRingingActivity` full-screen ringing interface with animated analog clock, Stop Adhan, and Snooze
  - `BootAndTimeChangeReceiver` + `WorkManager` daily/reboot/timezone/date rescheduling
- **Astronomical Prayer Time Engine**: Real solar calculations supporting MWL, ISNA, Umm al-Qura, Egyptian, Karachi, Tehran, and Gulf methods, Standard/Hanafi Asr, high-latitude rules, manual offsets, Hijri calendar, GPS, and manual city directory.
- **Fajr Challenge & Prayer Tracker**: 5-prayer daily tracker, 7/30/90-day Fajr challenges, achievement badges, and custom Compose Canvas weekly/monthly charts.
- **Islamic Content Center & Qibla Compass**: Verified Quran Surahs, Sahih Hadiths, Duas, Morning & Evening Azkar with counters, 99 Names of Allah, and real magnetometer/accelerometer Qibla compass in English, Bangla, and Arabic.
- **Four Signature Themes**: Midnight Black, Pure White, Royal Red, and Emerald Green with Dark/Light/System modes and custom accent colors.

## Setup in Android Studio
1. Extract the project ZIP archive and open the root folder in **Android Studio** (Ladybug or newer recommended).
2. Let Gradle sync automatically (uses Gradle Kotlin DSL and `gradle/libs.versions.toml`).
3. Run on a physical device or emulator running **Android 8.0 (API 26)+** (`minSdk = 24`, `targetSdk = 36`).
4. Grant **Notifications**, **Location** (optional, manual city selection also supported), and **Alarms & Reminders (Exact Alarms)** permissions for optimal alarm reliability.

## Alarm Reliability Note
Android manufacturers (Xiaomi, Samsung, Oppo, Vivo, Realme, etc.) may apply aggressive battery optimizations or restrict background starts in Doze mode. MAN OF FAJAR™ uses standard Android `AlarmManager` + `FOREGROUND_SERVICE_MEDIA_PLAYBACK` and prompts users for exact alarm permissions responsibly without claiming guaranteed delivery across restricted OEM ROMs.

## Developer Contact
- **Studio**: ANVEX™
- **Developer**: ANAN
- **Telegram**: [@ANVEX_7](https://t.me/ANVEX_7)
