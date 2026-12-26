# Brex Booster 0.4.0 — verification report

Date: 2026-12-26

## Confirmed in this environment

- `bash scripts/verify-pure-logic.sh` — passed.
  - Exercises Kotlin device assessment and game/freeze command policies, including additional protected-package rejection.
- `bash scripts/verify-native-contract.sh` — passed.
  - Compiles the Java JNI declaration, verifies its descriptor against the Rust JNI symbol contract, checks R8 keep rules, Android Gradle/Kotlin plugin invariants, and confirms there is no `INTERNET` or `QUERY_ALL_PACKAGES` permission.
- `PrivilegedCommandService.kt` — compiled with `kotlinc` against API-shaped Android/AIDL stubs after the role-protection, restore, and bounded-output changes.
- `FreezableAppsRepository.kt` — compiled with `kotlinc` against API-shaped Android stubs after default-role filtering was added.
- `NetworkStabilityMonitor.kt` — compiled with `kotlinc` against API-shaped Android network/coroutine stubs.
- `ShizukuController.kt` — compiled with `kotlinc` against API-shaped Shizuku/Android/coroutine stubs.
- All shell scripts pass `bash -n`.
- Android manifest XML parses successfully.
- Source archive integrity is checked after packaging.

API-shaped stubs are useful for Kotlin syntax and type-flow checks, but they are not a substitute for compiling against the real Android SDK, Shizuku AAR, and Compose artifacts.

## Not confirmed

The environment does not contain Gradle, Android SDK/NDK, Rust/Cargo, or ADB. Therefore the following have not been run:

- Full Gradle sync and `assembleDebug`.
- Compose compiler against the real Compose BOM and Material3 dependencies.
- AIDL generation by the Android Gradle Plugin.
- Rust unit tests and Android target builds.
- JNI load and call on Android/ART.
- Installation, Shizuku authorization, app suspension, and restoration on a physical device.
- Visual and animation performance on a Galaxy Tab A8 or Honor X6c.

No APK is included. This is a source milestone, not a production-ready release.

## Behavioral boundaries

- Freeze & Launch suspends and then force-stops explicitly selected third-party launcher apps. Android/OEM restrictions can reject the request. The restore list is visible and user-controlled.
- Stable Ping Monitor observes Android connectivity state. It does not measure in-game RTT, send ping packets, alter routing/DNS, or guarantee lower latency.
- The Thermal Guard switch controls only Brex Booster's own monitor. Android and OEM thermal limits remain active.
- No FPS gain is claimed without repeatable measurements.
