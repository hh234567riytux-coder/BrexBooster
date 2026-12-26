package com.brex.booster.settings

import android.content.Context

class FeaturePreferences(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("brex_feature_settings", Context.MODE_PRIVATE)

    var networkMonitorEnabled: Boolean
        get() = preferences.getBoolean(KEY_NETWORK_MONITOR, false)
        set(value) { preferences.edit().putBoolean(KEY_NETWORK_MONITOR, value).apply() }

    var thermalGuardEnabled: Boolean
        get() = preferences.getBoolean(KEY_THERMAL_GUARD, true)
        set(value) { preferences.edit().putBoolean(KEY_THERMAL_GUARD, value).apply() }

    private companion object {
        const val KEY_NETWORK_MONITOR = "network_monitor_enabled"
        const val KEY_THERMAL_GUARD = "thermal_guard_enabled"
    }
}
