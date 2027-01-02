package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.*
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository.ReviewSource
import io.github.wskeei.swipegap.ui.*
import io.github.wskeei.swipegap.ui.component.DigitalSelfDisciplineReviewPresentation
import io.github.wskeei.swipegap.ui.home.HomeDashboardPolicy
import io.github.wskeei.swipegap.util.ReviewSemanticTone.*
import io.github.wskeei.swipegap.util.ReviewBreakdownDimension.*
import io.github.wskeei.swipegap.util.ReviewEvidenceKind.*
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy.RuleKind
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

enum class IncompatibleFilterHint { TagRequiresRequests, TargetRequiresDifferentLens, ConflictingBlockKind }

data class ReviewMetricTile(
    val label: String,
    val value: String,
    val tone: ReviewSemanticTone,
    val subtitle: String? = null,
)

data class ReviewEarlyExitFact(
    val id: String,              // "usage_early_<id>" 或 "blocker_early_<id>"
    val occurredAt: Long,        // UsageGuard: endedAt; Blocker: occurredAt
    val targetKey: String,       // effectiveTargetKey 或 blocker targetKey
    val label: String,
    val savedDurationMs: Long,   // > 0
    val isAppBlockerWindow: Boolean,
)

/** 工作台统一原始数据源（两期，轻量化，不拉取睡眠与 60 天重型规则全量历史） */
data class ReviewWorkbenchSource(
    val usageRows: List<UsageReviewRow>,
    val attemptEvents: List<SelfControlAttemptEvent>, // 含 kind 1..5
    val earlyExits: List<ReviewEarlyExitFact>,        // 仅 USER_TERMINATED(grantedAt<=endedAt<expiresAt) + TYPE_APP_BLOCKER_EARLY_END
    val partialSourceFailed: Boolean = false,
)

enum class ReviewBreakdownDimension {
    TOP_TARGETS,      // All: 高频对象（应用+规则+拦截目标）
    BEHAVIOR_TYPE,    // All: 行为构成（申请/守住/拦截）
    USAGE_APPS,       // Requests: 应用分布（仅包名级申请）
    USAGE_RULES,      // Requests: 规则分布（仅 rule:... 申请）
    USAGE_TAGS,       // Requests: 标签分布
    USAGE_END_REASON, // Requests: 结束状态分布
    RESTRAINT_TARGETS,// Restraint: 守住对象
    RESTRAINT_WAYS,   // Restraint: 守住方式（放弃申请 / 提前结束授权 / 窗口早退）
    BLOCK_TARGETS,    // Blocks: 高频拦截目标
    BLOCK_SOURCES,    // Blocks: 拦截来源类型
}

data class ReviewBreakdownItem(
    val stableKey: String,
    val label: String,
    val isRuleTarget: Boolean,
    val count: Int,
    val share: Float,                 // 0f..1f
    val countText: String,
    val shareText: String,
    val tone: ReviewSemanticTone,
    val isSelected: Boolean,
    val isRemainder: Boolean = false,
    // 点击筛选载荷（null 表示仅展示不可下钻，如行为构成/结束状态可映射到对应筛选或不可筛）
    val filterTarget: String? = null,
    val filterTargetKind: ReviewTargetKind? = null,
    val filterExclude: List<String> = emptyList(),
    val filterInterceptKind: ReviewKind? = null,
    val filterIsTag: Boolean = false,
)

enum class ReviewSemanticTone { REQUEST, RESTRAINT, INTERCEPT, NEUTRAL }

enum class ReviewEvidenceKind {
    USAGE_REQUEST,
    CANCELLED_REQUEST,
    USAGE_EARLY_EXIT,
    BLOCKER_EARLY_EXIT,
    INTERCEPT_APP,
    INTERCEPT_SELECTOR,
    INTERCEPT_URL,
    INTERCEPT_FOCUS,
}

