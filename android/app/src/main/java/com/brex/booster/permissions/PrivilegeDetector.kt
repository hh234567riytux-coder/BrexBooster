package com.brex.booster.permissions

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

data class PrivilegeStatus(
    val shizukuInstalled: Boolean,
    val shizukuBinderAvailable: Boolean,
    val shizukuPermissionGranted: Boolean,
    val wirelessDebuggingEnabled: Boolean?,
    val note: String,
)

/**
 * Checks observable privilege prerequisites honestly without assuming silent ADB access.
 * Full official Shizuku binder API integration lands in Milestone 2.
 */
object PrivilegeDetector {
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"

    fun inspect(context: Context): PrivilegeStatus {
        val shizukuInstalled = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }

        val wirelessDebug = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) == 1
            } catch (_: SecurityException) {
                null
            }
        } else {
            null
        }

        val note = when {
            !shizukuInstalled -> "Shizuku app not installed. Privileged allowlisted commands stay disabled."
            else -> "Shizuku installed. Binder listener & permission request flow scheduled in Milestone 2."
        }

        return PrivilegeStatus(
            shizukuInstalled = shizukuInstalled,
            shizukuBinderAvailable = false,
            shizukuPermissionGranted = false,
            wirelessDebuggingEnabled = wirelessDebug,
            note = note,
        )
    }
}
