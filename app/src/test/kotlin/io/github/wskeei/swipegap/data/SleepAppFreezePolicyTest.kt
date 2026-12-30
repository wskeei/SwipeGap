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
        val prepared = SleepFreezeLedger().prepare(setOf("test.a", "test.b", "test.c"), 10, 100)
        val persisted = Json.decodeFromString<SleepFreezeLedger>(Json.encodeToString(prepared))
        assertEquals(prepared, persisted)
        assertTrue(persisted.suspendedPackages.isEmpty())
        val partial = persisted.verified(setOf("test.a", "unrelated"), setOf("test.c"))
        assertEquals(setOf("test.a"), partial.suspendedPackages)
        assertEquals(setOf("test.b"), partial.inFlight)
        val merged = partial.prepare(setOf("test.a", "test.d"), 20, 100)
            .verified(setOf("test.d", "test.b"), emptySet())
        assertEquals(10L, merged.suspendedAtEpochMs)
        assertEquals(100L, merged.expectedExitEpochMs)
        val remaining = merged.verified(setOf("test.b"), setOf("test.a", "test.d"))
        assertEquals(setOf("test.b"), remaining.outstanding)
        assertEquals(remaining, remaining.verified(emptySet(), setOf("test.d")))
        assertEquals(SleepFreezeLedger(), remaining.verified(emptySet(), setOf("test.b")))
    }
}
