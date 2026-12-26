# Testing strategy

## Host-side checks

- Rust unit tests for deterministic hardware and thermal policy.
- Kotlin unit tests for GameCatalog allowlist mapping.
- Kotlin unit tests proving the command builder only emits fixed arguments for allowlisted packages and the two supported modes.
- Kotlin unit tests proving Shizuku authorization requires both a live Binder and explicit permission.
- XML parsing and manifest invariant checks.

## Android build checks

```bash
cd android
gradle testDebugUnitTest
gradle assembleDebug
```

## Physical-device checks

Primary devices:
- Samsung Galaxy Tab A8 (Unisoc T618, 4 GB RAM, Android 11–14 variants).
- Honor X6c (8 GB RAM, Android 15).

For each device, validate:
- Install and clean launch.
- Shizuku binder not running.
- Shizuku binder starts after the app is open.
- Permission granted, denied, and revoked.
- Shizuku service restart / binder death.
- UserService bind, command response, and cleanup.
- Unknown package rejected before privileged execution.
- Unsupported mode rejected before privileged execution.
- Performance command request on a supported Android version.
- Standard command request.
- Android < 12 control disabled and API-level guard returns unsupported.
- Shizuku command timeout and process cleanup.
- Game installed / not installed / region-specific package variant.
- Game launch intent missing or blocked.
- Rotate, background, foreground, and close the app during connection.

## Performance claims

No FPS uplift claim is allowed until a controlled before/after run uses the same device, game, graphics settings, game scene, thermal starting state, battery state, duration, and measurement source. Report frame-time distribution and thermal/battery changes, not only a best-case FPS number.

## Environment limitation for this source delivery

The working environment contains a Java runtime/compiler and Kotlin compiler, but no Android SDK, Gradle executable/wrapper, AIDL compiler, Rust compiler/Cargo, or ADB. The pure Kotlin command-policy smoke test can run here. Android build, AIDL generation, Rust build, and physical-device checks remain unverified until run in Android Studio / on devices.


## Thermal guard test cases

- Unknown status (`-1`) maps to `unavailable` and does not request cooldown.
- Light status maps to watch-trend behavior.
- Moderate status avoids optional workload but does not trigger critical cooldown.
- Severe status pauses optional work.
- Critical, emergency, and shutdown statuses map to cool-down behavior.
- Thermal headroom is displayed as a ratio against Android's severe threshold, never as temperature.
- Confirm listener registration on Activity start and removal on Activity stop, including when a game launch backgrounds the Activity.
- Confirm the UI does not imply it is monitoring thermals while a game is foregrounded.
- Confirm no thermal polling timer or background service is created.
- Confirm a vendor that returns `NaN` for thermal headroom displays `Unavailable`.
