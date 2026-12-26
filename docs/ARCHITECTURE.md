# Brex Booster architecture — Milestone 0.2

## Runtime boundaries

```text
Jetpack Compose UI
      |
      +--> AndroidDeviceProbe (Kotlin, read-only Android APIs)
      |        |
      |        v
      |    EngineBridge (JNI or Kotlin fallback)
      |        |
      |        v
      |    Rust assess_device()
      |
      +--> GameRepository (explicit package visibility)
      |        |
      |        +--> supported game launch intents
      |
      +--> ShizukuController (Kotlin, lifecycle + permission checks)
               |
               v
          Shizuku UserService Binder
               |
               v
          IPrivilegedCommandService (AIDL)
               |
               v
          PrivilegedCommandService
               |
               v
          GameModeCommandPolicy
               |
               v
          /system/bin/cmd game mode <performance|standard> <allowlisted-package>
```

## Responsibilities

- **Kotlin / Android:** platform APIs, app visibility, lifecycle, permission prompts, game launch, and UI.
- **Rust:** deterministic device classification and policy calculations based on explicit input values. Rust does not own Android permissions or shell execution.
- **Shizuku UserService:** exposes only a typed AIDL method for Android Game Mode requests. It does not expose arbitrary command execution.
- **GameModeCommandPolicy:** permits only known game package IDs and `performance` / `standard` modes, then builds a fixed executable plus separate arguments.
- **JNI:** a narrow typed boundary. It does not hold Android `Context`, call Android APIs, or perform I/O.
- **Compose:** presents observed facts and explicit operation results. It does not invent FPS or claim that command acceptance proves a performance improvement.

## Threading

Device probing and Rust assessment run on `Dispatchers.IO`. Shizuku Binder calls run on a dedicated single-thread executor. UI state and permission results are marshalled to the main thread. Game package discovery runs off the main thread. No persistent service is started by the normal application process.

## Trust boundaries

1. Package visibility is limited to explicit `<queries>` entries; no `QUERY_ALL_PACKAGES` permission is declared.
2. The UI only enables Game Mode actions when Android 12+ and Shizuku authorization are present.
3. The Shizuku UserService independently validates package and mode input; UI checks alone are not trusted.
4. The command uses `ProcessBuilder` with a fixed command and separate arguments. There is no shell interpolation and no user-provided command string.
5. The command has a timeout and bounded output.
6. `performance` and `standard` are both user-triggered. The standard request is a manual return to Android's standard mode, not a snapshot restore of an OEM's prior custom mode.
7. An exit code of zero is reported only as Android accepting the command. Actual OEM policy, CPU/GPU behavior, and in-game FPS remain unverified.

## Future extension contract

Every future privileged operation must:

1. identify the system capability;
2. obtain required user-granted permission;
3. validate parameters on both app and privileged sides;
4. execute off the UI thread;
5. enforce a timeout;
6. observe the operation result;
7. verify resulting state when an official API allows it;
8. define rollback behavior;
9. report `unsupported`, `permission_denied`, `failed`, `command_accepted`, or `verified` distinctly.


## 0.3.0 — Device intelligence and thermal guard

The Android device probe now collects additional read-only signals: Battery Saver state, sustained-performance-mode support, and (on API 30+) a single request for a 10-second thermal-headroom forecast. Android may return current headroom during initial sensor warm-up. The estimate is best-effort and may be unavailable even when the API level is sufficient. It is a dimensionless thermal-envelope estimate, not a temperature.

`ThermalGuardMonitor` registers `PowerManager.OnThermalStatusChangedListener` only while `MainActivity` is started and unregisters it in `onStop`. This is event-driven; there is no polling loop or foreground service. When the user launches a game and the Activity stops, the listener is removed; this milestone therefore reports foreground thermal status, not a continuous in-game guard. A later opt-in in-game monitor would require a separately designed foreground service with a persistent user-visible notification. `ThermalGuardPolicy` maps platform thermal status to conservative app-side actions. Unknown status is treated as unavailable, never as a cooldown. The Rust assessment exports the same action identifiers, and the Kotlin fallback mirrors them. The native method is versioned as `analyzeDeviceV3`; its Java class and method name are kept during R8 because Rust resolves the entry point by JNI symbol name.

The guard does not write system settings, modify OEM thermal policy, overclock, kill background processes, or force-stop games. At severe or higher thermal status, it displays a recommendation that optional Brex Booster work should pause and tells the user to follow device thermal warnings; no automatic workload cancellation is implemented in this milestone.

## Android build integration

The Android module uses AGP 9.4 built-in Kotlin support. It intentionally does not apply `org.jetbrains.kotlin.android`, which can conflict with AGP 9 built-in Kotlin. The Compose compiler Gradle plugin is pinned separately and the module uses the typed `kotlin.compilerOptions` DSL for the JVM target.
