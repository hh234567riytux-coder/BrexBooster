package com.brex.booster.core.device

import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.view.WindowManager
import com.brex.booster.core.model.DeviceSnapshot

/** Read-only Android device probe. It performs no persistent monitoring or system changes. */
object AndroidDeviceProbe {
    fun read(context: Context): DeviceSnapshot {
        val appContext = context.applicationContext
        val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo().also(activityManager::getMemoryInfo)
        val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager

        val batteryPercent = runCatching {
            val batteryManager = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        }.getOrDefault(-1).takeIf { it in 0..100 } ?: -1

        val thermalStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching { powerManager?.currentThermalStatus ?: -1 }.getOrDefault(-1)
        } else {
            -1
        }

        // Android documents this estimate as sensor-dependent; it can be NaN on unsupported devices.
        // Read once during a user-visible refresh, never in a tight loop.
        val thermalHeadroom = readThermalHeadroom(powerManager)

        val powerSaveMode = runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)
        val sustainedPerformanceSupported = runCatching {
            powerManager?.isSustainedPerformanceModeSupported == true
        }.getOrDefault(false)

        @Suppress("DEPRECATION")
        val refreshRate = runCatching {
            val windowManager = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            windowManager.defaultDisplay.refreshRate
        }.getOrDefault(0f).takeIf { it.isFinite() && it > 0f } ?: 0f

        val totalRamMb = (memoryInfo.totalMem / MB).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val availableRamMb = (memoryInfo.availMem / MB).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val deviceName = if (manufacturer.isNotBlank() && !model.startsWith(manufacturer, ignoreCase = true)) {
            "$manufacturer $model"
        } else {
            model.ifBlank { manufacturer }
        }

        return DeviceSnapshot(
            deviceName = deviceName,
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            apiLevel = Build.VERSION.SDK_INT,
            totalRamMb = totalRamMb,
            availableRamMb = availableRamMb,
            cpuCores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1),
            supportedAbis = Build.SUPPORTED_ABIS.toList(),
            hardware = Build.HARDWARE.orEmpty(),
            refreshRateHz = refreshRate,
            batteryPercent = batteryPercent,
            thermalStatus = thermalStatus,
            thermalHeadroom = thermalHeadroom,
            powerSaveMode = powerSaveMode,
            sustainedPerformanceSupported = sustainedPerformanceSupported
        )
    }

    @Volatile
    private var lastHeadroomSampleAtMs: Long = Long.MIN_VALUE
    private var lastHeadroomSample: Float = Float.NaN

    @Synchronized
    private fun readThermalHeadroom(powerManager: PowerManager?): Float {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || powerManager == null) return Float.NaN
        val now = SystemClock.elapsedRealtime()
        if (lastHeadroomSampleAtMs != Long.MIN_VALUE && now - lastHeadroomSampleAtMs < MIN_HEADROOM_SAMPLE_INTERVAL_MS) {
            return lastHeadroomSample
        }
        val sample = runCatching { powerManager.getThermalHeadroom(THERMAL_FORECAST_SECONDS) }
            .getOrDefault(Float.NaN)
            .takeIf { it.isFinite() && it >= 0f } ?: Float.NaN
        lastHeadroomSample = sample
        lastHeadroomSampleAtMs = now
        return sample
    }

    private const val MB = 1024L * 1024L
    private const val THERMAL_FORECAST_SECONDS = 10
    private const val MIN_HEADROOM_SAMPLE_INTERVAL_MS = 1_000L
}
