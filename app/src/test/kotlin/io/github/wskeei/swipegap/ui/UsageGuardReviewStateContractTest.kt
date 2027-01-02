package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.TargetFilter
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy.RuleKind
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository.ReviewSource
import io.github.wskeei.swipegap.data.UsageReviewRow
import io.github.wskeei.swipegap.ui.home.AppBlockerAnalyticsRoute
import io.github.wskeei.swipegap.ui.home.GardenViewMode
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy
import io.github.wskeei.swipegap.ui.home.SleepEstimateRoute
import io.github.wskeei.swipegap.ui.home.WeeklyReportRoute
import io.github.wskeei.swipegap.ui.home.resolveGardenExportFileName
import io.github.wskeei.swipegap.util.AttentionRiverPolicy
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverKind
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverSegment
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy.TimelineKind
import java.io.File
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageGuardReviewStateContractTest {
    @Test
    fun reviewPageUsesOneStateFlowAndUnifiedSummaryOnly() {
        val pageSource = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/UsageGuardReviewPage.kt").readText()
        val source = pageSource +
            sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/UsageGuardReviewVm.kt").readText()

        assertTrue(source.contains("val reviewUiStateFlow"))
        assertTrue(source.contains("val selectedMetric = selected.metric"))
        assertTrue(source.contains("state.selection == selected"))
        assertTrue(pageSource.contains("vm.onLanguageChanged"))
        assertFalse(pageSource.contains("DigitalSelfDisciplineReviewPresentation.page"))
        assertFalse(pageSource.contains("legacySummary"))
        assertFalse(source.contains("usageGuardSummaryFlow"))
        assertFalse(source.contains("UsageRequestSummaryCard"))
        assertFalse(source.contains("legacy_usage_summary"))
        assertFalse(source.contains("UsageGuardReviewPolicy"))
    }

    @Test
    fun reviewPageUsesAccessibleSegmentedFiltersAndAdaptiveWidth() {
        val source = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/UsageGuardReviewPage.kt").readText()
        val segmentedControlSource = sourceFile(
            "app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/LiquidGlassSegmentedControl.kt"
        ).readText()

        assertTrue(source.contains("LiquidGlassSegmentedControl"))
        assertTrue(segmentedControlSource.contains("stateDescription"))
        assertTrue(source.contains("minimumInteractiveComponentSize"))
        assertTrue(source.contains("stateDescription"))
        assertTrue(source.contains("widthIn(max = 680.dp)"))
        assertTrue(source.contains("horizontalAlignment = Alignment.CenterHorizontally"))
        assertTrue(source.contains("pinnedScrollBehavior"))
        assertTrue(source.contains("inlineTitleAlpha"))
        assertTrue(source.contains("LiquidGlassLargeTitle"))
        assertTrue(source.contains("LiquidGlassGroupedCard"))
        assertTrue(source.contains("LiquidGlassModalBottomSheet"))
        assertTrue(source.contains("ReviewPulseCanvas"))
        assertTrue(source.contains("key = group.keyAt"))
        assertTrue(source.contains("contentType = group.contentTypeAt"))
        assertTrue(source.contains("UsageGuardReviewPagePreviewUsageData"))
        assertTrue(source.contains("UsageGuardReviewPagePreviewUsageEmpty"))
        assertTrue(source.contains("UsageGuardReviewPagePreviewInterceptData"))
        assertTrue(source.contains("invertedTheme = true"))
        assertTrue(source.contains("fontScale = 2f"))
    }

    @Test
    fun trendChartExposesAxisUnitsAndAtMostSixTimeLabels() {
        val source = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/DigitalSelfDisciplineTrendChart.kt").readText()
        val pulseSource = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/ReviewRhythmCanvas.kt").readText()
        val presentation = sourceFile("app/src/main/kotlin/io/github/wskeei/swipegap/ui/component/DigitalSelfDisciplineReviewPresentation.kt").readText()

        assertTrue(source.contains("R.string.i18n_pages_axis_summary"))
        assertTrue(source.contains("R.string.i18n_pages_chart_max"))
        assertTrue(source.contains("R.string.i18n_pages_chart_min"))
        assertTrue(source.contains("drawWithCache"))
        assertTrue(source.contains("wheelSpring"))
        assertTrue(source.contains("scrubTick"))
        assertTrue(pulseSource.contains("drawWithCache"))
        assertTrue(pulseSource.contains("wheelSpring"))
        assertTrue(pulseSource.contains("scrubTick"))
        assertTrue(presentation.contains("fun xAxisLabels"))
        assertTrue(presentation.contains("maxLabels: Int = 6"))
    }

    private fun sourceFile(relativePath: String): File {
        var directory = File(requireNotNull(System.getProperty("user.dir")))
        repeat(6) {
            val candidate = File(directory, relativePath)
            if (candidate.isFile) return candidate
            directory = directory.parentFile ?: return File(relativePath)
        }
        return File(relativePath)
    }

    @Test
    fun navigationRestoresRangeAndFiltersBeforeRecentLimit() {
        val route = UsageGuardReviewRoute(
            range = ReviewRange.ThirtyDays,
            metric = ReviewMetric.INTERCEPT_INTERVAL,
            target = "1:demo",
        )
        val json = kotlinx.serialization.json.Json
        val encoded = json.encodeToString(UsageGuardReviewRoute.serializer(), route)
        val restored = json.decodeFromString(UsageGuardReviewRoute.serializer(), encoded)
        assertEquals(route, restored)
        assertEquals(ReviewType.InterceptAttempt, restored.type)
        assertEquals(ReviewRange.Today, UsageGuardReviewRoute().range)
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            restored.range, java.time.LocalDate.ofEpochDay(1), java.time.ZoneOffset.UTC)
        val events = List(23) {
            val id = if (it < 12) "demo" else "other"
            SelfControlAttemptEvent(it.toLong(), "app:$id", 1, id,
                "Sample", bounds.startAt + it, null)
        }
        val source = ReviewSource(emptyList(), events)
        val filtered = restored.filter(source, bounds)
        val result = DigitalSelfDisciplineReviewPolicy.summarize(
            filtered.usageRows, filtered.interceptEvents, bounds, restored.type, restored.kind)
        assertEquals(12, result.eventCount)
        assertEquals(10, result.recentIntervals.size)
        assertEquals(bounds.startAt + 11, result.recentIntervals.first().occurredAt)
    }

    @Test
    fun usageRankingTargetsAndRemainderUseTheSameIdentityAsCounts() {
        val date = java.time.LocalDate.ofEpochDay(2)
        val zone = java.time.ZoneOffset.UTC
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(ReviewRange.Today, date, zone)
        val appId = "example.app"
        val ruleA = io.github.wskeei.swipegap.util.UsageGuardPolicy.ruleTargetKey(7L, appId, 1)
        val ruleB = io.github.wskeei.swipegap.util.UsageGuardPolicy.ruleTargetKey(7L, appId, 2)
        val keys = listOf("", appId, ruleA, ruleB, "app.c", "app.d", "app.e", "app.f")
        val rows = keys.mapIndexed { i, key ->
            UsageReviewRow(i.toLong(), if (i < 4) appId else key, "Same", emptyList(), 1,
                bounds.startAt + i, 1, null, targetKey = key)
        }
        val source = ReviewSource(rows, emptyList())
        fun idsFor(key: String) = UsageGuardReviewRoute(target = key).filter(source, bounds).usageRows.map { it.id }
        assertEquals(listOf(0L, 1L), idsFor(appId))
        assertEquals(listOf(2L), idsFor(ruleA))
        assertEquals(listOf(3L), idsFor(ruleB))
        val snapshot = HomeDashboardPolicy.summarize(ReviewRange.Today, date, zone, rows, emptyList(),
            emptyList(), emptyList(), emptyList(), bounds.endAt)
        val tab = HomeDashboardPolicy.BreakdownTab.TopApps
        val slices = snapshot.slicesFor(tab)
        assertTrue(slices.last().isRemainder)
        val allMatched = slices.flatMap { slice ->
            val route = rankingRoute(ReviewRange.Today, tab, slices, slice)
            val matched = route.filter(source, bounds).usageRows
            assertEquals(slice.count, matched.size)
            matched.map { it.id }
        }
        assertEquals(rows.map { it.id }.sorted(), allMatched.sorted())
    }

    @Test
    fun rankingAndPeriodRoutesMatchStableKeysWithoutRawTagsOrSelectors() {
        val date = java.time.LocalDate.ofEpochDay(2)
        val zone = java.time.ZoneOffset.UTC
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(ReviewRange.Today, date, zone)
        val rows = List(7) {
            UsageReviewRow(it.toLong(), "app.$it", "Same", listOf("private-$it"), 1,
                bounds.startAt + it * 3600000, 1, null)
        }
        val events = List(2) {
            SelfControlAttemptEvent(it.toLong(), "selector-private-$it", 2, "same", "Same", bounds.startAt, null)
        }
        val source = ReviewSource(rows, events)
        val snapshot = HomeDashboardPolicy.summarize(ReviewRange.Today, date, zone, rows, events,
            emptyList(), emptyList(), emptyList(), bounds.endAt)
        for (tab in HomeDashboardPolicy.BreakdownTab.entries) {
            val slices = snapshot.slicesFor(tab)
            for (slice in slices) {
                val route = rankingRoute(ReviewRange.Today, tab, slices, slice)
                assertFalse(slice.key.contains("private"))
                assertFalse(route.toString().contains("private"))
                val filtered = route.filter(source, bounds)
                val result = DigitalSelfDisciplineReviewPolicy.summarize(
                    filtered.usageRows, filtered.interceptEvents, bounds, route.type, route.kind)
                assertEquals(slice.count, result.eventCount)
            }
        }
        val morning = UsageGuardReviewRoute(periodIndex = 1).filter(source, bounds)
        assertEquals(listOf(5L, 6L), morning.usageRows.map { it.id })
    }

    @Test
    fun timelineUsesItsVisibleDateAndEventType() {
        val today = java.time.LocalDate.of(2026, 12, 31)
        val date = today.minusDays(4)
        assertEquals(today, AttentionTimelinePolicy.visibleDate(today.minusDays(7), today))
        assertEquals(today, AttentionTimelinePolicy.visibleDate(today.plusDays(1), today))
        assertEquals(date, AttentionTimelinePolicy.visibleDate(date, today))
        assertEquals(
            UsageGuardReviewRoute(ReviewRange.SevenDays, ReviewMetric.INTERCEPT_INTERVAL, periodIndex = 2),
            timelineReview(date, today, TimelineKind.INTERCEPTION),
        )
        assertEquals(
            UsageGuardReviewRoute(ReviewRange.Today, ReviewMetric.USAGE_GAP, cancellations = true),
            timelineReview(today, today, TimelineKind.VOLUNTARY_RESIST),
        )
    }

    @Test
    fun attentionRiverReviewMatchesDateDistanceAndKindWithinThirtyDays() {
        val today = java.time.LocalDate.of(2026, 12, 31)
        val zone = java.time.ZoneOffset.UTC
        fun seg(kind: RiverKind, id: String = "seg_1") = RiverSegment(
            id = id,
            kind = kind,
            startAt = 0L,
            endAt = 60_000L,
            startFraction = 0.2f,
            endFraction = 0.3f,
            label = "Sample",
            durationMs = 60_000L,
        )

        // Today -> Range.Today
        assertEquals(
            UsageGuardReviewRoute(ReviewRange.Today, ReviewMetric.USAGE_GAP, periodIndex = null, lens = ReviewLens.Requests, anchorDateIso = today.toString()),
            attentionRiverReview(today, today, seg(RiverKind.USAGE_REQUEST)),
        )
        assertEquals(
            UsageGuardReviewRoute(ReviewRange.Today, ReviewMetric.USAGE_RATIO, periodIndex = null, lens = ReviewLens.Requests, anchorDateIso = today.toString()),
            attentionRiverReview(today, today, seg(RiverKind.ENTERTAINMENT)),
        )

        // 4 days ago -> Range.SevenDays with matching period bucket
        val fourDaysAgo = today.minusDays(4)
        val window = seg(RiverKind.ENTERTAINMENT, "blocker_7").copy(
            windowTargets = listOf("group:3", "app:example.game"),
        )
        assertEquals(
            AppBlockerAnalyticsRoute(ReviewRange.SevenDays, TargetFilter.Groups, BlockTimeRule.TARGET_TYPE_GROUP, "3"),
            attentionRiverReview(fourDaysAgo, today, window),
        )
        assertEquals(
            AppBlockerAnalyticsRoute(ReviewRange.Today, TargetFilter.Apps, BlockTimeRule.TARGET_TYPE_APP, "example.game"),
            attentionRiverReview(today, today, window.copy(windowTargets = emptyList(), targetKey = "example.game")),
        )
        assertEquals(
            UsageGuardReviewRoute(ReviewRange.Today, ReviewMetric.USAGE_RATIO, lens = ReviewLens.Requests, anchorDateIso = today.toString()),
            attentionRiverReview(today, today, window.copy(id = "usage_7")),
        )
        val sevenRoute = attentionRiverReview(fourDaysAgo, today, seg(RiverKind.INTERCEPTION)) as UsageGuardReviewRoute
        assertEquals(ReviewRange.SevenDays, sevenRoute.range)
        assertEquals(ReviewMetric.INTERCEPT_INTERVAL, sevenRoute.metric)
        assertEquals(2, sevenRoute.periodIndex)
        val sevenBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(ReviewRange.SevenDays, today, zone)
        val sevenBucket = HomeDashboardPolicy.periods(sevenBounds)[sevenRoute.periodIndex!!]
        val fourDaysAgoStart = fourDaysAgo.atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue(fourDaysAgoStart in sevenBucket.startAt until sevenBucket.endAt)

        // 15 days ago -> Range.ThirtyDays with valid containing 5-day bucket
        val fifteenDaysAgo = today.minusDays(15)
        val thirtyRoute = attentionRiverReview(fifteenDaysAgo, today, seg(RiverKind.USAGE_REQUEST)) as UsageGuardReviewRoute
        assertEquals(ReviewRange.ThirtyDays, thirtyRoute.range)
        assertEquals(ReviewMetric.USAGE_GAP, thirtyRoute.metric)
        val thirtyBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(ReviewRange.ThirtyDays, today, zone)
        val thirtyBucket = HomeDashboardPolicy.periods(thirtyBounds)[thirtyRoute.periodIndex!!]
        val fifteenDaysAgoStart = fifteenDaysAgo.atStartOfDay(zone).toInstant().toEpochMilli()
        assertTrue(fifteenDaysAgoStart in thirtyBucket.startAt until thirtyBucket.endAt)

        // Voluntary win subtypes, sleep, focus
        assertEquals(
            UsageGuardReviewRoute(ReviewRange.Today, ReviewMetric.USAGE_GAP, cancellations = true, lens = ReviewLens.Restraint, anchorDateIso = today.toString()),
            attentionRiverReview(today, today, seg(RiverKind.VOLUNTARY_WIN, id = "res_7")),
        )
        assertEquals(
            AppBlockerAnalyticsRoute(ReviewRange.SevenDays),
            attentionRiverReview(fourDaysAgo, today, seg(RiverKind.VOLUNTARY_WIN, id = "early_9")),
        )
        assertEquals(SleepEstimateRoute, attentionRiverReview(fourDaysAgo, today, seg(RiverKind.SLEEP)))
        assertEquals(
            WeeklyReportRoute(ReviewRange.Today, 4),
            attentionRiverReview(fourDaysAgo, today, seg(RiverKind.DEEP_FOCUS)),
        )
        assertEquals(
            WeeklyReportRoute(ReviewRange.ThirtyDays, 0),
            attentionRiverReview(fifteenDaysAgo, today, seg(RiverKind.FOCUS)),
        )

        // Beyond 30 days or future date -> null
        assertNull(attentionRiverReview(today.minusDays(30), today, seg(RiverKind.USAGE_REQUEST)))
        assertNull(attentionRiverReview(today.plusDays(1), today, seg(RiverKind.USAGE_REQUEST)))
    }

    @Test
    fun ruleManagementOpensUsageOrTheSpecificSelectorGroup() {
        assertEquals(UsageGuardRoute, ruleManagementRoute(RuleKind.USAGE_GUARD_RULE, "rule:5:example.app:9"))
        assertEquals(
            SubsAppGroupListRoute(5L, "example.app", 9),
            ruleManagementRoute(RuleKind.SELECTOR_INTERCEPT, "selector_intercept:v2:5:example.app:2:9:key:4"),
        )
        assertEquals(
            SubsGlobalGroupListRoute(5L, 7),
            ruleManagementRoute(RuleKind.SELECTOR_INTERCEPT, "selector_intercept:v2:5:example.app:3:7:key:4"),
        )
        assertNull(ruleManagementRoute(RuleKind.SELECTOR_INTERCEPT, "legacy"))
        val deleted = "selector_intercept:v2:5:example.app:2:9:key:4"
        assertNull(ruleManagementRoute(RuleKind.SELECTOR_INTERCEPT, deleted) { false })
    }

    @Test
    fun gardenExportFileNameUsesRenderedFrameMonthInPlaybackMode() {
        assertEquals(
            "swipegap_garden_2026_03_playback.png",
            resolveGardenExportFileName(
                exportMode = GardenViewMode.PLAYBACK,
                hdWallpaper = false,
                exportYear = 2026,
                sceneYearMonth = YearMonth.of(2026, 3),
            ),
        )
        assertEquals(
            "swipegap_garden_wallpaper_2026_03.png",
            resolveGardenExportFileName(
                exportMode = GardenViewMode.PLAYBACK,
                hdWallpaper = true,
                exportYear = 2026,
                sceneYearMonth = YearMonth.of(2026, 3),
            ),
        )
        assertEquals(
            "swipegap_garden_2026_annual.png",
            resolveGardenExportFileName(
                exportMode = GardenViewMode.YEAR,
                hdWallpaper = false,
                exportYear = 2026,
                sceneYearMonth = YearMonth.of(2026, 12),
            ),
        )
        assertEquals(
            "swipegap_garden_2026_07.png",
            resolveGardenExportFileName(
                exportMode = GardenViewMode.MONTH,
                hdWallpaper = false,
                exportYear = 2026,
                sceneYearMonth = YearMonth.of(2026, 7),
            ),
        )
    }
}
