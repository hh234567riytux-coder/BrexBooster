package com.brex.booster.device

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.display.DisplayManager
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display
import androidx.compose.runtime.Immutable
import com.brex.booster.core.bridge.DeviceSnapshot
import com.brex.booster.core.bridge.MemorySnapshot
import com.brex.booster.core.bridge.ThermalReading
import com.brex.booster.permissions.PrivilegeDetector
import com.brex.booster.permissions.PrivilegeStatus

@Immutable
data class CollectedHardwareData(
    val deviceSnapshot: DeviceSnapshot,
    val thermalReading: ThermalReading,
    val memorySnapshot: MemorySnapshot,
    val privilegeStatus: PrivilegeStatus,
    val androidVersionLabel: String,
    val displayName: String,
)

/**
 * Reads genuine Android hardware, memory, display, battery, and thermal data.
 * Throttles expensive Binder/IPC probes (PSS memory map scan, thermal headroom,
 * and PackageManager Shizuku checks) to minimize overhead on low-end hardware.
 */
class DeviceCapabilityCollector(private val context: Context) {

    @Volatile
    private var lastPssSampleMs: Long = 0L
    @Volatile
    private var cachedAppPssMb: Float? = null

    @Volatile
    private var lastHeadroomSampleMs: Long = 0L
    @Volatile
    private var cachedHeadroom: Float? = null

    @Volatile
    private var cachedPrivilegeStatus: PrivilegeStatus? = null

    fun invalidatePrivilegeCache() {
        cachedPrivilegeStatus = null
    }

    fun collect(forceFullSample: Boolean = false): CollectedHardwareData {
        val nowMs = SystemClock.elapsedRealtime()
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memoryInfo)

        val totalRamMb = (memoryInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availableRamMb = (memoryInfo.availMem / (1024L * 1024L)).coerceIn(0L, totalRamMb)

        // Throttle Debug.getMemoryInfo (PSS) to at most once every 20s unless forced.
        val appPssMb = if (forceFullSample || lastPssSampleMs == 0L || (nowMs - lastPssSampleMs) >= PSS_INTERVAL_MS) {
            lastPssSampleMs = nowMs
            try {
                val debugMem = Debug.MemoryInfo()
                Debug.getMemoryInfo(debugMem)
                (debugMem.totalPss / 1024f).also { cachedAppPssMb = it }
            } catch (_: Exception) {
                cachedAppPssMb
            }
        } else {
            cachedAppPssMb
        }

        val batteryIntent = context.registerReceiver(
            null,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        val batteryPercent = batteryIntent?.let { intent ->
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else null
        }
        val batteryTempCelsius = batteryIntent?.let { intent ->
            val tenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            if (tenths != Int.MIN_VALUE) tenths / 10f else null
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                powerManager.currentThermalStatus
            } catch (_: Exception) {
                null
            }
        } else {
            null
        }

        // Respect Android thermal headroom rate limit (minimum 10s interval).
        val thermalHeadroom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (forceFullSample || lastHeadroomSampleMs == 0L || (nowMs - lastHeadroomSampleMs) >= HEADROOM_INTERVAL_MS) {
                lastHeadroomSampleMs = nowMs
                try {
                    val hr = powerManager.getThermalHeadroom(10)
                    (if (hr.isNaN() || hr < 0f) null else hr).also { cachedHeadroom = it }
                } catch (_: Exception) {
                    cachedHeadroom
                }
            } else {
                cachedHeadroom
            }
        } else {
            null
        }

        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val primaryDisplay = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
        val currentRefreshHz = primaryDisplay?.refreshRate ?: 60f
        val maxRefreshHz = primaryDisplay?.supportedModes
            ?.maxOfOrNull { it.refreshRate }
            ?: currentRefreshHz

        val hasGameModeApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.getSystemService(Context.GAME_SERVICE) != null
        val hasPerformanceHintApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.getSystemService(Context.PERFORMANCE_HINT_SERVICE) != null

        val socModel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
        } else {
            null
        }

        val privilegeStatus = if (forceFullSample || cachedPrivilegeStatus == null) {
            PrivilegeDetector.inspect(context).also { cachedPrivilegeStatus = it }
        } else {
            cachedPrivilegeStatus!!
        }

        val primaryAbi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown"

        val deviceSnapshot = DeviceSnapshot(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            apiLevel = Build.VERSION.SDK_INT,
            primaryAbi = primaryAbi,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            lowRamFlag = activityManager.isLowRamDevice,
            socModel = socModel,
            gpuRenderer = null,
            maxRefreshRateHz = maxRefreshHz,
            currentRefreshRateHz = currentRefreshHz,
            hasThermalApi = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
            hasGameModeApi = hasGameModeApi,
            hasPerformanceHintApi = hasPerformanceHintApi,
            shizukuAvailable = privilegeStatus.shizukuBinderAvailable,
            shizukuGranted = privilegeStatus.shizukuPermissionGranted,
            batteryPercent = batteryPercent,
            batteryTempCelsius = batteryTempCelsius,
        )

        val thermalReading = ThermalReading(
            androidThermalStatus = thermalStatus,
            thermalHeadroom = thermalHeadroom,
            batteryTempCelsius = batteryTempCelsius,
        )

        val memorySnapshot = MemorySnapshot(
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            systemLowMemory = memoryInfo.lowMemory,
            appPssMb = appPssMb,
        )

        return CollectedHardwareData(
            deviceSnapshot = deviceSnapshot,
            thermalReading = thermalReading,
            memorySnapshot = memorySnapshot,
            privilegeStatus = privilegeStatus,
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            displayName = "${Build.MANUFACTURER} ${Build.MODEL}",
        )
    }

    companion object {
        private const val PSS_INTERVAL_MS = 20_000L
        private const val HEADROOM_INTERVAL_MS = 10_000L
    }
}
