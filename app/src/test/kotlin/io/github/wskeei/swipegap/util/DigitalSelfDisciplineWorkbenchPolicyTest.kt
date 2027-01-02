package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.*
import io.github.wskeei.swipegap.ui.*
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class DigitalSelfDisciplineWorkbenchPolicyTest {
    private val date = LocalDate.of(2026, 12, 30)
    private val start = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private val empty = ReviewWorkbenchSource(emptyList(), emptyList(), emptyList())
    private val request = UsageReviewRow(1, "app", "Same", listOf("  demo "), 1, start,
        UsageGuardRecord.END_REASON_USER_TERMINATED, 120000L)
    private val cancellation = SelfControlAttemptEvent(1, "cancel", 5, "app", "Same", start + 1000L, null)

    private fun model(route: UsageGuardReviewRoute, source: ReviewWorkbenchSource = empty) =
        DigitalSelfDisciplineWorkbenchPolicy.build(route, source, date, ZoneOffset.UTC)

    @Test
    fun compactRequestKeepsRatioGapAndMinutesWithSingleRecordTags() {
        val row = request.copy(requestedDurationMinutes = 25, requestGapMs = 145 * 60_000L)
        val data = model(UsageGuardReviewRoute(lens = ReviewLens.All), empty.copy(usageRows = listOf(row)))
        val evidence = data.evidenceGroups.single().rows.single()
        assertEquals("5.8× · 间隔2小时 25分 · 申请25分", evidence.subtitleText)
        assertEquals("demo", evidence.detailFacts.toMap()["标签"])
        assertEquals("1 次申请 · 0 次取消或提前结束 · 0 次拦截", data.verdictHeadline)
    }

    @Test
    fun wholeMinutesOmitEmptySecondsWithoutRoundingPartialMinutes() {
        assertEquals("30分", formatReviewDuration(1_800_000L))
        assertEquals("6分", formatReviewDuration(360_000L))
        assertEquals("6分 01秒", formatReviewDuration(361_000L))
        assertEquals("59秒", formatReviewDuration(59_000L))
        assertEquals("0秒", formatReviewDuration(0L))
    }

    @Test
    fun requestAndRuleDistributionsStaySeparateAndTagsCannotLeakAcrossLenses() {
        val rule = request.copy(id = 2, targetKey = "rule:7:app:1")
        val source = empty.copy(usageRows = listOf(request, rule), attemptEvents = listOf(cancellation))
        val route = UsageGuardReviewRoute()
        val data = model(route, source)
        val app = data.breakdowns.getValue(ReviewBreakdownDimension.USAGE_APPS).single()
        val group = data.breakdowns.getValue(ReviewBreakdownDimension.USAGE_RULES).single()
        assertFalse(app.isRuleTarget)
        assertTrue(group.isRuleTarget)
        for (item in listOf(app, group)) {
            assertEquals(1, item.count)
            assertEquals(1f, item.share)
            assertEquals(1, model(route.toggleItem(item), source).totalEvidenceCount)
        }
        val tag = data.breakdowns.getValue(ReviewBreakdownDimension.USAGE_TAGS).single()
        assertEquals(reviewId("demo"), tag.filterTarget)
        val selected = route.toggleItem(tag)
        assertEquals(2, model(selected, source).totalEvidenceCount)
        assertFalse(selected.toString().contains("demo"))
        for (lens in listOf(ReviewLens.Blocks, ReviewLens.Restraint)) {
            val incompatible = model(selected.withLens(lens), source)
            assertEquals(IncompatibleFilterHint.TagRequiresRequests, incompatible.incompatibleFilterHint)
            assertEquals(0, incompatible.totalEvidenceCount)
        }
        assertEquals(2.0, data.legacySummary.ratioStats?.average)
        assertEquals(120000L, data.legacySummary.intervalStats.averageMs)
        assertTrue(data.restraintSummaryStrip!!.contains("33.3%"))
        assertTrue(data.isInProgressPeriod)
        assertNull(data.settledEvidenceDelta)
        assertFalse(data.verdictHeadline.contains("上期"))
    }

    @Test
    fun lazyMetadataAndDetailSearchOnlyResolveTheRequestedEvidence() {
        val data = empty.copy(usageRows = (1L..100L).map { request.copy(id = it, requestedAt = start + it) })
        var resolutions = 0
        val group = DigitalSelfDisciplineWorkbenchPolicy.build(UsageGuardReviewRoute(), data, date, ZoneOffset.UTC) {
                kind, key, title, time ->
            resolutions++
            DigitalSelfDisciplineWorkbenchPolicy.unmatched(kind, key, title, time)
        }.evidenceGroups.single()
        repeat(group.size) {
            assertEquals("req_${100 - it}", group.keyAt(it))
            assertEquals(ReviewEvidenceKind.USAGE_REQUEST.name, group.contentTypeAt(it))
        }
        assertNull(group.findByKey("stale"))
        assertEquals(0, resolutions)
        assertEquals("req_1", group.findByKey("req_1")?.stableKey)
        assertEquals(1, resolutions)
    }

    @Test
    fun numericGroupRewardsUseTheSameRuleKeyAsTheLiveBlockerCatalog() {
        val reward = PositiveReinforcementEvent(
            1, PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END, "42", "Group",
            savedDurationMs = 60000L, localDate = date.toString(), occurredAt = start,
        )
        val rewards = listOf(reward, reward.copy(id = 2, targetKey = "group:42"), reward.copy(id = 3, targetKey = "my.app"))
        val exits = ReviewWorkbenchRepository.earlyExits(emptyList(), rewards, start, start + 1)
        assertEquals(listOf("group:42", "group:42", "my.app"), exits.map { it.targetKey })
        val route = UsageGuardReviewRoute(lens = ReviewLens.Restraint)
        val source = empty.copy(earlyExits = exits)
        val item = model(route, source).breakdowns.getValue(ReviewBreakdownDimension.RESTRAINT_TARGETS).first()
        assertEquals("group:42", item.filterTarget)
        assertEquals(2, model(route.toggleItem(item), source).totalEvidenceCount)
    }

    @Test
    fun midnightUsesEndTimeAndIgnoresDuplicateReinforcement() {
        val record = UsageGuardRecord(
            id = 1, appId = "app", appName = "Sample", tagNames = emptyList(), reasonText = "sensitive",
            requestedDurationMinutes = 3, requestedAt = start - 60000, grantedAt = start - 60000,
            expiresAt = start + 120000, endedAt = start, endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
        )
        val reward = PositiveReinforcementEvent(
            1, PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END, "app", "Sample",
            savedDurationMs = 60000L, localDate = date.toString(), occurredAt = start,
        )
        val exits = ReviewWorkbenchRepository.earlyExits(
            listOf(record, record, record.copy(id = 2, endedAt = start - 1), record.copy(id = 3, endedAt = record.expiresAt)),
            listOf(reward, reward, reward.copy(id = 2, eventType = PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT),
                reward.copy(id = 3, eventType = PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT)),
            start, start + 86400000,
        )
        assertEquals(2, exits.size)
        assertEquals(180000L, exits.sumOf { it.savedDurationMs })
        val data = model(UsageGuardReviewRoute(cancellations = true),
            empty.copy(earlyExits = exits, attemptEvents = listOf(cancellation)))
        assertEquals(3, data.totalEvidenceCount)
        assertEquals(3, data.pulseBuckets.sumOf { it.restraintCount })
        val group = data.evidenceGroups.single()
        assertEquals(date, group.date)
        assertEquals(3, group.rows.map { it.stableKey }.distinct().size)
        assertFalse(group.rows.toString().contains("sensitive"))
    }

    @Test
    fun evidenceUsesSafeNamesAndStablePaginationAcrossPartialSources() {
        val attempts = (1..15).map {
            cancellation.copy(id = it.toLong(), eventKey = "private-key-$it", subjectLabel = "private-url",
                eventKind = if (it % 2 == 0) 2 else 3, subjectId = it.toString())
        }
        val route = UsageGuardReviewRoute(lens = ReviewLens.Blocks, metric = ReviewMetric.INTERCEPT_INTERVAL)
        val source = empty.copy(attemptEvents = attempts, partialSourceFailed = true)
        val data = model(route, source)
        assertTrue(data.partialSourceFailed)
        assertEquals(4, data.heroMetrics.size)
        assertEquals(15, data.evidenceGroups.single().rows.size)
        assertFalse(data.evidenceGroups.toString().contains("private"))
        val items = data.breakdowns.getValue(ReviewBreakdownDimension.BLOCK_TARGETS)
        assertEquals(6, items.size)
        assertTrue(items.last().isRemainder)
        assertEquals(10, model(route.toggleItem(items.last()), source).totalEvidenceCount)
        assertTrue(model(route).evidenceGroups.isEmpty())
        assertNull(model(UsageGuardReviewRoute(lens = ReviewLens.All)).trend)
    }

    @Test
    fun allTargetCountsEqualDrillRowsAndOnlySettledDaysGetDeltas() {
        val route = UsageGuardReviewRoute(lens = ReviewLens.All, anchorDateIso = date.toString())
        val source = empty.copy(
            usageRows = listOf(request, request.copy(id = 2, requestedAt = start - 1)),
            attemptEvents = (1..5).map { cancellation.copy(id = it.toLong(), eventKind = it) },
        )
        fun build(selection: UsageGuardReviewRoute) =
            DigitalSelfDisciplineWorkbenchPolicy.build(selection, source, date.plusDays(1), ZoneOffset.UTC)
        val data = build(route)
        assertEquals(6, data.totalEvidenceCount)
        assertEquals(1, data.previousEvidenceCount)
        assertEquals(5, data.settledEvidenceDelta)
        val items = data.breakdowns.getValue(ReviewBreakdownDimension.TOP_TARGETS)
        assertEquals(3, items.size)
        assertEquals(4, items.first().count)
        for (item in items) {
            val drill = route.toggleItem(item)
            assertEquals(item.count, build(drill).totalEvidenceCount)
            assertEquals(route.anchorDateIso, drill.anchorDateIso)
        }
    }
}
