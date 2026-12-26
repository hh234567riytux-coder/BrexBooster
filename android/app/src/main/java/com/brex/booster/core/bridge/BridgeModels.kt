package com.brex.booster.core.bridge

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class DeviceSnapshot(
    val manufacturer: String,
    val model: String,
    val apiLevel: Int,
    val primaryAbi: String,
    val cpuCores: Int,
    val totalRamMb: Long,
    val availableRamMb: Long,
    val lowRamFlag: Boolean,
    val socModel: String?,
    val gpuRenderer: String?,
    val maxRefreshRateHz: Float,
    val currentRefreshRateHz: Float,
    val hasThermalApi: Boolean,
    val hasGameModeApi: Boolean,
    val hasPerformanceHintApi: Boolean,
    val shizukuAvailable: Boolean,
    val shizukuGranted: Boolean,
    val batteryPercent: Int?,
    val batteryTempCelsius: Float?,
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("manufacturer", manufacturer)
        put("model", model)
        put("api_level", apiLevel)
        put("primary_abi", primaryAbi)
        put("cpu_cores", cpuCores)
        put("total_ram_mb", totalRamMb)
        put("available_ram_mb", availableRamMb)
        put("low_ram_flag", lowRamFlag)
        put("soc_model", socModel ?: JSONObject.NULL)
        put("gpu_renderer", gpuRenderer ?: JSONObject.NULL)
        put("max_refresh_rate_hz", maxRefreshRateHz.toDouble())
        put("current_refresh_rate_hz", currentRefreshRateHz.toDouble())
        put("has_thermal_api", hasThermalApi)
        put("has_game_mode_api", hasGameModeApi)
        put("has_performance_hint_api", hasPerformanceHintApi)
        put("shizuku_available", shizukuAvailable)
        put("shizuku_granted", shizukuGranted)
        put("battery_percent", batteryPercent ?: JSONObject.NULL)
        put("battery_temp_celsius", batteryTempCelsius?.toDouble() ?: JSONObject.NULL)
    }

    fun toJsonString(): String = toJsonObject().toString()
}

@Immutable
data class ThermalReading(
    val androidThermalStatus: Int?,
    val thermalHeadroom: Float?,
    val batteryTempCelsius: Float?,
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("android_thermal_status", androidThermalStatus ?: JSONObject.NULL)
        put("thermal_headroom", thermalHeadroom?.toDouble() ?: JSONObject.NULL)
        put("battery_temp_celsius", batteryTempCelsius?.toDouble() ?: JSONObject.NULL)
    }

    fun toJsonString(): String = toJsonObject().toString()
}

@Immutable
data class MemorySnapshot(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val systemLowMemory: Boolean,
    val appPssMb: Float?,
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("total_ram_mb", totalRamMb)
        put("available_ram_mb", availableRamMb)
        put("system_low_memory", systemLowMemory)
        put("app_pss_mb", appPssMb?.toDouble() ?: JSONObject.NULL)
    }

    fun toJsonString(): String = toJsonObject().toString()
}

@Immutable
data class BridgeError(
    val code: String,
    val message: String,
)

@Immutable
data class CapabilityReport(
    val thermalStatusSupported: Boolean,
    val thermalHeadroomSupported: Boolean,
    val gameModeSupported: Boolean,
    val performanceHintSupported: Boolean,
    val highRefreshRateSupported: Boolean,
    val privilegedShellAvailable: Boolean,
    val sixtyFourBit: Boolean,
    val notes: List<String>,
)

@Immutable
data class DeviceAnalysisResult(
    val tier: String,
    val socVendor: String,
    val ramUtilizationPercent: Float,
    val capabilities: CapabilityReport,
    val recommendedPollingIntervalMs: Long,
    val allowBackgroundMonitor: Boolean,
    val adaptiveMode: String,
    val adaptiveSummary: String,
)

@Immutable
data class ThermalAssessmentResult(
    val state: String,
    val allowOptionalMonitoring: Boolean,
    val allowOptionalOptimizations: Boolean,
    val sourceNote: String,
    val recommendation: String,
)

@Immutable
data class MemoryAssessmentResult(
    val usedRamMb: Long,
    val usedPercent: Float,
    val pressure: String,
    val withinAppBudget: Boolean?,
    val explanation: String,
)

