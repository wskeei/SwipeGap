package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSessionLog
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.earlyExitIn
import io.github.wskeei.swipegap.data.isGroupExit

/**
 * Pure per-rule review & effectiveness aggregation policy answering "Which rules help me?"
 *
 * Presents strictly observed behavioral data per rule (triggers, voluntary abandonments,
 * early exits, before-vs-after re-request interval comparisons, and temporary disable frequency)
 * without ever asserting causation.
 */
object RuleEffectivenessPolicy {

    enum class RuleKind {
        USAGE_GUARD_APP,
        USAGE_GUARD_RULE,
        APP_BLOCKER,
        URL_BLOCKER,
        FOCUS_RULE,
        SELECTOR_INTERCEPT,
    }

    enum class ComparisonStatus {
        OBSERVED,
        INSUFFICIENT_BEFORE,
        INSUFFICIENT_AFTER,
        NO_ANCHOR,
    }

    enum class RuleEventType {
        INTERCEPTED,
        REQUESTED,
        ABANDONED_REQUEST,
        EARLY_EXIT,
        DISABLED_TEMPORARILY,
        ENABLED,
        AUTO_REENABLED,
    }

    data class RuleTimelineEvent(
        val id: String,
        val type: RuleEventType,
        val occurredAt: Long,
        val detailMs: Long? = null,
    )

    data class BeforeAfterIntervalComparison(
        val anchorEpochMs: Long?,
        val beforeMedianMs: Long?,
        val afterMedianMs: Long?,
        val beforeSampleCount: Int,
        val afterSampleCount: Int,
        val deltaMedianMs: Long?,
        val status: ComparisonStatus,
        val measuresIntercepts: Boolean = false,
    )

    data class RuleReviewSummary(
        val ruleKey: String,
        val ruleKind: RuleKind,
        val title: String,
        val targetId: String,
        val currentlyEnabled: Boolean?,
        val triggerCount: Int,
        val interceptCount: Int,
        val requestCount: Int,
        val abandonedRequestCount: Int,
        val abandonRate: Double?,
        val earlyExitCount: Int,
        val savedDurationMs: Long,
        val temporaryDisableCount: Int,
        val autoReenableCount: Int,
        val lastDisabledAt: Long?,
        val beforeAfterComparison: BeforeAfterIntervalComparison,
        val recentEvents: List<RuleTimelineEvent>,
    ) {
        val frequentlyDisabled: Boolean get() = temporaryDisableCount >= 2
        val hasObservedActivity: Boolean
            get() = triggerCount > 0 || abandonedRequestCount > 0 || earlyExitCount > 0 ||
                temporaryDisableCount > 0 || autoReenableCount > 0
    }

    data class RuleReviewCatalog(
        val rules: List<RuleReviewSummary>,
        val frequentlyDisabledRules: List<RuleReviewSummary>,
        val rulesWithBeforeAfter: List<RuleReviewSummary>,
    ) {
        fun usageRule(targetKey: String): RuleReviewSummary? {
            val key = if (UsageGuardPolicy.isRuleTargetKey(targetKey)) targetKey
            else RuleLifecycleEvent.usageGuardAppKey(targetKey)
            return rules.firstOrNull { it.ruleKey == key &&
                (it.ruleKind == RuleKind.USAGE_GUARD_APP || it.ruleKind == RuleKind.USAGE_GUARD_RULE) }
        }
    }

    private const val MIN_COMPARISON_SAMPLES = 2
    private const val BEFORE_AFTER_WINDOW_MS = 14L * 24L * 60L * 60L * 1_000L

