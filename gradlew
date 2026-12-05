#!/bin/sh
set -e
GRADLE_VER="8.5"
DIST_DIR="$HOME/.gradle/wrapper/dists/gradle-${GRADLE_VER}-bin"
GRADLE_BIN=$(find "$DIST_DIR" -name "gradle" -type f 2>/dev/null | head -n 1)

if [ -z "$GRADLE_BIN" ]; then
  mkdir -p /tmp/gradle-dl
  curl -fsSL "https://services.gradle.org/distributions/gradle-${GRADLE_VER}-bin.zip" -o /tmp/gradle-dl/gradle.zip
  mkdir -p "$DIST_DIR/dist"
  unzip -qo /tmp/gradle-dl/gradle.zip -d "$DIST_DIR/dist"
  GRADLE_BIN=$(find "$DIST_DIR/dist" -name "gradle" -type f | head -n 1)
  chmod +x "$GRADLE_BIN"
fi

exec "$GRADLE_BIN" "$@" --no-daemon