@Immutable
data class SnapshotEvaluationResult(
    val deviceAnalysis: DeviceAnalysisResult,
    val thermalAssessment: ThermalAssessmentResult,
    val memoryAssessment: MemoryAssessmentResult,
)

sealed class BridgeResult<out T> {
    data class Success<T>(val bridgeVersion: Int, val data: T) : BridgeResult<T>()
    data class Failure(val error: BridgeError) : BridgeResult<Nothing>()
}

internal object BridgeJsonParser {
    fun <T> parseEnvelope(rawJson: String, decode: (JSONObject) -> T): BridgeResult<T> {
        return try {
            val root = JSONObject(rawJson)
            val version = root.optInt("bridge_version", -1)
            val ok = root.optBoolean("ok", false)
            if (ok) {
                val dataObj = root.getJSONObject("data")
                BridgeResult.Success(version, decode(dataObj))
            } else {
                val errObj = root.optJSONObject("error")
                BridgeResult.Failure(
                    BridgeError(
                        code = errObj?.optString("code", "UNKNOWN") ?: "UNKNOWN",
                        message = errObj?.optString("message", "Unknown native bridge error")
                            ?: "Unknown native bridge error",
                    )
                )
            }
        } catch (e: Exception) {
            BridgeResult.Failure(BridgeError("PARSE_ERROR", e.message ?: "Malformed JSON response"))
        }
    }

    fun parseSnapshotEvaluation(data: JSONObject): SnapshotEvaluationResult = SnapshotEvaluationResult(
        deviceAnalysis = parseDeviceAnalysis(data),
        thermalAssessment = parseThermal(data.getJSONObject("thermal")),
        memoryAssessment = parseMemory(data.getJSONObject("memory")),
    )

    fun parseDeviceAnalysis(data: JSONObject): DeviceAnalysisResult {
        val analysis = data.getJSONObject("analysis")
        val policy = data.getJSONObject("adaptive_policy")
        val caps = analysis.getJSONObject("capabilities")
        val notesArr: JSONArray = caps.optJSONArray("notes") ?: JSONArray()
        val notes = List(notesArr.length()) { idx -> notesArr.optString(idx) }

        return DeviceAnalysisResult(
            tier = analysis.getString("tier"),
            socVendor = analysis.getString("soc_vendor"),
            ramUtilizationPercent = analysis.getDouble("ram_utilization_percent").toFloat(),
            capabilities = CapabilityReport(
                thermalStatusSupported = caps.getBoolean("thermal_status_supported"),
                thermalHeadroomSupported = caps.getBoolean("thermal_headroom_supported"),
                gameModeSupported = caps.getBoolean("game_mode_supported"),
                performanceHintSupported = caps.getBoolean("performance_hint_supported"),
                highRefreshRateSupported = caps.getBoolean("high_refresh_rate_supported"),
                privilegedShellAvailable = caps.getBoolean("privileged_shell_available"),
                sixtyFourBit = caps.getBoolean("sixty_four_bit"),
                notes = notes,
            ),
            recommendedPollingIntervalMs = analysis.getLong("recommended_polling_interval_ms"),
            allowBackgroundMonitor = analysis.getBoolean("allow_background_monitor"),
            adaptiveMode = policy.getString("mode"),
            adaptiveSummary = policy.getString("summary"),
        )
    }

    fun parseThermal(data: JSONObject): ThermalAssessmentResult = ThermalAssessmentResult(
        state = data.getString("state"),
        allowOptionalMonitoring = data.getBoolean("allow_optional_monitoring"),
        allowOptionalOptimizations = data.getBoolean("allow_optional_optimizations"),
        sourceNote = data.getString("source_note"),
        recommendation = data.getString("recommendation"),
    )

    fun parseMemory(data: JSONObject): MemoryAssessmentResult = MemoryAssessmentResult(
        usedRamMb = data.getLong("used_ram_mb"),
        usedPercent = data.getDouble("used_percent").toFloat(),
        pressure = data.getString("pressure"),
        withinAppBudget = if (data.isNull("within_app_budget")) null else data.getBoolean("within_app_budget"),
        explanation = data.getString("explanation"),
    )
}