data class ReviewEvidenceRow(
    val stableKey: String,            // 例如 "req_102", "can_55", "uee_102", "bee_8", "int_301"
    val contentType: String,          // LazyColumn 复用类型
    val kind: ReviewEvidenceKind,
    val tone: ReviewSemanticTone,
    val occurredAt: Long,
    val localDate: LocalDate,
    val clockText: String,            // "HH:mm"
    val fullTimeText: String,         // "yyyy-MM-dd HH:mm"
    val title: String,                // 已脱敏显示名（URL 永远是通用标签）
    val badgeText: String?,           // 最多 1 个微标，如 "进行中" / "省 12m" / "规则" / "放弃"
    val subtitleText: String,         // 简洁结构化指标，如 "间用比 2.4× · 间隔 1h 12m · 申请 20m"
    val isRuleTarget: Boolean,
    // 筛选与归因载荷（供点击弹出的详情底表使用）
    val filterTarget: String?,
    val filterTargetKind: ReviewTargetKind?,
    val detailFacts: List<Pair<String, String>>, // 脱敏键值对（绝不含 reasonText / rawUrl / rawSelector）
    val ruleAttribution: RuleAttribution,
)

// Metadata queries by the lazy list and restored detail sheet must not materialize evidence
// rows: formatting and rule attribution are intentionally deferred until a row is displayed.
class ReviewEvidenceDayGroup internal constructor(
    val date: LocalDate,
    val size: Int,
    val keyAt: (Int) -> String,
    val contentTypeAt: (Int) -> String,
    private val rowAt: (Int) -> ReviewEvidenceRow,
) {
    val dateIso = date.toString()
    val rows: List<ReviewEvidenceRow> = object : AbstractList<ReviewEvidenceRow>() {
        override val size get() = this@ReviewEvidenceDayGroup.size
        override fun get(index: Int) = rowAt(index)
    }

    fun findByKey(key: String): ReviewEvidenceRow? {
        for (index in 0 until size) if (keyAt(index) == key) return rowAt(index)
        return null
    }
}

data class ReviewPulseBucket(
    val index: Int,
    val label: String,
    val fullLabel: String,
    val startAt: Long,
    val endAt: Long,
    val requestCount: Int,
    val restraintCount: Int,
    val cancelledCount: Int,
    val earlyExitCount: Int,
    val interceptCount: Int,
    val filterablePeriodIndex: Int?, // 非 null 时点击胶囊可按 periodIndex 下钻
)

data class ReviewWorkbenchModel(
    val bounds: DigitalSelfDisciplineReviewPolicy.RangeBounds,
    val isInProgressPeriod: Boolean,      // bounds.endDateExclusive > today
    val isSingleAnchorDay: Boolean,       // 来自 anchorDateIso
    val dateRangeCaption: String,         // "2026-12-27 – 2027-01-02" 或 "2026-12-29"
    val activeContextLabel: String?,      // 顶部上下文胶囊文案
    val activeContextRuleAttribution: RuleAttribution.Unique?,
    val incompatibleFilterHint: IncompatibleFilterHint?,
    val verdictHeadline: String,          // 中性可证实核心结论句
    val verdictSubnote: String?,          // 进行中提示 / 诚实口径补充
    val heroMetrics: List<ReviewMetricTile>,
    val restraintSummaryStrip: String?,   // Requests 视角融合展示的放弃与提前结束摘要
    val coverageSummaryText: String,
    val endedActiveText: String?,         // 供口径说明底表展示「已结束 X 条 · 进行中 Y 条」
    val pulseBuckets: List<ReviewPulseBucket>, // All / Restraint 视角画布数据
    val trend: DigitalSelfDisciplineReviewPresentation.TrendPresentation?, // Requests / Blocks 视角趋势数据
    val availableDimensions: List<ReviewBreakdownDimension>,
    val breakdowns: Map<ReviewBreakdownDimension, List<ReviewBreakdownItem>>,
    val evidenceGroups: List<ReviewEvidenceDayGroup>,
    val totalEvidenceCount: Int,
    val partialSourceFailed: Boolean,
    val legacySummary: DigitalSelfDisciplineReviewPolicy.ReviewSummary,
    val previousEvidenceCount: Int?,
    val settledEvidenceDelta: Int?,
)

internal fun formatReviewDuration(ms: Long): String = when {
    ms in 60_000L until 3_600_000L && ms / 1_000L % 60L == 0L ->
        localizedCoreText(R.string.review_work_short_minutes, ms / 60_000L)
    ms in 3_600_000L until 86_400_000L ->
        localizedCoreText(R.string.i18n_core_aggregate_hours_minutes, ms / 3_600_000L, ms / 60_000L % 60L)
    else -> SelfControlIntervalPolicy.formatDurationCompact(ms)
}

