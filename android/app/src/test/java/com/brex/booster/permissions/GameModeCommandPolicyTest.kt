package com.brex.booster.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GameModeCommandPolicyTest {
    @Test
    fun performanceCommandUsesSeparateArgumentsAndKnownPackage() {
        assertEquals(
            listOf(
                "/system/bin/cmd",
                "game",
                "mode",
                "performance",
                "com.mojang.minecraftpe"
            ),
            GameModeCommandPolicy.buildArguments(
                "com.mojang.minecraftpe",
                GameModeCommandPolicy.PERFORMANCE
            )
        )
    }

    @Test
    fun standardModeIsTheOnlyRestoreCommand() {
        assertEquals(
            listOf("/system/bin/cmd", "game", "mode", "standard", "com.mobile.legends"),
            GameModeCommandPolicy.buildArguments("com.mobile.legends", GameModeCommandPolicy.STANDARD)
        )
    }

    @Test
    fun arbitraryPackagesAndModesAreRejected() {
        assertNull(GameModeCommandPolicy.buildArguments("com.example.other", "performance"))
        assertNull(GameModeCommandPolicy.buildArguments("com.mobile.legends", "shell"))
        assertNull(GameModeCommandPolicy.buildArguments("com.mobile.legends;echo bad", "performance"))
    }
}
