# NOVA Android — Cloud Gaming Hub

NOVA is a native Android launcher that brings supported cloud-gaming and remote-play services into one place.

## Included service launchers
- Xbox Cloud Gaming
- NVIDIA GeForce NOW
- PlayStation Remote Play (official Android app listing)
- Boosteroid
- Steam Link
- Amazon Luna

The service buttons open the provider's official website or Google Play listing. Providers handle sign-in, subscriptions, game streaming, and controller input.

## Important limitations
- This project is a service launcher, not an emulator for Xbox Series X|S, Xbox One S, PS4, or PS5.
- NOVA does not host games or provide cloud servers.
- Provider availability, subscriptions, game catalogues, and device requirements vary by country and provider.
- PlayStation Remote Play streams from a PS4/PS5 owned and configured by the user; it is not PlayStation cloud gaming.
- A provider may require its own official app instead of browser playback.

## Build an APK
1. Install the latest stable Android Studio.
2. Open this folder (`NOVA-Android`) as an existing Android project.
3. Allow Android Studio to sync Gradle and install any requested Android SDK components.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. Android Studio will show the generated APK location, usually `app/build/outputs/apk/debug/app-debug.apk`.

## Requirements
- Android Studio with JDK 17
- Android SDK Platform 35
- Minimum Android version: Android 6.0 (API 23)

## Project identity
Application ID: `com.nova.cloudgaming`
Version: `1.0.0`
