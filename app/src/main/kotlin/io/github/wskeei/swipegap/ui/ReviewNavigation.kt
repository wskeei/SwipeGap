package io.github.wskeei.swipegap.ui

import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.util.ReviewBreakdownItem
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy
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
enum class ReviewLens {
    All,
    Requests,
    Restraint,
    Blocks,
}

@Serializable
enum class ReviewTargetKind {
    APP_ENTITY,         // 跨维度应用实体（packageName）：可同时匹配该应用的申请、取消、应用/专注拦截
    USAGE_RULE,         // 规则级使用申请（"rule:subsId:appId:groupKey"）
    APP_BLOCKER,        // 仅应用拦截（"1:packageName"）
    SELECTOR_INTERCEPT, // 仅选择器拦截（SHA-256 of "2:eventKey"，严禁存明文）
    URL_INTERCEPT,      // 仅网址拦截（"3:ruleId"）
    FOCUS_INTERCEPT,    // 仅专注拦截（"4:subjectId"）
    CANCELLED_TARGET,   // 仅取消目标（"5:subjectId"）
    TAG_DIGEST,         // 仅使用申请标签（SHA-256 of trimmed tag，严禁存明文）
}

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
    val lens: ReviewLens? = null,
    val anchorDateIso: String? = null,
    val targetKind: ReviewTargetKind? = null,
) : NavKey {
    val effectiveLens: ReviewLens get() = lens ?: when {
        cancellations -> ReviewLens.Restraint
        metric == ReviewMetric.INTERCEPT_INTERVAL -> ReviewLens.Blocks
        else -> ReviewLens.Requests
    }
    val type: ReviewType get() = if (effectiveLens == ReviewLens.Blocks || metric == ReviewMetric.INTERCEPT_INTERVAL) {
        ReviewType.InterceptAttempt
    } else ReviewType.UsageRequest

    val filtered get() = target != null || exclude.isNotEmpty() || periodIndex != null || anchorDateIso != null
    val hasActiveContext get() = filtered
    val resolvedTargetKind get() = targetKind ?: inferLegacyTargetKind(target, tags, effectiveLens)

    fun anchor(today: LocalDate) = anchorDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        ?.takeIf { it <= today && it.year in 1..9999 }

    fun bounds(today: LocalDate, zone: java.time.ZoneId) = anchor(today)?.let {
        DigitalSelfDisciplineReviewPolicy.rangeBounds(ReviewRange.Today, it, zone)
    } ?: DigitalSelfDisciplineReviewPolicy.rangeBounds(range, today, zone)

    internal fun period(bounds: DigitalSelfDisciplineReviewPolicy.RangeBounds) =
        periodIndex?.takeIf { anchor(bounds.endDateExclusive.minusDays(1)) == null }
            ?.let { HomeDashboardPolicy.periods(bounds).getOrNull(it) }

    internal fun matchesUsage(key: String): Boolean {
        if (resolvedTargetKind == ReviewTargetKind.TAG_DIGEST) return false
        if (target == null && targetKind == null) return key !in exclude
        val expected = if (key.startsWith("rule:")) ReviewTargetKind.USAGE_RULE else ReviewTargetKind.APP_ENTITY
        return resolvedTargetKind == expected && (target == null || key == target) && key !in exclude
    }

    internal fun matchesEvent(event: SelfControlAttemptEvent): Boolean {
        val key = event.reviewKey()
        if (key in exclude) return false
        if (target == null) {
            if (event.eventKind in listOf(1, 4, 5) && event.subjectId in exclude) return false
            return resolvedTargetKind != ReviewTargetKind.TAG_DIGEST
        }
        return when (resolvedTargetKind) {
            ReviewTargetKind.APP_ENTITY -> event.eventKind in listOf(1, 4, 5) && event.subjectId == target
            ReviewTargetKind.USAGE_RULE -> event.eventKind == 5 && event.subjectId == target
            ReviewTargetKind.SELECTOR_INTERCEPT -> event.eventKind == 2 && key == target
            ReviewTargetKind.TAG_DIGEST, null -> false
            else -> attemptTargetKind(event.eventKind) == resolvedTargetKind &&
                (key == target || key == "${event.eventKind}:$target")
        }
    }

    internal fun filter(source: ReviewSource, bounds: DigitalSelfDisciplineReviewPolicy.RangeBounds): ReviewSource {
        val exact = this.bounds(bounds.endDateExclusive.minusDays(1), bounds.zoneId)
        val period = period(exact)
        fun inside(time: Long) = exact.contains(time) && (period == null || time in period.startAt until period.endAt)
        val rows = source.usageRows.filter { row ->
            inside(row.requestedAt) && if (resolvedTargetKind == ReviewTargetKind.TAG_DIGEST) {
                effectiveLens in listOf(ReviewLens.Requests, ReviewLens.All) && row.tagNames.any {
                    it.isNotBlank() && reviewId(it.trim()).let { digest -> (target == null || target == digest) && digest !in exclude }
                }
            } else matchesUsage(row.effectiveTargetKey)
        }
        val events = source.interceptEvents.filter {
            inside(it.occurredAt) && matchesEvent(it) && (when (effectiveLens) {
                ReviewLens.Blocks -> it.eventKind != 5 && (kind == ReviewKind.All || kind.eventKind == it.eventKind)
                ReviewLens.Restraint -> it.eventKind == 5
                ReviewLens.Requests -> false
                ReviewLens.All -> true
            })
        }
        return ReviewSource(if (effectiveLens == ReviewLens.Blocks || effectiveLens == ReviewLens.Restraint) emptyList() else rows, events)
    }

    fun withLens(next: ReviewLens) = copy(
        lens = next, cancellations = next == ReviewLens.Restraint,
        targetKind = resolvedTargetKind,
        metric = when {
            next == ReviewLens.Blocks -> ReviewMetric.INTERCEPT_INTERVAL
            metric == ReviewMetric.INTERCEPT_INTERVAL -> ReviewMetric.USAGE_RATIO
            else -> metric
        },
    )

    fun withRange(next: ReviewRange) = copy(range = next, periodIndex = null, anchorDateIso = null)
    fun withMetric(next: ReviewMetric) =
        withLens(if (next == ReviewMetric.INTERCEPT_INTERVAL) ReviewLens.Blocks else ReviewLens.Requests).copy(metric = next)
    fun withKind(next: ReviewKind) = withLens(ReviewLens.Blocks).copy(kind = next)
    fun clearTarget() = copy(target = null, targetKind = null, exclude = emptyList(), tags = false)
}

