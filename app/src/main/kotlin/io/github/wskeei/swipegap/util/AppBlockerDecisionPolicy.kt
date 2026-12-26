package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppBlockerWindowOverride
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.parseTimeOrNull
import io.github.wskeei.swipegap.policy.matchesWeeklyWindow
import java.time.LocalDateTime
import java.time.ZoneId

enum class AppBlockerBlockReason { SCHEDULE, QUOTA_EXHAUSTED, WINDOW_ENDED_EARLY }

data class ActiveAllowedTarget(
    val targetType: Int,
    val targetId: String,
    val targetLabel: String,
    val rule: BlockTimeRule,
    val window: AppBlockerAllowedWindowPolicy.AllowedWindow,
    val allowedDurationMs: Long,
    val usedDurationMs: Long,
) {
    val remainingDurationMs: Long?
        get() = if (allowedDurationMs <= 0) null else (allowedDurationMs - usedDurationMs).coerceAtLeast(0)
    val usageKey get() = AppBlockerDecisionPolicy.usageKey(targetType, targetId, window.windowKey)
}

sealed interface AppBlockerDecision {
    data class Block(
        val ruleId: Long,
        val message: String,
        /** Immutable rule data captured in the same snapshot as the decision. */
        val ruleSnapshot: BlockTimeRule? = null,
        val reason: AppBlockerBlockReason = AppBlockerBlockReason.SCHEDULE,
    ) : AppBlockerDecision
    data object EngineDisabled : AppBlockerDecision
    data object NoMatchingTarget : AppBlockerDecision
    data object GroupDisabled : AppBlockerDecision
    data object NoEnabledRule : AppBlockerDecision
    data object OutsideSchedule : AppBlockerDecision
    data class InvalidRule(val ruleIds: List<Long>) : AppBlockerDecision
}

/** Pure, deterministic application blocker decision logic. */
object AppBlockerDecisionPolicy {
    internal class Candidate(val rule: BlockTimeRule) {
        private val start = parseTimeOrNull(rule.startTime)?.let { it.hour * 60 + it.minute } ?: -1
        private val end = parseTimeOrNull(rule.endTime)?.let { it.hour * 60 + it.minute } ?: -1
        private val days = rule.getDaysOfWeekList()
        val valid = start >= 0 && end >= 0 && hasValidDays(rule.daysOfWeek)

        fun blocks(now: LocalDateTime) = valid && matchesWeeklyWindow(
            now.dayOfWeek.value, now.hour * 60 + now.minute,
            start, end, days, rule.isAllowMode,
        )
    }

    data class Plan(val rules: List<BlockTimeRule>, val groups: List<AppGroup>) {
        internal class Targets(val groups: List<AppGroup>, val candidates: List<Candidate>)

        private val targets: Map<String, Targets>

        init {
            class Builder {
                val groups = mutableListOf<AppGroup>()
                val candidates = mutableListOf<Candidate>()
            }

            val builders = mutableMapOf<String, Builder>()
            val packages = mutableMapOf<String, MutableSet<String>>()
            for (group in groups) {
                for (pkg in group.getAppList().distinct()) {
                    builders.getOrPut(pkg, ::Builder).groups.add(group)
                    if (group.enabled) packages.getOrPut(group.id.toString()) { mutableSetOf() }.add(pkg)
                }
            }
            // Direct rules precede group rules. Preserve DAO order within both tiers.
            for (rule in rules) {
                if (rule.targetType == BlockTimeRule.TARGET_TYPE_APP) {
                    builders.getOrPut(rule.targetId, ::Builder).candidates.add(Candidate(rule))
                }
            }
            for (rule in rules) {
                if (rule.targetType != BlockTimeRule.TARGET_TYPE_GROUP) continue
                val members = packages[rule.targetId] ?: continue
                val candidate = Candidate(rule)
                for (pkg in members) builders.getValue(pkg).candidates.add(candidate)
            }
            targets = builders.mapValues { (_, value) -> Targets(value.groups, value.candidates) }
        }

        internal fun targetsFor(pkg: String) = targets[pkg]
    }

    data class Snapshot(
        val plan: Plan,
        val usageByWindowKey: Map<String, Long> = emptyMap(),
        val windowOverrides: List<AppBlockerWindowOverride> = emptyList(),
    ) {
        constructor(
            rules: List<BlockTimeRule> = emptyList(),
            groups: List<AppGroup> = emptyList(),
            usageByWindowKey: Map<String, Long> = emptyMap(),
            windowOverrides: List<AppBlockerWindowOverride> = emptyList(),
        ) : this(Plan(rules, groups), usageByWindowKey, windowOverrides)

        val rules get() = plan.rules
        val groups get() = plan.groups
        internal fun groupsFor(pkg: String): List<AppGroup> = plan.targetsFor(pkg)?.groups.orEmpty()

        fun copy(groups: List<AppGroup>) = copy(plan = Plan(rules, groups))
        fun copy(
            rules: List<BlockTimeRule>,
            groups: List<AppGroup> = this.groups,
            windowOverrides: List<AppBlockerWindowOverride> = this.windowOverrides,
        ) = Snapshot(rules, groups, usageByWindowKey, windowOverrides)
    }

