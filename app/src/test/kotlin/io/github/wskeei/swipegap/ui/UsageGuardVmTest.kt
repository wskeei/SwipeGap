package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.store.intentReminder
import io.github.wskeei.swipegap.util.UsageGuardIntentReminderPolicy.ReminderConfig
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.store.SettingsStore
import io.github.wskeei.swipegap.util.UsageGuardUiStatePolicy
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardVmTest {
    @Test
    fun reminderDefaultsAndGlobalLock() {
        val current = SettingsStore(actionToast = "", customNotifTitle = "", updateChannel = 0).intentReminder
        assertEquals(ReminderConfig(), current)
        assertFalse(UsageGuardVm.canSaveReminder(current, current.copy(mode = 0), true))
        assertTrue(UsageGuardVm.canSaveReminder(current, current.copy(mode = 0), false))
        assertTrue(UsageGuardVm.canSaveReminder(current, current.copy(style = 1), true))
    }

    @Test
    fun windowOverridesSurviveProfileCleanup() {
        val profile = UsageGuardAppProfile("example")
        fun retain(value: UsageGuardAppProfile) = UsageGuardVm.shouldRetainProfile(value, profile.grantMode)
        assertFalse(retain(profile))
        assertTrue(retain(profile.copy(allowedRequestWindowsJson = "[]")))
        for (mode in 1..3) assertTrue(retain(profile.copy(requestWindowMode = mode)))
        with(UsageGuardVm) {
            assertTrue(profile.followsWindowDefault())
            assertTrue(profile.copy(requestWindowMode = -1).followsWindowDefault())
            assertFalse(profile.copy(requestWindowMode = UsageGuardRequestWindowPolicy.WINDOW_MODE_CUSTOM)
                .followsWindowDefault())
        }
    }

    @Test
    fun settingsStoreDefaultsIncludeFourDurationOptions() {
        assertEquals(
            UsageGuardUiStatePolicy.defaultDurationOptions,
            SettingsStore(
                actionToast = "",
                customNotifTitle = "",
                updateChannel = 0,
            ).usageGuardDurationOptionsMinutes,
        )
    }

    @Test
    fun activeRecordCloseReasonsStayStable() {
        assertEquals(UsageGuardPolicy.GRANT_MODE_STRICT, 0)
        assertEquals(UsageGuardRecord.END_REASON_EXPIRED, 1)
        assertEquals(UsageGuardRecord.END_REASON_LEFT_APP, 2)
        assertEquals(UsageGuardRecord.END_REASON_HOME_BUTTON, 4)
        assertEquals(UsageGuardRecord.END_REASON_USER_TERMINATED, 5)
    }

    @Test
    fun overrideOnlyProfileIsRetainedWhenGrantModeDiffersFromDefault() {
        val profile = UsageGuardAppProfile(
            appId = "com.example.video",
            selectedTarget = false,
            globalWhitelist = false,
            grantMode = UsageGuardPolicy.GRANT_MODE_STRICT,
        )

        assertTrue(
            UsageGuardVm.shouldRetainProfile(
                profile = profile,
                defaultGrantMode = UsageGuardPolicy.GRANT_MODE_RESUMABLE,
            )
        )
    }

    @Test
    fun overrideOnlyProfileMatchingDefaultCanBeDropped() {
        val profile = UsageGuardAppProfile(
            appId = "com.example.video",
            selectedTarget = false,
            globalWhitelist = false,
            grantMode = UsageGuardPolicy.GRANT_MODE_RESUMABLE,
        )

        assertFalse(
            UsageGuardVm.shouldRetainProfile(
                profile = profile,
                defaultGrantMode = UsageGuardPolicy.GRANT_MODE_RESUMABLE,
            )
        )
    }

    @Test
    fun durationOptionsAlwaysNormalizeToFourPositiveValues() {
        val normalized = UsageGuardUiStatePolicy.normalizeDurationOptions(listOf(5, 0, -1, 25))

        assertEquals(listOf(5, 25, 10, 15), normalized)
    }

    @Test
    fun oppositeGrantModeStillFlipsStrictAndResumable() {
        assertEquals(
            UsageGuardPolicy.GRANT_MODE_STRICT,
            UsageGuardVm.oppositeGrantMode(UsageGuardPolicy.GRANT_MODE_RESUMABLE),
        )
        assertEquals(
            UsageGuardPolicy.GRANT_MODE_RESUMABLE,
            UsageGuardVm.oppositeGrantMode(UsageGuardPolicy.GRANT_MODE_STRICT),
        )
    }

    @Test
    fun modePickerUpdatesOnlyChangedSelectionsInBothDirections() {
        val strict = UsageGuardPolicy.GRANT_MODE_STRICT
        val standard = UsageGuardPolicy.GRANT_MODE_RESUMABLE
        assertEquals(mapOf("add" to strict, "remove" to standard),
            UsageGuardVm.modeOverrideChanges(listOf("keep", "remove"), listOf("keep", "add"), standard))
        assertEquals(emptyMap<String, Int>(),
            UsageGuardVm.modeOverrideChanges(listOf("locked"), listOf("locked"), strict))
    }

    @Test
    fun quotaOrLockRetainsOtherwiseUnusedProfile() {
        val profile = UsageGuardAppProfile("example")
        assertFalse(UsageGuardVm.shouldRetainProfile(profile, profile.grantMode))
        listOf(profile.copy(dailyMaxRequests = 1), profile.copy(dailyMaxMinutes = 5),
            profile.copy(lockEndTime = 1)).forEach {
            assertTrue(UsageGuardVm.shouldRetainProfile(it, profile.grantMode))
        }
    }
}
