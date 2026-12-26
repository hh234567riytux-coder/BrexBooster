package com.brex.booster.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceSnapshotTest {
    @Test
    fun ramUsageIsCalculatedFromAvailableMemory() {
        val snapshot = sample(totalRamMb = 4096, availableRamMb = 1024)
        assertEquals(75, snapshot.usedRamPercent)
    }

    @Test
    fun ramUsageClampsToValidPercentageRange() {
        assertEquals(0, sample(4096, 8192).usedRamPercent)
        assertEquals(100, sample(4096, 0).usedRamPercent)
        assertEquals(50, sample(Int.MAX_VALUE, Int.MAX_VALUE / 2).usedRamPercent)
    }

    @Test
    fun thermalHeadroomIsFormattedAsAThresholdRatioNotAsTemperature() {
        val snapshot = sample(4096, 2048).copy(thermalHeadroom = 0.75f)
        assertEquals("0.75× severe threshold", snapshot.thermalHeadroomLabel)
        assertTrue(snapshot.thermalHeadroomDescription.contains("below"))
        assertTrue(snapshot.thermalHeadroomDescription.contains("Early samples"))
    }

    @Test
    fun unavailableMemoryDoesNotProduceNegativeOrInfiniteLabels() {
        val snapshot = sample(totalRamMb = 0, availableRamMb = 0)
        assertEquals("Unavailable", snapshot.totalRamLabel)
        assertEquals("Unavailable", snapshot.availableRamLabel)
        assertEquals("Unavailable", snapshot.thermalHeadroomLabel)
        assertEquals(0, snapshot.usedRamPercent)
    }

    private fun sample(totalRamMb: Int, availableRamMb: Int) = DeviceSnapshot(
        deviceName = "Test",
        androidRelease = "15",
        apiLevel = 35,
        totalRamMb = totalRamMb,
        availableRamMb = availableRamMb,
        cpuCores = 8,
        supportedAbis = listOf("arm64-v8a"),
        hardware = "test",
        refreshRateHz = 60f,
        batteryPercent = 90,
        thermalStatus = 0
    )
}
