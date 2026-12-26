package com.brex.booster.ui.dashboard

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeviceHub
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.brex.booster.apps.FreezableApp
import com.brex.booster.apps.FreezableAppsRepository
import com.brex.booster.apps.FrozenAppsStore
import com.brex.booster.core.device.AndroidDeviceProbe
import com.brex.booster.core.engine.DeviceAssessment
import com.brex.booster.core.engine.EngineBridge
import com.brex.booster.core.model.DeviceSnapshot
import com.brex.booster.games.GameLaunchResult
import com.brex.booster.games.GameRepository
import com.brex.booster.games.InstalledGame
import com.brex.booster.network.NetworkSnapshot
import com.brex.booster.network.NetworkStabilityMonitor
import com.brex.booster.permissions.AdbSetup
import com.brex.booster.permissions.GameModeCommandPolicy
import com.brex.booster.permissions.PrivilegedOperationResult
import com.brex.booster.permissions.ShizukuController
import com.brex.booster.permissions.ShizukuStatus
import com.brex.booster.settings.FeaturePreferences
import com.brex.booster.thermal.ThermalGuardMonitor
import com.brex.booster.thermal.ThermalGuardPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private sealed interface DashboardState {
    data object Loading : DashboardState
    data class Ready(val snapshot: DeviceSnapshot, val assessment: DeviceAssessment) : DashboardState
    data class Failed(val message: String) : DashboardState
}

private enum class DashboardPage(val label: String) {
    HOME("Home"), FREEZE("Freeze"), BOOST("Boost"), FEATURES("Features")
}

