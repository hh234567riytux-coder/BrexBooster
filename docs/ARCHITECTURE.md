# Brex Booster Architecture (Milestone 1 — Foundation)

## Hybrid Split

- **Rust Core (`rust/brex_core`)**: Owns hardware tiering, SoC vendor detection, Thermal Guard state policy, Memory Intelligence pressure scoring, Performance Profile definitions (CODM, MLBB, Minecraft Bedrock, Generic), Optimization planning/allowlist validation, and Benchmark comparability logic.
- **Kotlin Android Layer (`android/app`)**: Owns Android API queries (`ActivityManager`, `PowerManager`, `DisplayManager`, `BatteryManager`, `Build`), lifecycle management, coroutine dispatch off the main thread, privilege detection, and Jetpack Compose UI.
- **JNI Bridge (`jni_bridge.rs` ↔ `NativeBridge.kt`)**: Coarse-grained JSON-envelope calls across a versioned ABI (`v1`). If `libbrex_core.so` is missing for an ABI, `NativeBridge` reports `NATIVE_UNAVAILABLE` honestly instead of crashing or fabricating metrics.

## Safety & Privacy Boundaries

- No `INTERNET` permission, no telemetry SDKs, no ad SDKs.
- No root requirement, no Accessibility service, no Device Admin permission.
- No arbitrary shell execution; `OptimizationValidator` enforces an explicit allowlist.
- No indiscriminate process killing or LMK bypasses.
- Thermal Guard pauses optional operations at `SEVERE` (`PowerManager` status >= 3 or fallback >= 42.0°C).
