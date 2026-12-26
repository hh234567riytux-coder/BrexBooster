package com.brex.booster.thermal

import android.content.Context
import android.os.Build
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground-only, event-driven thermal status monitor.
 * It registers no timer and performs no periodic polling.
 */
class ThermalGuardMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
    private val mutableStatus = MutableStateFlow(readCurrentStatus())
    val status: StateFlow<Int> = mutableStatus.asStateFlow()

    @Volatile
    private var registration: Any? = null
    @Volatile
    private var enabled = true

    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        if (value) start() else {
            stop()
            mutableStatus.value = ThermalGuardPolicy.UNKNOWN
        }
    }

    @Synchronized
    fun start() {
        if (!enabled || registration != null || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return
        val manager = powerManager ?: return
        runCatching {
            mutableStatus.value = Api29ThermalBridge.currentStatus(manager)
            registration = Api29ThermalBridge.register(manager, appContext.mainExecutor) { newStatus ->
                mutableStatus.value = newStatus
            }
        }.onFailure {
            // Keep the last valid reading; -1 is explicitly represented as unavailable.
            if (mutableStatus.value !in 0..6) mutableStatus.value = ThermalGuardPolicy.UNKNOWN
            registration = null
        }
    }

    @Synchronized
    fun stop() {
        val currentRegistration = registration ?: return
        runCatching { powerManager?.let { Api29ThermalBridge.unregister(it, currentRegistration) } }
        registration = null
    }

    fun close() = stop()

    private fun readCurrentStatus(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return ThermalGuardPolicy.UNKNOWN
        val manager = powerManager ?: return ThermalGuardPolicy.UNKNOWN
        return runCatching { Api29ThermalBridge.currentStatus(manager) }
            .getOrDefault(ThermalGuardPolicy.UNKNOWN)
            .takeIf { it in 0..6 } ?: ThermalGuardPolicy.UNKNOWN
    }
}
