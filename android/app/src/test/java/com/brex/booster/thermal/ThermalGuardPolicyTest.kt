package com.brex.booster.thermal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThermalGuardPolicyTest {
    @Test
    fun unknownStatusDoesNotTriggerCooldown() {
        val decision = ThermalGuardPolicy.evaluate(ThermalGuardPolicy.UNKNOWN)
        assertEquals(ThermalGuardPolicy.Action.UNAVAILABLE, decision.action)
        assertFalse(decision.shouldPauseOptionalWork)
    }

    @Test
    fun moderateStatusOnlyRecommendsAvoidingExtraWork() {
        val decision = ThermalGuardPolicy.evaluate(ThermalGuardPolicy.STATUS_MODERATE)
        assertEquals(ThermalGuardPolicy.Action.AVOID_EXTRA_WORK, decision.action)
        assertFalse(decision.shouldPauseOptionalWork)
    }

    @Test
    fun severeAndAbovePauseOptionalWork() {
        listOf(
            ThermalGuardPolicy.STATUS_SEVERE,
            ThermalGuardPolicy.STATUS_CRITICAL,
            ThermalGuardPolicy.STATUS_EMERGENCY,
            ThermalGuardPolicy.STATUS_SHUTDOWN
        ).forEach { status ->
            val decision = ThermalGuardPolicy.evaluate(status)
            assertTrue("status=$status", decision.shouldPauseOptionalWork)
        }
    }

    @Test
    fun shutdownUsesCoolDownAction() {
        assertEquals(
            ThermalGuardPolicy.Action.COOL_DOWN,
            ThermalGuardPolicy.evaluate(ThermalGuardPolicy.STATUS_SHUTDOWN).action
        )
    }
}
