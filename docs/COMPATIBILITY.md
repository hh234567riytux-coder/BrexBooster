# Compatibility matrix

| Capability | Minimum API / condition | Current state |
|---|---:|---|
| Read total / available RAM | API 26+ | Implemented |
| Read battery percentage | BatteryManager support | Implemented, unavailable reported as `—` |
| Read display refresh | WindowManager display report | Implemented, unavailable reported as `—` |
| Read thermal status | API 29+ | Implemented, read-only |
| Performance Hint Manager | API 31+ | Detected as conditional, not activated |
| Android Game Mode | API 31+ plus OEM/game behavior | Conditional only, not activated |
| Shizuku | User setup and API support | Planned |
| ADB | User-enabled debugging / authorized host flow | Planned |

The minSdk is 26 (Android 8.0). Hardware fields vary by vendor. `Build.HARDWARE`, ABI, logical processor count, and display refresh are best-effort descriptors, not complete CPU/GPU telemetry. GPU model and true in-game FPS are not currently collected.


## Device intelligence and thermal monitoring

- Android 8–9 (API 26–28): thermal status listener is unavailable; the UI reports thermal information as unavailable. Battery Saver and sustained-performance capability are detected where the platform API allows.
- Android 10+ (API 29+): read-only thermal status and foreground event callbacks are available. OEMs may vary in the status they report.
- Android 11+ (API 30+): a request for a 10-second thermal-headroom forecast is attempted once when the user refreshes device analysis. It can return `NaN` on unsupported devices; during initial sensor warm-up Android may return current headroom instead of a forecast.
- Android 12+ (API 31+): Performance Hint and Game Mode API availability is still conditional on workload, device, game, and OEM implementation.

Thermal headroom values are shown as a ratio to Android's severe-throttling threshold (`1.0`); they are not Celsius or Fahrenheit readings. No CPU/GPU sensor temperature is inferred.
