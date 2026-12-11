#!/usr/bin/env bash
set -euo pipefail
if ! command -v gradle >/dev/null 2>&1; then
  echo "Gradle tidak ditemukan. Buka proyek di Android Studio atau pasang Gradle 8.9+."
  exit 1
fi
gradle --no-daemon :app:assembleDebug
echo "APK: app/build/outputs/apk/debug/app-debug.apk"
