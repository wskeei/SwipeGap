package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.RuleAttribution
import io.github.wskeei.swipegap.ui.resolveRuleAttribution
import io.github.wskeei.swipegap.util.*
import io.github.wskeei.swipegap.util.RuleEffectivenessPolicy.RuleKind
import kotlinx.coroutines.flow.*

internal typealias ReviewRuleLookup = (RuleKind, String, String, Long) -> RuleAttribution

internal object ReviewWorkbenchRepository {
    internal fun earlyExits(
        records: List<UsageGuardRecord>,
        rewards: List<PositiveReinforcementEvent>,
        start: Long,
        end: Long,
    ) = buildList {
        records.filter { it.earlyExitIn(start, end) }.forEach {
            add(ReviewEarlyExitFact("usage_early_${it.id}", it.endedAt, it.effectiveTargetKey, it.appName,
                it.expiresAt - it.endedAt, false))
        }
        rewards.filter {
            it.eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END &&
                it.occurredAt in start until end && it.savedDurationMs > 0
        }.forEach {
            // Old reward rows store a bare numeric group ID; the live rule index uses group:<id>.
            val key = if (it.isGroupExit) "group:${it.targetKey.removePrefix("group:")}" else it.targetKey
            add(ReviewEarlyExitFact("blocker_early_${it.id}", it.occurredAt, key, it.targetLabel,
                it.savedDurationMs, true))
        }
    }.distinctBy { it.id }

    private fun <T> Flow<T>.optional(): Flow<T?> = map<T, T?> { it }.catch { emit(null) }

    fun observe(bounds: DigitalSelfDisciplineReviewPolicy.RangeBounds): Flow<ReviewWorkbenchSource> {
        val start = bounds.previousStartAt
        val end = bounds.endAt
        return combine(
            DbSet.usageGuardRecordDao.queryReviewRowsByRequestedAtRange(start, end),
            DbSet.selfControlAttemptDao.queryByOccurredAtRange(start, end),
            DbSet.usageGuardRecordDao.queryOverlappingRange(usageHistoryStart(start), end).optional(),
            DbSet.positiveReinforcementDao.queryByOccurredAtRange(start, end).optional(),
            analyticsTargetNames(includeWeb = true).optional(),
        ) { rows, attempts, records, rewards, names ->
            val events = attempts.map { event ->
                when (event.eventKind) {
                    SelfControlAttempt.KIND_URL_INTERCEPT -> event.copy(subjectLabel = coreText(R.string.film_web, "网站"))
                    SelfControlAttempt.KIND_SELECTOR_INTERCEPT -> event.copy(
                        subjectLabel = coreText(R.string.analytics_rules_kind_selector, "页面规则"),
                    )
                    else -> names?.attempt(event) ?: event
                }
            }
            ReviewWorkbenchSource(
                rows, events,
                earlyExits(records.orEmpty(), rewards.orEmpty().map { names?.positive(it) ?: it }, start, end),
                partialSourceFailed = records == null || rewards == null || names == null,
            )
        }
    }

    // Resolve only modules represented in the visible window. No sleep or lifecycle history.
    fun rules(source: ReviewWorkbenchSource, bounds: DigitalSelfDisciplineReviewPolicy.RangeBounds): Flow<ReviewRuleLookup> {
        val kinds = source.attemptEvents.map { it.eventKind }.toSet()
        val usage = source.usageRows.isNotEmpty() || source.earlyExits.any { !it.isAppBlockerWindow } || 5 in kinds
        val blocker = 1 in kinds || source.earlyExits.any { it.isAppBlockerWindow }
        val apps = combine(
            if (usage) DbSet.usageGuardAppProfileDao.queryAll() else flowOf(emptyList()),
            if (usage) DbSet.ruleUsageRequestConfigDao.queryAll() else flowOf(emptyList()),
            if (blocker) DbSet.blockTimeRuleDao.queryAll() else flowOf(emptyList()),
            if (blocker) DbSet.appGroupDao.queryAll() else flowOf(emptyList()),
        ) { profiles, configs, blocks, groups ->
            val groupIds = groups.map { it.id.toString() }.toSet()
            Triple(
                profiles.filter { it.selectedTarget }.map { it.appId }.toSet(),
                configs.map { UsageGuardPolicy.ruleTargetKey(it.subsId, it.appId, it.groupKey) }.toSet(),
                blocks.groupBy { if (it.targetType == BlockTimeRule.TARGET_TYPE_GROUP) {
                    if (it.targetId in groupIds) "group:${it.targetId}" else null
                } else it.targetId },
            )
        }
        return combine(
            apps,
            if (3 in kinds) DbSet.urlBlockRuleDao.queryAll().map { rules -> rules.map { it.id.toString() }.toSet() }
            else flowOf(emptySet()),
            if (4 in kinds) DbSet.focusRuleDao.queryAll().map { rules -> rules.map { it.id }.toSet() }
            else flowOf(emptySet()),
            if (4 in kinds) DbSet.focusSessionLogDao.queryOverlappingRange(bounds.startAt, bounds.endAt)
            else flowOf(emptyList()),
            if (2 in kinds || usage) subsMapFlow else flowOf(emptyMap()),
        ) { (profiles, configs, blocks), urls, focus, logs, subscriptions ->
            fun exists(subsId: Long, appId: String, global: Boolean, groupKey: Int): Boolean {
                val subscription = subscriptions[subsId] ?: return false
                val groups = if (global) subscription.globalGroups else subscription.getAppGroups(appId)
                return groups?.any { it.key == groupKey } == true
            }
            val lookup: ReviewRuleLookup = { kind, key, title, time ->
                val candidates = when (kind) {
                    RuleKind.USAGE_GUARD_APP -> listOfNotNull(key.takeIf { it in profiles }?.let(RuleLifecycleEvent::usageGuardAppKey))
                    RuleKind.USAGE_GUARD_RULE -> listOfNotNull(key.takeIf {
                        val rule = UsageGuardPolicy.parseRuleTargetKey(it)
                        it in configs && rule != null && exists(rule.subsId, rule.appId, rule.appId.isEmpty(), rule.groupKey)
                    })
                    RuleKind.APP_BLOCKER -> blocks[key].orEmpty().filter { it.createdAt <= time }
                        .map { RuleLifecycleEvent.appBlockerRuleKey(it.id) }
                    RuleKind.URL_BLOCKER -> listOfNotNull(key.takeIf { it in urls }?.toLongOrNull()?.let(RuleLifecycleEvent::urlRuleKey))
                    RuleKind.SELECTOR_INTERCEPT -> listOf(key)
                    RuleKind.FOCUS_RULE -> {
                        val overlapping = logs.filter { time in it.startedAt until (it.endedAt.takeIf { t -> t > 0 } ?: it.plannedEndAt) }
                        val id = overlapping.singleOrNull()?.takeIf { !it.isManual && it.endedAt > 0 }?.ruleId
                        listOfNotNull(id?.takeIf { it in focus }?.let(RuleLifecycleEvent::focusRuleKey))
                    }
                }
                resolveRuleAttribution(kind, title, candidates) {
                    exists(it.subsId, it.appId, it.groupType == SubsConfig.GlobalGroupType, it.groupKey)
                }
            }
            lookup
        }
    }
}
