#!/usr/bin/env sh
# Lanceur Gradle sans « gradle-wrapper.jar » : télécharge Gradle (version de gradle-wrapper.properties)
# dans ~/.gradle-universal, puis lance la commande. Usage : ./gradlew assembleDebug
set -e
DIR="$(cd "$(dirname "$0")" && pwd)"
VERSION="$(sed -n 's#.*gradle-\([0-9][0-9.]*\)-bin.zip.*#\1#p' "$DIR/gradle/wrapper/gradle-wrapper.properties" | head -n 1)"
VERSION="${VERSION:-8.9}"
HOME_DIR="${GRADLE_UNIVERSAL_HOME:-$HOME/.gradle-universal}"
GRADLE_HOME="$HOME_DIR/gradle-$VERSION"

if [ ! -x "$GRADLE_HOME/bin/gradle" ]; then
  echo "Téléchargement de Gradle $VERSION…"
  mkdir -p "$HOME_DIR"
  TMP="$HOME_DIR/gradle-$VERSION.zip"
  if command -v curl >/dev/null 2>&1; then
    curl -fL "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip" -o "$TMP"
  else
    wget -O "$TMP" "https://services.gradle.org/distributions/gradle-$VERSION-bin.zip"
  fi
  unzip -q -o "$TMP" -d "$HOME_DIR"
  rm -f "$TMP"
fi

exec "$GRADLE_HOME/bin/gradle" -p "$DIR" "$@"
