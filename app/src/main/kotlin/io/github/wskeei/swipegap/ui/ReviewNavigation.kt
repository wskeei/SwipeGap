package io.github.wskeei.swipegap.ui

import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository.ReviewSource
import io.github.wskeei.swipegap.ui.home.AppBlockerAnalyticsRoute
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy
import io.github.wskeei.swipegap.ui.home.SleepEstimateRoute
import io.github.wskeei.swipegap.ui.home.SelectorEventKey
import io.github.wskeei.swipegap.ui.home.parseSelectorEventKey
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.TargetFilter
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy.RuleKind
import io.github.wskeei.swipegap.ui.home.WeeklyReportRoute
import io.github.wskeei.swipegap.util.AttentionRiverPolicy
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy.TimelineKind
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import java.time.LocalDate
import kotlinx.serialization.Serializable
import java.security.MessageDigest

internal typealias ReviewRange = DigitalSelfDisciplineReviewPolicy.Range
internal typealias ReviewMetric = DigitalSelfDisciplineReviewPolicy.ReviewMetric
internal typealias ReviewType = DigitalSelfDisciplineReviewPolicy.ReviewType
internal typealias ReviewKind = DigitalSelfDisciplineReviewPolicy.InterceptKindFilter

// Keep free-form tags and selector identities out of saved navigation state.
internal fun reviewId(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).toHexString()

@Serializable
data class UsageGuardReviewRoute(
    val range: ReviewRange = ReviewRange.Today,
    val metric: ReviewMetric = ReviewMetric.USAGE_RATIO,
    val kind: ReviewKind = ReviewKind.All,
    val target: String? = null,
    val exclude: List<String> = emptyList(),
    val tags: Boolean = false,
    val periodIndex: Int? = null,
    val cancellations: Boolean = false,
) : NavKey {
    val type: ReviewType get() = if (metric == ReviewMetric.INTERCEPT_INTERVAL) {
        ReviewType.InterceptAttempt
    } else ReviewType.UsageRequest

    val filtered: Boolean get() = target != null || exclude.isNotEmpty() || periodIndex != null || cancellations

    internal fun filter(source: ReviewSource, bounds: DigitalSelfDisciplineReviewPolicy.RangeBounds): ReviewSource {
        if (!filtered) return source
        val period = periodIndex?.let { HomeDashboardPolicy.periods(bounds)[it] }
        fun matchesTime(at: Long) = period == null || at in period.startAt until period.endAt
        fun matches(key: String) = (target == null || key == target) && key !in exclude
        val digests = mutableMapOf<String, String>()
        fun id(key: String) = digests.getOrPut(key) { reviewId(key) }
        fun matchesEvent(event: SelfControlAttemptEvent): Boolean {
            if (target == null && exclude.isEmpty()) return true
            val key = DigitalSelfDisciplineReviewPolicy.targetKey(event)
            return matches(if (event.eventKind == ReviewKind.Selector.eventKind) id(key) else key)
        }
        return if (type == ReviewType.InterceptAttempt || cancellations) {
            ReviewSource(emptyList(), source.interceptEvents.filter { event ->
                matchesTime(event.occurredAt) && matchesEvent(event)
            })
        } else {
            ReviewSource(source.usageRows.filter { row ->
                matchesTime(row.requestedAt) && if (tags) {
                    row.tagNames.any { it.isNotBlank() && matches(id(it.trim())) }
                } else matches(row.effectiveTargetKey)
            }, emptyList())
        }
    }
}

internal fun rankingRoute(
    range: ReviewRange,
    tab: HomeDashboardPolicy.BreakdownTab,
    slices: List<HomeDashboardPolicy.RingSlice>,
    selected: HomeDashboardPolicy.RingSlice,
): UsageGuardReviewRoute {
    val blocks = tab == HomeDashboardPolicy.BreakdownTab.InterceptTargets ||
        tab == HomeDashboardPolicy.BreakdownTab.InterceptSources
    val route = UsageGuardReviewRoute(range, if (blocks) ReviewMetric.INTERCEPT_INTERVAL else ReviewMetric.USAGE_RATIO)
    if (tab == HomeDashboardPolicy.BreakdownTab.InterceptSources) {
        return route.copy(kind = ReviewKind.entries.first { it.eventKind == selected.key.substringAfter('_').toInt() })
    }
    val tags = tab == HomeDashboardPolicy.BreakdownTab.RequestTags
    fun id(slice: HomeDashboardPolicy.RingSlice) = slice.key.substringAfter('_')
    return if (selected.isRemainder) {
        route.copy(tags = tags, exclude = slices.dropLast(1).map(::id))
    } else route.copy(tags = tags, target = id(selected))
}