internal object DigitalSelfDisciplineWorkbenchPolicy {
    private val clock = DateTimeFormatter.ofPattern("HH:mm")
    private fun text(id: Int, vararg args: Any?) = localizedCoreText(id, *args)
    private fun duration(ms: Long?) = ms?.let(::formatReviewDuration) ?: "—"
    private fun ratio(value: Double?) = UsageRequestRhythmPolicy.formatRatio(value)?.plus("×") ?: "—"

    private data class Fact(
        val id: String,
        val at: Long,
        val key: String,
        val targetKind: ReviewTargetKind,
        val title: String,
        val kind: ReviewEvidenceKind,
        val tone: ReviewSemanticTone,
        val ruleKind: RuleKind,
        val ruleKey: String,
        val request: UsageReviewRow? = null,
        val gap: Long? = null,
        val saved: Long? = null,
        val block: ReviewKind? = null,
    ) {
        val rule get() = ruleKind == RuleKind.USAGE_GUARD_RULE || ruleKind == RuleKind.SELECTOR_INTERCEPT
    }

    private fun usageKind(key: String) =
        if (UsageGuardPolicy.isRuleTargetKey(key)) RuleKind.USAGE_GUARD_RULE else RuleKind.USAGE_GUARD_APP

    private fun facts(
        source: ReviewSource,
        exits: List<ReviewEarlyExitFact>,
        grantSavings: Map<String, Long>,
    ) = buildList {
        for (row in source.usageRows) {
            val key = row.effectiveTargetKey
            add(Fact("req_${row.id}", row.requestedAt, key, inferLegacyTargetKind(key, false, ReviewLens.Requests)!!,
                row.appName, USAGE_REQUEST, REQUEST, usageKind(key), key, row, row.requestGapMs?.takeIf { it >= 0 },
                saved = grantSavings["usage_early_${row.id}"]))
        }
        for (event in source.interceptEvents) {
            val (kind, rule) = when (event.eventKind) {
                1 -> INTERCEPT_APP to RuleKind.APP_BLOCKER
                2 -> INTERCEPT_SELECTOR to RuleKind.SELECTOR_INTERCEPT
                3 -> INTERCEPT_URL to RuleKind.URL_BLOCKER
                4 -> INTERCEPT_FOCUS to RuleKind.FOCUS_RULE
                5 -> CANCELLED_REQUEST to usageKind(event.subjectId)
                else -> continue
            }
            val cancel = kind == CANCELLED_REQUEST
            val prefix = if (cancel) "can" else "int"
            add(Fact("${prefix}_${event.id}", event.occurredAt, event.reviewKey(), attemptTargetKind(event.eventKind)!!,
                event.subjectLabel, kind, if (cancel) RESTRAINT else INTERCEPT, rule,
                if (kind == INTERCEPT_SELECTOR) event.eventKey else event.subjectId,
                gap = event.intervalMs?.takeIf { it >= 0 }, block = ReviewKind.entries.find { it.eventKind == event.eventKind }))
        }
        for (exit in exits) {
            val window = exit.isAppBlockerWindow
            add(Fact(exit.id, exit.occurredAt, exit.targetKey, inferLegacyTargetKind(exit.targetKey, false, ReviewLens.Requests)!!,
                exit.label, if (window) BLOCKER_EARLY_EXIT else USAGE_EARLY_EXIT, RESTRAINT,
                if (window) RuleKind.APP_BLOCKER else usageKind(exit.targetKey), exit.targetKey, saved = exit.savedDurationMs))
        }
    }

