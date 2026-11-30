#!/usr/bin/env bash
# Builds the debug APK -> app/build/outputs/apk/debug/app-debug.apk
set -euo pipefail
cd "$(dirname "$0")/.."
./gradlew clean assembleDebug test
echo "APK: app/build/outputs/apk/debug/app-debug.apk"