internal fun timelineReview(date: LocalDate, today: LocalDate, kind: TimelineKind, blockerUsage: Boolean = false): NavKey {
    val ago = (today.toEpochDay() - date.toEpochDay()).coerceIn(0L, 6L).toInt()
    val range = if (ago == 0) ReviewRange.Today else ReviewRange.SevenDays
    when (kind) {
        TimelineKind.NAP, TimelineKind.BEDTIME, TimelineKind.WAKE_UP -> return SleepEstimateRoute
        TimelineKind.FOCUS, TimelineKind.EARLY_EXIT -> return WeeklyReportRoute(ReviewRange.Today, ago)
        TimelineKind.USAGE_SESSION -> if (blockerUsage) return AppBlockerAnalyticsRoute(range)
        else -> Unit
    }
    return UsageGuardReviewRoute(
        range = range,
        metric = if (kind == TimelineKind.INTERCEPTION) ReviewMetric.INTERCEPT_INTERVAL else ReviewMetric.USAGE_GAP,
        periodIndex = if (ago == 0) null else 6 - ago,
        cancellations = kind == TimelineKind.VOLUNTARY_RESIST,
    )
}

internal fun attentionRiverReview(
    date: LocalDate,
    today: LocalDate,
    segment: AttentionRiverPolicy.RiverSegment,
): NavKey? {
    val ago = today.toEpochDay() - date.toEpochDay()
    if (ago !in 0L..29L) return null
    val range = when {
        ago == 0L -> ReviewRange.Today
        ago < 7L -> ReviewRange.SevenDays
        else -> ReviewRange.ThirtyDays
    }
    val periodIndex = when (range) {
        ReviewRange.Today -> null
        ReviewRange.SevenDays -> (6L - ago).toInt()
        ReviewRange.ThirtyDays -> ((29L - ago) / 5L).toInt()
    }
    if (segment.id.startsWith("blocker_")) {
        val target = segment.windowTargets.firstOrNull() ?: segment.targetKey?.substringBefore('|')
        val group = target?.startsWith("group:") == true
        val id = target?.substringAfter(':')?.takeIf { it.isNotBlank() }
        return if (id == null) AppBlockerAnalyticsRoute(range) else AppBlockerAnalyticsRoute(
            initialRange = range,
            initialFilter = if (group) TargetFilter.Groups else TargetFilter.Apps,
            initialTargetType = if (group) BlockTimeRule.TARGET_TYPE_GROUP else BlockTimeRule.TARGET_TYPE_APP,
            initialTargetId = id,
        )
    }
    return when (segment.kind) {
        AttentionRiverPolicy.RiverKind.SLEEP,
        AttentionRiverPolicy.RiverKind.PRE_SLEEP,
        AttentionRiverPolicy.RiverKind.WAKE_ESTIMATE,
        -> SleepEstimateRoute

        AttentionRiverPolicy.RiverKind.FOCUS,
        AttentionRiverPolicy.RiverKind.DEEP_FOCUS,
        -> if (ago <= 12L) {
            WeeklyReportRoute(ReviewRange.Today, ago.toInt())
        } else {
            WeeklyReportRoute(ReviewRange.ThirtyDays, 0)
        }

        AttentionRiverPolicy.RiverKind.INTERCEPTION -> UsageGuardReviewRoute(
            range = range,
            metric = ReviewMetric.INTERCEPT_INTERVAL,
            periodIndex = periodIndex,
        )

        AttentionRiverPolicy.RiverKind.VOLUNTARY_WIN -> when {
            segment.id.startsWith("res_") -> UsageGuardReviewRoute(
                range = range,
                metric = ReviewMetric.USAGE_GAP,
                periodIndex = periodIndex,
                cancellations = true,
            )

            segment.id.startsWith("early_") -> AppBlockerAnalyticsRoute(range)

            else -> UsageGuardReviewRoute(
                range = range,
                metric = ReviewMetric.USAGE_RATIO,
                periodIndex = periodIndex,
            )
        }

        AttentionRiverPolicy.RiverKind.USAGE_REQUEST -> UsageGuardReviewRoute(
            range = range,
            metric = ReviewMetric.USAGE_GAP,
            periodIndex = periodIndex,
        )

        AttentionRiverPolicy.RiverKind.ENTERTAINMENT,
        AttentionRiverPolicy.RiverKind.SOCIAL,
        AttentionRiverPolicy.RiverKind.MANAGED_USAGE,
        -> UsageGuardReviewRoute(
            range = range,
            metric = ReviewMetric.USAGE_RATIO,
            periodIndex = periodIndex,
        )
    }
}

/** Missing or unidentifiable selector groups fall back to the Pause tab. */
internal fun ruleManagementRoute(
    kind: RuleKind,
    key: String,
    selectorExists: (SelectorEventKey) -> Boolean = { true },
): NavKey? = when (kind) {
    RuleKind.USAGE_GUARD_APP, RuleKind.USAGE_GUARD_RULE -> UsageGuardRoute
    RuleKind.APP_BLOCKER -> AppBlockerRoute
    RuleKind.URL_BLOCKER -> UrlBlockRoute
    RuleKind.FOCUS_RULE -> FocusModeRoute
    RuleKind.SELECTOR_INTERCEPT -> parseSelectorEventKey(key)?.takeIf(selectorExists)?.let { selector ->
        when {
            selector.groupType == SubsConfig.GlobalGroupType ->
                SubsGlobalGroupListRoute(selector.subsId, selector.groupKey)
            selector.appId.isNotBlank() ->
                SubsAppGroupListRoute(selector.subsId, selector.appId, selector.groupKey)
            else -> null
        }
    }
}
