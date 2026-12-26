package com.brex.booster.thermal

import android.os.Build
import android.os.PowerManager
import androidx.annotation.RequiresApi
import java.util.concurrent.Executor

/** Isolates API 29 thermal listener references from the minSdk 26 monitor class. */
@RequiresApi(Build.VERSION_CODES.Q)
internal object Api29ThermalBridge {
    fun currentStatus(powerManager: PowerManager): Int = powerManager.currentThermalStatus

    fun register(
        powerManager: PowerManager,
        executor: Executor,
        callback: (Int) -> Unit
    ): Any {
        val listener = PowerManager.OnThermalStatusChangedListener(callback)
        powerManager.addThermalStatusListener(executor, listener)
        return listener
    }

    fun unregister(powerManager: PowerManager, registration: Any) {
        val listener = registration as? PowerManager.OnThermalStatusChangedListener ?: return
        powerManager.removeThermalStatusListener(listener)
    }
}
