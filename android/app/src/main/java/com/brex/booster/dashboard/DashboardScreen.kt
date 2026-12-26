package com.brex.booster.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brex.booster.ui.theme.BrexColors

@Composable
fun DashboardScreen(
    state: DashboardUiState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BrexColors.Obsidian)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "BREX BOOSTER",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = BrexColors.Cyan,
                )
                Text(
                    text = "Milestone 1.1 • Audited Foundation",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrexColors.TextSecondary,
                )
            }
            Button(
                onClick = onRefresh,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrexColors.ElectricBlue,
                    contentColor = BrexColors.TextPrimary,
                ),
            ) {
                Text("Refresh")
            }
        }

        if (state.isLoading && state.hardware == null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(color = BrexColors.Cyan)
                Spacer(Modifier.height(12.dp))
                Text("Reading device capabilities…", color = BrexColors.TextSecondary)
            }
            return@Column
        }

        val hw = state.hardware ?: return@Column
        val dev = hw.deviceSnapshot

        EngineStatusCard(
            nativeLoaded = state.nativeLoaded,
            nativeVersion = state.nativeVersion,
            message = state.bridgeMessage,
        )

        InfoCard(title = "Device Profile", accent = BrexColors.Cyan) {
            MetricRow("Model", hw.displayName)
            MetricRow("OS", hw.androidVersionLabel)
            MetricRow("Architecture", "${dev.primaryAbi} (${dev.cpuCores} cores)")
            MetricRow("SoC", dev.socModel ?: "Not exposed on API ${dev.apiLevel}")
            MetricRow("Display", "${dev.currentRefreshRateHz.toInt()} Hz (max ${dev.maxRefreshRateHz.toInt()} Hz)")
            state.deviceAnalysis?.let { analysis ->
                MetricRow("Hardware Tier", analysis.tier)
                MetricRow("Adaptive Mode", analysis.adaptiveMode)
            }
        }

        val usedRamMb = (dev.totalRamMb - dev.availableRamMb).coerceAtLeast(0L)
        val ramFraction = (usedRamMb.toFloat() / dev.totalRamMb.coerceAtLeast(1L)).coerceIn(0f, 1f)
        InfoCard(title = "Memory Intelligence", accent = BrexColors.ElectricBlue) {
            MetricRow("Total RAM", "${dev.totalRamMb} MB")
            MetricRow("Available RAM", "${dev.availableRamMb} MB")
            state.appPssFormatted?.let { pssText ->
                MetricRow("Brex PSS", pssText)
            }
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { ramFraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp),
                color = if (ramFraction >= 0.85f) BrexColors.Crimson else BrexColors.Cyan,
                trackColor = BrexColors.Outline,
            )
            state.memoryAssessment?.let { mem ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Pressure: ${mem.pressure} — ${mem.explanation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = BrexColors.TextSecondary,
                )
            }
        }

        InfoCard(title = "Thermal & Battery", accent = BrexColors.Purple) {
            MetricRow("Battery", dev.batteryPercent?.let { "$it%" } ?: "Unavailable")
            MetricRow("Battery Temp", state.batteryTempFormatted ?: "Unavailable")
            MetricRow(
                "Thermal API Status",
                hw.thermalReading.androidThermalStatus?.toString() ?: "Unavailable (API < 29)",
            )
            state.thermalAssessment?.let { thermal ->
                MetricRow("Thermal State", thermal.state)
                Text(
                    text = thermal.recommendation,
                    style = MaterialTheme.typography.bodySmall,
                    color = BrexColors.TextSecondary,
                )
            }
        }

        InfoCard(title = "Supported Capabilities & Access", accent = BrexColors.Emerald) {
            MetricRow("Game Mode API (31+)", if (dev.hasGameModeApi) "Available" else "Unavailable")
            MetricRow("Perf Hint API (31+)", if (dev.hasPerformanceHintApi) "Available" else "Unavailable")
            MetricRow("Shizuku App", if (hw.privilegeStatus.shizukuInstalled) "Installed" else "Not installed")
            MetricRow(
                "Wireless Debugging",
                when (hw.privilegeStatus.wirelessDebuggingEnabled) {
                    true -> "Enabled"
                    false -> "Disabled"
                    null -> "Unknown / Restricted"
                },
            )
            Text(
                text = hw.privilegeStatus.note,
                style = MaterialTheme.typography.bodySmall,
                color = BrexColors.TextSecondary,
            )
        }
    }
}

@Composable
private fun EngineStatusCard(
    nativeLoaded: Boolean,
    nativeVersion: Int?,
    message: String?,
) {
    val accent = if (nativeLoaded) BrexColors.Emerald else BrexColors.Amber
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BrexColors.GraphiteElevated),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = if (nativeLoaded) {
                    "Rust Core Connected (ABI v${nativeVersion ?: "?"})"
                } else {
                    "Rust Core Not Loaded"
                },
                color = accent,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.titleSmall,
            )
            if (message != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message,
                    color = BrexColors.TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun InfoCard(
    title: String,
    accent: Color,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BrexColors.Graphite),
        border = BorderStroke(1.dp, BrexColors.Outline),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                color = accent,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            content()
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = BrexColors.TextSecondary,
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(
            text = value,
            color = BrexColors.TextPrimary,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}
