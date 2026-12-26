package com.brex.booster.thermal

/**
 * Pure policy mapping for Android PowerManager thermal status values.
 * This class never changes device settings; it only describes safe app-side behavior.
 */
object ThermalGuardPolicy {
    const val UNKNOWN = -1
    const val STATUS_NONE = 0
    const val STATUS_LIGHT = 1
    const val STATUS_MODERATE = 2
    const val STATUS_SEVERE = 3
    const val STATUS_CRITICAL = 4
    const val STATUS_EMERGENCY = 5
    const val STATUS_SHUTDOWN = 6

    enum class Action(val wireValue: String) {
        UNAVAILABLE("unavailable"),
        NORMAL_MONITORING("normal_monitoring"),
        WATCH_TREND("watch_trend"),
        AVOID_EXTRA_WORK("avoid_extra_work"),
        PAUSE_OPTIONAL_WORK("pause_optional_work"),
        COOL_DOWN("cool_down")
    }

    data class Decision(
        val status: Int,
        val label: String,
        val action: Action,
        val message: String,
        val shouldPauseOptionalWork: Boolean
    )

    fun evaluate(status: Int): Decision = when (status) {
        STATUS_NONE -> Decision(
            status, "Normal", Action.NORMAL_MONITORING,
            "No platform thermal throttling is currently reported.", false
        )
        STATUS_LIGHT -> Decision(
            status, "Light", Action.WATCH_TREND,
            "Light thermal throttling is reported. Keep monitoring lightweight.", false
        )
        STATUS_MODERATE -> Decision(
            status, "Moderate", Action.AVOID_EXTRA_WORK,
            "Moderate thermal throttling is reported. Avoid optional analysis and extra workload.", false
        )
        STATUS_SEVERE -> Decision(
            status, "Severe", Action.PAUSE_OPTIONAL_WORK,
            "Severe thermal throttling is reported. Pause optional Brex Booster work and let the device cool.", true
        )
        STATUS_CRITICAL, STATUS_EMERGENCY, STATUS_SHUTDOWN -> Decision(
            status,
            when (status) {
                STATUS_CRITICAL -> "Critical"
                STATUS_EMERGENCY -> "Emergency"
                else -> "Shutdown"
            },
            Action.COOL_DOWN,
            "The platform reports a critical thermal condition. Stop optional booster activity and follow the device's thermal warnings.",
            true
        )
        else -> Decision(
            status, "Unavailable", Action.UNAVAILABLE,
            "Thermal status is unavailable on this Android version or device.", false
        )
    }
}
