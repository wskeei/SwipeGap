package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository.ReviewSource
import io.github.wskeei.swipegap.ui.home.AnalyticsDaySummaryPolicy
import io.github.wskeei.swipegap.ui.home.AnalyticsScale
import io.github.wskeei.swipegap.ui.home.recordsRoute
import io.github.wskeei.swipegap.ui.home.resolveDistractionDestination
import io.github.wskeei.swipegap.util.AttentionRiverPolicy
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy.RuleKind
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class ReviewNavigationIdentityTest {
    private val date = LocalDate.of(2026, 3, 8)
    private val today = date.plusDays(15)
    private val start = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private val events = (1..5).map {
        SelfControlAttemptEvent(it.toLong(), "private-$it", it, "42", "Sample", start, null)
    }
    private val raw = ReviewSource(emptyList(), events)

    @Test
    fun recordsActionOnlyAnchorsHistoricalDays() {
        for (selected in listOf(null, today, today.plusDays(1))) {
            val route = AnalyticsScale.Day.recordsRoute(selected, today)
            assertFalse(route.hasActiveContext)
            assertEquals(ReviewLens.All, route.effectiveLens)
            assertEquals(ReviewRange.Today, route.range)
        }
        assertEquals(date.toString(), AnalyticsScale.Day.recordsRoute(date, today).anchorDateIso)
        for (scale in listOf(AnalyticsScale.Week, AnalyticsScale.Month, AnalyticsScale.Year)) {
            assertFalse(scale.recordsRoute(date, today).hasActiveContext)
        }
    }

    @Test
    fun riverToDistractionToFilteredRecordsRetainsTypedIdentityAndExactDay() {
        val inputs = events.take(4).map {
            AttentionRiverPolicy.RiverInputEvent(
                "int_${it.id}", AttentionRiverPolicy.RiverKind.INTERCEPTION, start, start, "Sample",
                targetKey = it.subjectId, attemptKind = it.eventKind, reviewTargetKey = it.reviewKey(),
            )
        }
        val river = AttentionRiverPolicy.buildDayRiver(date, ZoneOffset.UTC, inputs)
        val top = AnalyticsDaySummaryPolicy.topDistractions(river, 4)
        assertEquals(4, top.size)
        assertEquals((1..4).toSet(), top.map { it.interceptKind.eventKind }.toSet())
        top.forEach { item ->
            val route = resolveDistractionDestination(item, date, today, null) as UsageGuardReviewRoute
            assertEquals(date.toString(), route.anchorDateIso)
            assertEquals(ReviewLens.Blocks, route.effectiveLens)
            assertFalse(route.toString().contains("private"))
            val matches = route.filter(raw, route.bounds(today, ZoneOffset.UTC)).interceptEvents
            assertEquals(item.interceptKind.eventKind, matches.single().eventKind)
            assertEquals(route.target, matches.single().reviewKey())
        }
        val selector = river.segments.single { it.attemptKind == 2 }
        val direct = attentionRiverReview(date, today, selector) as UsageGuardReviewRoute
        assertEquals(events[1].reviewKey(), direct.target)
        assertEquals(date, direct.bounds(today, ZoneOffset.UTC).startDate)
    }

    @Test
    fun legacyJsonAndExplicitBareKeysDoNotCrossIdentityDomains() {
        val old = Json.decodeFromString<UsageGuardReviewRoute>("""{"metric":"INTERCEPT_INTERVAL","target":"1:42"}""")
        val bounds = old.bounds(date, ZoneOffset.UTC)
        fun kinds(route: UsageGuardReviewRoute) = route.filter(raw, bounds).interceptEvents.map { it.eventKind }
        assertEquals(listOf(1), kinds(old))
        assertEquals(listOf(3), kinds(old.copy(target = "42", targetKind = ReviewTargetKind.URL_INTERCEPT)))
        assertEquals(listOf(1, 4, 5), kinds(old.copy(target = "42", lens = ReviewLens.All)))
        assertEquals(listOf(2), kinds(old.copy(target = events[1].reviewKey())))
        assertEquals(listOf(5), kinds(UsageGuardReviewRoute(cancellations = true)))
        assertFalse(UsageGuardReviewRoute(cancellations = true).filtered)
    }

    @Test
    fun contextChangesAndInvalidWindows() {
        val route = UsageGuardReviewRoute(target = "42", anchorDateIso = date.toString(), periodIndex = 2)
        var next = route
        ReviewLens.entries.forEach {
            next = next.withLens(it)
            assertEquals(it, next.effectiveLens)
            assertEquals(route.target, next.target)
            assertEquals(route.anchorDateIso, next.anchorDateIso)
            assertEquals(2, next.periodIndex)
        }
        next = next.withKind(ReviewKind.Focus).withMetric(ReviewMetric.USAGE_GAP)
        assertEquals(route.anchorDateIso, next.anchorDateIso)
        assertEquals(route.target, next.target)
        assertNull(next.withRange(ReviewRange.SevenDays).anchorDateIso)
        assertEquals(route.target, next.withRange(ReviewRange.SevenDays).target)
        val zone = ZoneId.of("America/New_York")
        val bounds = route.bounds(today, zone)
        assertEquals(23 * 3600000L, bounds.endAt - bounds.startAt)
        assertEquals(24 * 3600000L, bounds.previousEndAt - bounds.previousStartAt)
        assertNull(route.period(bounds))
        for (index in listOf(-1, 99)) {
            for (anchor in listOf("invalid", date.plusDays(1).toString())) {
                val bad = route.copy(lens = ReviewLens.All, periodIndex = index, anchorDateIso = anchor)
                assertEquals(3, bad.filter(raw, bad.bounds(date, ZoneOffset.UTC)).interceptEvents.size)
            }
        }
    }

    @Test
    fun onlyUniqueLiveRulesGetDirectDestinations() {
        val key = "selector_intercept:v2:5:example.app:2:9:key:4"
        val unique = resolveRuleAttribution(RuleKind.SELECTOR_INTERCEPT, "Sample", listOf(key)) { true }
        assertEquals(SubsAppGroupListRoute(5L, "example.app", 9), (unique as RuleAttribution.Unique).managementRoute)
        assertFalse(unique.ruleKey.contains(key))
        assertTrue(matchesReviewRuleKey(unique.ruleKey, RuleKind.SELECTOR_INTERCEPT, key))
        assertFalse(matchesReviewRuleKey(unique.ruleKey, RuleKind.APP_BLOCKER, key))
        assertTrue(matchesReviewRuleKey(key, RuleKind.SELECTOR_INTERCEPT, key))
        assertTrue(resolveRuleAttribution(RuleKind.SELECTOR_INTERCEPT, "", listOf(key)) { false }
            is RuleAttribution.HistoricalOrUnmatched)
        assertTrue(resolveRuleAttribution(RuleKind.APP_BLOCKER, "", listOf("a", "b")) is RuleAttribution.Ambiguous)
        assertTrue(resolveRuleAttribution(RuleKind.URL_BLOCKER, "", emptyList()) is RuleAttribution.HistoricalOrUnmatched)
    }
}
