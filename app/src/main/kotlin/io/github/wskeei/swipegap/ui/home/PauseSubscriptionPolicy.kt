package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.AppRulePreset
import io.github.wskeei.swipegap.data.ConstraintConfig
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import io.github.wskeei.swipegap.util.LOCAL_HTTP_SUBS_ID
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID

enum class SubscriptionSourceKind {
    Local,
    TemporaryHttp,
    Remote,
}

enum class SubscriptionDetailTab {
    Apps,
    GlobalRules,
    Protected,
}

data class SubscriptionProtectionSummary(
    val isSubscriptionLocked: Boolean = false,
    val subscriptionLockEndTime: Long = 0L,
    val lockedAppCount: Int = 0,
    val lockedRuleCount: Int = 0,
    val usageRequestRuleCount: Int = 0,
    val maxActiveLockEndTime: Long = 0L,
) {
    val hasAnyActiveLock: Boolean
        get() = isSubscriptionLocked || lockedAppCount > 0 || lockedRuleCount > 0

    val protectedItemCount: Int
        get() = lockedAppCount + lockedRuleCount + usageRequestRuleCount
}

data class BuiltInPresetGroupSummary(
    val appId: String,
    val presets: List<AppRulePreset>,
    val installedCount: Int,
) {
    val totalCount: Int get() = presets.size
}

/**
 * Pure Kotlin presentation & filtering policy for the redesigned Pause subscriptions hub
 * and unified Subscription Detail workbench.
 */
object PauseSubscriptionPolicy {

    fun sourceKind(subsId: Long): SubscriptionSourceKind = when (subsId) {
        LOCAL_SUBS_ID -> SubscriptionSourceKind.Local
        LOCAL_HTTP_SUBS_ID -> SubscriptionSourceKind.TemporaryHttp
        else -> SubscriptionSourceKind.Remote
    }

    fun appDisableLocked(subsId: Long, appId: String, constraints: List<ConstraintConfig>, now: Long): Boolean =
        constraints.any { c ->
            c.subsId == subsId && c.lockEndTime > now && when (c.targetType) {
                ConstraintConfig.TYPE_SUBSCRIPTION -> true
                ConstraintConfig.TYPE_APP, ConstraintConfig.TYPE_RULE_GROUP -> c.appId == appId
                else -> false
            }
        }

    fun canSelectForDeletion(subsId: Long, lockedSubsIds: Set<Long>): Boolean {
        if (subsId == LOCAL_SUBS_ID) return false
        return subsId !in lockedSubsIds
    }

    fun deletableSelection(selectedIds: Set<Long>, lockedSubsIds: Set<Long>): Set<Long> =
        selectedIds.filterTo(LinkedHashSet()) { canSelectForDeletion(it, lockedSubsIds) }

    fun availableDetailTabs(
        hasGlobalRules: Boolean,
        isLocal: Boolean,
    ): List<SubscriptionDetailTab> = buildList {
        add(SubscriptionDetailTab.Apps)
        if (hasGlobalRules || isLocal) {
            add(SubscriptionDetailTab.GlobalRules)
        }
        add(SubscriptionDetailTab.Protected)
    }

    fun evaluateProtectionSummary(
        subsId: Long,
        constraints: List<ConstraintConfig>,
        usageRequests: List<RuleUsageRequestConfig>,
        now: Long,
    ): SubscriptionProtectionSummary {
        val activeForSubs = constraints.filter { it.subsId == subsId && it.lockEndTime > now }

        val subsLockEnd = activeForSubs
            .filter { it.targetType == ConstraintConfig.TYPE_SUBSCRIPTION }
            .maxOfOrNull { it.lockEndTime }
            ?: 0L

        val lockedApps = activeForSubs
            .filter { it.targetType == ConstraintConfig.TYPE_APP && !it.appId.isNullOrEmpty() }
            .mapTo(mutableSetOf()) { it.appId!! }

        val lockedRules = activeForSubs
            .filter { it.targetType == ConstraintConfig.TYPE_RULE_GROUP && it.groupKey != null }
            .mapTo(mutableSetOf()) { (it.appId.orEmpty()) to it.groupKey!! }

        val enabledRequestRules = usageRequests
            .filter { it.subsId == subsId && it.enabled }
            .mapTo(mutableSetOf()) { it.appId to it.groupKey }

        val maxEnd = activeForSubs.maxOfOrNull { it.lockEndTime } ?: 0L

        return SubscriptionProtectionSummary(
            isSubscriptionLocked = subsLockEnd > now,
            subscriptionLockEndTime = subsLockEnd,
            lockedAppCount = lockedApps.size,
            lockedRuleCount = lockedRules.size,
            usageRequestRuleCount = enabledRequestRules.size,
            maxActiveLockEndTime = maxEnd,
        )
    }

    fun matchesSearch(query: String, vararg candidates: String?): Boolean {
        val normalized = query.trim()
        if (normalized.isEmpty()) return true
        return candidates.any { candidate ->
            !candidate.isNullOrBlank() && candidate.contains(normalized, ignoreCase = true)
        }
    }

    fun groupBuiltInPresets(
        installedKeys: Set<Pair<String, Int>>,
        presets: List<AppRulePreset> = AppRulePreset.entries,
    ): List<BuiltInPresetGroupSummary> {
        val grouped = LinkedHashMap<String, MutableList<AppRulePreset>>()
        presets.forEach { preset ->
            grouped.getOrPut(preset.appId) { mutableListOf() }.add(preset)
        }
        return grouped.map { (appId, items) ->
            BuiltInPresetGroupSummary(
                appId = appId,
                presets = items,
                installedCount = items.count { (it.appId to it.key) in installedKeys },
            )
        }
    }

    /**
     * Extracts a clean HTTP(S) subscription link from clipboard text when present.
     */
    fun extractClipboardUrl(rawText: String?): String? {
        val trimmed = rawText?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val token = trimmed.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
            ?: return null
        val url = token.takeWhile { !it.isWhitespace() }
        return url.takeIf { it.length > "https://".length }
    }
}
