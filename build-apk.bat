@echo off
where gradle >nul 2>nul
if errorlevel 1 (
  echo Gradle tidak ditemukan. Buka proyek di Android Studio atau pasang Gradle 8.9+.
  exit /b 1
)
gradle --no-daemon :app:assembleDebug
if errorlevel 1 exit /b 1
echo APK: app\build\outputs\apk\debug\app-debug.apk
