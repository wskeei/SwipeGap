package io.github.wskeei.swipegap.data

import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class SleepAppFreezePolicyTest {
    @Test
    fun systemUpdatedSelfPhoneAndDynamicRolesNeverEnterBatches() {
        val roles = setOf("test.phone", "test.sms", "test.home", "test.ime", "test.wake", "test.a11y")
        fun eligible(name: String, system: Boolean = false, updated: Boolean = false) =
            SleepAppFreezePolicy.eligible(name, "test.self", system, updated, roles)
        assertTrue(eligible("test.social"))
        assertFalse(eligible("test.social", system = true))
        assertFalse(eligible("test.social", updated = true))
        for (name in roles + setOf(
            "test.self", "moe.shizuku.privileged.api", "rikka.sui", "com.android.server.telecom",
            "com.android.incallui", "com.google.android.dialer", "com.android.dialer", "com.android.phone",
            "com.android.emergency", "com.android.deskclock", "test.alarm", "test.clock",
            "", "test.app;echo", "test.app\ncommand", "--user",
        )) assertFalse(name, eligible(name))
    }

    @Test
    fun crashPartialSuccessDuplicateAndUnknownReadbackAreRecoverable() {
        val installed = SleepFreezeIdentity(1234, 5)
        val token = "12345678-1234-1234-1234-123456789abc"
        val prepared = SleepFreezeLedger().prepare(
            listOf("test.a", "test.b", "test.c").associateWith { installed }, 10, 100, token, 2000, 0,
        )
        val persisted = Json.decodeFromString<SleepFreezeLedger>(Json.encodeToString(prepared))
        assertEquals(prepared, persisted)
        assertTrue(persisted.suspendedPackages.isEmpty())
        assertTrue(persisted.matchesOwner(2000, 0))
        assertFalse(persisted.matchesOwner(0, 0))
        assertFalse(persisted.matchesOwner(2000, 10))
        assertTrue(persisted.owns("test.a", installed, token))
        assertFalse(persisted.owns("test.a", installed.copy(firstInstallTime = 7), token))
        assertFalse(persisted.owns("test.a", installed, "other-owner"))
        assertFalse(persisted.owns("test.a", installed, null))
        val partial = persisted.verified(setOf("test.a", "unrelated"), setOf("test.c"))
        assertEquals(setOf("test.a"), partial.suspendedPackages)
        assertEquals(setOf("test.b"), partial.inFlight)
        val merged = partial.prepare(mapOf("test.a" to installed, "test.d" to installed), 20, 100, token, 2000, 0)
            .verified(setOf("test.d", "test.b"), emptySet())
        assertEquals(10L, merged.suspendedAtEpochMs)
        assertEquals(100L, merged.expectedExitEpochMs)
        val remaining = merged.verified(setOf("test.b"), setOf("test.a", "test.d"))
        assertEquals(setOf("test.b"), remaining.outstanding)
        assertEquals(remaining, remaining.verified(emptySet(), setOf("test.d")))
        assertEquals(SleepFreezeLedger(), remaining.verified(emptySet(), setOf("test.b")))
    }
    @Test
    fun onlyEnabledWholeAppRulesAndEnabledGroupMembersAreCandidates() {
        fun rule(id: String, type: Int = BlockTimeRule.TARGET_TYPE_APP, enabled: Boolean = true) =
            BlockTimeRule(targetType = type, targetId = id, startTime = "22:00",
                endTime = "06:00", daysOfWeek = "1", enabled = enabled)
        val group = AppGroup(id = 1, name = "social", appIds = "[\"test.social\",\"test.game\"]")
        val disabled = AppGroup(id = 2, name = "disabled", appIds = "[\"test.bank\"]", enabled = false)
        assertEquals(setOf("test.video", "test.social", "test.game"),
            SleepAppFreezePolicy.configuredApps(listOf(
                rule("test.video"), rule("test.health", enabled = false),
                rule("1", BlockTimeRule.TARGET_TYPE_GROUP), rule("2", BlockTimeRule.TARGET_TYPE_GROUP),
            ), listOf(group, disabled)))
    }
}
