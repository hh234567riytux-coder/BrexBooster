package com.brex.booster.permissions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreezeCommandPolicyTest {
    @Test
    fun onlyValidThirdPartyLookingPackageNamesAreAccepted() {
        assertTrue(FreezeCommandPolicy.isAllowedPackage("org.mozilla.firefox"))
        assertFalse(FreezeCommandPolicy.isAllowedPackage("com.android.settings"))
        assertFalse(FreezeCommandPolicy.isAllowedPackage("com.brex.booster"))
        assertFalse(FreezeCommandPolicy.isAllowedPackage("com.mojang.minecraftpe"))
        assertFalse(FreezeCommandPolicy.isAllowedPackage("org.example.app;id"))
        assertFalse(FreezeCommandPolicy.isAllowedPackage("not-a-package"))
    }

    @Test
    fun freezeAndRestoreCommandsAreArgumentArrays() {
        val packageName = "org.mozilla.firefox"
        assertEquals(
            listOf("/system/bin/pm", "suspend", "--user", "0", packageName),
            FreezeCommandPolicy.suspendArguments(packageName)
        )
        assertEquals(
            listOf("/system/bin/am", "force-stop", "--user", "0", packageName),
            FreezeCommandPolicy.forceStopArguments(packageName)
        )
        assertEquals(
            listOf("/system/bin/pm", "unsuspend", "--user", "0", packageName),
            FreezeCommandPolicy.unsuspendArguments(packageName)
        )
    }

    @Test
    fun batchesMustBeDistinctBoundedAndEligible() {
        assertTrue(FreezeCommandPolicy.isValidBatch(listOf("org.mozilla.firefox", "com.discord")))
        assertFalse(FreezeCommandPolicy.isValidBatch(emptyList()))
        assertFalse(FreezeCommandPolicy.isValidBatch(listOf("org.mozilla.firefox", "org.mozilla.firefox")))
        assertFalse(FreezeCommandPolicy.isValidBatch(listOf("com.mojang.minecraftpe")))
        assertFalse(FreezeCommandPolicy.isValidBatch((1..13).map { "org.example.app$it" }))
    }

    @Test
    fun invalidPackagesNeverProduceCommands() {
        assertNull(FreezeCommandPolicy.suspendArguments("com.android.systemui"))
        assertNull(FreezeCommandPolicy.forceStopArguments("com.mojang.minecraftpe"))
        assertNull(FreezeCommandPolicy.unsuspendArguments("org.example;pm clear"))
    }
}
