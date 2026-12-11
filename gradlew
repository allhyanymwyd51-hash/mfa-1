#!/usr/bin/env sh
# Self-contained Gradle launcher for moai 1.0 (no wrapper jar needed).
set -e

APP_HOME=$(cd "$(dirname "$0")" && pwd)
PROPS="$APP_HOME/gradle/wrapper/gradle-wrapper.properties"

if [ ! -f "$PROPS" ]; then
  echo "ERROR: missing $PROPS"
  exit 1
fi

URL=$(grep '^distributionUrl=' "$PROPS" | sed 's/^distributionUrl=//' | tr -d '\r' | sed 's/\\:/:/g')
if [ -z "$URL" ]; then
  echo "ERROR: distributionUrl not found in $PROPS"
  exit 1
fi

DIST_NAME=$(basename "$URL")
CACHE="$HOME/.gradle/wrapper/dists/$DIST_NAME"
mkdir -p "$CACHE"

GRADLE_BIN=$(find "$CACHE" -type f -path '*/bin/gradle' 2>/dev/null | head -n 1)

if [ -z "$GRADLE_BIN" ]; then
  echo "Downloading $DIST_NAME ..."
  TMP="$CACHE/download.zip"
  curl -fsSL "$URL" -o "$TMP"
  (cd "$CACHE" && unzip -q -o "$TMP")
  rm -f "$TMP"
  GRADLE_BIN=$(find "$CACHE" -type f -path '*/bin/gradle' 2>/dev/null | head -n 1)
fi

if [ -z "$GRADLE_BIN" ]; then
  echo "ERROR: gradle binary not found after extracting $URL"
  exit 1
fi

exec "$GRADLE_BIN" "$@"
