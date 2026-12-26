package com.brex.booster.permissions

import com.brex.booster.games.GameCatalog

/** Builds a command only for a known game and one of two reversible Android Game Mode values. */
object GameModeCommandPolicy {
    const val PERFORMANCE = "performance"
    const val STANDARD = "standard"

    fun buildArguments(packageName: String, mode: String): List<String>? {
        if (!GameCatalog.isSupportedPackage(packageName)) return null
        if (mode != PERFORMANCE && mode != STANDARD) return null
        return listOf("/system/bin/cmd", "game", "mode", mode, packageName)
    }
}
