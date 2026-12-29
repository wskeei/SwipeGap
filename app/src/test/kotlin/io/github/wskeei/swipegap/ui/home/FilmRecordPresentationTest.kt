package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.data.toFilmRecord
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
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
        wakeTitle = "Wake up",
        bedTitle = "Bedtime",
        webTitle = "Web",
        unknownTitle = "Unknown app",
        ruleFallbackTitle = "Subscription rule",
    )

    @Test
    fun appScopedRuleCancellationResolvesTargetAppIconNameAndLocalizedRule() {
        val record = FilmRecord(
            id = "1",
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
        assertEquals(FilmEventDescription.RuleCancelled("Exit Moments"), resolved.description)
    }

    @Test
    fun appScopedRuleCancellationFallsBackToSnapshotRuleNameWhenSubscriptionRemoved() {
        val record = FilmRecord(
            id = "2",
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
        assertEquals(FilmEventDescription.RuleCancelled("Block Short Video"), resolved.description)
    }

    @Test
    fun globalRuleCancellationResolvesUniqueAppAndNeverFallsBackToUnknownApp() {
        val uniqueAppRecord = FilmRecord(
            id = "3",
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
        assertEquals(FilmEventDescription.RuleCancelled("Skip Feed"), uniqueResolved.description)

        val ambiguousRecord = uniqueAppRecord.copy(label = "Dupe · Skip Feed")
        val ambiguousResolved = resolve(ambiguousRecord)
        assertEquals(FilmIconMode.Rule, ambiguousResolved.iconMode)
        assertEquals("", ambiguousResolved.iconAppId)
        assertEquals("Dupe", ambiguousResolved.title)
        assertEquals(FilmEventDescription.RuleCancelled("Skip Feed"), ambiguousResolved.description)

        val unlabeledRecord = uniqueAppRecord.copy(label = "rule:5::2")
        val unlabeledResolved = resolve(unlabeledRecord)
        assertEquals(FilmIconMode.Rule, unlabeledResolved.iconMode)
        assertEquals("Subscription rule", unlabeledResolved.title)
        assertEquals(FilmEventDescription.Cancelled, unlabeledResolved.description)
    }

    @Test
    fun selectorInterceptResolvesAppFromEventKeyAndShowsRuleDescription() {
        val record = FilmRecord(
            id = "4",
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
                id = "5",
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
                id = "6",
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
                id = "7",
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
                id = "8",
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
                id = "-1",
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

    @Test
    fun historicalFilmPreservesGroupAndBothSleepMarkersWithoutCountingThemAsBlocks() {
        val date = LocalDate.of(2026, 12, 20)
        val zone = ZoneOffset.UTC
        fun hour(h: Int) = date.atTime(h, 0).toInstant(zone).toEpochMilli()
        val sleep = SleepEstimateDay(
            date, Instant.ofEpochMilli(hour(0)), Instant.ofEpochMilli(hour(7)), SleepEstimateSource.MANUAL, zone,
        )
        val next = sleep.copy(
            wakeDate = date.plusDays(1),
            bedtime = Instant.ofEpochMilli(hour(23)),
            wakeTime = sleep.wakeTime!!.plusSeconds(86400),
        )
        val log = AppBlockerUsageLog(
            id = 1, targetType = 1, targetId = "1", targetLabel = "娱乐", packageName = "com.example.video",
            localDate = date.toString(), windowKey = "test", startedAt = hour(10), endedAt = hour(11),
            durationMs = 3_600_000L,
        )
        fun timeline(source: SleepEstimateSource) = AttentionTimelinePolicy.buildDailyTimeline(
            date, zone, hour(23) + 86400000L, emptyList(), emptyList(), emptyList(),
            appBlockerUsageLogs = listOf(log), sleepDay = sleep.copy(source = source), nextSleepDay = next.copy(source = source),
        )
        val day = timeline(SleepEstimateSource.MANUAL)
        val rows = day.entries.map { it.toFilmRecord() }
        assertEquals(listOf(hour(0), day.wakeTimeAt, hour(10), day.bedtimeAt), rows.map { it.atMillis })
        assertEquals(listOf("Bedtime", "Wake up", "娱乐", "Bedtime"), rows.map { resolve(it).title })
        assertEquals(day.entries[2].title, resolve(rows[2]).title)
        assertEquals("com.example.video", resolve(rows[2]).iconAppId)
        assertEquals(day.sleepDurationMs, rows[1].durationMs)
        assertEquals(FilmDaySummary(4, 0, 0, 0), FilmDaySummary.from(rows))
        assertEquals(rows[2], timeline(SleepEstimateSource.MISSING).entries.single().toFilmRecord())
    }

    @Test
    fun groupedAttemptsKeepCountsSelectorIdentityAndUrlPrivacy() {
        val date = LocalDate.of(2026, 12, 20)
        val start = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
        val url = SelfControlAttemptEvent(1, "url_intercept:1", SelfControlAttempt.KIND_URL_INTERCEPT,
            "1", "private label", start, null)
        val selector = url.copy(id = 3, eventKind = SelfControlAttempt.KIND_SELECTOR_INTERCEPT,
            eventKey = "selector_intercept:v2:12:com.example.chat:1:3:0", occurredAt = start + 3000)
        val snapshot = AttentionTimelinePolicy.buildDailyTimeline(
            date, ZoneOffset.UTC, start + 4000, emptyList(),
            listOf(url, url.copy(id = 2, occurredAt = start + 1000), selector), emptyList(),
        )
        val rows = snapshot.entries.map { it.toFilmRecord() }
        assertEquals(2, rows.size)
        assertEquals(2, rows.first().count)
        assertEquals("", rows.first().appId + rows.first().label + rows.first().targetKey)
        assertEquals(selector.eventKey, rows.last().targetKey)
        assertEquals(snapshot.totalInterruptions, FilmDaySummary.from(rows).blocked)
    }
}
