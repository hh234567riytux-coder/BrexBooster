package com.brex.booster.ui.dashboard

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.brex.booster.games.InstalledGame
import com.brex.booster.permissions.GameModeCommandPolicy
import com.brex.booster.permissions.ShizukuStatus

@Composable
fun GameAndAccessPanel(
    games: List<InstalledGame>,
    shizukuStatus: ShizukuStatus,
    operationNotice: String?,
    onOpenShizuku: () -> Unit,
    onOpenWirelessDebugging: () -> Unit,
    onRequestPermission: () -> Unit,
    onLaunchGame: (InstalledGame) -> Unit,
    onSetGameMode: (InstalledGame, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("PRIVILEGED ACCESS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Shizuku can provide ADB-shell privileges after you start it. Brex Booster does not embed, start, or control the ADB daemon.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Shizuku connection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    AccessPill(if (shizukuStatus.authorized) "AUTHORIZED" else if (shizukuStatus.binderAlive) "CONNECTED" else "OFFLINE")
                }
                Text(shizukuStatus.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                shizukuStatus.serverIdentity?.let {
                    Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = onOpenShizuku, modifier = Modifier.weight(1f)) {
                        Text("Open Shizuku")
                    }
                    OutlinedButton(onClick = onOpenWirelessDebugging, modifier = Modifier.weight(1f)) {
                        Text("ADB settings")
                    }
                }
                if (shizukuStatus.binderAlive && !shizukuStatus.permissionGranted) {
                    Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) {
                        Text("Grant Brex Booster permission")
                    }
                } else {
                    TextButton(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) {
                        Text("Refresh / request access")
                    }
                }
                Text(
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        "Setup: enable Developer options → Wireless debugging. Open Shizuku, choose Pairing, enter the pairing code shown by Android, then start Shizuku. Return here and grant permission. Shizuku may need to be started again after a reboot."
                    } else {
                        "Setup: this Android version does not provide built-in Wireless debugging. Shizuku must be started from an authorized ADB connection, commonly using a computer."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("SUPPORTED GAMES", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("Only recognized game packages are scanned. No full installed-app inventory is requested.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (games.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Text(
                    "No supported game was detected. Install COD Mobile, Mobile Legends, or Minecraft from a trusted app store, then refresh device information.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            games.forEach { game ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(game.definition.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(game.installedLabel + " · " + game.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = { onLaunchGame(game) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Launch game")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onSetGameMode(game, GameModeCommandPolicy.PERFORMANCE) },
                                enabled = shizukuStatus.authorized && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Performance")
                            }
                            TextButton(
                                onClick = { onSetGameMode(game, GameModeCommandPolicy.STANDARD) },
                                enabled = shizukuStatus.authorized && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Standard")
                            }
                        }
                    }
                }
            }
        }
        operationNotice?.let { notice ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Text(
                    notice,
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
        Text(
            "Game Mode is an Android/system feature, not an FPS unlock. The device may reject the command or apply no OEM-specific change. Performance mode can increase battery use and heat. Standard requests the platform's default mode.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AccessPill(text: String) {
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(50)) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}
