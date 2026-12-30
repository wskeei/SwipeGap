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
        assertFalse(SleepModePolicy.canEndManually(active, 10, 100, 19))
        assertFalse(SleepModePolicy.canEndManually(active, 10, 101, 21))
        assertFalse(SleepModePolicy.canEndManually(active, 10, 100, 100))
        assertTrue(SleepModePolicy.canEndManually(active, 10, 100, 20))
        assertFalse(SleepModePolicy.canEndManually(active, 11, 100, 21))
        assertNull(SleepNativeZenPolicy.edit(active, 25, zen = false))
        assertNull(SleepNativeZenPolicy.edit(active, 25, freeze = false))
        assertEquals(active.copy(allowPhoneCalls = false), SleepNativeZenPolicy.edit(active, 25, calls = false))
    }
    @Test
    fun rollbackPreservesExternallyChangedSettingsAndHandlesPartialWrites() {
        val start = original.copy(filter = 1)
        val first = start.forSleep(SleepNativeZenPolicy(34, true))
        val next = start.forSleep(SleepNativeZenPolicy(34, false))
        val transaction = SleepZenRecovery(start, next, first)
        assertEquals(start, transaction.restoreTarget(next))
        assertEquals(start, transaction.restoreTarget(first))
        assertEquals(start, transaction.restoreTarget(next.copy(filter = start.filter)))
        assertEquals(start, transaction.restoreTarget(start.copy(filter = next.filter)))
        assertEquals(start.copy(filter = 3), transaction.restoreTarget(next.copy(filter = 3)))
        assertNull(transaction.restoreTarget(next.copy(visual = 999)))
        val editedAndOff = next.copy(filter = start.filter, visual = 999)
        assertEquals(editedAndOff, transaction.restoreTarget(editedAndOff))
        assertFalse(transaction.canUpdate(first))
        assertTrue(transaction.canUpdate(next))
    }

    @Test
    fun failedRecoveryKeepsRetryEvenAfterSessionEndsAndClosedSessionCannotRemount() {
        assertEquals(0L, SleepRecoverySchedule.next(0, 100, false))
        assertEquals(900100L, SleepRecoverySchedule.next(0, 100, true))
        assertEquals(200L, SleepRecoverySchedule.next(200, 100, true))
        val session = SleepModeConfig(activeStartEpochMs = 10, activeEndEpochMs = 200)
        val closed = SleepNativeEndedSession(10, 200, 50)
        assertTrue(closed.matches(session))
        assertFalse(closed.matches(session.copy(activeStartEpochMs = 11)))
    }
    @Test
    fun onlyExactMountedLocalSessionCanAuthorizeNativeRestrictions() {
        val session = SleepModeConfig(activeStartEpochMs = 10, activeEndEpochMs = 100)
        val authorization = SleepNativeSessionAuthorization(10, 100)
        assertTrue(authorization.matches(session, 50))
        assertFalse(authorization.matches(session.copy(activeStartEpochMs = 20), 50))
        assertFalse(authorization.matches(session.copy(activeEndEpochMs = 120), 50))
        assertFalse(authorization.matches(session, 100))
    }
}
