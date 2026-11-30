#!/usr/bin/env bash
# One-time: creates the release keystore. BACK IT UP - without the same key you can never update the installed app.
set -euo pipefail
cd "$(dirname "$0")/.."
keytool -genkeypair -v -keystore maya-release.jks -alias maya -keyalg RSA -keysize 2048 -validity 10000
echo "Now copy keystore.properties.example to keystore.properties and fill in the passwords."
