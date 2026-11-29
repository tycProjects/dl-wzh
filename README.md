# SHINCRACKER TOOLS — Android starter

A local-only Android prototype for creating license keys, assigning an optional customer note, setting an expiry (1/7/30/90/365 days or never), copying a key, and revoking active keys.

## Build the APK
1. Install Android Studio (with Android SDK 35) and JDK 17.
2. Open this folder (`SHINCRACKER-TOOLS`) in Android Studio and allow Gradle sync.
3. Use **Build → Build APK(s)**. The debug APK will be under `app/build/outputs/apk/debug/`.

## Important
This starter is an offline demo: records are stored in the app's local WebView storage and can be lost if app data is cleared. The APK is not itself a secure licensing service. For production, use an authenticated backend, store signing/validation secrets only on the server, and have your own software validate licenses against that backend. This project contains no GameGuardian integration or game-modification code.
