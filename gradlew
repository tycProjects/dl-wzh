#!/usr/bin/env sh
set -eu
APP_HOME=$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)
WRAPPER_JAR="$APP_HOME/gradle/wrapper/gradle-wrapper.jar"
if [ -f "$WRAPPER_JAR" ]; then
  exec java ${JAVA_OPTS:-} ${GRADLE_OPTS:-} -Dorg.gradle.appname=gradlew -classpath "$WRAPPER_JAR" org.gradle.wrapper.GradleWrapperMain "$@"
fi
GRADLE_VERSION=8.13
BASE="${GRADLE_USER_HOME:-$HOME/.gradle}/vibra-bootstrap"
DIST="$BASE/gradle-$GRADLE_VERSION"
ZIP="$BASE/gradle-$GRADLE_VERSION-bin.zip"
if [ ! -x "$DIST/bin/gradle" ]; then
  mkdir -p "$BASE"
  URL="https://services.gradle.org/distributions/gradle-$GRADLE_VERSION-bin.zip"
  if command -v curl >/dev/null 2>&1; then curl -fL "$URL" -o "$ZIP"; elif command -v wget >/dev/null 2>&1; then wget -O "$ZIP" "$URL"; else echo 'curl/wget required for first Gradle bootstrap' >&2; exit 1; fi
  rm -rf "$DIST"
  if command -v unzip >/dev/null 2>&1; then unzip -q "$ZIP" -d "$BASE"; else echo 'unzip required for first Gradle bootstrap' >&2; exit 1; fi
fi
exec "$DIST/bin/gradle" "$@"
