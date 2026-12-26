package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.store.SettingsStore
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardConfigurationReconcilerTest {
    @Test
    fun reminderChangesReconcileOncePerEffectiveValue() {
        var calls = 0
        val reconciler = UsageGuardConfigurationReconciler { calls++ }
        val base = settings(true)
        for (settings in listOf(
            base, base.copy(usageGuardIntentReminderMode = 2),
            base.copy(usageGuardIntentReminderIntervalMinutes = 3),
            base.copy(usageGuardIntentReminderStyle = 1),
            base.copy(usageGuardIntentReminderOnReturn = false),
            base.copy(usageGuardIntentReminderAutoDismissSeconds = 12),
        )) {
            repeat(2) { reconciler.accept(UsageGuardRuntimeConfiguration.from(settings, emptyList())) }
        }
        assertEquals(6, calls)
    }

    @Test
    fun windowChangesTriggerReconciliationOncePerSnapshot() {
        var calls = 0
        val reconciler = UsageGuardConfigurationReconciler { calls++ }
        val window = UsageGuardRequestWindowPolicy.AllowedRequestWindow("12:00", "13:00")
        val settings = settings(true)
        val defaults = settings.copy(usageGuardDefaultAllowedRequestWindows = listOf(window))
        val app = UsageGuardAppProfile("example")
        val custom = app.copy(requestWindowMode = UsageGuardRequestWindowPolicy.WINDOW_MODE_CUSTOM)
        val configured = custom.copy(allowedRequestWindowsJson = UsageGuardRequestWindowPolicy.encodeWindows(listOf(window)))
        reconciler.accept(UsageGuardRuntimeConfiguration.from(settings, listOf(app)))
        for (profile in listOf(app, custom, configured, configured.copy(updatedAt = 0))) {
            reconciler.accept(UsageGuardRuntimeConfiguration.from(defaults, listOf(profile)))
        }
        assertEquals(4, calls)
        assertEquals(listOf(window), configured.allowedRequestWindows)
    }

    @Test
    fun firstPersistedSnapshotTriggersCurrentAppReconciliation() {
        val reasons = mutableListOf<String>()
        val reconciler = UsageGuardConfigurationReconciler { reasons += it }
        val configuration = UsageGuardRuntimeConfiguration.from(
            settings(usageGuardEnabled = true),
            listOf(
                UsageGuardAppProfile(
                    appId = "com.example.reader",
                    selectedTarget = true,
                ),
            ),
        )

        reconciler.accept(configuration)

        assertEquals(listOf("usage-guard-configuration-updated"), reasons)
    }

    @Test
    fun semanticallyUnchangedSnapshotDoesNotReconcileAgain() {
        val reasons = mutableListOf<String>()
        val reconciler = UsageGuardConfigurationReconciler { reasons += it }
        val first = UsageGuardRuntimeConfiguration.from(
            settings(usageGuardEnabled = true),
            listOf(
                UsageGuardAppProfile(
                    appId = "com.example.reader",
                    selectedTarget = true,
                    updatedAt = 10L,
                ),
            ),
        )
        val sameSemantics = UsageGuardRuntimeConfiguration.from(
            settings(usageGuardEnabled = true),
            listOf(
                UsageGuardAppProfile(
                    appId = "com.example.reader",
                    selectedTarget = true,
                    updatedAt = 20L,
                ),
            ),
        )

        reconciler.accept(first)
        reconciler.accept(sameSemantics)

        assertEquals(1, reasons.size)
    }

    @Test
    fun settingOrProfileChangesTriggerReconciliation() {
        val reasons = mutableListOf<String>()
        val reconciler = UsageGuardConfigurationReconciler { reasons += it }
        val profile = UsageGuardAppProfile(
            appId = "com.example.reader",
        )

        reconciler.accept(
            UsageGuardRuntimeConfiguration.from(
                settings(usageGuardEnabled = false),
                listOf(profile),
            )
        )
        reconciler.accept(
            UsageGuardRuntimeConfiguration.from(
                settings(usageGuardEnabled = true),
                listOf(profile),
            )
        )
        reconciler.accept(
            UsageGuardRuntimeConfiguration.from(
                settings(usageGuardEnabled = true),
                listOf(profile.copy(selectedTarget = true)),
            )
        )
        reconciler.accept(
            UsageGuardRuntimeConfiguration.from(
                settings(usageGuardEnabled = true),
                listOf(profile.copy(selectedTarget = true, globalWhitelist = true)),
            )
        )
        reconciler.accept(
            UsageGuardRuntimeConfiguration.from(
                settings(usageGuardEnabled = true),
                listOf(
                    profile.copy(
                        selectedTarget = true,
                        globalWhitelist = true,
                        grantMode = UsageGuardPolicy.GRANT_MODE_STRICT,
                    )
                ),
            )
        )

        assertEquals(5, reasons.size)
        assertTrue(reasons.all { it == "usage-guard-configuration-updated" })
    }

    @Test
    fun snapshotSortsProfilesAndOmitsPersistenceTimestamp() {
        val snapshot = UsageGuardRuntimeConfiguration.from(
            settings(
                usageGuardEnabled = true,
                usageGuardScopeMode = UsageGuardPolicy.SCOPE_GLOBAL_EXCEPT_WHITELIST,
                usageGuardDefaultGrantMode = UsageGuardPolicy.GRANT_MODE_STRICT,
            ),
            listOf(
                UsageGuardAppProfile(
                    appId = "com.example.z",
                    updatedAt = 200L,
                ),
                UsageGuardAppProfile(
                    appId = "com.example.a",
                    globalWhitelist = true,
                    grantMode = UsageGuardPolicy.GRANT_MODE_STRICT,
                    updatedAt = 100L,
                ),
            ),
        )

        assertEquals(true, snapshot.enabled)
        assertEquals(UsageGuardPolicy.SCOPE_GLOBAL_EXCEPT_WHITELIST, snapshot.scopeMode)
        assertEquals(UsageGuardPolicy.GRANT_MODE_STRICT, snapshot.defaultGrantMode)
        assertEquals(listOf("com.example.a", "com.example.z"), snapshot.profiles.map { it.appId })
    }

    private fun settings(
        usageGuardEnabled: Boolean,
        usageGuardScopeMode: Int = UsageGuardPolicy.SCOPE_SELECTED_ONLY,
        usageGuardDefaultGrantMode: Int = UsageGuardPolicy.GRANT_MODE_RESUMABLE,
    ): SettingsStore = SettingsStore(
        actionToast = "",
        customNotifTitle = "",
        updateChannel = 0,
        usageGuardEnabled = usageGuardEnabled,
        usageGuardScopeMode = usageGuardScopeMode,
        usageGuardDefaultGrantMode = usageGuardDefaultGrantMode,
    )

    @Test
    fun quotaChangesReconcileOncePerEffectiveSnapshot() {
        var calls = 0
        val reconciler = UsageGuardConfigurationReconciler { calls++ }
        val original = settings(usageGuardEnabled = true)
        val profile = UsageGuardAppProfile("example")
        for (s in listOf(original, original.copy(usageGuardDefaultDailyMaxMinutes = 5),
                original.copy(usageGuardDefaultDailyMaxRequests = 2))) {
            for (p in listOf(profile, profile.copy(dailyMaxMinutes = 4), profile.copy(dailyMaxRequests = 1))) {
                repeat(2) { reconciler.accept(UsageGuardRuntimeConfiguration.from(s, listOf(p))) }
            }
        }
        assertEquals(9, calls)
    }
}
