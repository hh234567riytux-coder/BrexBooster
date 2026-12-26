#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

if ! command -v kotlinc >/dev/null 2>&1 || ! command -v kotlin >/dev/null 2>&1; then
  echo "ERROR: kotlinc and kotlin are required for the host-side pure logic checks." >&2
  exit 1
fi

kotlinc \
  "$ROOT_DIR/android/app/src/main/java/com/brex/booster/games/GameCatalog.kt" \
  "$ROOT_DIR/android/app/src/main/java/com/brex/booster/permissions/GameModeCommandPolicy.kt" \
  "$ROOT_DIR/android/app/src/main/java/com/brex/booster/permissions/FreezeCommandPolicy.kt" \
  "$ROOT_DIR/android/app/src/main/java/com/brex/booster/permissions/ShizukuStatus.kt" \
  "$ROOT_DIR/android/app/src/main/java/com/brex/booster/thermal/ThermalGuardPolicy.kt" \
  "$ROOT_DIR/android/app/src/main/java/com/brex/booster/core/model/DeviceSnapshot.kt" \
  "$ROOT_DIR/tests/host/LogicSmokeTest.kt" \
  -include-runtime -d "$TMP_DIR/brex-logic-tests.jar"

java -jar "$TMP_DIR/brex-logic-tests.jar"
