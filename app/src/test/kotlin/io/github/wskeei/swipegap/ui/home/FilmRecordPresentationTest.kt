package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SubsConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class FilmRecordPresentationTest {
    private val installedApps = mapOf(
        "com.example.chat" to "Chat",
        "com.example.video" to "Video",
        "com.example.dup1" to "Dupe",
        "com.example.dup2" to "Dupe",
    )

    private fun resolve(
        record: FilmRecord,
        appNames: Map<String, String> = installedApps,
        badgeNames: Map<String, String> = emptyMap(),
        ruleGroupNames: Map<Triple<Long, String, Int>, String> = emptyMap(),
    ): ResolvedFilmRecord = FilmRecordPresentation.resolve(
        record = record,
        appNames = appNames,
        badgeNames = badgeNames,
        ruleGroupNames = ruleGroupNames,
        webTitle = "Web",
        unknownTitle = "Unknown app",
        ruleFallbackTitle = "Subscription rule",
    )

    @Test
    fun appScopedRuleCancellationResolvesTargetAppIconNameAndLocalizedRule() {
        val record = FilmRecord(
            id = 1L,
            atMillis = 1_000L,
            appId = "rule:-2:com.example.chat:4",
            kind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
            minutes = 0,
            targetKey = "usage_guard_cancelled:rule:-2:com.example.chat:4",
            label = "Chat · Old Moments Name",
        )
        val resolved = resolve(
            record = record,
            ruleGroupNames = mapOf(Triple(-2L, "com.example.chat", 4) to "Exit Moments"),
        )
        assertEquals(FilmIconMode.App, resolved.iconMode)
        assertEquals("com.example.chat", resolved.iconAppId)
        assertEquals("Chat", resolved.title)
        assertEquals(FilmEventDescription.RuleBlocked("Exit Moments"), resolved.description)
    }

    @Test
    fun appScopedRuleCancellationFallsBackToSnapshotRuleNameWhenSubscriptionRemoved() {
        val record = FilmRecord(
            id = 2L,
            atMillis = 2_000L,
            appId = "rule:9:com.example.chat:1",
            kind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
            minutes = 0,
            label = "Chat · Block Short Video",
        )
        val resolved = resolve(record)
        assertEquals(FilmIconMode.App, resolved.iconMode)
        assertEquals("com.example.chat", resolved.iconAppId)
        assertEquals("Chat", resolved.title)
        assertEquals(FilmEventDescription.RuleBlocked("Block Short Video"), resolved.description)
    }

    @Test
    fun globalRuleCancellationResolvesUniqueAppAndNeverFallsBackToUnknownApp() {
        val uniqueAppRecord = FilmRecord(
            id = 3L,
            atMillis = 3_000L,
            appId = "rule:5::2",
            kind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
            minutes = 0,
            label = "Video · Skip Feed",
        )
        val uniqueResolved = resolve(uniqueAppRecord)
        assertEquals(FilmIconMode.App, uniqueResolved.iconMode)
        assertEquals("com.example.video", uniqueResolved.iconAppId)
        assertEquals("Video", uniqueResolved.title)
        assertEquals(FilmEventDescription.RuleBlocked("Skip Feed"), uniqueResolved.description)

        val ambiguousRecord = uniqueAppRecord.copy(label = "Dupe · Skip Feed")
        val ambiguousResolved = resolve(ambiguousRecord)
        assertEquals(FilmIconMode.Rule, ambiguousResolved.iconMode)
        assertEquals("", ambiguousResolved.iconAppId)
        assertEquals("Dupe", ambiguousResolved.title)
        assertEquals(FilmEventDescription.RuleBlocked("Skip Feed"), ambiguousResolved.description)

        val unlabeledRecord = uniqueAppRecord.copy(label = "rule:5::2")
        val unlabeledResolved = resolve(unlabeledRecord)
        assertEquals(FilmIconMode.Rule, unlabeledResolved.iconMode)
        assertEquals("Subscription rule", unlabeledResolved.title)
        assertEquals(FilmEventDescription.RuleBlockedGeneric, unlabeledResolved.description)
    }

    @Test
    fun selectorInterceptResolvesAppFromEventKeyAndShowsRuleDescription() {
        val record = FilmRecord(
            id = 4L,
            atMillis = 4_000L,
            appId = "legacy_rule_subject",
            kind = SelfControlAttempt.KIND_SELECTOR_INTERCEPT,
            minutes = 0,
            targetKey = "selector_intercept:v2:12:com.example.chat:${SubsConfig.AppGroupType}:3:key:7",
            label = "Feed Banner",
        )
        val resolved = resolve(
            record = record,
            ruleGroupNames = mapOf(Triple(12L, "com.example.chat", 3) to "Social Feed"),
        )
        assertEquals(FilmIconMode.App, resolved.iconMode)
        assertEquals("com.example.chat", resolved.iconAppId)
        assertEquals("Chat", resolved.title)
        assertEquals(FilmEventDescription.RuleBlocked("Social Feed"), resolved.description)

        val fallback = resolve(
            FilmRecord(
                id = 5L,
                atMillis = 5_000L,
                appId = "com.example.chat",
                kind = SelfControlAttempt.KIND_SELECTOR_INTERCEPT,
                minutes = 0,
            ),
        )
        assertEquals(FilmIconMode.App, fallback.iconMode)
        assertEquals("com.example.chat", fallback.iconAppId)
        assertEquals("Chat", fallback.title)
        assertEquals(FilmEventDescription.SelectorBlocked, fallback.description)
    }

    @Test
    fun grantedRuleRequestIncludesRuleNameWhileRegularEventsKeepExistingCopy() {
        val ruleGranted = resolve(
            record = FilmRecord(
                id = 6L,
                atMillis = 6_000L,
                appId = "com.example.chat",
                kind = FilmRecord.GRANTED,
                minutes = 10,
                targetKey = "rule:-2:com.example.chat:0",
                label = "Chat · Exit Moments",
            ),
        )
        assertEquals(FilmIconMode.App, ruleGranted.iconMode)
        assertEquals("com.example.chat", ruleGranted.iconAppId)
        assertEquals("Chat", ruleGranted.title)
        assertEquals(FilmEventDescription.RuleGranted("Exit Moments", 10), ruleGranted.description)

        val uninstalledAppCancel = resolve(
            record = FilmRecord(
                id = 7L,
                atMillis = 7_000L,
                appId = "com.removed.app",
                kind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                minutes = 0,
                label = "Removed App",
            ),
        )
        assertEquals(FilmIconMode.App, uninstalledAppCancel.iconMode)
        assertEquals("Removed App", uninstalledAppCancel.title)
        assertEquals(FilmEventDescription.Cancelled, uninstalledAppCancel.description)

        val urlBlocked = resolve(
            record = FilmRecord(
                id = 8L,
                atMillis = 8_000L,
                appId = "",
                kind = SelfControlAttempt.KIND_URL_INTERCEPT,
                minutes = 0,
                label = "Sensitive Rule Name Should Not Leak",
            ),
        )
        assertEquals(FilmIconMode.Web, urlBlocked.iconMode)
        assertEquals("Web", urlBlocked.title)
        assertEquals(FilmEventDescription.UrlBlocked, urlBlocked.description)

        val badgeRecord = resolve(
            record = FilmRecord(
                id = -1L,
                atMillis = 9_000L,
                appId = "sample:0",
                kind = SelfControlAttempt.KIND_APP_BLOCKER,
                minutes = 0,
            ),
            badgeNames = mapOf("sample:0" to "Orbit"),
        )
        assertEquals(FilmIconMode.Badge, badgeRecord.iconMode)
        assertEquals("Orbit", badgeRecord.title)
        assertEquals(FilmEventDescription.AppBlocked, badgeRecord.description)
    }
}
