package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.AppBlockerWindowOverride
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.parseTimeOrNull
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
    data class Snapshot(
        val rules: List<BlockTimeRule> = emptyList(),
        val groups: List<AppGroup> = emptyList(),
        val usageByWindowKey: Map<String, Long> = emptyMap(),
        val windowOverrides: List<AppBlockerWindowOverride> = emptyList(),
    ) {
        // Built on the existing IO collector and published with the same snapshot.
        private val groupsByPackage = buildMap<String, MutableList<AppGroup>> {
            for (group in groups) {
                for (pkg in group.getAppList().distinct()) {
                    getOrPut(pkg) { mutableListOf() }.add(group)
                }
            }
        }
        private val appRules = rules.filter { it.targetType == BlockTimeRule.TARGET_TYPE_APP }
            .groupBy { it.targetId }
        internal val groupRules = rules.filter { it.targetType == BlockTimeRule.TARGET_TYPE_GROUP }

        internal fun groupsFor(pkg: String): List<AppGroup> = groupsByPackage[pkg].orEmpty()
        internal fun rulesFor(pkg: String): List<BlockTimeRule> = appRules[pkg].orEmpty()
    }

    fun decide(
        packageName: String,
        snapshot: Snapshot,
        now: LocalDateTime,
        enabled: Boolean = true,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): AppBlockerDecision {
        if (!enabled) return AppBlockerDecision.EngineDisabled
        if (packageName.isBlank()) return AppBlockerDecision.NoMatchingTarget

        val matchingGroups = snapshot.groupsFor(packageName)
        val appRules = snapshot.rulesFor(packageName)
        if (matchingGroups.isEmpty() && appRules.isEmpty()) return AppBlockerDecision.NoMatchingTarget

        val allTargetRules = snapshot.matchingRules(packageName)
        if (allTargetRules.isEmpty()) {
            return when {
                matchingGroups.any { !it.enabled } -> AppBlockerDecision.GroupDisabled
                else -> AppBlockerDecision.NoEnabledRule
            }
        }

        val enabledRules = allTargetRules.filter { it.enabled }
        if (enabledRules.isEmpty()) return AppBlockerDecision.NoEnabledRule

        val (validRules, invalidRules) = enabledRules.partition(::hasValidSchedule)
        val blockingRule = validRules.asSequence()
            .filter { it.isActiveAt(now) }
            .maxByOrNull { it.createdAt }
        if (blockingRule != null) {
            return AppBlockerDecision.Block(
                ruleId = blockingRule.id,
                message = blockingRule.interceptMessage,
                ruleSnapshot = blockingRule,
            )
        }
        val epoch = now.atZone(zoneId).toInstant().toEpochMilli()
        for (rule in validRules) {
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
        if (invalidRules.isNotEmpty()) return AppBlockerDecision.InvalidRule(invalidRules.map { it.id })
        return AppBlockerDecision.OutsideSchedule
    }

    fun usageKey(targetType: Int, targetId: String, windowKey: String) = "$targetType:$targetId:$windowKey"

    private fun Snapshot.matchingRules(packageName: String): List<BlockTimeRule> {
        val matchingGroups = groupsFor(packageName)
        val appRules = rulesFor(packageName)
        val groupIds = matchingGroups.filter { it.enabled }.mapTo(mutableSetOf()) { it.id.toString() }
        // Preserve DAO order across groups when creation times tie.
        return if (groupIds.isEmpty()) appRules else {
            appRules + groupRules.filter { it.targetId in groupIds }
        }
    }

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
        return snapshot.matchingRules(packageName).mapNotNull { rule ->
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

    private fun hasValidSchedule(rule: BlockTimeRule): Boolean =
        parseTimeOrNull(rule.startTime) != null &&
            parseTimeOrNull(rule.endTime) != null &&
            hasValidDays(rule.daysOfWeek)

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
