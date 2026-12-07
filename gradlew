#!/bin/sh
# Lightweight launcher for environments with Gradle installed.
# A hosted native Android builder can also use the included Gradle project files.
if command -v gradle >/dev/null 2>&1; then
  exec gradle "$@"
fi
echo "Gradle is not installed on this device. Open this project in a native Java Android builder or install Gradle 8.7+ and Android SDK 35." >&2
exit 1
