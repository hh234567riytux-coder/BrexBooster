package com.brex.booster.permissions

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShizukuStatusTest {
    @Test
    fun authorizationRequiresBothLiveBinderAndGrantedPermission() {
        assertFalse(ShizukuStatus(binderAlive = false, permissionGranted = true).authorized)
        assertFalse(ShizukuStatus(binderAlive = true, permissionGranted = false).authorized)
        assertTrue(ShizukuStatus(binderAlive = true, permissionGranted = true).authorized)
    }
}