    fun buildCatalog(
        rangeStartAt: Long,
        rangeEndAt: Long,
        usageRecordsAll: List<UsageGuardRecord>,
        attemptEventsAll: List<SelfControlAttemptEvent>,
        positiveEventsAll: List<PositiveReinforcementEvent>,
        lifecycleEventsAll: List<RuleLifecycleEvent>,
        usageGuardProfiles: List<UsageGuardAppProfile> = emptyList(),
        ruleUsageConfigs: List<RuleUsageRequestConfig> = emptyList(),
        blockTimeRules: List<BlockTimeRule> = emptyList(),
        appGroups: List<AppGroup> = emptyList(),
        urlBlockRules: List<UrlBlockRule> = emptyList(),
        focusRules: List<FocusRule> = emptyList(),
        focusSessionLogs: List<FocusSessionLog> = emptyList(),
        appNameResolver: (String) -> String? = { null },
        groupFallback: String = "—",
    ): RuleReviewCatalog {
        val groupsById = appGroups.associateBy { it.id }
        val inRangeUsage = usageRecordsAll.filter { it.requestedAt in rangeStartAt until rangeEndAt }
        val completedEarly = usageRecordsAll.filter { it.earlyExitIn(rangeStartAt, rangeEndAt) }
        val inRangeAttempts = attemptEventsAll.filter { it.occurredAt in rangeStartAt until rangeEndAt }
        val inRangePositive = positiveEventsAll.filter { it.occurredAt in rangeStartAt until rangeEndAt }
        val inRangeLifecycle = lifecycleEventsAll.filter { it.occurredAt in rangeStartAt until rangeEndAt }

        val summaries = mutableMapOf<String, RuleReviewSummary>()

        // 1. Usage Guard App Rules (configured profiles + any app with UsageGuard records/cancels)
        val usageAppIds = buildSet {
            usageGuardProfiles.filter { it.selectedTarget }.forEach { add(it.appId) }
            completedEarly.filterNot { it.isRuleTarget }.forEach { add(it.appId) }
            inRangeUsage.filter { !it.isRuleTarget }.forEach { add(it.appId) }
            inRangeAttempts
                .filter { it.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED && !UsageGuardPolicy.isRuleTargetKey(it.subjectId) }
                .forEach { add(it.subjectId) }
            inRangeLifecycle
                .filter { it.ruleKind == RuleLifecycleEvent.KIND_USAGE_GUARD_APP }
                .forEach { add(it.targetId) }
        }
        val profilesByApp = usageGuardProfiles.associateBy { it.appId }
        usageAppIds.filter { it.isNotBlank() }.forEach { appId ->
            val ruleKey = RuleLifecycleEvent.usageGuardAppKey(appId)
            val profile = profilesByApp[appId]
            val appRecordsInRange = inRangeUsage.filter { !it.isRuleTarget && it.appId == appId }
            val appRecordsAll = usageRecordsAll.filter { !it.isRuleTarget && it.appId == appId }
            val cancels = inRangeAttempts.filter {
                it.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED && it.subjectId == appId
            }
            val earlyExits = completedEarly.filter { !it.isRuleTarget && it.appId == appId }
            val savedMs = earlyExits.sumOf { it.expiresAt - it.endedAt }
            val lifeAll = lifecycleEventsAll.filter { it.ruleKey == ruleKey }
            val lifeInRange = inRangeLifecycle.filter { it.ruleKey == ruleKey }
            val anchor = resolveEnableAnchor(lifeAll, profile?.updatedAt?.takeIf { it > 0L })
            val comparison = compareIntervalsBeforeAfter(
                anchorEpochMs = anchor,
                samples = appRecordsAll.mapNotNull { rec ->
                    rec.requestGapMs?.takeIf { it >= 0L }?.let { rec.requestedAt to it }
                },
            )
            val label = appNameResolver(appId)?.takeIf { it.isNotBlank() }
                ?: appRecordsAll.lastOrNull()?.appName?.takeIf { it.isNotBlank() }
                ?: cancels.lastOrNull()?.subjectLabel?.takeIf { it.isNotBlank() }
                ?: appId
            val recentEvents = buildRecentEvents(
                requests = appRecordsInRange,
                intercepts = emptyList(),
                cancels = cancels,
                earlyExitRecords = earlyExits,
                lifecycle = lifeInRange,
            )
            val requestCount = appRecordsInRange.size
            val abandonedCount = cancels.size
            val denom = requestCount + abandonedCount
            summaries[ruleKey] = RuleReviewSummary(
                ruleKey = ruleKey,
                ruleKind = RuleKind.USAGE_GUARD_APP,
                title = label,
                targetId = appId,
                currentlyEnabled = profile?.selectedTarget,
                triggerCount = requestCount + abandonedCount,
                interceptCount = 0,
                requestCount = requestCount,
                abandonedRequestCount = abandonedCount,
                abandonRate = if (denom > 0) abandonedCount.toDouble() / denom else null,
                earlyExitCount = earlyExits.size,
                savedDurationMs = savedMs,
                temporaryDisableCount = lifeInRange.count { it.action == RuleLifecycleEvent.ACTION_DISABLED },
                autoReenableCount = lifeInRange.count { it.action == RuleLifecycleEvent.ACTION_AUTO_REENABLED },
                lastDisabledAt = lifeAll.lastOrNull { it.action == RuleLifecycleEvent.ACTION_DISABLED }?.occurredAt,
                beforeAfterComparison = comparison,
                recentEvents = recentEvents,
            )
        }

        // 2. Usage Guard Subscription Rule targets
        val usageRuleKeys = buildSet {
            ruleUsageConfigs.filter { it.enabled }.forEach {
                add(UsageGuardPolicy.ruleTargetKey(it.subsId, it.appId.takeIf { id -> id.isNotEmpty() }, it.groupKey))
            }
            completedEarly.filter { it.isRuleTarget }.forEach { add(it.effectiveTargetKey) }
            inRangeUsage.filter { it.isRuleTarget }.forEach { add(it.effectiveTargetKey) }
            inRangeAttempts
                .filter { it.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED && UsageGuardPolicy.isRuleTargetKey(it.subjectId) }
                .forEach { add(it.subjectId) }
        }
        val configsByRuleKey = ruleUsageConfigs.associateBy {
            UsageGuardPolicy.ruleTargetKey(it.subsId, it.appId.takeIf { id -> id.isNotEmpty() }, it.groupKey)
        }
        usageRuleKeys.forEach { ruleKey ->
            val config = configsByRuleKey[ruleKey]
            val recsInRange = inRangeUsage.filter { it.effectiveTargetKey == ruleKey }
            val recsAll = usageRecordsAll.filter { it.effectiveTargetKey == ruleKey }
            val cancels = inRangeAttempts.filter {
                it.eventKind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED && it.subjectId == ruleKey
            }
            val earlyExits = completedEarly.filter { it.effectiveTargetKey == ruleKey }
            val savedMs = earlyExits.sumOf { it.expiresAt - it.endedAt }
            val lifeAll = lifecycleEventsAll.filter { it.ruleKey == ruleKey }
            val lifeInRange = inRangeLifecycle.filter { it.ruleKey == ruleKey }
            val anchor = resolveEnableAnchor(lifeAll, config?.updatedAt?.takeIf { it > 0L })
            val comparison = compareIntervalsBeforeAfter(
                anchorEpochMs = anchor,
                samples = recsAll.mapNotNull { rec ->
                    rec.requestGapMs?.takeIf { it >= 0L }?.let { rec.requestedAt to it }
                },
            )
            val label = recsAll.lastOrNull()?.appName?.takeIf { it.isNotBlank() }
                ?: cancels.lastOrNull()?.subjectLabel?.takeIf { it.isNotBlank() }
                ?: lifeAll.lastOrNull()?.ruleLabel?.takeIf { it.isNotBlank() }
                ?: config?.appId?.let { appNameResolver(it) }
                ?: ruleKey
            val denom = recsInRange.size + cancels.size
            summaries[ruleKey] = RuleReviewSummary(
                ruleKey = ruleKey,
                ruleKind = RuleKind.USAGE_GUARD_RULE,
                title = label,
                targetId = config?.appId ?: recsAll.lastOrNull()?.appId.orEmpty(),
                currentlyEnabled = config?.enabled,
                triggerCount = recsInRange.size + cancels.size,
                interceptCount = 0,
                requestCount = recsInRange.size,
                abandonedRequestCount = cancels.size,
                abandonRate = if (denom > 0) cancels.size.toDouble() / denom else null,
                earlyExitCount = earlyExits.size,
                savedDurationMs = savedMs,
                temporaryDisableCount = lifeInRange.count { it.action == RuleLifecycleEvent.ACTION_DISABLED },
                autoReenableCount = lifeInRange.count { it.action == RuleLifecycleEvent.ACTION_AUTO_REENABLED },
                lastDisabledAt = lifeAll.lastOrNull { it.action == RuleLifecycleEvent.ACTION_DISABLED }?.occurredAt,
                beforeAfterComparison = comparison,
                recentEvents = buildRecentEvents(
                    requests = recsInRange,
                    intercepts = emptyList(),
                    cancels = cancels,
                    earlyExitRecords = earlyExits,
                    lifecycle = lifeInRange,
                ),
            )
        }

        // 3. App Blocker Rules (configured BlockTimeRule + historical app blocker attempts)
        fun members(rule: BlockTimeRule): Set<String> =
            if (rule.targetType == BlockTimeRule.TARGET_TYPE_GROUP) {
                rule.targetId.toLongOrNull()?.let { groupsById[it]?.getAppList() }.orEmpty().toSet()
            } else setOf(rule.targetId)

        // Legacy events have only a package. Keep ambiguous attempts in a target-only row.
        val candidates = blockTimeRules.filter { it.targetType == BlockTimeRule.TARGET_TYPE_APP }
            .groupBy { it.targetId }
        val attributed = attemptEventsAll.filter { it.eventKind == SelfControlAttempt.KIND_APP_BLOCKER }
            .groupBy { event ->
                candidates[event.subjectId]?.singleOrNull { it.createdAt <= event.occurredAt }?.id
            }
        val blockerExits = inRangePositive.filter { it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END }
            .groupBy { event ->
                blockTimeRules.singleOrNull {
                    val type = if (event.isGroupExit) BlockTimeRule.TARGET_TYPE_GROUP else BlockTimeRule.TARGET_TYPE_APP
                    it.targetType == type && it.targetId == event.targetKey.removePrefix("group:") &&
                        it.createdAt <= event.occurredAt
                }?.id
            }
        blockTimeRules.forEach { rule ->
            val ruleKey = RuleLifecycleEvent.appBlockerRuleKey(rule.id)
            val memberApps = members(rule)
            val label = if (rule.targetType == BlockTimeRule.TARGET_TYPE_GROUP) {
                rule.targetId.toLongOrNull()?.let { groupsById[it]?.name?.displayName() } ?: groupFallback
            } else {
                appNameResolver(rule.targetId)?.displayName() ?: rule.targetId.displayName() ?: groupFallback
            }
            val interceptsAll = attributed[rule.id].orEmpty()
            val interceptsInRange = interceptsAll.filter { it.occurredAt in rangeStartAt until rangeEndAt }
            val earlyPos = blockerExits[rule.id].orEmpty()
            val lifeAll = lifecycleEventsAll.filter {
                it.ruleKey == ruleKey ||
                    (rule.targetType == BlockTimeRule.TARGET_TYPE_GROUP &&
                        it.ruleKey == RuleLifecycleEvent.appGroupKey(rule.targetId.toLongOrNull() ?: -1L))
            }
            val lifeInRange = inRangeLifecycle.filter { ev -> lifeAll.any { it.id == ev.id } }
            val anchor = resolveEnableAnchor(lifeAll, rule.createdAt.takeIf { it > 0L })
            // For App Blocker rules, observe re-request intervals on those apps before vs after, falling back to intercept intervals
            val usageSamples = usageRecordsAll
                .filter { !it.isRuleTarget && it.appId in memberApps }
                .mapNotNull { rec -> rec.requestGapMs?.takeIf { it >= 0L }?.let { rec.requestedAt to it } }
            val usageComparison = compareIntervalsBeforeAfter(anchor, usageSamples)
            val comparison = if (usageComparison.status == ComparisonStatus.OBSERVED) usageComparison else {
                compareIntervalsBeforeAfter(
                    anchor,
                    interceptsAll.mapNotNull { ev -> ev.intervalMs?.let { ev.occurredAt to it } },
                ).copy(measuresIntercepts = true)
            }
            summaries[ruleKey] = RuleReviewSummary(
                ruleKey = ruleKey,
                ruleKind = RuleKind.APP_BLOCKER,
                title = label,
                targetId = rule.targetId,
                currentlyEnabled = rule.enabled,
                triggerCount = interceptsInRange.size,
                interceptCount = interceptsInRange.size,
                requestCount = 0,
                abandonedRequestCount = 0,
                abandonRate = null,
                earlyExitCount = earlyPos.size,
                savedDurationMs = earlyPos.sumOf { it.savedDurationMs },
                temporaryDisableCount = lifeInRange.count { it.action == RuleLifecycleEvent.ACTION_DISABLED },
                autoReenableCount = lifeInRange.count { it.action == RuleLifecycleEvent.ACTION_AUTO_REENABLED },
                lastDisabledAt = lifeAll.lastOrNull { it.action == RuleLifecycleEvent.ACTION_DISABLED }?.occurredAt,
                beforeAfterComparison = comparison,
                recentEvents = buildRecentEvents(
                    requests = emptyList(),
                    intercepts = interceptsInRange,
                    cancels = emptyList(),
                    earlyExitPositive = earlyPos,
                    lifecycle = lifeInRange,
                ),
            )
        }

        // Unmatched App Blocker targets (e.g. deleted rules with historical blocks)
        val unmatchedBlocks = attributed[null].orEmpty()
            .filter { it.occurredAt in rangeStartAt until rangeEndAt }
            .groupBy { false to it.subjectId }
        val unmatchedExits = blockerExits[null].orEmpty()
            .groupBy { it.isGroupExit to it.targetKey.removePrefix("group:") }
        (unmatchedBlocks.keys + unmatchedExits.keys).forEach { target ->
            val (group, appId) = target
            val intercepts = unmatchedBlocks[target].orEmpty()
            val exits = unmatchedExits[target].orEmpty()
            val ruleKey = if (group) "app_blocker_group:$appId" else "app_blocker_app:$appId"
            val label = exits.lastOrNull()?.targetLabel?.displayName()
                ?: if (group) groupsById[appId.toLongOrNull()]?.name?.displayName() ?: groupFallback
                else appNameResolver(appId) ?: intercepts.lastOrNull()?.subjectLabel?.displayName() ?: appId
            summaries[ruleKey] = RuleReviewSummary(
                ruleKey = ruleKey,
                ruleKind = RuleKind.APP_BLOCKER,
                title = label,
                targetId = appId,
                currentlyEnabled = null,
                triggerCount = intercepts.size,
                interceptCount = intercepts.size,
                requestCount = 0,
                abandonedRequestCount = 0,
                abandonRate = null,
                earlyExitCount = exits.size,
                savedDurationMs = exits.sumOf { it.savedDurationMs },
                temporaryDisableCount = 0,
                autoReenableCount = 0,
                lastDisabledAt = null,
                beforeAfterComparison = BeforeAfterIntervalComparison(null, null, null, 0, 0, null, ComparisonStatus.NO_ANCHOR),
                recentEvents = buildRecentEvents(emptyList(), intercepts, emptyList(), exits, emptyList()),
            )
        }

        // 4. URL Block Rules
        val urlRuleIdsCovered = mutableSetOf<String>()
        urlBlockRules.forEach { rule ->
            val ruleKey = RuleLifecycleEvent.urlRuleKey(rule.id)
            val idStr = rule.id.toString()
            urlRuleIdsCovered.add(idStr)
            val interceptsInRange = inRangeAttempts.filter {
                it.eventKind == SelfControlAttempt.KIND_URL_INTERCEPT && it.subjectId == idStr
            }
            val interceptsAll = attemptEventsAll.filter {
                it.eventKind == SelfControlAttempt.KIND_URL_INTERCEPT && it.subjectId == idStr
            }
            val lifeAll = lifecycleEventsAll.filter { it.ruleKey == ruleKey }
            val lifeInRange = inRangeLifecycle.filter { it.ruleKey == ruleKey }
            val anchor = resolveEnableAnchor(lifeAll, null)
            val comparison = compareIntervalsBeforeAfter(
                anchorEpochMs = anchor,
                samples = interceptsAll.mapNotNull { ev -> ev.intervalMs?.takeIf { it >= 0L }?.let { ev.occurredAt to it } },
            ).copy(measuresIntercepts = true)
            val safeLabel = RuleLifecycleEvent.sanitizeLabel(
                rule.name.displayName() ?: interceptsAll.lastOrNull()?.subjectLabel?.displayName() ?: "Web",
                "Web",
            )
            summaries[ruleKey] = RuleReviewSummary(
                ruleKey = ruleKey,
                ruleKind = RuleKind.URL_BLOCKER,
                title = safeLabel,
                targetId = idStr,
                currentlyEnabled = rule.enabled,
                triggerCount = interceptsInRange.size,
                interceptCount = interceptsInRange.size,
                requestCount = 0,
                abandonedRequestCount = 0,
                abandonRate = null,
                earlyExitCount = 0,
                savedDurationMs = 0L,
                temporaryDisableCount = lifeInRange.count { it.action == RuleLifecycleEvent.ACTION_DISABLED },
                autoReenableCount = lifeInRange.count { it.action == RuleLifecycleEvent.ACTION_AUTO_REENABLED },
                lastDisabledAt = lifeAll.lastOrNull { it.action == RuleLifecycleEvent.ACTION_DISABLED }?.occurredAt,
                beforeAfterComparison = comparison,
                recentEvents = buildRecentEvents(emptyList(), interceptsInRange, emptyList(), emptyList(), lifeInRange),
            )
        }

        // 5. Focus Rules. Historic event keys identify the blocked application, not a rule.
        // Associate only with a uniquely observed scheduled session, not the current whitelist.
        val attributedFocusEvents = attemptEventsAll
            .filter { it.eventKind == SelfControlAttempt.KIND_FOCUS_INTERCEPT }
            .mapNotNull { event ->
                val matchingSessions = focusSessionLogs.filter { log ->
                    val end = if (log.endedAt > 0L) log.endedAt else log.plannedEndAt
                    event.occurredAt in log.startedAt until end
                }
                val session = matchingSessions.singleOrNull()?.takeIf { !it.isManual && it.endedAt > 0L }
                session?.ruleId?.let { it to event }
            }.groupBy({ it.first }, { it.second })
        focusRules.forEach { rule ->
            val ruleKey = RuleLifecycleEvent.focusRuleKey(rule.id)
            val lifeAll = lifecycleEventsAll.filter { it.ruleKey == ruleKey }
            val lifeInRange = inRangeLifecycle.filter { it.ruleKey == ruleKey }
            val focusAllIntercepts = attributedFocusEvents[rule.id].orEmpty()
            val focusIntercepts = focusAllIntercepts.filter { it.occurredAt in rangeStartAt until rangeEndAt }
            val anchor = resolveEnableAnchor(lifeAll, null)
            val comparison = compareIntervalsBeforeAfter(
                anchorEpochMs = anchor,
                samples = focusAllIntercepts.mapNotNull { ev -> ev.intervalMs?.takeIf { it >= 0L }?.let { ev.occurredAt to it } },
            ).copy(measuresIntercepts = true)
            summaries[ruleKey] = RuleReviewSummary(
                ruleKey = ruleKey,
                ruleKind = RuleKind.FOCUS_RULE,
                title = rule.name.ifBlank { "Focus #${rule.id}" },
                targetId = rule.id.toString(),
                currentlyEnabled = rule.enabled,
                triggerCount = focusIntercepts.size,
                interceptCount = focusIntercepts.size,
                requestCount = 0,
                abandonedRequestCount = 0,
                abandonRate = null,
                earlyExitCount = 0,
                savedDurationMs = 0L,
                temporaryDisableCount = lifeInRange.count { it.action == RuleLifecycleEvent.ACTION_DISABLED },
                autoReenableCount = lifeInRange.count { it.action == RuleLifecycleEvent.ACTION_AUTO_REENABLED },
                lastDisabledAt = lifeAll.lastOrNull { it.action == RuleLifecycleEvent.ACTION_DISABLED }?.occurredAt,
                beforeAfterComparison = comparison,
                recentEvents = buildRecentEvents(emptyList(), focusIntercepts, emptyList(), emptyList(), lifeInRange),
            )
        }

        // 6. Selector Intercept Rules with recorded blocks or disable events
        inRangeAttempts
            .filter { it.eventKind == SelfControlAttempt.KIND_SELECTOR_INTERCEPT }
            .groupBy { it.eventKey }
            .forEach { (eventKey, intercepts) ->
                val label = intercepts.last().subjectLabel.ifBlank { intercepts.last().subjectId }
                summaries[eventKey] = RuleReviewSummary(
                    ruleKey = eventKey,
                    ruleKind = RuleKind.SELECTOR_INTERCEPT,
                    title = RuleLifecycleEvent.sanitizeLabel(label, "Selector Rule"),
                    targetId = intercepts.last().subjectId,
                    currentlyEnabled = null,
                    triggerCount = intercepts.size,
                    interceptCount = intercepts.size,
                    requestCount = 0,
                    abandonedRequestCount = 0,
                    abandonRate = null,
                    earlyExitCount = 0,
                    savedDurationMs = 0L,
                    temporaryDisableCount = 0,
                    autoReenableCount = 0,
                    lastDisabledAt = null,
                    beforeAfterComparison = compareIntervalsBeforeAfter(null, emptyList()),
                    recentEvents = buildRecentEvents(emptyList(), intercepts, emptyList(), emptyList(), emptyList()),
                )
            }

        val sorted = summaries.values
            .filter { it.hasObservedActivity || it.currentlyEnabled == true }
            .sortedWith(
                compareByDescending<RuleReviewSummary> { it.triggerCount + it.earlyExitCount + it.temporaryDisableCount * 2 }
                    .thenByDescending { it.temporaryDisableCount }
                    .thenBy { it.title },
            )

        return RuleReviewCatalog(
            rules = sorted,
            frequentlyDisabledRules = sorted.filter { it.frequentlyDisabled }
                .sortedByDescending { it.temporaryDisableCount },
            rulesWithBeforeAfter = sorted.filter {
                it.beforeAfterComparison.status == ComparisonStatus.OBSERVED
            },
        )
    }

