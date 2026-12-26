# Native Bridge Contract v1

**Library name:** `libbrex_core.so`  
**Android class:** `com.brex.booster.core.bridge.NativeBridge`  
**Bridge version constant:** `NATIVE_BRIDGE_VERSION = 1`

## Why Direct JNI + Versioned JSON Envelope (vs. UniFFI)

1. **Low-end binary overhead:** Minimal dependencies (`serde`, `serde_json`, `jni`) keep the `.so` compact on 2–4 GB RAM devices (e.g., Samsung Galaxy Tab A8).
2. **Panic safety:** Every Rust entrypoint wraps execution in `std::panic::catch_unwind` and returns a structured envelope rather than aborting the Android process.
3. **Explicit versioning:** `nativeBridgeVersion()` allows Kotlin to verify ABI compatibility before issuing analysis requests.
4. **Upgrade path:** If the bridge grows beyond ~10 coarse-grained calls, migrating to UniFFI remains straightforward because core modules (`device`, `adaptive`, `thermal`, `memory`, `optimization`, `benchmark`) are already decoupled from `jni_bridge.rs`.

## Response Envelope

Every JSON-returning native method returns:

```json
{
  "bridge_version": 1,
  "ok": true,
  "data": { ... }
}
```

Or on failure:

```json
{
  "bridge_version": 1,
  "ok": false,
  "error": {
    "code": "INVALID_INPUT",
    "message": "..."
  }
}
```

## Entrypoints

| Method | Signature | Description |
|---|---|---|
| `nativeBridgeVersion` | `() -> Int` | Returns `1`. |
| `nativeAnalyzeDevice` | `(String) -> String` | Validates `DeviceSnapshot`, returns `{ analysis, adaptive_policy }`. |
| `nativeEvaluateThermal` | `(String) -> String` | Evaluates `ThermalReading` into `ThermalAssessment`. |
| `nativeEvaluateMemory` | `(String) -> String` | Evaluates `MemorySnapshot` into `MemoryAssessment`. |
| `nativePlanOptimizations` | `(String) -> String` | Validates `{ device, thermal }`, returns `OptimizationPlan`. |
