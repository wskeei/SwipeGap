package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.ConstraintConfig
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import org.junit.Assert.*
import org.junit.Test

class FocusLockVmRuleUsageRequestTest {
    private val app = RuleUsageRequestConfig(subsId = 1, appId = "example", groupKey = 2)
    private val global = app.copy(appId = "")
    private val parent = ConstraintConfig(targetType = ConstraintConfig.TYPE_APP, subsId = 1,
        appId = "example", lockEndTime = 10)

    @Test
    fun batchSkipsOnlyAffectedTargetsAndNormalizesGlobalIds() {
        fun allowed(lock: ConstraintConfig) = listOf(app, global).filter {
            FocusLockVm.canSaveRequest(it, it.copy(enabled = true), 0, listOf(lock), 5)
        }
        assertEquals(listOf(global), allowed(parent))
        assertEquals(listOf(app), allowed(parent.copy(targetType = ConstraintConfig.TYPE_RULE_GROUP, appId = null, groupKey = 2)))
        assertTrue(allowed(parent.copy(targetType = ConstraintConfig.TYPE_SUBSCRIPTION)).isEmpty())
        assertEquals(2, allowed(parent.copy(lockEndTime = 5)).size)
        assertEquals(2, allowed(parent.copy(subsId = 2)).size)
    }

    @Test
    fun singleUpdateChecksGlobalAndParentLocksAgainstCurrentRow() {
        val current = app.copy(enabled = true, dailyMaxRequests = 2)
        assertFalse(FocusLockVm.canSaveRequest(current, current.copy(dailyMaxRequests = 3), 10, emptyList(), 5))
        assertTrue(FocusLockVm.canSaveRequest(current, current.copy(dailyMaxRequests = 1), 10, listOf(parent), 5))
        assertTrue(FocusLockVm.canSaveRequest(current, app, 10, listOf(parent), 5))
        assertNotNull(FocusLockVm::updateRuleUsageRequestConfig)
        assertNotNull(FocusLockVm::batchUpdateRuleUsageRequestConfig)
    }

    @Test
    fun strictInheritedModeCannotBeRelaxedUnderParentLock() {
        val current = app.copy(enabled = true)
        assertFalse(FocusLockVm.canSaveRequest(current, current.copy(grantMode = 1), 0, listOf(parent), 5, 0))
        assertTrue(FocusLockVm.canSaveRequest(current, current.copy(dailyMaxMinutes = 5), 0, listOf(parent), 5, 0))
    }
}
