package io.github.wskeei.swipegap.data

import org.junit.Assert.*
import org.junit.Test

class SleepNativeZenPolicyTest {
    private val original = SleepZenBackup(3, 255, 2, 1, 128, 2)

    @Test
    fun effectsAndCallsRespectSdkBoundary() {
        for (sdk in listOf(26, 27, 28, 30, 34, 35, 37)) {
            for (allowed in listOf(false, true)) {
                val plan = SleepNativeZenPolicy(sdk, allowed)
                assertEquals(sdk >= 35, plan.deviceEffects)
                assertTrue(plan.allowAlarms)
                assertEquals(allowed, plan.repeatCallers)
                assertEquals(allowed, plan.allowCalls)
                val policy = original.forSleep(plan)
                assertEquals(if (allowed) 24 else 0, policy.categories and 24)
                assertEquals(if (sdk >= 28) 32 else 0, policy.categories and 32)
                assertEquals(0, policy.calls)
                assertEquals(original.visual, policy.visual)
                assertEquals(2, original.calls)
            }
        }
    }

    @Test
    fun onlyVerifiedRestorationClearsBackupAndFilterIsAttemptedEvenOnPolicyFailure() {
        var applied = original.forSleep(SleepNativeZenPolicy(34, true))
        var filter = 0
        var cleared = false
        fun restore(writer: (SleepZenBackup) -> Unit) =
            original.restoreVerified(writer, { filter = it }, { applied }, { cleared = true })
        assertTrue(runCatching { restore { throw SecurityException() } }.isFailure)
        assertEquals(original.filter, filter)
        assertFalse(cleared)
        assertTrue(runCatching { restore {} }.isFailure)
        assertFalse(cleared)
        restore { applied = it }
        assertTrue(cleared)
        assertEquals(original, applied)
    }

    @Test
    fun lockAndActiveScheduleCannotBeWeakenedButUnlockedCallsUpdateLive() {
        val defaults = SleepModeConfig()
        assertTrue(defaults.nativeZenEnabled)
        assertFalse(defaults.shizukuFreezeEnabled)
        val locked = defaults.copy(lockEndTime = 20, shizukuFreezeEnabled = true)
        assertNull(SleepNativeZenPolicy.edit(locked, 19, zen = false))
        assertNull(SleepNativeZenPolicy.edit(locked, 19, freeze = false))
        assertNull(SleepNativeZenPolicy.edit(locked, 19, calls = false))
        assertFalse(SleepNativeZenPolicy.edit(locked, 20, freeze = false)!!.shizukuFreezeEnabled)
        val active = locked.copy(activeStartEpochMs = 10, activeEndEpochMs = 100)
        assertFalse(SleepModePolicy.canEndManually(active, 100, 19))
        assertFalse(SleepModePolicy.canEndManually(active, 101, 21))
        assertFalse(SleepModePolicy.canEndManually(active, 100, 100))
        assertTrue(SleepModePolicy.canEndManually(active, 100, 20))
        assertNull(SleepNativeZenPolicy.edit(active, 25, zen = false))
        assertNull(SleepNativeZenPolicy.edit(active, 25, freeze = false))
        assertEquals(active.copy(allowPhoneCalls = false), SleepNativeZenPolicy.edit(active, 25, calls = false))
    }
}
