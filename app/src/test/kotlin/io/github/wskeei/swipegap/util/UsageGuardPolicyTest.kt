package io.github.wskeei.swipegap.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardPolicyTest {
    @Test
    fun selectedScopeOnlyProtectsSelectedApps() {
        val selectedProfile = UsageGuardPolicy.AppProfileSnapshot(
            appId = "com.example.chat",
            selectedTarget = true,
            globalWhitelist = false,
            grantMode = UsageGuardPolicy.GRANT_MODE_RESUMABLE,
        )

        assertTrue(
            UsageGuardPolicy.shouldProtectApp(
                enabled = true,
                scopeMode = UsageGuardPolicy.SCOPE_SELECTED_ONLY,
                appProfile = selectedProfile,
            )
        )
        assertFalse(
            UsageGuardPolicy.shouldProtectApp(
                enabled = true,
                scopeMode = UsageGuardPolicy.SCOPE_SELECTED_ONLY,
                appProfile = null,
            )
        )
    }

    @Test
    fun globalScopeProtectsNonWhitelistedApps() {
        val whitelistedProfile = UsageGuardPolicy.AppProfileSnapshot(
            appId = "com.example.bank",
            selectedTarget = false,
            globalWhitelist = true,
            grantMode = UsageGuardPolicy.GRANT_MODE_STRICT,
        )

        assertFalse(
            UsageGuardPolicy.shouldProtectApp(
                enabled = true,
                scopeMode = UsageGuardPolicy.SCOPE_GLOBAL_EXCEPT_WHITELIST,
                appProfile = whitelistedProfile,
            )
        )
        assertTrue(
            UsageGuardPolicy.shouldProtectApp(
                enabled = true,
                scopeMode = UsageGuardPolicy.SCOPE_GLOBAL_EXCEPT_WHITELIST,
                appProfile = null,
            )
        )
    }

    @Test
    fun requestValidationRequiresTagReasonAndPositiveDuration() {
        val invalid = UsageGuardPolicy.validateRequest(
            selectedTags = emptyList(),
            reason = "太短",
            minReasonLength = 6,
            requestedDurationMinutes = 0,
        )

        assertFalse(invalid.accepted)

        val valid = UsageGuardPolicy.validateRequest(
            selectedTags = listOf("查资料"),
            reason = "查资料准备今晚的演讲",
            minReasonLength = 6,
            requestedDurationMinutes = 15,
        )

        assertTrue(valid.accepted)
    }

    @Test
    fun ruleIdentityAndDisplayAreIndependentOfPackageLabel() {
        val p = UsageGuardPolicy
        assertEquals("rule:-2::7", p.ruleTargetKey(-2, null, 7))
        assertEquals("rule:1:example:3", p.ruleTargetKey(1, "example", 3))
        assertEquals(UsageGuardPolicy.RuleTargetKey(-2L, "", 7), p.parseRuleTargetKey("rule:-2::7"))
        assertEquals(UsageGuardPolicy.RuleTargetKey(1L, "example", 3), p.parseRuleTargetKey("rule:1:example:3"))
        assertEquals(null, p.parseRuleTargetKey("example"))
        assertEquals(null, p.parseRuleTargetKey("rule:bad:example:3"))
        assertEquals(null, p.parseRuleTargetKey("rule:1:example"))
        assertEquals(true, p.isRuleTargetKey("rule:1::3"))
        assertEquals(false, p.isRuleTargetKey("example"))
        assertEquals("Chat · Feed", p.formatRuleDisplayName("Chat", "Feed"))
        assertEquals("Chat Feed", p.formatRuleDisplayName("Chat", "Chat Feed"))
        assertEquals("Chat", p.formatRuleDisplayName("Chat", ""))
        assertEquals(0, p.resolveGrantMode(-1, 0))
        assertEquals(1, p.resolveGrantMode(1, 0))
    }
}
