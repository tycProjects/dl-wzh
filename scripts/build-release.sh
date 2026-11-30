#!/usr/bin/env bash
# Builds the SIGNED release APK. Requires keystore.properties (see keystore.properties.example).
set -euo pipefail
cd "$(dirname "$0")/.."
[ -f keystore.properties ] || { echo "keystore.properties missing - see docs/ and keystore.properties.example"; exit 1; }
./gradlew clean assembleRelease
echo "APK: app/build/outputs/apk/release/app-release.apk"
