package com.brex.booster.core

import com.brex.booster.core.engine.EngineBridge
import com.brex.booster.core.model.DeviceSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EngineBridgeTest {
    @Test
    fun lowMemoryDeviceUsesLightweightPolicy() {
        val assessment = EngineBridge.assess(snapshot(totalRamMb = 4096, thermalStatus = 0))
        assertEquals("low_end", assessment.deviceTier)
        assertEquals("lightweight", assessment.policy)
    }

    @Test
    fun severeThermalStateTakesPriority() {
        val assessment = EngineBridge.assess(snapshot(totalRamMb = 8192, thermalStatus = 3))
        assertEquals("cooldown", assessment.policy)
        assertEquals("pause_optional_work", assessment.thermalAction)
        assertTrue(assessment.recommendations.any { it.contains("cool", ignoreCase = true) })
    }

    @Test
    fun unknownThermalStatusDoesNotRecommendCooldown() {
        val assessment = EngineBridge.assess(snapshot(totalRamMb = 4096, thermalStatus = -1))
        assertEquals("unavailable", assessment.thermalAction)
        assertEquals("lightweight", assessment.policy)
    }

    @Test
    fun thermalHeadroomCapabilityRequiresAValidForecast() {
        val supported = EngineBridge.assess(snapshot(4096, 0).copy(thermalHeadroom = 0.6f))
        assertEquals("supported", supported.features.first { it.id == "thermal_headroom" }.status)

        val unavailable = EngineBridge.assess(snapshot(4096, 0))
        assertEquals("conditional", unavailable.features.first { it.id == "thermal_headroom" }.status)
    }

    @Test
    fun batterySaverAndSustainedModeAreReportedButNeverChanged() {
        val assessment = EngineBridge.assess(
            snapshot(totalRamMb = 8192, thermalStatus = 0).copy(
                powerSaveMode = true,
                sustainedPerformanceSupported = true
            )
        )
        assertTrue(assessment.recommendations.any { it.contains("Battery Saver") })
        assertTrue(assessment.recommendations.any { it.contains("has not activated") })
    }

    private fun snapshot(totalRamMb: Int, thermalStatus: Int) = DeviceSnapshot(
        deviceName = "Test device",
        androidRelease = "15",
        apiLevel = 35,
        totalRamMb = totalRamMb,
        availableRamMb = totalRamMb / 2,
        cpuCores = 8,
        supportedAbis = listOf("arm64-v8a"),
        hardware = "test",
        refreshRateHz = 60f,
        batteryPercent = 80,
        thermalStatus = thermalStatus
    )
}
