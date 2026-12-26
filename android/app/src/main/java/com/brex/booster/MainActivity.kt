package com.brex.booster

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.brex.booster.ui.dashboard.DashboardScreen
import com.brex.booster.ui.theme.BrexTheme
import com.brex.booster.thermal.ThermalGuardMonitor
import com.brex.booster.network.NetworkStabilityMonitor

class MainActivity : ComponentActivity() {
    private lateinit var thermalGuardMonitor: ThermalGuardMonitor
    private lateinit var networkStabilityMonitor: NetworkStabilityMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        thermalGuardMonitor = ThermalGuardMonitor(applicationContext)
        networkStabilityMonitor = NetworkStabilityMonitor(applicationContext)
        setContent {
            BrexTheme {
                DashboardScreen(
                    thermalMonitor = thermalGuardMonitor,
                    networkMonitor = networkStabilityMonitor
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        thermalGuardMonitor.start()
        networkStabilityMonitor.start()
    }

    override fun onStop() {
        thermalGuardMonitor.stop()
        networkStabilityMonitor.stop()
        super.onStop()
    }

    override fun onDestroy() {
        thermalGuardMonitor.close()
        networkStabilityMonitor.close()
        super.onDestroy()
    }
}
