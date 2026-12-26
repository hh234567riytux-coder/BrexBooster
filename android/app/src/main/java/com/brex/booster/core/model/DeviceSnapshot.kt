package com.brex.booster.core.model

import java.util.Locale

/** Read-only hardware and system observations captured at a point in time. */
data class DeviceSnapshot(
    val deviceName: String,
    val androidRelease: String,
    val apiLevel: Int,
    val totalRamMb: Int,
    val availableRamMb: Int,
    val cpuCores: Int,
    val supportedAbis: List<String>,
    val hardware: String,
    val refreshRateHz: Float,
    val batteryPercent: Int,
    val thermalStatus: Int,
    /** Requested 10-second forecast; early Android samples may be current headroom. NaN means unavailable. */
    val thermalHeadroom: Float = Float.NaN,
    val powerSaveMode: Boolean = false,
    val sustainedPerformanceSupported: Boolean = false
) {
    val usedRamPercent: Int
        get() {
            if (totalRamMb <= 0) return 0
            val total = totalRamMb.toLong()
            val used = (total - availableRamMb.toLong()).coerceAtLeast(0L)
            return ((used * 100L / total).coerceIn(0L, 100L)).toInt()
        }

    val totalRamLabel: String
        get() = formatRam(totalRamMb)

    val availableRamLabel: String
        get() = formatRam(availableRamMb)

    val thermalHeadroomLabel: String
        get() = if (thermalHeadroom.isFinite() && thermalHeadroom >= 0f) {
            String.format(Locale.US, "%.2f× severe threshold", thermalHeadroom)
        } else {
            "Unavailable"
        }

    val thermalHeadroomDescription: String
        get() = when {
            !thermalHeadroom.isFinite() || thermalHeadroom < 0f -> "This device does not expose a usable thermal-headroom estimate."
            thermalHeadroom >= 1f -> "The estimate is at or above Android's severe-throttling threshold."
            else -> "The estimate is below Android's severe-throttling threshold. Early samples may be current headroom while Android builds its forecast; this is not a temperature reading."
        }

    private fun formatRam(valueMb: Int): String =
        if (valueMb <= 0) "Unavailable" else String.format(Locale.US, "%.1f GB", valueMb / 1024f)
}
