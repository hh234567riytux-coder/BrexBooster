package com.brex.booster.permissions

import com.brex.booster.games.GameCatalog

/** Strict package and command policy for user-selected third-party apps. */
object FreezeCommandPolicy {
    const val MAX_BATCH_SIZE = 12
    private val packagePattern = Regex("[A-Za-z0-9_]+(\\.[A-Za-z0-9_]+)+")
    private val protectedPackages = setOf(
        "com.brex.booster",
        "android",
        "com.android.systemui",
        "com.android.settings",
        "com.android.phone",
        "com.android.providers.telephony",
        "com.google.android.permissioncontroller"
    )

    fun isAllowedPackage(packageName: String): Boolean =
        packagePattern.matches(packageName) &&
            packageName !in protectedPackages &&
            !packageName.startsWith("com.android.") &&
            !packageName.startsWith("com.google.android.inputmethod.") &&
            !GameCatalog.isSupportedPackage(packageName)

    fun isValidBatch(
        packageNames: List<String>,
        additionalProtectedPackages: Set<String> = emptySet()
    ): Boolean =
        packageNames.isNotEmpty() &&
            packageNames.size <= MAX_BATCH_SIZE &&
            packageNames.distinct().size == packageNames.size &&
            packageNames.all { isAllowedPackage(it) && it !in additionalProtectedPackages }

    fun suspendArguments(packageName: String): List<String>? {
        if (!isAllowedPackage(packageName)) return null
        return listOf("/system/bin/pm", "suspend", "--user", "0", packageName)
    }

    fun forceStopArguments(packageName: String): List<String>? {
        if (!isAllowedPackage(packageName)) return null
        return listOf("/system/bin/am", "force-stop", "--user", "0", packageName)
    }

    fun unsuspendArguments(packageName: String): List<String>? {
        if (!isAllowedPackage(packageName)) return null
        return listOf("/system/bin/pm", "unsuspend", "--user", "0", packageName)
    }
}
