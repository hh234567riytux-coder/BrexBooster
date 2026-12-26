package com.brex.booster.core.engine

import com.brex.booster.core.model.DeviceSnapshot
import com.brex.booster.thermal.ThermalGuardPolicy
import org.json.JSONArray
import org.json.JSONObject

/** Calls the Rust policy engine when packaged; otherwise uses a conservative Kotlin fallback. */
object EngineBridge {
    private val nativeLibraryLoaded: Boolean by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        runCatching {
            System.loadLibrary("brex_core")
            true
        }.getOrDefault(false)
    }

    fun assess(snapshot: DeviceSnapshot): DeviceAssessment {
        if (nativeLibraryLoaded) {
            val nativeResult = runCatching {
                BrexNative.analyzeDeviceV3(
                    snapshot.totalRamMb,
                    snapshot.availableRamMb,
                    snapshot.apiLevel,
                    snapshot.cpuCores,
                    snapshot.thermalStatus,
                    snapshot.refreshRateHz,
                    snapshot.thermalHeadroom,
                    snapshot.powerSaveMode,
                    snapshot.sustainedPerformanceSupported
                )
            }.getOrNull()
            if (!nativeResult.isNullOrBlank()) {
                runCatching { parseNativeResult(nativeResult) }.getOrNull()?.let { return it }
            }
        }
        return assessInKotlin(snapshot)
    }

    private fun parseNativeResult(json: String): DeviceAssessment {
        val root = JSONObject(json)
        val featuresJson = root.optJSONArray("features") ?: JSONArray()
        val recommendationsJson = root.optJSONArray("recommendations") ?: JSONArray()
        val features = buildList {
            for (index in 0 until featuresJson.length()) {
                val item = featuresJson.optJSONObject(index) ?: continue
                add(
                    FeatureCapability(
                        id = item.optString("id", "unknown"),
                        status = item.optString("status", "unknown"),
                        detail = item.optString("detail", "No detail supplied.")
                    )
                )
            }
        }
        val recommendations = buildList {
            for (index in 0 until recommendationsJson.length()) {
                recommendationsJson.optString(index).takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        return DeviceAssessment(
            deviceTier = root.optString("deviceTier", "unknown"),
            policy = root.optString("policy", "conservative"),
            thermalState = root.optString("thermalState", "unknown"),
            thermalAction = root.optString("thermalAction", "unavailable"),
            headline = root.optString("headline", "Device analysis ready"),
            summary = root.optString("summary", "Assessment returned by the Rust engine."),
            ramUsedPercent = root.optInt("ramUsedPercent", 0).coerceIn(0, 100),
            features = features,
            recommendations = recommendations,
            engineSource = "Rust native engine"
        )
    }

    private fun assessInKotlin(snapshot: DeviceSnapshot): DeviceAssessment {
        val tier = when {
            snapshot.totalRamMb <= 0 -> "unknown"
            snapshot.totalRamMb <= 3072 -> "ultra_low_end"
            snapshot.totalRamMb <= 4608 -> "low_end"
            snapshot.totalRamMb <= 8192 -> "mid_range"
            else -> "high_end"
        }
        val thermal = thermalLabel(snapshot.thermalStatus)
        val thermalDecision = ThermalGuardPolicy.evaluate(snapshot.thermalStatus)
        val severeThermal = thermalDecision.shouldPauseOptionalWork
        val recommendations = buildList {
            if (tier == "ultra_low_end" || tier == "low_end") {
                add("Prefer lightweight game settings and close only apps you intentionally opened.")
            } else {
                add("Keep background monitoring lightweight; more monitoring does not create more FPS.")
            }
            if (thermalDecision.shouldPauseOptionalWork) add(thermalDecision.message)
            if (snapshot.powerSaveMode) add("Android Battery Saver is active. The system may prioritize power efficiency over sustained performance.")
            if (snapshot.sustainedPerformanceSupported) add("This device reports sustained-performance-mode support; Brex Booster has not activated or changed that mode.")
            if (snapshot.apiLevel < 29) add("This Android version does not expose the modern public thermal-status API.")
            add("This milestone measures device capabilities only; it has not applied performance tweaks.")
        }
        val features = listOf(
            FeatureCapability(
                id = "thermal_status",
                status = if (snapshot.apiLevel >= 29) "supported" else "unavailable",
                detail = if (snapshot.apiLevel >= 29) "Read-only Android thermal status is available." else "Requires Android 10 / API 29 or newer."
            ),
            FeatureCapability(
                id = "performance_hints",
                status = if (snapshot.apiLevel >= 31) "conditional" else "unavailable",
                detail = if (snapshot.apiLevel >= 31) "Framework API exists; actual benefit depends on device and workload. Not activated in this milestone." else "Requires Android 12 / API 31 or newer."
            ),
            FeatureCapability(
                id = "game_mode",
                status = if (snapshot.apiLevel >= 31) "conditional" else "unavailable",
                detail = "Game Mode availability and behavior are device-, game-, and OEM-dependent. Not activated yet."
            ),
            FeatureCapability(
                id = "thermal_headroom",
                status = if (snapshot.apiLevel >= 30 && snapshot.thermalHeadroom.isFinite() && snapshot.thermalHeadroom >= 0f) "supported" else if (snapshot.apiLevel >= 30) "conditional" else "unavailable",
                detail = if (snapshot.apiLevel >= 30) "10-second thermal-envelope forecast is available when the device exposes a valid reading." else "Requires Android 11 / API 30 or newer."
            ),
            FeatureCapability(
                id = "sustained_performance_mode",
                status = if (snapshot.sustainedPerformanceSupported) "supported" else "not_reported",
                detail = "A positive result means Android reports support. A negative result is not treated as proof that another performance mode is available; Brex Booster does not enable it."
            ),
            FeatureCapability(
                id = "battery_saver",
                status = if (snapshot.powerSaveMode) "active" else "inactive",
                detail = "Reports Android's current Battery Saver state; Brex Booster does not change it."
            )
        )
        return DeviceAssessment(
            deviceTier = tier,
            policy = if (severeThermal) "cooldown" else if (tier == "ultra_low_end" || tier == "low_end") "lightweight" else "balanced",
            thermalState = thermal,
            thermalAction = thermalDecision.action.wireValue,
            headline = if (severeThermal) "Thermal caution detected" else "Device analysis ready",
            summary = "Capability assessment only. No system settings or game processes were changed.",
            ramUsedPercent = snapshot.usedRamPercent,
            features = features,
            recommendations = recommendations,
            engineSource = "Kotlin fallback (Rust library not packaged)"
        )
    }

    private fun thermalLabel(status: Int): String = when (status) {
        0 -> "normal"
        1 -> "light"
        2 -> "moderate"
        3 -> "severe"
        4 -> "critical"
        5 -> "emergency"
        6 -> "shutdown"
        else -> "unknown"
    }
}
