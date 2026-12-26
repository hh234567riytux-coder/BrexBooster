package com.brex.booster.games

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build

class GameRepository(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    /** Queries only the small, explicit package allowlist declared in AndroidManifest.xml. */
    fun findInstalledSupportedGames(): List<InstalledGame> = buildList {
        GameCatalog.supportedGames.forEach { definition ->
            val installed = definition.packageNames.firstNotNullOfOrNull { packageName ->
                val applicationInfo = findApplicationInfo(packageName) ?: return@firstNotNullOfOrNull null
                InstalledGame(
                    definition = definition,
                    installedLabel = applicationInfo.loadLabel(packageManager).toString(),
                    packageName = packageName
                )
            }
            if (installed != null) add(installed)
        }
    }

    fun launch(packageName: String): GameLaunchResult {
        if (!GameCatalog.isSupportedPackage(packageName)) {
            return GameLaunchResult.Failure("This package is not in Brex Booster's supported-game list.")
        }
        return try {
            val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
                ?: return GameLaunchResult.Failure("The game is installed but does not expose a launch activity.")
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
            appContext.startActivity(launchIntent)
            GameLaunchResult.Success
        } catch (_: ActivityNotFoundException) {
            GameLaunchResult.Failure("The game's launch activity is unavailable.")
        } catch (security: SecurityException) {
            GameLaunchResult.Failure("Android blocked the launch request: ${security.message ?: "permission denied"}")
        }
    }

    private fun findApplicationInfo(packageName: String): ApplicationInfo? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.getApplicationInfo(
                packageName,
                PackageManager.ApplicationInfoFlags.of(0L)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(packageName, 0)
        }
    } catch (_: PackageManager.NameNotFoundException) {
        null
    } catch (_: SecurityException) {
        null
    }
}

sealed interface GameLaunchResult {
    data object Success : GameLaunchResult
    data class Failure(val reason: String) : GameLaunchResult
}
