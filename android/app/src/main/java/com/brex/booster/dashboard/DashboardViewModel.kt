package com.brex.booster.dashboard

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.brex.booster.core.bridge.BridgeResult
import com.brex.booster.core.bridge.DeviceAnalysisResult
import com.brex.booster.core.bridge.MemoryAssessmentResult
import com.brex.booster.core.bridge.NativeBridge
import com.brex.booster.core.bridge.ThermalAssessmentResult
import com.brex.booster.device.CollectedHardwareData
import com.brex.booster.device.DeviceCapabilityCollector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

@Immutable
data class DashboardUiState(
    val isLoading: Boolean = true,
    val hardware: CollectedHardwareData? = null,
    val nativeLoaded: Boolean = false,
    val nativeVersion: Int? = null,
    val nativeLoadError: String? = null,
    val deviceAnalysis: DeviceAnalysisResult? = null,
    val thermalAssessment: ThermalAssessmentResult? = null,
    val memoryAssessment: MemoryAssessmentResult? = null,
    val appPssFormatted: String? = null,
    val batteryTempFormatted: String? = null,
    val bridgeMessage: String? = null,
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val collector = DeviceCapabilityCollector(application.applicationContext)

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        refresh(forceFullSample = true)
    }

    fun refresh(forceFullSample: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            // Run Binder IPC reads on Dispatchers.IO.
            val hw = withContext(Dispatchers.IO) {
                collector.collect(forceFullSample = forceFullSample)
            }

            val appPssFormatted = hw.memorySnapshot.appPssMb?.let {
                String.format(Locale.US, "%.1f MB", it)
            }
            val batteryTempFormatted = hw.deviceSnapshot.batteryTempCelsius?.let {
                String.format(Locale.US, "%.1f °C", it)
            }

            val loaded = NativeBridge.isLoaded
            val version = NativeBridge.getBridgeVersion()

            if (!loaded) {
                _uiState.value = DashboardUiState(
                    isLoading = false,
                    hardware = hw,
                    nativeLoaded = false,
                    nativeVersion = null,
                    nativeLoadError = NativeBridge.loadError,
                    appPssFormatted = appPssFormatted,
                    batteryTempFormatted = batteryTempFormatted,
                    bridgeMessage = "Rust native engine (libbrex_core.so) is not bundled yet for ${hw.deviceSnapshot.primaryAbi}. Build it with cargo-ndk to enable engine analysis.",
                )
                return@launch
            }

            // Single batched JNI crossing on Dispatchers.Default.
            val evalRes = withContext(Dispatchers.Default) {
                NativeBridge.evaluateSnapshot(
                    device = hw.deviceSnapshot,
                    thermal = hw.thermalReading,
                    memory = hw.memorySnapshot,
                )
            }

            when (evalRes) {
                is BridgeResult.Success -> {
                    _uiState.value = DashboardUiState(
                        isLoading = false,
                        hardware = hw,
                        nativeLoaded = true,
                        nativeVersion = version,
                        nativeLoadError = null,
                        deviceAnalysis = evalRes.data.deviceAnalysis,
                        thermalAssessment = evalRes.data.thermalAssessment,
                        memoryAssessment = evalRes.data.memoryAssessment,
                        appPssFormatted = appPssFormatted,
                        batteryTempFormatted = batteryTempFormatted,
                        bridgeMessage = null,
                    )
                }

                is BridgeResult.Failure -> {
                    _uiState.value = DashboardUiState(
                        isLoading = false,
                        hardware = hw,
                        nativeLoaded = true,
                        nativeVersion = version,
                        nativeLoadError = null,
                        appPssFormatted = appPssFormatted,
                        batteryTempFormatted = batteryTempFormatted,
                        bridgeMessage = "Bridge error: ${evalRes.error.code} (${evalRes.error.message})",
                    )
                }
            }
        }
    }
}
