package com.brex.booster.games

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GameCatalogTest {
    @Test
    fun knownRegionalGamePackagesAreAllowlisted() {
        assertTrue(GameCatalog.isSupportedPackage("com.activision.callofduty.shooter"))
        assertTrue(GameCatalog.isSupportedPackage("com.garena.game.codm"))
        assertTrue(GameCatalog.isSupportedPackage("com.vng.codmvn"))
        assertTrue(GameCatalog.isSupportedPackage("com.mobile.legends"))
        assertTrue(GameCatalog.isSupportedPackage("com.mojang.minecraftpe"))
    }

    @Test
    fun unknownOrModifiedPackageNamesAreRejected() {
        assertFalse(GameCatalog.isSupportedPackage("com.example.unrelated"))
        assertFalse(GameCatalog.isSupportedPackage("com.mobile.legends;id"))
        assertFalse(GameCatalog.isSupportedPackage(""))
    }

    @Test
    fun knownPackageMapsBackToItsGameDefinition() {
        assertNotNull(GameCatalog.definitionFor("com.mojang.minecraftpe"))
        assertTrue(GameCatalog.definitionFor("com.mojang.minecraftpe")?.id == "minecraft")
    }
}
