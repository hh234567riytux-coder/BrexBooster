#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ANDROID_DIR="$ROOT_DIR/android"
REQUIRED_GRADLE="9.6.0"

if ! command -v gradle >/dev/null 2>&1; then
  echo "ERROR: Install Gradle ${REQUIRED_GRADLE} first, then rerun this script." >&2
  exit 1
fi

GRADLE_VERSION="$(gradle --version | awk '/^Gradle / { print $2; exit }')"
if [[ "$GRADLE_VERSION" != "$REQUIRED_GRADLE" ]]; then
  echo "ERROR: Gradle ${REQUIRED_GRADLE} is required for Android Gradle Plugin 9.4.0; found ${GRADLE_VERSION:-unknown}." >&2
  exit 1
fi

cd "$ANDROID_DIR"
gradle wrapper --gradle-version "$REQUIRED_GRADLE" --distribution-type bin
printf '\nGradle Wrapper generated. Build with: cd android && ./gradlew assembleDebug\n'