    internal fun resolveEnableAnchor(
        lifecycleEvents: List<RuleLifecycleEvent>,
        fallbackCreatedOrUpdatedAt: Long?,
    ): Long? {
        val earliestEnable = lifecycleEvents
            .filter { it.action == RuleLifecycleEvent.ACTION_ENABLED }
            .minByOrNull { it.occurredAt }
            ?.occurredAt
        return earliestEnable ?: fallbackCreatedOrUpdatedAt?.takeIf { it > 0L }
    }

    internal fun compareIntervalsBeforeAfter(
        anchorEpochMs: Long?,
        samples: List<Pair<Long, Long>>,
    ): BeforeAfterIntervalComparison {
        if (anchorEpochMs == null || anchorEpochMs <= 0L) {
            return BeforeAfterIntervalComparison(
                anchorEpochMs = null,
                beforeMedianMs = null,
                afterMedianMs = null,
                beforeSampleCount = 0,
                afterSampleCount = 0,
                deltaMedianMs = null,
                status = ComparisonStatus.NO_ANCHOR,
            )
        }
        val beforeWindowStart = (anchorEpochMs - BEFORE_AFTER_WINDOW_MS).coerceAtLeast(0L)
        val afterWindowEnd = anchorEpochMs + BEFORE_AFTER_WINDOW_MS
        val before = samples
            .filter { (ts, gap) -> ts in beforeWindowStart until anchorEpochMs && gap >= 0L }
            .map { it.second }
            .sorted()
        val after = samples
            .filter { (ts, gap) -> ts in anchorEpochMs until afterWindowEnd && gap >= 0L }
            .map { it.second }
            .sorted()

        val beforeMedian = medianOfSorted(before)
        val afterMedian = medianOfSorted(after)
        val status = when {
            before.size < MIN_COMPARISON_SAMPLES -> ComparisonStatus.INSUFFICIENT_BEFORE
            after.size < MIN_COMPARISON_SAMPLES -> ComparisonStatus.INSUFFICIENT_AFTER
            else -> ComparisonStatus.OBSERVED
        }
        val delta = if (status == ComparisonStatus.OBSERVED && beforeMedian != null && afterMedian != null) {
            afterMedian - beforeMedian
        } else {
            null
        }
        return BeforeAfterIntervalComparison(
            anchorEpochMs = anchorEpochMs,
            beforeMedianMs = beforeMedian,
            afterMedianMs = afterMedian,
            beforeSampleCount = before.size,
            afterSampleCount = after.size,
            deltaMedianMs = delta,
            status = status,
        )
    }

