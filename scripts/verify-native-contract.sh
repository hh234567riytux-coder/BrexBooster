#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TMP_DIR="$(mktemp -d)"
trap 'rm -rf "$TMP_DIR"' EXIT

for tool in javac javap python3; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "ERROR: $tool is required for JNI contract verification." >&2
    exit 1
  fi
done

javac -d "$TMP_DIR" "$ROOT_DIR/android/app/src/main/java/com/brex/booster/core/engine/BrexNative.java"
DESCRIPTOR="$(javap -classpath "$TMP_DIR" -s com.brex.booster.core.engine.BrexNative)"
grep -Fq 'descriptor: (IIIIIFFZZ)Ljava/lang/String;' <<< "$DESCRIPTOR"

python3 - "$ROOT_DIR" <<'PY'
from pathlib import Path
import sys
import xml.etree.ElementTree as ET

root = Path(sys.argv[1])
java = (root / "android/app/src/main/java/com/brex/booster/core/engine/BrexNative.java").read_text()
rust_bridge = (root / "rust/brex-core/src/jni_bridge.rs").read_text()
rust_model = (root / "rust/brex-core/src/model.rs").read_text()
rust_assessment = (root / "rust/brex-core/src/assessment.rs").read_text()
proguard = (root / "android/app/proguard-rules.pro").read_text()
root_gradle = (root / "android/build.gradle.kts").read_text()
app_gradle = (root / "android/app/build.gradle.kts").read_text()
gradle_properties = (root / "android/gradle.properties").read_text()
manifest = ET.parse(root / "android/app/src/main/AndroidManifest.xml").getroot()
android_ns = "{http://schemas.android.com/apk/res/android}"
permissions = {
    element.attrib.get(android_ns + "name", "")
    for element in manifest
    if element.tag in {"uses-permission", "uses-permission-sdk-23", "uses-permission-sdk-m"}
}

checks = {
    "Java JNI method is versioned": "analyzeDeviceV3" in java,
    "Rust JNI symbol matches Java method": "Java_com_brex_booster_core_engine_BrexNative_analyzeDeviceV3" in rust_bridge,
    "Thermal headroom is passed into Rust": "thermal_headroom" in rust_bridge and "thermal_headroom" in rust_model,
    "Power capability flags are passed into Rust": "power_save_mode" in rust_bridge and "sustained_performance_supported" in rust_bridge,
    "Rust exports thermal action": "thermal_action" in rust_assessment and "thermal_action" in rust_model,
    "R8 preserves the JNI entry point": "-keep class com.brex.booster.core.engine.BrexNative" in proguard,
    "AGP built-in Kotlin is enabled": "android.builtInKotlin=true" in gradle_properties,
    "Compose compiler plugin is pinned": 'id("org.jetbrains.kotlin.plugin.compose") version "2.5.0"' in root_gradle,
    "Legacy Kotlin Android plugin is not applied": "org.jetbrains.kotlin.android" not in root_gradle and "org.jetbrains.kotlin.android" not in app_gradle,
    "Typed Kotlin compiler options are used": "kotlin {" in app_gradle and "compilerOptions" in app_gradle and "kotlinOptions" not in app_gradle,
    "No INTERNET permission": "android.permission.INTERNET" not in permissions,
    "No broad package-visibility permission": "android.permission.QUERY_ALL_PACKAGES" not in permissions,
}
for label, passed in checks.items():
    print(f"{'PASS' if passed else 'FAIL'}: {label}")
if not all(checks.values()):
    raise SystemExit(1)
PY

echo "JNI native contract verification: PASSED"
