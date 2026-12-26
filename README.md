# Brex Booster

Local-first, ad-free Android gaming optimization platform powered by a **Rust** core engine and **Kotlin / Jetpack Compose** Android layer.

## Status: Milestone 1 — Foundation

Implemented in this milestone:
- **Rust Core Workspace (`rust/brex_core`)**: `device`, `adaptive`, `thermal`, `memory`, `performance`, `optimization`, `benchmark`, `errors`, and panic-safe `jni_bridge` (v1) with unit tests covering Samsung Galaxy Tab A8 and Honor X6c profiles.
- **Android Studio Project (`android/`)**: Gradle Kotlin DSL (`com.brex.booster`, `minSdk 26`, `compileSdk 35`, Kotlin 2.0, Jetpack Compose Material 3).
- **JNI Bridge (`NativeBridge.kt` + `BridgeModels.kt`)**: Explicit types, version check, safe `UnsatisfiedLinkError` handling.
- **Device Capability Detection (`DeviceCapabilityCollector.kt` + `PrivilegeDetector.kt`)**: Real `ActivityManager`, `PowerManager`, `DisplayManager`, `BatteryManager`, API 31+ Game Mode & Performance Hint probes, Shizuku & wireless debugging checks.
- **Dark Futuristic Compose Dashboard (`DashboardScreen.kt`)**: Obsidian/graphite theme with cyan, electric blue, and purple accents showing real metrics and native bridge status.

See `docs/BUILD.md` for compilation steps and `shared/native_bridge/CONTRACT_V1.md` for the Kotlin↔Rust ABI contract.

## Planned Next Milestones

- **Milestone 2**: Official Shizuku binder API integration, wireless ADB onboarding screen, and allowlisted Game Mode execution with rollback verification.
- **Milestone 3**: Game Library discovery (CODM, MLBB, Minecraft Bedrock + user confirmation), Optimization screen, Device Info & Settings screens with DataStore.
- **Milestone 4**: Lightweight network diagnostics, repeatable before/after benchmarking, and physical device testing on Galaxy Tab A8 and Honor X6c.