internal fun attemptTargetKind(kind: Int?) = when (kind) {
    1 -> ReviewTargetKind.APP_BLOCKER
    2 -> ReviewTargetKind.SELECTOR_INTERCEPT
    3 -> ReviewTargetKind.URL_INTERCEPT
    4 -> ReviewTargetKind.FOCUS_INTERCEPT
    5 -> ReviewTargetKind.CANCELLED_TARGET
    else -> null
}

private val digestPattern = Regex("[0-9a-f]{64}")

internal fun inferLegacyTargetKind(target: String?, tags: Boolean, lens: ReviewLens): ReviewTargetKind? = when {
    tags -> ReviewTargetKind.TAG_DIGEST
    target == null -> null
    target.startsWith("rule:") -> ReviewTargetKind.USAGE_RULE
    target.getOrNull(1) == ':' -> attemptTargetKind(target.first().digitToIntOrNull()) ?: ReviewTargetKind.APP_ENTITY
    lens == ReviewLens.Blocks && digestPattern.matches(target) -> ReviewTargetKind.SELECTOR_INTERCEPT
    else -> ReviewTargetKind.APP_ENTITY
}

internal fun SelfControlAttemptEvent.reviewKey(): String {
    val key = DigitalSelfDisciplineReviewPolicy.targetKey(this)
    return if (eventKind == ReviewKind.Selector.eventKind) reviewId(key) else key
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
    val destination = when (segment.kind) {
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
    if (destination !is UsageGuardReviewRoute) return destination
    val key = segment.reviewTargetKey
    val lens = if (segment.kind == AttentionRiverPolicy.RiverKind.VOLUNTARY_WIN) {
        ReviewLens.Restraint
    } else destination.effectiveLens
    return destination.copy(
        anchorDateIso = date.toString(),
        lens = lens,
        target = key,
        targetKind = attemptTargetKind(segment.attemptKind) ?: inferLegacyTargetKind(key, false, lens),
        kind = ReviewKind.entries.firstOrNull { it.eventKind == segment.attemptKind } ?: ReviewKind.All,
    )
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

sealed interface RuleAttribution {
    data class Unique(
        val ruleKey: String,
        val ruleKind: RuleEffectivenessPolicy.RuleKind,
        val ruleTitle: String,
        val managementRoute: NavKey?, // 由 ruleManagementRoute(...) 生成；null 表示订阅组已删除，回退知止
    ) : RuleAttribution

    data class Ambiguous(
        val moduleLabelRes: Int,
        val fallbackRoute: NavKey?, // null 表示 openPauseTab()
    ) : RuleAttribution

    data class HistoricalOrUnmatched(
        val moduleLabelRes: Int,
        val fallbackRoute: NavKey?,
    ) : RuleAttribution
}

internal fun resolveRuleAttribution(
    kind: RuleKind,
    title: String,
    candidateKeys: List<String>,
    selectorExists: (SelectorEventKey) -> Boolean = { false },
): RuleAttribution {
    val label = when (kind) {
        RuleKind.USAGE_GUARD_APP, RuleKind.USAGE_GUARD_RULE -> R.string.i18n_pages_usage_requests
        RuleKind.APP_BLOCKER -> R.string.i18n_pages_app_blocking
        RuleKind.FOCUS_RULE -> R.string.i18n_pages_focus_mode
        RuleKind.URL_BLOCKER -> R.string.i18n_pages_url_blocking
        RuleKind.SELECTOR_INTERCEPT -> R.string.pause_hub_title
    }
    val keys = candidateKeys.distinct()
    val fallback = ruleManagementRoute(kind, "")
    if (keys.isEmpty()) return RuleAttribution.HistoricalOrUnmatched(label, fallback)
    if (keys.size > 1) return RuleAttribution.Ambiguous(label, fallback)
    val key = keys.single()
    val route = ruleManagementRoute(kind, key, selectorExists)
        ?: return RuleAttribution.HistoricalOrUnmatched(label, fallback)
    return RuleAttribution.Unique(
        if (kind == RuleKind.SELECTOR_INTERCEPT) reviewId("2:$key") else key, kind, title, route,
    )
}

internal fun UsageGuardReviewRoute.toggleItem(item: ReviewBreakdownItem): UsageGuardReviewRoute {
    item.filterInterceptKind?.let { return withKind(if (item.isSelected) ReviewKind.All else it) }
    if (item.isSelected) return clearTarget()
    if (item.filterTarget == null && item.filterExclude.isEmpty()) return this
    return copy(
        target = item.filterTarget, targetKind = item.filterTargetKind,
        exclude = item.filterExclude, tags = item.filterIsTag,
    )
}

// A selector route carries only the digest. Resolve the actual key inside the local rule catalog.
internal fun matchesReviewRuleKey(requested: String, kind: RuleKind, key: String): Boolean =
    requested == key || (kind == RuleKind.SELECTOR_INTERCEPT && digestPattern.matches(requested) &&
        reviewId("2:$key") == requested)
