# Development roadmap

## Milestone 0.1 — Foundation
- Android app and futuristic Compose dashboard.
- Device capability probe.
- Rust policy engine and JNI boundary.
- Kotlin fallback if native libraries are not present.
- Initial unit tests and build instructions.

## Milestone 0.2 — Privileged integration (implemented in source; device verification pending)
- Shizuku provider and permission lifecycle.
- ADB / Wireless debugging onboarding.
- Typed Shizuku UserService AIDL bridge.
- Allowlisted command runner with concurrent bounded output draining and timeout cleanup.
- Game discovery and launch for COD Mobile, Mobile Legends, and Minecraft.
- User-triggered Android Game Mode `performance` and `standard` requests.
- Unit tests for package and command allowlists.

## Milestone 0.3 — Device intelligence and thermal guard (implemented in source; platform verification pending)
- Read-only Battery Saver state and sustained-performance-mode capability detection.
- One-shot request for a thermal-headroom forecast on supported API 30+ devices; initial samples may be current headroom.
- Foreground-only, event-driven thermal status listener on API 29+; monitoring stops when the Activity stops, including when a game is launched.
- Matching Rust and Kotlin thermal policy with conservative behavior for unknown values.
- Device capability facts with explicit unsupported / conditional reporting.

## Milestone 0.4 — Game library
- User-managed game list and package-variant expansion based on test evidence.
- Per-game profile selection.
- Improve launcher discovery without broad package visibility.
- Regional package validation for each supported market.

## Milestone 0.5 — Supported performance APIs
- Evaluate `PerformanceHintManager` where a legitimate workload signal exists.
- Add only supported platform interventions.
- Verify API outcomes; do not equate a request with a measured FPS increase.
- Validate workload-scoped hint lifecycle and rollback behavior.
- Design an explicitly opt-in in-game thermal monitor only if a foreground service and persistent notification are justified.

## Milestone 0.6 — Benchmarking and release hardening
- Controlled before/after test harness.
- Measurement provenance and confidence.
- Battery, thermal, and memory regression tests.
- Physical test matrix: Galaxy Tab A8, Honor X6c, representative 2–4 GB phone, and other tablets.
- Release build, signing, privacy review, and compatibility documentation.

## Release gate

Milestones 0.2 and 0.3 are source implementations, not production-certified until the Android project builds, the AIDL UserService binds on-device, Shizuku permission/revocation paths pass, thermal callbacks are observed on supported devices, and Game Mode behavior is verified on each target OEM. No FPS benefit is claimed before controlled game measurements.


## 0.3.0 — Device intelligence and thermal guard

Completed in source: read-only Battery Saver and sustained-performance support detection, one-shot thermal-headroom forecast, foreground event-driven thermal-status monitoring, Kotlin/Rust thermal policy parity, and tests for unknown and critical states. The listener is lifecycle-bound and does not poll.

Still requires verification: full Android Gradle build, Rust compilation for Android ABIs, emulator/device installation, and physical thermal-event behavior on the Galaxy Tab A8 and Honor X6c.
