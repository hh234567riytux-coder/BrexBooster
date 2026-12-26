# Brex Booster 0.3.0 verification record

This record separates source-level checks from checks that require the Android/Rust toolchains or physical devices.

## Confirmed in the available host environment

| Check | Result | Evidence |
|---|---|---|
| Pure Kotlin policy/model smoke tests | Passed | `./scripts/verify-pure-logic.sh` |
| JNI Java declaration and descriptor | Passed | `javac` + `javap`; descriptor is `(IIIIIFFZZ)Ljava/lang/String;` |
| JNI Java/Rust symbol and argument contract | Passed | `./scripts/verify-native-contract.sh` |
| R8 JNI keep rule | Passed | Native-contract script checks `BrexNative` is preserved |
| Android manifest XML and permission policy | Passed | XML parsing; no `INTERNET` or `QUERY_ALL_PACKAGES` permission |
| Shell script syntax | Passed | `bash -n scripts/*.sh` |
| Android-facing Kotlin source syntax/type check | Passed with API-shaped stubs | Compiled device probe, thermal bridge/monitor, engine bridge, and data models with local Android-shaped stubs; this is not a platform SDK build |
| Thermal monitor lifecycle smoke test | Passed with API-shaped stubs | Initial state, listener registration, dispatched status update, listener removal |
| Kotlin fallback engine smoke test | Passed with API-shaped stubs | Severe, unknown, and thermal-headroom capability cases |

## Not verified in this environment

The host environment does not contain Gradle, the Android SDK/NDK, Cargo/Rust, or ADB. Therefore the following remain unverified:

- Android Gradle configuration and full `assembleDebug` build.
- Rust compilation, `cargo test`, `cargo fmt`, and Android ABI builds.
- JNI loading in Android Runtime (ART) and integration with the packaged Rust `.so`.
- Generated AIDL compilation and a real Shizuku UserService bind/permission lifecycle.
- Installation and runtime behavior on a Galaxy Tab A8, Honor X6c, or other physical devices.
- Actual thermal callback and thermal-headroom readings from OEM firmware.
- Any FPS, frame-time, battery, or game-performance improvement.

## Build configuration

- Android Gradle Plugin: `9.4.0`.
- AGP built-in Kotlin is enabled; `org.jetbrains.kotlin.android` is intentionally not applied. The Compose compiler plugin is `2.5.0`, which aligns the Kotlin Gradle plugin version.
- AGP 9.4 requires Gradle 9.6.0; use JDK 17 and Android SDK/build tools appropriate to the selected compile SDK.
- Compose BOM: `2026.09.00`.
- Rust native build is optional; without the Rust shared library, the app uses the Kotlin fallback.

AGP 9+ provides built-in Kotlin; applying `org.jetbrains.kotlin.android` alongside it can conflict, so the project uses the built-in support and the Compose compiler plugin. See the official [AGP built-in Kotlin migration guide](https://developer.android.com/build/migrate-to-built-in-kotlin), [Kotlin Gradle compatibility table](https://kotlinlang.org/docs/gradle-configure-project.html), and [Android Gradle Plugin 9.4 release notes](https://developer.android.com/build/releases/agp-9-4-0-release-notes).

## Thermal API behavior notes

- The status listener is registered only while `MainActivity` is started and is removed when it stops. It does not monitor a game while Brex Booster is backgrounded.
- A 10-second thermal-headroom forecast is requested on dashboard refresh. During initial sensor warm-up Android may return current headroom instead of a forecast; unsupported devices may return `NaN`.
- A headroom value of `1.0` corresponds to Android's severe-throttling threshold. It is an estimate, not a temperature.
- Thermal Guard presents a conservative recommendation only. It does not cancel work, change OEM settings, overclock, or bypass thermal protections.

See the Android [PowerManager API reference](https://developer.android.com/reference/android/os/PowerManager) for API levels and thermal-headroom semantics.