    fun decide(
        packageName: String,
        snapshot: Snapshot,
        now: LocalDateTime,
        enabled: Boolean = true,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): AppBlockerDecision {
        if (!enabled) return AppBlockerDecision.EngineDisabled
        val targets = snapshot.plan.targetsFor(packageName) ?: return AppBlockerDecision.NoMatchingTarget
        if (packageName.isBlank()) return AppBlockerDecision.NoMatchingTarget

        val candidates = targets.candidates
        if (candidates.isEmpty()) {
            val groups = targets.groups
            return when {
                groups.isEmpty() -> AppBlockerDecision.NoMatchingTarget
                groups.any { !it.enabled } -> AppBlockerDecision.GroupDisabled
                else -> AppBlockerDecision.NoEnabledRule
            }
        }

        var blockingRule: BlockTimeRule? = null
        var enabledRule = false
        var invalid = false
        var checkWindows = false
        for (candidate in candidates) {
            val rule = candidate.rule
            if (!rule.enabled) continue
            enabledRule = true
            if (!candidate.valid) {
                invalid = true
                continue
            }
            if (rule.allowedDurationMinutes > 0 || snapshot.windowOverrides.isNotEmpty()) checkWindows = true
            if ((blockingRule == null || rule.createdAt > blockingRule.createdAt) && candidate.blocks(now)) {
                blockingRule = rule
            }
        }
        if (!enabledRule) return AppBlockerDecision.NoEnabledRule
        if (blockingRule != null) {
            return AppBlockerDecision.Block(
                ruleId = blockingRule.id,
                message = blockingRule.interceptMessage,
                ruleSnapshot = blockingRule,
            )
        }
        if (checkWindows) {
            val epoch = now.atZone(zoneId).toInstant().toEpochMilli()
            for (candidate in candidates) {
                val rule = candidate.rule
                if (!rule.enabled || !candidate.valid) continue
                if (rule.allowedDurationMinutes <= 0 && snapshot.windowOverrides.isEmpty()) continue
                val window = AppBlockerAllowedWindowPolicy.resolveAllowedWindow(rule, now, zoneId) ?: continue
                val key = usageKey(rule.targetType, rule.targetId, window.windowKey)
                val reason = when {
                    snapshot.windowOverrides.any {
                        it.targetType == rule.targetType && it.targetId == rule.targetId && it.ruleId == rule.id &&
                            it.windowKey == window.windowKey && epoch < it.suppressedUntil
                    } -> AppBlockerBlockReason.WINDOW_ENDED_EARLY
                    rule.allowedDurationMinutes > 0 &&
                        (snapshot.usageByWindowKey[key] ?: 0L) >= rule.allowedDurationMinutes * 60_000L ->
                        AppBlockerBlockReason.QUOTA_EXHAUSTED
                    else -> continue
                }
                return AppBlockerDecision.Block(rule.id, rule.interceptMessage, rule, reason)
            }
        }
        if (invalid) return AppBlockerDecision.InvalidRule(
            candidates.filter { it.rule.enabled && !it.valid }.map { it.rule.id },
        )
        return AppBlockerDecision.OutsideSchedule
    }

    fun usageKey(targetType: Int, targetId: String, windowKey: String) = "$targetType:$targetId:$windowKey"

    fun resolveActiveAllowedTargets(
        packageName: String,
        snapshot: Snapshot,
        now: LocalDateTime,
        zoneId: ZoneId = ZoneId.systemDefault(),
        appNameResolver: (String) -> String? = { null },
    ): List<ActiveAllowedTarget> {
        if (decide(packageName, snapshot, now, zoneId = zoneId) != AppBlockerDecision.OutsideSchedule) {
            return emptyList()
        }
        return snapshot.plan.targetsFor(packageName)?.candidates.orEmpty().mapNotNull { candidate ->
            val rule = candidate.rule
            val window = AppBlockerAllowedWindowPolicy.resolveAllowedWindow(rule, now, zoneId)
                ?: return@mapNotNull null
            val label = if (rule.targetType == BlockTimeRule.TARGET_TYPE_GROUP) {
                snapshot.groupsFor(packageName).first { it.id.toString() == rule.targetId }.name
            } else appNameResolver(packageName) ?: packageName
            val key = usageKey(rule.targetType, rule.targetId, window.windowKey)
            ActiveAllowedTarget(
                rule.targetType, rule.targetId, label, rule, window,
                rule.allowedDurationMinutes.coerceAtLeast(0) * 60_000L,
                (snapshot.usageByWindowKey[key] ?: 0L).coerceAtLeast(0),
            )
        }
    }

    fun selectPrimaryAllowedTarget(targets: List<ActiveAllowedTarget>) = targets.minWithOrNull(
        compareBy<ActiveAllowedTarget> { it.remainingDurationMs ?: Long.MAX_VALUE }
            .thenByDescending { it.targetType == BlockTimeRule.TARGET_TYPE_GROUP }
            .thenBy { it.window.windowEndEpochMs },
    )

    private fun hasValidDays(value: String): Boolean {
        if (value.isBlank()) return false
        return value.split(',').all { token ->
            val day = token.trim().toIntOrNull()
            day != null && day in 1..7
        }
    }

    fun isValidTime(value: String): Boolean = parseTimeOrNull(value) != null

    fun isValidDays(value: String): Boolean = hasValidDays(value)
}