    private fun Fact.row(date: LocalDate, zone: ZoneId, lookup: ReviewRuleLookup): ReviewEvidenceRow {
        val time = clock.format(Instant.ofEpochMilli(at).atZone(zone))
        val requestRatio = request?.let { ratio(UsageRequestRhythmPolicy.ratio(gap, it.requestedDurationMinutes)) }
        val gapText = duration(gap)
        val details = buildList {
            when {
                request != null -> {
                    add(text(R.string.review_work_single_ratio) to requireNotNull(requestRatio))
                    add(text(R.string.review_work_single_gap) to gapText)
                    add(text(R.string.review_work_duration) to text(R.string.review_work_minutes, request.requestedDurationMinutes))
                    add(text(R.string.review_work_end) to UsageGuardReviewPolicy.endReasonLabel(request.endReason))
                    val tags = request.tagNames.map { it.trim() }.filter { it.isNotBlank() }
                    if (tags.isNotEmpty()) add(text(R.string.review_work_dim_usage_tags) to tags.joinToString(" · "))
                    if (saved != null) add(text(R.string.review_work_saved) to duration(saved))
                }
                saved != null -> add(text(R.string.review_work_saved) to duration(saved))
                block != null -> {
                    add(text(R.string.review_work_source) to block.label)
                    add(text(R.string.review_work_single_gap) to gapText)
                }
                else -> add(text(R.string.review_work_source) to text(R.string.review_work_cancel))
            }
        }
        val badge = when {
            kind == CANCELLED_REQUEST -> text(R.string.review_work_cancel)
            request == null && saved != null -> text(if (kind == BLOCKER_EARLY_EXIT) R.string.review_work_window else R.string.review_work_early)
            request?.endReason == UsageGuardRecord.END_REASON_ACTIVE -> text(R.string.i18n_core_in_progress)
            rule -> text(R.string.review_work_rule)
            else -> null
        }
        val subtitle = if (request != null) {
            text(R.string.review_work_request_line, requestRatio, gapText, request.requestedDurationMinutes)
        } else {
            details.joinToString(" · ") { "${it.first} ${it.second}" }
        }
        return ReviewEvidenceRow(id, kind.name, kind, tone, at, date, time, "$date $time", title, badge,
            subtitle, rule, key, targetKind, details,
            lookup(ruleKind, ruleKey, title, at))
    }

    private data class Slice(
        val key: String,
        val label: String,
        val tone: ReviewSemanticTone,
        val targetKind: ReviewTargetKind? = null,
        val block: ReviewKind? = null,
        val rule: Boolean = false,
    )

    private fun breakdown(
        dimension: ReviewBreakdownDimension,
        facts: List<Fact>,
        route: UsageGuardReviewRoute,
    ): List<ReviewBreakdownItem> {
        // A package-level drill also includes cancellations and app/focus blocks.
        // Use the same scope in the parent bar, without collapsing pure block identities.
        val entityKeys = if (dimension == TOP_TARGETS || dimension == RESTRAINT_TARGETS) {
            facts.filter { it.targetKind == ReviewTargetKind.APP_ENTITY || it.targetKind == ReviewTargetKind.USAGE_RULE }
                .mapTo(mutableSetOf()) { it.key }
        } else emptySet()
        val slices = buildList {
            for (fact in facts) {
                val row = fact.request
                when (dimension) {
                    USAGE_TAGS -> row?.tagNames?.forEach {
                        val tag = it.trim()
                        if (tag.isNotEmpty()) add(Slice(reviewId(tag), tag, REQUEST, ReviewTargetKind.TAG_DIGEST))
                    }
                    USAGE_END_REASON -> if (row != null && row.endReason != UsageGuardRecord.END_REASON_ACTIVE) {
                        add(Slice(row.endReason.toString(), UsageGuardReviewPolicy.endReasonLabel(row.endReason), REQUEST))
                    }
                    BLOCK_SOURCES -> fact.block?.let { add(Slice(it.name, it.label, INTERCEPT, block = it)) }
                    BEHAVIOR_TYPE -> {
                        val label = when (fact.tone) {
                            REQUEST -> R.string.review_work_requests
                            INTERCEPT -> R.string.review_work_blocks
                            else -> R.string.review_work_wins
                        }
                        add(Slice(fact.tone.name, text(label), fact.tone))
                    }
                    RESTRAINT_WAYS -> {
                        val label = when (fact.kind) {
                            CANCELLED_REQUEST -> R.string.review_work_cancel
                            BLOCKER_EARLY_EXIT -> R.string.review_work_window
                            else -> R.string.review_work_early
                        }
                        add(Slice(fact.kind.name, text(label), RESTRAINT))
                    }
                    else -> {
                        if (dimension == USAGE_APPS && fact.rule || dimension == USAGE_RULES && !fact.rule) continue
                        val useEntity = fact.ruleKey in entityKeys && when (fact.kind) {
                            CANCELLED_REQUEST -> true
                            INTERCEPT_APP, INTERCEPT_FOCUS -> !UsageGuardPolicy.isRuleTargetKey(fact.ruleKey)
                            else -> false
                        }
                        if (useEntity) {
                            val type = inferLegacyTargetKind(fact.ruleKey, false, ReviewLens.Requests)
                            add(Slice(fact.ruleKey, fact.title, fact.tone, type, rule = fact.rule))
                        } else {
                            add(Slice(fact.key, fact.title, fact.tone, fact.targetKind, rule = fact.rule))
                        }
                    }
                }
            }
        }
        val groups = slices.groupBy { it.key }.values.sortedWith(
            compareByDescending<List<Slice>> { it.size }.thenBy { it.first().key },
        )
        fun item(slice: Slice, count: Int, remainder: Boolean = false): ReviewBreakdownItem {
            val share = count.toFloat() / slices.size
            val target = slice.key.takeIf { slice.targetKind != null && !remainder }
            val excluded = if (remainder && slice.targetKind != null) groups.take(5).map { it.first().key } else emptyList()
            val selected = when {
                slice.block != null -> route.kind == slice.block
                target != null -> target == route.target && slice.targetKind == route.resolvedTargetKind
                else -> excluded.isNotEmpty() && excluded == route.exclude
            }
            return ReviewBreakdownItem("${dimension.name}_${slice.key}", slice.label, slice.rule, count, share,
                count.toString(), String.format(coreTextLocale(), "%.1f%%", share * 100), slice.tone, selected,
                remainder, target, slice.targetKind, excluded, slice.block, slice.targetKind == ReviewTargetKind.TAG_DIGEST)
        }
        return buildList {
            groups.take(5).forEach { add(item(it.first(), it.size)) }
            if (groups.size > 5) {
                val kind = when (dimension) {
                    USAGE_APPS -> ReviewTargetKind.APP_ENTITY
                    USAGE_RULES -> ReviewTargetKind.USAGE_RULE
                    USAGE_TAGS -> ReviewTargetKind.TAG_DIGEST
                    else -> null
                }
                val other = Slice("remainder:$dimension", text(R.string.review_work_other), NEUTRAL, kind)
                val count = groups.drop(5).sumOf { it.size }
                val result = item(other, count, true)
                add(if (dimension in listOf(TOP_TARGETS, RESTRAINT_TARGETS, BLOCK_TARGETS)) {
                    val omitted = groups.take(5).map { it.first().key }
                    result.copy(filterExclude = omitted, isSelected = omitted == route.exclude)
                } else result)
            }
        }
    }

