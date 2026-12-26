# Brex Booster

Brex Booster is an ad-free Android gaming assistant built with a Kotlin + Jetpack Compose front end and a Rust decision engine. It targets low-end phones and tablets first, with Call of Duty: Mobile, Mobile Legends: Bang Bang, and Minecraft as the initial supported-game catalog.

## Current milestone: 0.4.0 — Gaming workflow and animated UI

### User experience
- Four animated sections: Home, Freeze & Launch, Boosting, and Features.
- Lightweight Compose transitions, subtle hero pulse, animated metric bars, selected-app color feedback, and expanding feature cards.
- No continuous heavy animation loops or background service.

### Freeze & Launch
- Lists only launchable third-party apps; it does not request `QUERY_ALL_PACKAGES`.
- Excludes Brex Booster, supported games, detected home/launcher apps, default dialer/SMS apps, enabled accessibility services, active device-admin apps, the current input method, and known protected Android packages.
- Allows the user to select up to 12 optional apps at a time.
- Uses the typed Shizuku UserService interface to run `pm suspend` and then `am force-stop` for each selected package.
- Verifies selected packages against Android's third-party package list before any command runs.
- Rolls back package suspension if the sequence fails where Android permits it.
- Stores successful suspensions locally and provides an explicit Unfreeze All action using `pm unsuspend`.
- Never automatically restores, force-stops, or suspends apps without a user action.

Important: app suspension can block launches and hide notifications, but it does not guarantee that all background work is stopped. Force-stopping stops the current process; it may interrupt notifications, messaging, syncing, timers, or other background tasks. Only select apps you are comfortable pausing. Suspended apps are not automatically restored when the game closes. Return to Brex Booster and use **Unfreeze all**.

### Boosting
- Separate game cards for the supported CODM, MLBB, and Minecraft package variants.
- A user-triggered Android Game Mode `performance` request followed by game launch.
- A user-triggered `standard` restore action.
- API and Shizuku permission checks; command acceptance is never reported as a measured FPS increase.

### Feature controls
- **Stable Ping Monitor:** event-driven default-network monitoring for connection availability, Android's validated-internet state, transport, metered status, and path transitions. It sends no ping packets and does not change DNS, routing, signal, or game-server latency. It is a network stability monitor, not a ping modifier.
- **Thermal Guard:** enables/disables Brex Booster's own foreground thermal monitor. Turning it off does not and cannot disable Android/OEM thermal limits, cooling, or throttling safeguards.
- Feature preferences are stored locally. Monitoring stops when disabled or when the Activity leaves the foreground.

### Existing foundation retained
- Kotlin + Jetpack Compose Android app and Rust assessment engine.
- Optional JNI native library with Kotlin fallback when the Rust `.so` is absent.
- Read-only device snapshot and thermal-aware device assessment.
- Shizuku binder lifecycle and explicit permission handling.
- Typed AIDL UserService with no generic shell execution method.
- Bounded command output, process timeouts, and allowlisted operations.
- Foreground-only Android thermal status callbacks and one-shot headroom estimate.
- Local-first: no `INTERNET` permission, advertising, analytics, or telemetry SDK.

## Open-source research and implementation provenance

The design was informed by publicly documented approaches in: [WaffleBoost](https://github.com/WafflingNinja/waffleboost) (MIT; launch/boost/restore workflow), [Freezer](https://github.com/Samantha-fd/Freezer) (MIT; selected-app suspension and restore), and [Hail](https://github.com/aistra0528/Hail) (GPL-3.0-or-later; distinctions between force-stop, suspend, disable, and hide). Brex Booster's implementation is original code; no repository was copied wholesale. Third-party licenses and notices must be added if any third-party code is adopted in a future change.

## Toolchain

- Android Studio with a JDK supported by the selected Android Gradle Plugin.
- Android SDK Platform 36 and matching Build Tools.
- Android Gradle Plugin 9.4.0, Gradle 9.6.0, and AGP built-in Kotlin support.
- Rust stable toolchain, Android NDK 28.2, and `cargo-ndk` for native builds.
- Shizuku installed separately, running, and explicitly authorized by the user.

Open the `android/` directory in Android Studio. This source project does not include a generated Gradle Wrapper JAR. Generate the wrapper using the documented compatible Gradle installation or Android Studio.


## Build from an Android tablet

See [docs/SETUP-ON-TABLET.md](docs/SETUP-ON-TABLET.md). A GitHub Actions workflow is included at `.github/workflows/android-build.yml` to build the Rust Android libraries and debug APK on a hosted Linux runner.

## Build

```bash
cd android
gradle assembleDebug
gradle testDebugUnitTest
```

To build the optional Rust Android libraries, configure Android NDK and `cargo-ndk`, then from the project root run:

```bash
./scripts/build-rust-android.sh
```

Without Rust native libraries, the app uses its Kotlin fallback engine.

## Verification status

See [docs/VERIFICATION-0.4.0.md](docs/VERIFICATION-0.4.0.md) for the exact checks completed and the Android/Rust/device checks that remain pending. API-shaped Kotlin stubs do not replace a real Android Gradle build.

## Host-side checks

```bash
bash scripts/verify-pure-logic.sh
bash scripts/verify-native-contract.sh
```

## Compatibility and safety limitations

- Real suspension behavior depends on Android/OEM package-manager policy. Shizuku's shell UID may be denied on device-managed or restricted profiles.
- The service verifies the target is a third-party package, but the platform can still reject suspension for protected apps.
- A force-stopped or suspended app may not deliver notifications, messages, alarms, or sync until restored and opened.
- A partial restore leaves its package names in the local restore list for retry.
- The 12-app limit is deliberate to bound each privileged request.
- The network monitor observes Android connectivity callbacks only. It does not measure game-server RTT or guarantee stable ping.
- Android thermal protections remain active at all times. Brex Booster never disables thermal safeguards, overclocks, modifies game files, interferes with anti-cheat, or indiscriminately kills processes.
- No benchmark result or FPS improvement is claimed without repeatable physical-device measurements.
- This version still requires an actual Android Gradle build, Rust build, and physical testing on the Galaxy Tab A8 and Honor X6c before it can be called production-ready.
