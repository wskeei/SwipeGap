package io.github.wskeei.swipegap.ui

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardFrontendContractTest {
    @Test
    fun usageGuardPageSupportsDailyQuotasAndAllLockPresets() {
        val src = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/UsageGuardPage.kt").readText()
        assertTrue(src.contains("UsageGuardLockPolicy.LockPreset.TODAY_END"))
        assertTrue(src.contains("UsageGuardLockPolicy.LockPreset.ONE_WEEK"))
        assertTrue(src.contains("UsageGuardLockPolicy.LockPreset.ONE_MONTH"))
        assertTrue(src.contains("UsageGuardLockPolicy.LockPreset.CUSTOM"))
        assertTrue(src.contains("vm.updateDefaultDailyLimits("))
        assertTrue(src.contains("vm.saveAppQuota("))
        assertTrue(src.contains("vm.lockGlobal("))
        assertTrue(src.contains("vm.lockApp("))
        assertTrue(src.contains("enabledRuleUsageConfigsFlow"))
        assertTrue(src.contains("record.isRuleTarget"))
    }

    @Test
    fun focusLockPageReplacesBulkFullScreenInterceptWithRuleUsageRequestConfig() {
        val src = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/FocusLockPage.kt").readText()
        assertTrue(src.contains("fun RuleUsageRequestSheet("))
        assertTrue(src.contains("vm.updateRuleUsageRequestConfig("))
        assertTrue(src.contains("vm.batchUpdateRuleUsageRequestConfig("))
        assertFalse(src.contains("fun MindfulPauseSheet("))
        assertFalse(src.contains("vm.batchUpdateInterceptConfig("))
    }

    @Test
    fun requestOverlayHandlesQuotaExhaustionAndRuleCancelWithoutForcingHome() {
        val src = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/service/UsageGuardRequestOverlayService.kt",
        ).readText()
        assertTrue(src.contains("UsageQuotaStatusPanel("))
        assertTrue(src.contains("UsageQuotaExhaustedPanel("))
        assertTrue(src.contains("UsageGuardQuotaPolicy.availableQuickDurations("))
        assertTrue(src.contains("UsageGuardQuotaPolicy.checkRequestedDuration("))
        assertTrue(src.contains("if (!isRuleRequest)"))
        assertTrue(src.contains("A11yRuleEngine.performActionHome()"))
    }

    @Test
    fun aGrantSkipsOnlyTheMatchingGroupAndTheOverlayRefreshesOnDayChange() {
        val engine = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/a11y/A11yRuleEngine.kt").readText()
        val grantedBranch = engine.substringAfter("UsageGuardEngine.isRuleTemporarilyAllowed(")
            .substringBefore("if (!effective")
        assertTrue(grantedBranch.contains("continue"))
        assertFalse(grantedBranch.contains("return"))
        val overlay = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/service/UsageGuardRequestOverlayService.kt",
        ).readText()
        assertTrue(overlay.substringAfter("while (isActive)").substringBefore("delay(1_000L)")
            .contains("refreshQuotaForLocalDay(nowEpochMs)"))
    }

    private fun sourceFile(relativePath: String): File {
        var directory = File(System.getProperty("user.dir"))
        repeat(6) {
            val candidate = File(directory, relativePath)
            if (candidate.isFile) return candidate
            directory = directory.parentFile ?: return File(relativePath)
        }
        return File(relativePath)
    }
}