@Composable
fun DashboardScreen(
    thermalMonitor: ThermalGuardMonitor,
    networkMonitor: NetworkStabilityMonitor
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val gameRepository = remember(context) { GameRepository(context) }
    val appRepository = remember(context) { FreezableAppsRepository(context) }
    val frozenStore = remember(context) { FrozenAppsStore(context) }
    val featurePreferences = remember(context) { FeaturePreferences(context) }
    val shizukuController = remember(context) { ShizukuController(context) }

    var page by remember { mutableStateOf(DashboardPage.HOME) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<DashboardState>(DashboardState.Loading) }
    var games by remember { mutableStateOf<List<InstalledGame>>(emptyList()) }
    var userApps by remember { mutableStateOf<List<FreezableApp>>(emptyList()) }
    var selectedPackages by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedGamePackage by remember { mutableStateOf<String?>(null) }
    var frozenPackages by remember { mutableStateOf(frozenStore.all()) }
    var operationNotice by remember { mutableStateOf<String?>(null) }
    var freezeInProgress by remember { mutableStateOf(false) }
    var networkEnabled by remember { mutableStateOf(featurePreferences.networkMonitorEnabled) }
    var thermalEnabled by remember { mutableStateOf(featurePreferences.thermalGuardEnabled) }

    val shizukuStatus by shizukuController.status.collectAsState()
    val thermalStatus by thermalMonitor.status.collectAsState()
    val networkState by networkMonitor.state.collectAsState()

    DisposableEffect(shizukuController) {
        shizukuController.start()
        onDispose { shizukuController.close() }
    }

    LaunchedEffect(networkEnabled) {
        featurePreferences.networkMonitorEnabled = networkEnabled
        networkMonitor.setEnabled(networkEnabled)
    }
    LaunchedEffect(thermalEnabled) {
        featurePreferences.thermalGuardEnabled = thermalEnabled
        thermalMonitor.setEnabled(thermalEnabled)
    }

    LaunchedEffect(refreshKey) {
        try {
            val loaded = withContext(Dispatchers.IO) {
                Triple(
                    gameRepository.findInstalledSupportedGames(),
                    appRepository.loadCandidates(),
                    frozenStore.all()
                )
            }
            games = loaded.first
            userApps = loaded.second
            frozenPackages = loaded.third
            if (selectedGamePackage == null || games.none { it.packageName == selectedGamePackage }) {
                selectedGamePackage = games.firstOrNull()?.packageName
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            operationNotice = "Could not refresh game and app lists: ${error.message ?: error.javaClass.simpleName}"
        }
    }

    LaunchedEffect(refreshKey) {
        state = DashboardState.Loading
        try {
            val result = withContext(Dispatchers.IO) {
                val snapshot = AndroidDeviceProbe.read(context)
                snapshot to EngineBridge.assess(snapshot)
            }
            state = DashboardState.Ready(result.first, result.second)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            state = DashboardState.Failed(error.message ?: "Device inspection failed.")
        }
    }

    LaunchedEffect(thermalStatus, state) {
        val ready = state as? DashboardState.Ready ?: return@LaunchedEffect
        if (ready.snapshot.thermalStatus == thermalStatus) return@LaunchedEffect
        val updated = ready.snapshot.copy(thermalStatus = thermalStatus)
        val assessment = withContext(Dispatchers.Default) { EngineBridge.assess(updated) }
        state = DashboardState.Ready(updated, assessment)
    }

    fun launch(game: InstalledGame): String = when (val result = gameRepository.launch(game.packageName)) {
        GameLaunchResult.Success -> "Launching ${game.definition.title}."
        is GameLaunchResult.Failure -> result.reason
    }

    fun freezeThenLaunch(game: InstalledGame, packages: List<String>) {
        if (packages.isEmpty()) {
            operationNotice = launch(game)
            return
        }
        freezeInProgress = true
        shizukuController.freezeUserApps(packages) { result ->
            freezeInProgress = false
            if (result.successful) {
                frozenStore.addAll(packages)
                frozenPackages = frozenStore.all()
                selectedPackages = selectedPackages - packages.toSet()
            }
            val launchMessage = launch(game)
            operationNotice = if (result.successful) {
                "${result.message} $launchMessage"
            } else {
                "Freeze was not completed: ${result.message} The game will launch without freezing selected apps. $launchMessage"
            }
        }
    }

    fun restoreFrozenApps() {
        val packages = frozenPackages.toList()
        if (packages.isEmpty()) return
        freezeInProgress = true
        shizukuController.unfreezeUserApps(packages) { result ->
            freezeInProgress = false
            if (result.successful) {
                frozenStore.removeAll(packages)
                frozenPackages = frozenStore.all()
                operationNotice = "${result.message} Open the apps normally when you need them."
            } else {
                operationNotice = "Restore was incomplete: ${result.message} Saved entries were kept so you can retry."
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("BREX BOOSTER", fontWeight = FontWeight.Black)
                        Text("ADAPTIVE GAMING SYSTEM", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                },
                actions = {
                    IconButton(onClick = { refreshKey++ }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh device information")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                DashboardPage.entries.forEach { destination ->
                    NavigationBarItem(
                        selected = page == destination,
                        onClick = { page = destination },
                        icon = {
                            Icon(
                                when (destination) {
                                    DashboardPage.HOME -> Icons.Filled.Home
                                    DashboardPage.FREEZE -> Icons.Filled.Apps
                                    DashboardPage.BOOST -> Icons.Filled.Bolt
                                    DashboardPage.FEATURES -> Icons.Filled.Tune
                                },
                                contentDescription = destination.label
                            )
                        },
                        label = { Text(destination.label) }
                    )
                }
            }
        }
    ) { insets ->
        when (val current = state) {
            DashboardState.Loading -> LoadingPanel(Modifier.fillMaxSize().padding(insets))
            is DashboardState.Failed -> ErrorPanel(current.message, Modifier.fillMaxSize().padding(insets)) { refreshKey++ }
            is DashboardState.Ready -> AnimatedContent(
                targetState = page,
                modifier = Modifier.fillMaxSize().padding(insets),
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 12 }) togetherWith
                        (fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -it / 16 })
                },
                label = "brex-page-transition"
            ) { destination ->
                when (destination) {
                    DashboardPage.HOME -> HomePage(
                        snapshot = current.snapshot,
                        assessment = current.assessment,
                        thermalEnabled = thermalEnabled,
                        thermalStatus = thermalStatus,
                        networkState = networkState,
                        shizukuStatus = shizukuStatus,
                        onNavigate = { page = it },
                        onOpenShizuku = { operationNotice = if (AdbSetup.openShizuku(context)) "Opened Shizuku." else "Could not open Shizuku." },
                        onOpenWirelessDebugging = { operationNotice = if (AdbSetup.openWirelessDebuggingSettings(context)) "Opened Wireless debugging settings." else "Could not open Android debugging settings." },
                        onRequestPermission = { shizukuController.requestPermission() }
                    )
                    DashboardPage.FREEZE -> FreezeLaunchPage(
                        games = games,
                        apps = userApps,
                        selectedGamePackage = selectedGamePackage,
                        selectedPackages = selectedPackages,
                        frozenPackages = frozenPackages,
                        shizukuStatus = shizukuStatus,
                        busy = freezeInProgress,
                        notice = operationNotice,
                        onSelectGame = { selectedGamePackage = it },
                        onToggleApp = { packageName ->
                            selectedPackages = if (packageName in selectedPackages) {
                                selectedPackages - packageName
                            } else if (selectedPackages.size + frozenPackages.size < 12) {
                                selectedPackages + packageName
                            } else {
                                operationNotice = "Brex Booster can keep up to 12 apps suspended at once. Restore some apps first."
                                selectedPackages
                            }
                        },
                        onSetSelectedPackages = { packages ->
                            val remaining = (12 - frozenPackages.size).coerceAtLeast(0)
                            selectedPackages = packages.take(remaining).toSet()
                            if (packages.size > remaining) operationNotice = "Only $remaining additional app(s) can be selected because the active restore list is limited to 12."
                        },
                        onFreezeAndLaunch = { game -> freezeThenLaunch(game, selectedPackages.toList()) },
                        onLaunchOnly = { game -> operationNotice = launch(game) },
                        onRestoreAll = ::restoreFrozenApps,
                        onOpenShizuku = { operationNotice = if (AdbSetup.openShizuku(context)) "Opened Shizuku." else "Could not open Shizuku." },
                        onOpenWirelessDebugging = { operationNotice = if (AdbSetup.openWirelessDebuggingSettings(context)) "Opened Wireless debugging settings." else "Could not open Android debugging settings." },
                        onRequestPermission = { shizukuController.requestPermission() },
                        onRefresh = { refreshKey++ }
                    )
                    DashboardPage.BOOST -> BoostingPage(
                        games = games,
                        shizukuStatus = shizukuStatus,
                        apiLevel = current.snapshot.apiLevel,
                        onBoostAndLaunch = { game ->
                            shizukuController.setGameMode(game.packageName, GameModeCommandPolicy.PERFORMANCE) { result ->
                                val launchMessage = launch(game)
                                operationNotice = if (result.successful) "${result.message} $launchMessage" else "Performance mode was not applied: ${result.message} $launchMessage"
                            }
                        },
                        onRestoreDefault = { game ->
                            shizukuController.setGameMode(game.packageName, GameModeCommandPolicy.STANDARD) { result ->
                                operationNotice = "${game.definition.title}: ${result.message}"
                            }
                        },
                        onLaunch = { game -> operationNotice = launch(game) },
                        notice = operationNotice
                    )
                    DashboardPage.FEATURES -> FeaturesPage(
                        networkEnabled = networkEnabled,
                        thermalEnabled = thermalEnabled,
                        networkState = networkState,
                        thermalStatus = thermalStatus,
                        onNetworkEnabled = { networkEnabled = it },
                        onThermalEnabled = { thermalEnabled = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingPanel(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text("Analyzing device capabilities…", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ErrorPanel(message: String, modifier: Modifier = Modifier, onRetry: () -> Unit) {
    Box(modifier.padding(24.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Device analysis failed", style = MaterialTheme.typography.titleLarge)
            Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
private fun HomePage(
    snapshot: DeviceSnapshot,
    assessment: DeviceAssessment,
    thermalEnabled: Boolean,
    thermalStatus: Int,
    networkState: NetworkSnapshot,
    shizukuStatus: ShizukuStatus,
    onNavigate: (DashboardPage) -> Unit,
    onOpenShizuku: () -> Unit,
    onOpenWirelessDebugging: () -> Unit,
    onRequestPermission: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        AnimatedHeroCard(snapshot, assessment)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            AnimatedMetricCard("RAM USED", "${snapshot.usedRamPercent}%", "${snapshot.availableRamLabel} free", snapshot.usedRamPercent / 100f, Modifier.weight(1f))
            AnimatedMetricCard("BATTERY", snapshot.batteryPercent.takeIf { it >= 0 }?.let { "$it%" } ?: "—", "Current charge", null, Modifier.weight(1f))
            AnimatedMetricCard("DISPLAY", snapshot.refreshRateHz.takeIf { it > 0f }?.let { "${it.toInt()} Hz" } ?: "—", "Refresh rate", null, Modifier.weight(1f))
        }
        SectionHeading("QUICK ACTIONS", "Jump directly into a gaming workflow")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            QuickActionCard("Freeze & launch", "Choose apps to suspend", Icons.Filled.Apps, Modifier.weight(1f)) { onNavigate(DashboardPage.FREEZE) }
            QuickActionCard("Boosting", "Game Mode controls", Icons.Filled.Bolt, Modifier.weight(1f)) { onNavigate(DashboardPage.BOOST) }
        }
        SectionHeading("DEVICE STATUS", "Hardware observations, not fabricated FPS values")
        InfoCard {
            KeyValueRow("Device", snapshot.deviceName.ifBlank { "Unknown device" })
            KeyValueRow("Android", "${snapshot.androidRelease} · API ${snapshot.apiLevel}")
            KeyValueRow("CPU cores", snapshot.cpuCores.toString())
            KeyValueRow("Memory", "${snapshot.totalRamLabel} total · ${snapshot.availableRamLabel} free")
            KeyValueRow("Thermal monitor", if (thermalEnabled) ThermalGuardPolicy.evaluate(thermalStatus).label else "Disabled in Brex Booster")
            KeyValueRow("Network", if (networkState.enabled) networkState.transport else "Monitor off")
            KeyValueRow("Shizuku", if (shizukuStatus.authorized) "Authorized" else "Not authorized")
        }
        SectionHeading("PRIVILEGED ACCESS", "Needed only for app suspension and Android Game Mode")
        ShizukuAccessCard(
            status = shizukuStatus,
            onOpenShizuku = onOpenShizuku,
            onOpenWirelessDebugging = onOpenWirelessDebugging,
            onRequestPermission = onRequestPermission
        )
        Text(
            "Brex Booster never disables Android or manufacturer thermal protection. Performance commands are requests; actual game FPS depends on the device, game, and thermal conditions.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun FreezeLaunchPage(
    games: List<InstalledGame>,
    apps: List<FreezableApp>,
    selectedGamePackage: String?,
    selectedPackages: Set<String>,
    frozenPackages: Set<String>,
    shizukuStatus: ShizukuStatus,
    busy: Boolean,
    notice: String?,
    onSelectGame: (String) -> Unit,
    onToggleApp: (String) -> Unit,
    onSetSelectedPackages: (Set<String>) -> Unit,
    onFreezeAndLaunch: (InstalledGame) -> Unit,
    onLaunchOnly: (InstalledGame) -> Unit,
    onRestoreAll: () -> Unit,
    onOpenShizuku: () -> Unit,
    onOpenWirelessDebugging: () -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit
) {
    var showConfirmation by remember { mutableStateOf(false) }
    val selectedGame = games.firstOrNull { it.packageName == selectedGamePackage }

    if (showConfirmation && selectedGame != null) {
        AlertDialog(
            onDismissRequest = { showConfirmation = false },
            title = { Text("Suspend selected apps?") },
            text = {
                Text("Brex Booster will suspend and force-stop ${selectedPackages.size} selected third-party app(s), then launch ${selectedGame.definition.title}. Their notifications and background sync may pause until you restore them. System apps and the selected game are excluded.")
            },
            confirmButton = {
                Button(onClick = { showConfirmation = false; onFreezeAndLaunch(selectedGame) }) { Text("Suspend & launch") }
            },
            dismissButton = { TextButton(onClick = { showConfirmation = false }) { Text("Cancel") } },
            properties = DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true)
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageHeader("FREEZE & LAUNCH", "Select optional apps to suspend before opening your game.", Icons.Filled.Lock)
        InfoCard {
            SectionHeading("1 · SELECT YOUR GAME", "The chosen game is never included in the freeze list")
            if (games.isEmpty()) {
                Text("No supported game was detected.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onRefresh) { Text("Refresh games") }
            } else {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    games.forEach { game ->
                        FilterChip(
                            selected = game.packageName == selectedGamePackage,
                            onClick = { onSelectGame(game.packageName) },
                            label = { Text(game.definition.title.substringBefore(':').take(18)) }
                        )
                    }
                }
                selectedGame?.let { Text("Selected: ${it.definition.title}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
            }
        }
        InfoCard {
            SectionHeading("2 · CHOOSE APPS TO FREEZE", "Only user-installed launcher apps are shown")
            if (apps.isEmpty()) {
                Text("No eligible third-party launcher apps were found, or Android limited app visibility.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${selectedPackages.size} selected · ${frozenPackages.size}/12 suspended", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    TextButton(onClick = {
                        if (selectedPackages.isNotEmpty()) onSetSelectedPackages(emptySet())
                        else onSetSelectedPackages(apps.asSequence().filterNot { it.packageName in frozenPackages }.take((12 - frozenPackages.size).coerceAtLeast(0)).map { it.packageName }.toSet())
                    }) {
                        Text(if (selectedPackages.isNotEmpty()) "Clear selection" else "Select up to 12")
                    }
                }
                apps.filterNot { it.packageName in frozenPackages }.take(60).forEach { app ->
                    AppSelectionRow(app, checked = app.packageName in selectedPackages, onCheckedChange = { onToggleApp(app.packageName) })
                }
                if (apps.size > 60) Text("Showing the first 60 apps. Narrower app search can be added in a later release.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        InfoCard {
            SectionHeading("3 · LAUNCH WORKFLOW", "Actions require Shizuku authorization")
            Text(
                if (shizukuStatus.authorized) "Shizuku is authorized. Selected apps can be suspended where Android permits." else "Shizuku is not authorized. You can launch games normally, but app suspension requires Shizuku.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = {
                    if (selectedGame != null) {
                        when {
                        selectedPackages.isEmpty() -> onLaunchOnly(selectedGame)
                        !shizukuStatus.authorized -> onLaunchOnly(selectedGame)
                        else -> showConfirmation = true
                    }
                    }
                },
                enabled = selectedGame != null && !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Icon(Icons.Filled.Gamepad, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(when {
                    selectedPackages.isEmpty() -> "LAUNCH GAME"
                    !shizukuStatus.authorized -> "LAUNCH WITHOUT FREEZING"
                    else -> "FREEZE SELECTED & LAUNCH"
                })
            }
            if (!shizukuStatus.authorized) {
                ShizukuSetupButtons(onOpenShizuku, onOpenWirelessDebugging, onRequestPermission)
            }
        }
        if (frozenPackages.isNotEmpty()) {
            InfoCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("SUSPENDED APPS", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${frozenPackages.size} saved for restoration", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = onRestoreAll, enabled = shizukuStatus.authorized && !busy) { Text("Unfreeze all") }
                }
                frozenPackages.forEach { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Text("Suspended apps are not automatically restored when you close the game. Return here and use Unfreeze all.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
        }
        notice?.let { NoticeCard(it) }
        Text(
            "Suspension blocks normal launches and hides notifications; force-stop additionally stops the current process. Android or an OEM may reject suspension for protected apps. This does not guarantee a measurable FPS increase.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun BoostingPage(
    games: List<InstalledGame>,
    shizukuStatus: ShizukuStatus,
    apiLevel: Int,
    onBoostAndLaunch: (InstalledGame) -> Unit,
    onRestoreDefault: (InstalledGame) -> Unit,
    onLaunch: (InstalledGame) -> Unit,
    notice: String?
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageHeader("BOOSTING", "Apply supported Android Game Mode requests before launching.", Icons.Filled.Bolt)
        InfoCard {
            Text("PERFORMANCE PROFILE", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            Text("Performance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Requests Android's performance Game Mode for the selected game. This may increase power use and heat, and the device may ignore the request.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            KeyValueRow("Android support", if (apiLevel >= 31) "Android 12+ · device dependent" else "Requires Android 12 or newer")
            KeyValueRow("Shizuku", if (shizukuStatus.authorized) "Authorized" else "Not authorized")
        }
        if (games.isEmpty()) {
            InfoCard { Text("No supported games detected. Refresh the Home screen to scan again.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            games.forEach { game ->
                InfoCard {
                    Text(game.definition.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(game.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onBoostAndLaunch(game) },
                            enabled = shizukuStatus.authorized && apiLevel >= 31,
                            modifier = Modifier.weight(1f)
                        ) { Text("BOOST & LAUNCH") }
                        OutlinedButton(onClick = { onLaunch(game) }) { Text("Launch") }
                    }
                    TextButton(
                        onClick = { onRestoreDefault(game) },
                        enabled = shizukuStatus.authorized && apiLevel >= 31,
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Restore standard mode") }
                }
            }
        }
        notice?.let { NoticeCard(it) }
        Text(
            "A successful command means Android accepted the request. It does not prove that the manufacturer changed CPU/GPU behavior or that the game's frame rate increased.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable
private fun FeaturesPage(
    networkEnabled: Boolean,
    thermalEnabled: Boolean,
    networkState: NetworkSnapshot,
    thermalStatus: Int,
    onNetworkEnabled: (Boolean) -> Unit,
    onThermalEnabled: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        PageHeader("FEATURES", "Enable lightweight system monitors. Each switch controls Brex Booster only.", Icons.Filled.DeviceHub)
        FeatureToggleCard(
            title = "Stable Ping Monitor",
            subtitle = "Track active network changes and Android's validated internet state.",
            icon = Icons.Filled.Wifi,
            checked = networkEnabled,
            onCheckedChange = onNetworkEnabled,
            status = if (networkEnabled) networkState.description else "Disabled · no network callback is registered."
        ) {
            KeyValueRow("Connection", if (networkState.enabled && networkState.connected) networkState.transport else "Not connected / monitoring off")
            KeyValueRow("Internet validation", when {
                !networkEnabled -> "Not monitored"
                networkState.validated -> "Validated by Android"
                networkState.connected -> "Not yet validated"
                else -> "Unavailable"
            })
            KeyValueRow("Network transitions", if (networkEnabled) networkState.changeCount.toString() else "—")
            Text(
                "This is a connection-stability monitor, not a ping modifier. It does not change DNS, routing, mobile signal, or game servers, and it cannot guarantee lower in-game latency.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        FeatureToggleCard(
            title = "Thermal Guard",
            subtitle = "Observe Android thermal status and advise when to stop optional booster work.",
            icon = Icons.Filled.Thermostat,
            checked = thermalEnabled,
            onCheckedChange = onThermalEnabled,
            status = if (thermalEnabled) ThermalGuardPolicy.evaluate(thermalStatus).let { "${it.label}: ${it.message}" } else "Brex Booster's thermal monitor is paused."
        ) {
            Text(
                "Turning this off only disables Brex Booster's monitor. Android and the device manufacturer continue to enforce thermal limits and cooling protections. Brex Booster cannot disable those safeguards.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
        }
        InfoCard {
            Text("SYSTEM SAFETY", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text("No root, no overclocking, no thermal protection bypass, no background RAM killer, and no advertising or analytics. Monitoring stops when its switch is off or Brex Booster leaves the foreground.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AnimatedHeroCard(snapshot: DeviceSnapshot, assessment: DeviceAssessment) {
    val pulse = rememberInfiniteTransition(label = "brex-hero-pulse")
    val glow by pulse.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "hero-glow"
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF0C293A), Color(0xFF151B35), Color(0xFF101521)),
                    start = androidx.compose.ui.geometry.Offset.Zero,
                    end = androidx.compose.ui.geometry.Offset(900f, 500f)
                )
            )
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Surface(color = Color(0x3338D9FF), shape = RoundedCornerShape(50)) {
                Text("BREX PERFORMANCE CORE", color = Color(0xFF71E5FF), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(0xFF42E6C3).copy(alpha = 0.5f + glow)))
        }
        Text("READY TO PLAY?", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = Color.White)
        Text(snapshot.deviceName.ifBlank { assessment.headline }, style = MaterialTheme.typography.titleMedium, color = Color(0xFFD5E9F5))
        Text(assessment.summary, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB9C9DA))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusBadge("${assessment.deviceTier.replace('_', ' ').uppercase()}")
            StatusBadge("THERMAL ${assessment.thermalState.uppercase()}")
        }
        Text("Engine: ${assessment.engineSource}", style = MaterialTheme.typography.labelSmall, color = Color(0xFF8EA9BD))
    }
}

@Composable
private fun AnimatedMetricCard(title: String, value: String, detail: String, progress: Float?, modifier: Modifier = Modifier) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress?.coerceIn(0f, 1f) ?: 0f,
        animationSpec = tween(550, easing = FastOutSlowInEasing),
        label = "metric-progress-$title"
    )
    Card(
        modifier = modifier.animateContentSize(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (progress != null) {
                Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
                    Box(Modifier.fillMaxWidth(animatedProgress).height(5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                }
            }
        }
    }
}

@Composable
private fun QuickActionCard(title: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.animateContentSize().clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(23.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AppSelectionRow(app: FreezableApp, checked: Boolean, onCheckedChange: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (checked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        animationSpec = tween(180),
        label = "app-selection-${app.packageName}"
    )
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(background)
            .clickable(onClick = onCheckedChange).padding(horizontal = 11.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(app.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(app.packageName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        androidx.compose.material3.Checkbox(checked = checked, onCheckedChange = { onCheckedChange() })
    }
}

@Composable
private fun ShizukuAccessCard(
    status: ShizukuStatus,
    onOpenShizuku: () -> Unit,
    onOpenWirelessDebugging: () -> Unit,
    onRequestPermission: () -> Unit
) {
    InfoCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Text("Shizuku connection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            StatusBadge(if (status.authorized) "AUTHORIZED" else if (status.binderAlive) "CONNECTED" else "OFFLINE")
        }
        Text(status.message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        status.serverIdentity?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary) }
        ShizukuSetupButtons(onOpenShizuku, onOpenWirelessDebugging, onRequestPermission)
    }
}

@Composable
private fun ShizukuSetupButtons(onOpenShizuku: () -> Unit, onOpenWirelessDebugging: () -> Unit, onRequestPermission: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = onOpenShizuku, modifier = Modifier.weight(1f)) { Text("Open Shizuku") }
        OutlinedButton(onClick = onOpenWirelessDebugging, modifier = Modifier.weight(1f)) { Text("ADB settings") }
    }
    Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) { Text("Refresh / grant access") }
}

@Composable
private fun FeatureToggleCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    status: String,
    details: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
                Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(42.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = checked, onCheckedChange = onCheckedChange)
            }
            AnimatedVisibility(visible = checked) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    details()
                }
            }
            if (!checked) Text("Disabled", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun PageHeader(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(48.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(25.dp)) }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun InfoCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

@Composable
private fun KeyValueRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.width(12.dp))
        Text(value, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StatusBadge(text: String) {
    Surface(color = Color(0x222EBDD9), shape = RoundedCornerShape(50)) {
        Text(text, color = Color(0xFF83E8FF), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp))
    }
}

@Composable
private fun NoticeCard(message: String) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
        Text(message, modifier = Modifier.padding(13.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}
