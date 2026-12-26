import com.brex.booster.games.GameCatalog
import com.brex.booster.permissions.GameModeCommandPolicy
import com.brex.booster.permissions.FreezeCommandPolicy
import com.brex.booster.permissions.ShizukuStatus
import com.brex.booster.thermal.ThermalGuardPolicy
import com.brex.booster.core.model.DeviceSnapshot

fun main() {
    check(GameCatalog.isSupportedPackage("com.activision.callofduty.shooter"))
    check(GameCatalog.isSupportedPackage("com.garena.game.codm"))
    check(GameCatalog.isSupportedPackage("com.vng.codmvn"))
    check(GameCatalog.isSupportedPackage("com.mobile.legends"))
    check(GameCatalog.isSupportedPackage("com.mojang.minecraftpe"))
    check(!GameCatalog.isSupportedPackage("com.example.unrelated"))
    check(!GameCatalog.isSupportedPackage("com.mobile.legends;id"))

    check(
        GameModeCommandPolicy.buildArguments("com.mojang.minecraftpe", "performance") ==
            listOf("/system/bin/cmd", "game", "mode", "performance", "com.mojang.minecraftpe")
    )
    check(
        GameModeCommandPolicy.buildArguments("com.mobile.legends", "standard") ==
            listOf("/system/bin/cmd", "game", "mode", "standard", "com.mobile.legends")
    )
    check(GameModeCommandPolicy.buildArguments("com.example.other", "performance") == null)
    check(GameModeCommandPolicy.buildArguments("com.mobile.legends", "shell") == null)
    check(GameModeCommandPolicy.buildArguments("com.mobile.legends;id", "performance") == null)

    check(FreezeCommandPolicy.isAllowedPackage("org.mozilla.firefox"))
    check(!FreezeCommandPolicy.isAllowedPackage("com.android.settings"))
    check(!FreezeCommandPolicy.isAllowedPackage("com.mojang.minecraftpe"))
    check(!FreezeCommandPolicy.isAllowedPackage("org.example.app;id"))
    check(FreezeCommandPolicy.isValidBatch(listOf("org.mozilla.firefox", "com.discord")))
    check(!FreezeCommandPolicy.isValidBatch(emptyList()))
    check(!FreezeCommandPolicy.isValidBatch(listOf("org.mozilla.firefox", "org.mozilla.firefox")))
    check(
        FreezeCommandPolicy.suspendArguments("org.mozilla.firefox") ==
            listOf("/system/bin/pm", "suspend", "--user", "0", "org.mozilla.firefox")
    )
    check(
        FreezeCommandPolicy.forceStopArguments("org.mozilla.firefox") ==
            listOf("/system/bin/am", "force-stop", "--user", "0", "org.mozilla.firefox")
    )
    check(
        FreezeCommandPolicy.unsuspendArguments("org.mozilla.firefox") ==
            listOf("/system/bin/pm", "unsuspend", "--user", "0", "org.mozilla.firefox")
    )

    check(!ShizukuStatus(binderAlive = false, permissionGranted = true).authorized)
    check(!ShizukuStatus(binderAlive = true, permissionGranted = false).authorized)
    check(ShizukuStatus(binderAlive = true, permissionGranted = true).authorized)

    check(ThermalGuardPolicy.evaluate(ThermalGuardPolicy.UNKNOWN).action == ThermalGuardPolicy.Action.UNAVAILABLE)
    check(!ThermalGuardPolicy.evaluate(ThermalGuardPolicy.UNKNOWN).shouldPauseOptionalWork)
    check(ThermalGuardPolicy.evaluate(ThermalGuardPolicy.STATUS_MODERATE).action == ThermalGuardPolicy.Action.AVOID_EXTRA_WORK)
    check(!ThermalGuardPolicy.evaluate(ThermalGuardPolicy.STATUS_MODERATE).shouldPauseOptionalWork)
    check(ThermalGuardPolicy.evaluate(ThermalGuardPolicy.STATUS_SEVERE).shouldPauseOptionalWork)
    check(ThermalGuardPolicy.evaluate(ThermalGuardPolicy.STATUS_CRITICAL).action == ThermalGuardPolicy.Action.COOL_DOWN)
    check(ThermalGuardPolicy.evaluate(ThermalGuardPolicy.STATUS_EMERGENCY).shouldPauseOptionalWork)
    check(ThermalGuardPolicy.evaluate(ThermalGuardPolicy.STATUS_SHUTDOWN).shouldPauseOptionalWork)
    check(ThermalGuardPolicy.evaluate(7).action == ThermalGuardPolicy.Action.UNAVAILABLE)
    check(!ThermalGuardPolicy.evaluate(7).shouldPauseOptionalWork)

    val forecast = DeviceSnapshot(
        deviceName = "Test",
        androidRelease = "15",
        apiLevel = 35,
        totalRamMb = 4096,
        availableRamMb = 2048,
        cpuCores = 8,
        supportedAbis = listOf("arm64-v8a"),
        hardware = "test",
        refreshRateHz = 60f,
        batteryPercent = 80,
        thermalStatus = 0,
        thermalHeadroom = 1.05f
    )
    check(forecast.thermalHeadroomLabel == "1.05× severe threshold")
    check(forecast.thermalHeadroomDescription.contains("at or above"))
    check(forecast.usedRamPercent == 50)
    val largeMemory = forecast.copy(
        totalRamMb = Int.MAX_VALUE,
        availableRamMb = Int.MAX_VALUE / 2
    )
    check(largeMemory.usedRamPercent == 50)

    println("Brex Booster pure Kotlin logic checks: PASSED")
}
