package com.brex.booster.apps

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.admin.DevicePolicyManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager
import android.telephony.Telephony
import android.view.accessibility.AccessibilityManager
import com.brex.booster.games.GameCatalog

/**
 * Lists launchable third-party apps only. It deliberately avoids QUERY_ALL_PACKAGES,
 * system apps, the selected games, the current keyboard, and launcher applications.
 */
class FreezableAppsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    fun loadCandidates(): List<FreezableApp> {
        val excluded = buildSet {
            add(appContext.packageName)
            GameCatalog.supportedGames.flatMapTo(this) { it.packageNames }
            addAll(homePackages())
            addAll(defaultCommunicationPackages())
            addAll(enabledAccessibilityPackages())
            addAll(activeDeviceAdminPackages())
            currentInputMethodPackage()?.let(::add)
            addAll(PROTECTED_PACKAGES)
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
        }

        return activities.mapNotNull { resolveInfo ->
            val info = resolveInfo.activityInfo?.applicationInfo ?: return@mapNotNull null
            val packageName = info.packageName
            if (packageName in excluded || !isThirdParty(info)) return@mapNotNull null
            FreezableApp(
                label = resolveInfo.loadLabel(packageManager).toString(),
                packageName = packageName
            )
        }.distinctBy(FreezableApp::packageName)
            .sortedBy { it.label.lowercase() }
    }

    private fun isThirdParty(info: ApplicationInfo): Boolean {
        val systemFlags = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
        return info.flags and systemFlags == 0
    }

    private fun homePackages(): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val matches = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        }
        return matches.mapNotNullTo(linkedSetOf()) { it.activityInfo?.packageName }
    }


    /** Protects apps whose suspension would break calls, SMS, accessibility, or device policy. */
    private fun defaultCommunicationPackages(): Set<String> = buildSet {
        runCatching {
            Telephony.Sms.getDefaultSmsPackage(appContext)?.takeIf(String::isNotBlank)?.let(::add)
        }
        runCatching {
            val telecom = appContext.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
            telecom?.defaultDialerPackage?.takeIf(String::isNotBlank)?.let(::add)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val roleManager = appContext.getSystemService(RoleManager::class.java)
                if (roleManager != null) {
                    listOf(RoleManager.ROLE_DIALER, RoleManager.ROLE_SMS, RoleManager.ROLE_CALL_SCREENING)
                        .filter(roleManager::isRoleAvailable)
                        .flatMapTo(this) { roleManager.getRoleHolders(it) }
                }
            }
        }
    }

    private fun enabledAccessibilityPackages(): Set<String> = runCatching {
        val manager = appContext.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        manager?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
            .orEmpty()
            .mapNotNull { it.resolveInfo?.serviceInfo?.packageName }
            .toSet()
    }.getOrDefault(emptySet())

    private fun activeDeviceAdminPackages(): Set<String> = runCatching {
        val manager = appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        manager?.activeAdmins.orEmpty().mapTo(linkedSetOf()) { it.packageName }
    }.getOrDefault(emptySet())

    private fun currentInputMethodPackage(): String? = runCatching {
        Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD
        )?.substringBefore('/')?.takeIf(String::isNotBlank)
    }.getOrNull()

    private companion object {
        val PROTECTED_PACKAGES = setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.phone",
            "com.android.providers.telephony",
            "com.google.android.permissioncontroller"
        )
    }
}
