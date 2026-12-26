# Engineering plan

## Core mechanics in milestone 0.1

1. Kotlin reads a small, read-only device snapshot from public Android APIs.
2. The snapshot is transferred to the Rust engine through a fixed primitive JNI signature.
3. Rust computes a hardware tier, a thermal-priority policy, feature availability, and plain-language recommendations.
4. The result is serialized to JSON and parsed into Kotlin data classes.
5. Compose displays the result. No system setting, game process, or persistent service is modified.

## Bottlenecks and edge cases

- **Android API variance:** thermal APIs are unavailable below API 29; unknown readings must remain unknown rather than being treated as normal.
- **Vendor variance:** memory, refresh-rate, and hardware identifiers are descriptive signals, not complete CPU/GPU telemetry.
- **Low memory:** the app avoids background polling and expensive graphics effects. Refresh occurs only on screen entry or explicit user action.
- **Thermal escalation:** thermal status at severe or above takes priority over the selected device tier and produces a cooldown policy.
- **Invalid readings:** zero total RAM avoids division by zero; available RAM is clamped to total RAM; unsupported battery and display readings remain unavailable.
- **Native library absence:** a guarded Kotlin fallback keeps the dashboard functional. The UI explicitly identifies which engine produced the result.
- **JNI failure:** the bridge returns an error through the JNI exception policy; Kotlin catches native-call and JSON-parse failures and uses the fallback assessment.

## Data structures and algorithms

- `DeviceInput` is an immutable value struct. It is the entire input to the deterministic Rust decision function.
- The current feature and recommendation collections use `Vec` / `List` because they are short, ordered collections (three feature checks and a few recommendations). A hash map would add complexity without improving this small fixed traversal.
- Device-tier selection is a constant-time range match on total RAM.
- RAM percentage uses integer arithmetic and clamps impossible readings.
- The later game library should use a `HashMap<PackageName, GameProfile>` for O(1) profile lookup, with a separate ordered list for UI display.
- If future thermal samples are retained, use a small fixed-capacity ring buffer rather than an unbounded history.

## Thread-safety model

- Android device reads and engine assessment run on `Dispatchers.IO` in this milestone.
- Compose state is only updated after the coroutine returns to the main dispatcher.
- Rust receives copied primitive values and uses no shared mutable global state.
- The JNI method is synchronous and intentionally CPU-light; it must not perform disk, network, or long-running work.
- Future ADB/Shizuku operations must use a bounded worker or dedicated single-thread executor, validate commands against an allowlist, impose a timeout and output limit, and marshal UI state changes back to the main thread.
- Never call Android UI APIs from Rust or from background workers.

## Acceptance criteria for milestone 0.1

- App source and Gradle project are present.
- Rust engine exposes the declared JNI symbol.
- Java native declaration and Rust symbol use the same class, method, and primitive argument order.
- Device assessment handles zero RAM, over-reported available RAM, unknown thermal state, and severe thermal state.
- Missing native library does not prevent the Kotlin dashboard from opening.
- No Internet permission, advertising SDK, analytics SDK, root requirement, or always-on service is introduced.
