package com.brex.booster.core.bridge

import org.json.JSONObject

/**
 * Versioned JNI bridge to the Rust `brex_core` shared library (`libbrex_core.so`).
 *
 * Uses explicit load verification: if the native library has not been compiled for the
 * device ABI, methods return [BridgeResult.Failure] with `NATIVE_UNAVAILABLE` rather than
 * crashing the app or fabricating optimization results.
 */
object NativeBridge {
    const val EXPECTED_BRIDGE_VERSION: Int = 1

    val loadError: String?
    val isLoaded: Boolean

    init {
        var error: String? = null
        val loaded = try {
            System.loadLibrary("brex_core")
            true
        } catch (t: UnsatisfiedLinkError) {
            error = t.message ?: "libbrex_core.so not bundled for this ABI"
            false
        }
        isLoaded = loaded
        loadError = error
    }

    private external fun nativeBridgeVersion(): Int
    private external fun nativeEvaluateSnapshot(requestJson: String): String
    private external fun nativeAnalyzeDevice(snapshotJson: String): String
    private external fun nativeEvaluateThermal(readingJson: String): String
    private external fun nativeEvaluateMemory(snapshotJson: String): String
    private external fun nativePlanOptimizations(requestJson: String): String

    fun getBridgeVersion(): Int? = if (!isLoaded) null else nativeBridgeVersion()

    fun isVersionCompatible(): Boolean {
        val actual = getBridgeVersion() ?: return false
        return actual == EXPECTED_BRIDGE_VERSION
    }

    /**
     * Single batched JNI crossing returning device analysis, adaptive policy,
     * thermal assessment, and memory pressure together.
     */
    fun evaluateSnapshot(
        device: DeviceSnapshot,
        thermal: ThermalReading,
        memory: MemorySnapshot,
    ): BridgeResult<SnapshotEvaluationResult> {
        if (!isLoaded) {
            return BridgeResult.Failure(
                BridgeError("NATIVE_UNAVAILABLE", loadError ?: "Native engine not loaded")
            )
        }
        val requestJson = JSONObject().apply {
            put("device", device.toJsonObject())
            put("thermal", thermal.toJsonObject())
            put("memory", memory.toJsonObject())
        }.toString()
        val raw = nativeEvaluateSnapshot(requestJson)
        return BridgeJsonParser.parseEnvelope(raw, BridgeJsonParser::parseSnapshotEvaluation)
    }

    fun analyzeDevice(snapshot: DeviceSnapshot): BridgeResult<DeviceAnalysisResult> {
        if (!isLoaded) {
            return BridgeResult.Failure(
                BridgeError("NATIVE_UNAVAILABLE", loadError ?: "Native engine not loaded")
            )
        }
        val raw = nativeAnalyzeDevice(snapshot.toJsonString())
        return BridgeJsonParser.parseEnvelope(raw, BridgeJsonParser::parseDeviceAnalysis)
    }

    fun evaluateThermal(reading: ThermalReading): BridgeResult<ThermalAssessmentResult> {
        if (!isLoaded) {
            return BridgeResult.Failure(
                BridgeError("NATIVE_UNAVAILABLE", loadError ?: "Native engine not loaded")
            )
        }
        val raw = nativeEvaluateThermal(reading.toJsonString())
        return BridgeJsonParser.parseEnvelope(raw, BridgeJsonParser::parseThermal)
    }

    fun evaluateMemory(snapshot: MemorySnapshot): BridgeResult<MemoryAssessmentResult> {
        if (!isLoaded) {
            return BridgeResult.Failure(
                BridgeError("NATIVE_UNAVAILABLE", loadError ?: "Native engine not loaded")
            )
        }
        val raw = nativeEvaluateMemory(snapshot.toJsonString())
        return BridgeJsonParser.parseEnvelope(raw, BridgeJsonParser::parseMemory)
    }
}