    val unmatched: ReviewRuleLookup = { kind, _, title, _ -> resolveRuleAttribution(kind, title, emptyList()) }

    fun build(
        route: UsageGuardReviewRoute,
        source: ReviewWorkbenchSource,
        today: LocalDate,
        zone: ZoneId,
        lookup: ReviewRuleLookup = unmatched,
    ): ReviewWorkbenchModel {
        val bounds = route.bounds(today, zone)
        val anchored = route.anchor(today) != null
        val lens = route.effectiveLens
        val period = route.period(bounds)
        val filter = route.copy(
            range = bounds.range, anchorDateIso = null, periodIndex = if (anchored) null else route.periodIndex,
            targetKind = route.resolvedTargetKind,
        )
        val events = source.attemptEvents.map {
            when (it.eventKind) {
                3 -> it.copy(subjectLabel = coreText(R.string.film_web, "网站"))
                2 -> it.copy(subjectLabel = coreText(R.string.analytics_rules_kind_selector, "页面规则"))
                else -> it
            }
        }
        val raw = ReviewSource(source.usageRows, events)
        val current = filter.filter(raw, bounds)
        // Keep event keys local to attribution. The compatibility summary must not expose selector identities.
        fun ReviewSource.safeAttempts() = interceptEvents.map {
            if (it.eventKind == SelfControlAttempt.KIND_SELECTOR_INTERCEPT) it.copy(eventKey = it.reviewKey()) else it
        }
        val previousBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(bounds.range, bounds.startDate.minusDays(1), zone)
        val previous = filter.filter(raw, previousBounds)
        val before = DigitalSelfDisciplineReviewPolicy.summarize(
            previous.usageRows, previous.safeAttempts(), previousBounds, route.type, route.kind,
        )
        val summary = DigitalSelfDisciplineReviewPolicy.summarize(
            current.usageRows, current.safeAttempts(), bounds, route.type, route.kind, previousSummary = before,
        )
        fun exitsIn(window: DigitalSelfDisciplineReviewPolicy.RangeBounds): List<ReviewEarlyExitFact> {
            val selected = filter.period(window)
            return source.earlyExits.filter {
                window.contains(it.occurredAt) &&
                    (selected == null || it.occurredAt in selected.startAt until selected.endAt) &&
                    route.matchesUsage(it.targetKey) && it.savedDurationMs > 0
            }.distinctBy { it.id }
        }
        val exits = exitsIn(bounds)
        val savings = source.earlyExits.filterNot { it.isAppBlockerWindow }.associate { it.id to it.savedDurationMs }
        val rows = facts(current, if (lens == ReviewLens.Blocks || lens == ReviewLens.Requests) emptyList() else exits, savings)
            .sortedWith(compareByDescending<Fact> { it.at }.thenByDescending { it.id })
        val groups = rows.groupBy { Instant.ofEpochMilli(it.at).atZone(zone).toLocalDate() }.map { (date, items) ->
            ReviewEvidenceDayGroup(
                date, items.size,
                keyAt = { items[it].id },
                contentTypeAt = { items[it].kind.name },
                rowAt = { items[it].row(date, zone, lookup) },
            )
        }
        val dimensions = when (lens) {
            ReviewLens.Requests -> listOf(USAGE_APPS, USAGE_RULES, USAGE_TAGS, USAGE_END_REASON)
            ReviewLens.Blocks -> listOf(BLOCK_TARGETS, BLOCK_SOURCES)
            ReviewLens.All -> listOf(TOP_TARGETS, BEHAVIOR_TYPE)
            ReviewLens.Restraint -> listOf(RESTRAINT_TARGETS, RESTRAINT_WAYS)
        }
        val pulse = HomeDashboardPolicy.periods(bounds).mapIndexed { index, bucket ->
            val slice = rows.filter { it.at in bucket.startAt until bucket.endAt }
            val cancelled = slice.count { it.kind == CANCELLED_REQUEST }
            val early = slice.count { it.kind == USAGE_EARLY_EXIT || it.kind == BLOCKER_EARLY_EXIT }
            ReviewPulseBucket(index, bucket.label, bucket.fullLabel, bucket.startAt, bucket.endAt,
                slice.count { it.tone == REQUEST }, cancelled + early, cancelled, early,
                slice.count { it.tone == INTERCEPT }, index.takeUnless { anchored })
        }
        val requests = current.usageRows.size
        val blocks = current.interceptEvents.count { SelfControlAttempt.isInterceptKind(it.eventKind) }
        val cancels = if (lens == ReviewLens.Requests) {
            filter.withLens(ReviewLens.Restraint).filter(raw, bounds).interceptEvents.size
        } else current.interceptEvents.count { it.eventKind == 5 }
        val saved = duration(exits.sumOf { it.savedDurationMs })
        val average = duration(summary.intervalStats.averageMs)
        val totalMinutes = summary.usageDetails?.totalRequestedMinutes ?: 0L
        val wins = cancels + exits.size
        val headline = when (lens) {
            ReviewLens.All -> text(R.string.review_work_all_title, requests, wins, blocks)
            ReviewLens.Requests -> text(R.string.review_work_requests_title, requests, totalMinutes)
            ReviewLens.Blocks -> text(R.string.review_work_blocks_title, blocks, average)
            ReviewLens.Restraint -> text(R.string.review_work_wins_title, cancels, exits.size, saved)
        }
        val requestTile = ReviewMetricTile(text(R.string.review_work_requests), requests.toString(), REQUEST)
        val blockTile = ReviewMetricTile(text(R.string.review_work_blocks), blocks.toString(), INTERCEPT)
        val gapTile = ReviewMetricTile(text(R.string.review_work_gap), average, NEUTRAL)
        val winTile = ReviewMetricTile(text(R.string.review_work_wins), wins.toString(), RESTRAINT,
            if (lens == ReviewLens.All) "${text(R.string.review_work_saved)} $saved" else null)
        val tiles = when (lens) {
            ReviewLens.All -> listOf(requestTile, winTile, blockTile, gapTile)
            ReviewLens.Requests -> listOf(requestTile,
                ReviewMetricTile(text(R.string.review_work_duration), text(R.string.review_work_minutes, totalMinutes), REQUEST),
                gapTile, ReviewMetricTile(text(R.string.review_work_ratio), ratio(summary.ratioStats?.average), NEUTRAL))
            ReviewLens.Restraint -> listOf(winTile,
                ReviewMetricTile(text(R.string.review_work_cancel), cancels.toString(), RESTRAINT),
                ReviewMetricTile(text(R.string.review_work_early), exits.size.toString(), RESTRAINT),
                ReviewMetricTile(text(R.string.review_work_saved), saved, NEUTRAL))
            ReviewLens.Blocks -> listOf(blockTile,
                ReviewMetricTile(text(R.string.review_work_valid), summary.coverage.validIntervalCount.toString(), INTERCEPT),
                gapTile, ReviewMetricTile(text(R.string.review_work_median), duration(summary.intervalStats.medianMs), NEUTRAL))
        }
        val trend = if (lens == ReviewLens.Requests || lens == ReviewLens.Blocks) {
            DigitalSelfDisciplineReviewPresentation.trend(summary, route.metric)
        } else null
        val progress = bounds.endDateExclusive > today
        val tag = route.resolvedTargetKind == ReviewTargetKind.TAG_DIGEST
        val incompatible = when {
            tag && (lens == ReviewLens.Blocks || lens == ReviewLens.Restraint) -> IncompatibleFilterHint.TagRequiresRequests
            lens == ReviewLens.Blocks && route.kind != ReviewKind.All && route.resolvedTargetKind in
                listOf(ReviewTargetKind.APP_BLOCKER, ReviewTargetKind.SELECTOR_INTERCEPT,
                    ReviewTargetKind.URL_INTERCEPT, ReviewTargetKind.FOCUS_INTERCEPT) &&
                attemptTargetKind(route.kind.eventKind) != route.resolvedTargetKind -> IncompatibleFilterHint.ConflictingBlockKind
            route.target != null && when (route.resolvedTargetKind) {
                ReviewTargetKind.USAGE_RULE -> lens == ReviewLens.Blocks
                ReviewTargetKind.CANCELLED_TARGET -> lens == ReviewLens.Blocks || lens == ReviewLens.Requests
                ReviewTargetKind.APP_ENTITY, ReviewTargetKind.TAG_DIGEST, null -> false
                else -> lens == ReviewLens.Requests || lens == ReviewLens.Restraint
            } -> IncompatibleFilterHint.TargetRequiresDifferentLens
            else -> null
        }
        val context = listOfNotNull(
            route.anchor(today)?.toString(), period?.fullLabel,
            when {
                route.exclude.isNotEmpty() -> text(R.string.review_work_other)
                tag -> text(R.string.review_work_tag)
                route.target != null -> rows.firstOrNull()?.title ?: text(R.string.review_work_filter)
                else -> null
            },
        ).joinToString(" · ").ifEmpty { null }
        val attribution = if (route.target == null || tag || source.partialSourceFailed || rows.isEmpty()) null else {
            rows.asSequence().map { lookup(it.ruleKind, it.ruleKey, it.title, it.at) }
                .distinctBy { (it as? RuleAttribution.Unique)?.ruleKey }.take(2).singleOrNull() as? RuleAttribution.Unique
        }
        val strip = if (lens == ReviewLens.Requests && !tag && incompatible == null) {
            val rate = if (requests + cancels > 0) String.format(coreTextLocale(), " (%.1f%%)", 100.0 * cancels / (requests + cancels)) else ""
            "${text(R.string.review_work_cancel)} $cancels$rate · ${text(R.string.review_work_early)} ${exits.size} · ${text(R.string.review_work_saved)} $saved"
        } else null
        val previousCount = if (source.partialSourceFailed || incompatible != null) null else {
            val early = if (lens == ReviewLens.All || lens == ReviewLens.Restraint) exitsIn(previousBounds).size else 0
            previous.usageRows.size + previous.interceptEvents.size + early
        }
        return ReviewWorkbenchModel(
            bounds, progress, anchored,
            if (bounds.range == ReviewRange.Today) bounds.startDate.toString() else "${bounds.startDate} – ${bounds.endDateExclusive.minusDays(1)}",
            context, attribution, incompatible, headline,
            when {
                source.partialSourceFailed -> text(R.string.review_work_partial)
                lens == ReviewLens.Restraint -> text(R.string.review_work_note)
                progress -> text(R.string.review_work_progress)
                else -> null
            },
            tiles, strip, trend?.coverageText ?: text(R.string.review_work_records, rows.size),
            summary.usageDetails?.let { text(R.string.review_work_active, requests - it.activeCount, it.activeCount) },
            pulse, trend, dimensions, dimensions.associateWith { breakdown(it, rows, route) },
            groups, rows.size, source.partialSourceFailed, summary,
            previousCount, previousCount?.takeUnless { progress }?.let { rows.size - it },
        )
    }
}
