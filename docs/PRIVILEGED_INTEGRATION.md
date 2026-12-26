# Brex Booster 0.2.0 — Privileged integration

## What is implemented

- Shizuku API and provider dependencies pinned to `13.1.5`.
- Shizuku provider registration in the manifest.
- Binder-ready, binder-dead, and permission-result listeners.
- Permission request and server identity detection (ADB shell UID versus root UID).
- Shizuku UserService with a typed AIDL contract.
- A strict allowlist for supported COD Mobile, Mobile Legends, and Minecraft package IDs.
- Only two privileged operations: request Android Game Mode `performance` and restore `standard`.
- An eight-second command timeout, concurrent bounded diagnostic-output draining, and cleanup of a timed-out UserService bind.
- Explicit game package visibility using `<queries>`; no `QUERY_ALL_PACKAGES`.
- Game launch controls and an in-app wireless-debugging onboarding guide.

## Why UserService is used

Shizuku's current developer guide recommends `UserService` for remote code execution and notes that `newProcess` is deprecated and planned for removal in API 14. The UserService exposes a small AIDL interface instead of an arbitrary shell function.

## Setup on Android 11+

1. Enable Android Developer options.
2. Open Wireless debugging and keep the settings page available.
3. Open Shizuku and select its Wireless debugging / Pairing workflow.
4. Use Android's pairing code to pair Shizuku.
5. Start Shizuku.
6. Return to Brex Booster and grant its permission in the Shizuku prompt.

On Android 8–10, Shizuku generally needs to be started through an authorized ADB connection from a computer. Brex Booster does not implement wireless ADB pairing itself and cannot silently start the Shizuku server.

## Android Game Mode operation

The app exposes the platform shell command shape documented by Android:

`cmd game mode performance <PACKAGE_NAME>`

and the explicit restore request:

`cmd game mode standard <PACKAGE_NAME>`

Brex Booster invokes the command using `ProcessBuilder` with a fixed executable and separate arguments. It does not use `sh -c`, accept user-entered commands, or execute downloaded shell text.

A successful command exit only means Android accepted the request. It does not prove the OEM changed CPU/GPU behavior or that the game achieved a higher FPS. The feature is gated to Android 12+ and can still be rejected by a device's Game Mode service or policy.

## Permission and privilege notes

Shizuku can be started with ADB shell privileges (UID 2000) or root privileges (UID 0, for example through a root backend). Brex Booster reports the detected identity. The command service itself is intentionally restricted to the same narrow game package allowlist regardless of backend.

## Privacy

The app declares visibility only for the game package variants it supports and the Shizuku app package. It does not request `QUERY_ALL_PACKAGES`, accessibility service access, device administrator access, or `INTERNET` permission.

## Known limitations

- Game package variants differ by market and store; currently recognized variants are explicit and may not include every regional edition.
- Android and OEM builds differ. Game Mode commands may be unavailable or have no measurable effect.
- The app does not inspect the game process, game memory, anti-cheat, or protected app data.
- No FPS boost is claimed. FPS/frame-time measurement is a separate milestone and must be independently validated.
- The UserService and AIDL need an Android build and physical-device integration test; this environment lacks Gradle and the Android SDK.
