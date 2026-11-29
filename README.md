# Vibra Music 7.4 — WZH 2 APK edition (alpha)

Native Android Kotlin / Compose. Adapted from Vibra Music 7.1 rebuild, **not** Metrolist v7.3. The separate Metrolist archive remains unchanged. One module, explicit dependencies, no KSP/KAPT or generated multiplatform resources. Every route shares a translucent glass container over a gradient, with glass music cards and navigation. The island is intentionally black to blend with the camera cutout. This is a visual approximation, not optical refraction.

## WZH build from phone
1. Import the ZIP itself as Kotlin/Java Android project, not HTML quick template or Flutter.
2. Select APK and local/Termux build if offered. Install WZH tools; allow dependency downloads. Compose needs Termux Kotlin 2.0 or newer and its matching Compose compiler plugin (WZH downloads it).
3. Keep package com.anzas.vibramusic unless deliberately creating another app. Select build. Use the full error log if unsuccessful.
4. APK signing is handled by the builder. Existing Vibra installs require the same signing certificate; do not uninstall without backup.

WZH's embedded wzh_build.sh directly compiles resources, Kotlin/Java and dex, returning base.apk. It does not run Gradle. This ZIP also retains ordinary Gradle settings for a full server build. AAB output is not verified in the local script; if offered use the server option that supports Android App Bundles. No build service account or API key is included.

## Status and scope
Verified only by local static checks: XML, Kotlin syntax, WZH-style module/config detection, ZIP integrity. No Android SDK, Termux runtime or Maven dependencies are available here, so APK/AAB compilation and device behavior are not verified. WZH doctor may apply fixes on device. Target SDK 34 for local compatibility (compile SDK 35 for full Gradle); this is not a Play Store submission target.

Features retained from 7.1: Spotify OAuth PKCE and Connect, Google local profile, local playback/service/widget, configurable in-app Dynamic Island, search, library, lyrics, podcast search, Smart DJ, queue, stats, audio effects, sleep timer. Spotify uses official external playback; requires configured client ID and permissions; Google requires OAuth Web client ID and signed Android package SHA-1. Does not include all Metrolist or original Flutter features; video and several others are not implemented. See MIGRATION.md and README_LEGACY_7.1.md for migration limitations and auth details. No source from Metrolist is used in this edition.