    private fun buildRecentEvents(
        requests: List<UsageGuardRecord>,
        intercepts: List<SelfControlAttemptEvent>,
        cancels: List<SelfControlAttemptEvent>,
        earlyExitPositive: List<PositiveReinforcementEvent> = emptyList(),
        lifecycle: List<RuleLifecycleEvent>,
        earlyExitRecords: List<UsageGuardRecord> = emptyList(),
    ): List<RuleTimelineEvent> {
        val all = mutableListOf<RuleTimelineEvent>()
        requests.forEach { rec ->
            all.add(
                RuleTimelineEvent(
                    id = "req_${rec.id}",
                    type = RuleEventType.REQUESTED,
                    occurredAt = rec.requestedAt,
                    detailMs = rec.requestGapMs,
                ),
            )
        }
        earlyExitRecords.forEach { rec ->
            all.add(
                RuleTimelineEvent(
                    id = "early_${rec.id}",
                    type = RuleEventType.EARLY_EXIT,
                    occurredAt = rec.endedAt,
                    detailMs = rec.expiresAt - rec.endedAt,
                ),
            )
        }
        intercepts.forEach { ev ->
            all.add(
                RuleTimelineEvent(
                    id = "int_${ev.id}",
                    type = RuleEventType.INTERCEPTED,
                    occurredAt = ev.occurredAt,
                    detailMs = ev.intervalMs,
                ),
            )
        }
        cancels.forEach { ev ->
            all.add(
                RuleTimelineEvent(
                    id = "can_${ev.id}",
                    type = RuleEventType.ABANDONED_REQUEST,
                    occurredAt = ev.occurredAt,
                ),
            )
        }
        earlyExitPositive.forEach { ev ->
            val alreadyIn = all.any { it.type == RuleEventType.EARLY_EXIT && kotlin.math.abs(it.occurredAt - ev.occurredAt) < 5_000L }
            if (!alreadyIn) {
                all.add(
                    RuleTimelineEvent(
                        id = "pos_${ev.id}",
                        type = RuleEventType.EARLY_EXIT,
                        occurredAt = ev.occurredAt,
                        detailMs = ev.savedDurationMs,
                    ),
                )
            }
        }
        lifecycle.forEach { ev ->
            val type = when (ev.action) {
                RuleLifecycleEvent.ACTION_DISABLED -> RuleEventType.DISABLED_TEMPORARILY
                RuleLifecycleEvent.ACTION_AUTO_REENABLED -> RuleEventType.AUTO_REENABLED
                else -> RuleEventType.ENABLED
            }
            all.add(
                RuleTimelineEvent(
                    id = "life_${ev.id}",
                    type = type,
                    occurredAt = ev.occurredAt,
                ),
            )
        }
        return all.sortedByDescending { it.occurredAt }.take(30)
    }

    private fun medianOfSorted(sorted: List<Long>): Long? {
        if (sorted.isEmpty()) return null
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2L
    }
}
