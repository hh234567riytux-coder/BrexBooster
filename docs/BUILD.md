# Build & Verification Instructions

## Prerequisites (Local Developer Machine)

- Rust stable toolchain (`rustup`, `cargo`) + Android targets:
  ```bash
  rustup target add aarch64-linux-android armv7-linux-androideabi
  cargo install cargo-ndk
  ```
- Android Studio (Ladybug+ recommended) with:
  - JDK 17
  - Android SDK 35 (`compileSdk = 35`, `minSdk = 26`)
  - Android NDK (r26+ or r27+)

## Step 1 — Run Rust Unit Tests (Host)

Disable the default `jni-bridge` feature only if testing pure logic without JNI headers, or run with defaults:

```bash
cd BrexBooster/rust
cargo test --workspace
```

## Step 2 — Cross-Compile `libbrex_core.so` for Android

```bash
cd BrexBooster/rust/brex_core
cargo ndk -t arm64-v8a -t armeabi-v7a -o ../../android/app/src/main/jniLibs build --release
```

Verify output files exist:
- `android/app/src/main/jniLibs/arm64-v8a/libbrex_core.so`
- `android/app/src/main/jniLibs/armeabi-v7a/libbrex_core.so`

## Step 3 — Build & Install Android Debug APK

Open `BrexBooster/android` in Android Studio (or run with Gradle wrapper once generated in Android Studio):

```bash
cd BrexBooster/android
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Step 4 — Target Device Verification Checklist

- **Samsung Galaxy Tab A8 (4 GB, Unisoc T618, Mali-G52, Android 11–14)**: confirm `LOW_END` tier, `UNISOC` vendor, conservative polling, `arm64-v8a` native load.
- **Honor X6c (8 GB, MediaTek, Android 15)**: confirm `MID_RANGE` tier, `MEDIATEK` vendor, high refresh rate detection, Game Mode & Performance Hint API probes.
