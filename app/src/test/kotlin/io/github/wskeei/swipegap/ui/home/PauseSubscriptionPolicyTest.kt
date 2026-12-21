package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.AppRulePreset
import io.github.wskeei.swipegap.data.ConstraintConfig
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import io.github.wskeei.swipegap.util.LOCAL_HTTP_SUBS_ID
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PauseSubscriptionPolicyTest {

    @Test
    fun sourceKind_distinguishesLocalTemporaryAndRemote() {
        assertEquals(SubscriptionSourceKind.Local, PauseSubscriptionPolicy.sourceKind(LOCAL_SUBS_ID))
        assertEquals(SubscriptionSourceKind.TemporaryHttp, PauseSubscriptionPolicy.sourceKind(LOCAL_HTTP_SUBS_ID))
        assertEquals(SubscriptionSourceKind.Remote, PauseSubscriptionPolicy.sourceKind(0L))
        assertEquals(SubscriptionSourceKind.Remote, PauseSubscriptionPolicy.sourceKind(517L))
    }

    @Test
    fun appDisableHonorsParentAndChildLocksButNotOtherApplications() {
        val child = ConstraintConfig(targetType = ConstraintConfig.TYPE_RULE_GROUP, subsId = 3, appId = "a", groupKey = 1, lockEndTime = 11)
        fun blocked(vararg locks: ConstraintConfig) = PauseSubscriptionPolicy.appDisableLocked(3, "a", locks.toList(), 10)
        assertTrue(blocked(child))
        assertTrue(blocked(child.copy(targetType = ConstraintConfig.TYPE_SUBSCRIPTION, appId = null)))
        assertTrue(blocked(child.copy(targetType = ConstraintConfig.TYPE_APP, groupKey = null)))
        assertFalse(blocked(child.copy(appId = "b"), child.copy(subsId = 4), child.copy(lockEndTime = 10)))
    }

    @Test
    fun deletionGuard_protectsLocalAndLockedSubscriptions() {
        val locked = setOf(10L, 20L)
        assertFalse(PauseSubscriptionPolicy.canSelectForDeletion(LOCAL_SUBS_ID, locked))
        assertFalse(PauseSubscriptionPolicy.canSelectForDeletion(10L, locked))
        assertTrue(PauseSubscriptionPolicy.canSelectForDeletion(LOCAL_HTTP_SUBS_ID, locked))
        assertTrue(PauseSubscriptionPolicy.canSelectForDeletion(30L, locked))

        assertEquals(
            setOf(LOCAL_HTTP_SUBS_ID, 30L),
            PauseSubscriptionPolicy.deletableSelection(
                selectedIds = setOf(LOCAL_SUBS_ID, LOCAL_HTTP_SUBS_ID, 10L, 30L),
                lockedSubsIds = locked,
            ),
        )
    }

    @Test
    fun availableDetailTabs_hidesGlobalTabForRemoteSubscriptionWithoutGlobalRules() {
        assertEquals(
            listOf(SubscriptionDetailTab.Apps, SubscriptionDetailTab.Protected),
            PauseSubscriptionPolicy.availableDetailTabs(hasGlobalRules = false, isLocal = false),
        )
        assertEquals(
            listOf(SubscriptionDetailTab.Apps, SubscriptionDetailTab.GlobalRules, SubscriptionDetailTab.Protected),
            PauseSubscriptionPolicy.availableDetailTabs(hasGlobalRules = true, isLocal = false),
        )
        assertEquals(
            listOf(SubscriptionDetailTab.Apps, SubscriptionDetailTab.GlobalRules, SubscriptionDetailTab.Protected),
            PauseSubscriptionPolicy.availableDetailTabs(hasGlobalRules = false, isLocal = true),
        )
    }

    @Test
    fun evaluateProtectionSummary_aggregatesActiveLocksAndUsageRequestsIgnoringExpired() {
        val now = 10_000L
        val constraints = listOf(
            // Expired subscription lock should be ignored
            ConstraintConfig(targetType = ConstraintConfig.TYPE_SUBSCRIPTION, subsId = 1L, lockEndTime = 9_999L),
            // Exact boundary expiry should be ignored
            ConstraintConfig(targetType = ConstraintConfig.TYPE_APP, subsId = 1L, appId = "com.expired", lockEndTime = 10_000L),
            // Active locks on subsId = 1L
            ConstraintConfig(targetType = ConstraintConfig.TYPE_SUBSCRIPTION, subsId = 1L, lockEndTime = 20_000L),
            ConstraintConfig(targetType = ConstraintConfig.TYPE_APP, subsId = 1L, appId = "com.a", lockEndTime = 25_000L),
            ConstraintConfig(targetType = ConstraintConfig.TYPE_APP, subsId = 1L, appId = "com.a", lockEndTime = 22_000L), // duplicate app
            ConstraintConfig(targetType = ConstraintConfig.TYPE_RULE_GROUP, subsId = 1L, appId = "com.a", groupKey = 1, lockEndTime = 30_000L),
            ConstraintConfig(targetType = ConstraintConfig.TYPE_RULE_GROUP, subsId = 1L, appId = null, groupKey = 2, lockEndTime = 18_000L),
            // Other subscription should not pollute summary
            ConstraintConfig(targetType = ConstraintConfig.TYPE_SUBSCRIPTION, subsId = 2L, lockEndTime = 99_999L),
        )
        val requests = listOf(
            RuleUsageRequestConfig(subsId = 1L, appId = "com.a", groupKey = 1, enabled = true),
            RuleUsageRequestConfig(subsId = 1L, appId = "com.a", groupKey = 2, enabled = false),
            RuleUsageRequestConfig(subsId = 1L, appId = "", groupKey = 7, enabled = true),
            RuleUsageRequestConfig(subsId = 2L, appId = "com.b", groupKey = 1, enabled = true),
        )

        val summary = PauseSubscriptionPolicy.evaluateProtectionSummary(
            subsId = 1L,
            constraints = constraints,
            usageRequests = requests,
            now = now,
        )

        assertTrue(summary.isSubscriptionLocked)
        assertTrue(summary.hasAnyActiveLock)
        assertEquals(20_000L, summary.subscriptionLockEndTime)
        assertEquals(1, summary.lockedAppCount)
        assertEquals(2, summary.lockedRuleCount)
        assertEquals(2, summary.usageRequestRuleCount)
        assertEquals(30_000L, summary.maxActiveLockEndTime)
    }

    @Test
    fun matchesSearch_handlesBlankCaseInsensitiveAndNulls() {
        assertTrue(PauseSubscriptionPolicy.matchesSearch("", null))
        assertTrue(PauseSubscriptionPolicy.matchesSearch("   ", "WeChat"))
        assertTrue(PauseSubscriptionPolicy.matchesSearch("wechat", null, "com.tencent.mm", "WeChat Channels"))
        assertFalse(PauseSubscriptionPolicy.matchesSearch("taobao", "WeChat", "com.tencent.mm"))
    }

    @Test
    fun groupBuiltInPresets_preservesOrderAndCountsInstalledPresets() {
        val installed = setOf(
            AppRulePreset.Channels.appId to AppRulePreset.Channels.key,
            AppRulePreset.AlipayGold.appId to AppRulePreset.AlipayGold.key,
            AppRulePreset.AlipayStock.appId to AppRulePreset.AlipayStock.key,
        )
        val groups = PauseSubscriptionPolicy.groupBuiltInPresets(installed)

        assertEquals(AppRulePreset.entries.size, groups.sumOf { it.totalCount })
        assertEquals(3, groups.sumOf { it.installedCount })

        val wechatGroup = groups.first { it.appId == AppRulePreset.Channels.appId }
        assertEquals(2, wechatGroup.totalCount)
        assertEquals(1, wechatGroup.installedCount)

        val alipayGroup = groups.first { it.appId == AppRulePreset.AlipayGold.appId }
        assertEquals(5, alipayGroup.totalCount)
        assertEquals(2, alipayGroup.installedCount)
    }

    @Test
    fun extractClipboardUrl_extractsValidHttpLinksAndRejectsNoise() {
        assertEquals(
            "https://example.com/sub.json5",
            PauseSubscriptionPolicy.extractClipboardUrl("  https://example.com/sub.json5  "),
        )
        assertEquals(
            "http://127.0.0.1:8080/subs.json",
            PauseSubscriptionPolicy.extractClipboardUrl("订阅链接:\nhttp://127.0.0.1:8080/subs.json 分享"),
        )
        assertNull(PauseSubscriptionPolicy.extractClipboardUrl(""))
        assertNull(PauseSubscriptionPolicy.extractClipboardUrl("not a url"))
        assertNull(PauseSubscriptionPolicy.extractClipboardUrl("https://"))
    }
}
