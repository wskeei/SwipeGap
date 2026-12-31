package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.util.UsageGuardPolicy

internal enum class FilmIconMode {
    Badge,
    App,
    Web,
    Rule,
    Wake,
    Bed,
    Nap,
    Focus,
    Exit,
}

internal sealed interface FilmEventDescription {
    data class Granted(val minutes: Int) : FilmEventDescription
    data class RuleGranted(val ruleName: String, val minutes: Int) : FilmEventDescription
    data object Sleep : FilmEventDescription
    data object Focus : FilmEventDescription
    data object ManagedUse : FilmEventDescription
    data object EarlyExit : FilmEventDescription
    data class RuleCancelled(val ruleName: String) : FilmEventDescription
    data object Cancelled : FilmEventDescription
    data object AppBlocked : FilmEventDescription
    data object FocusBlocked : FilmEventDescription
    data object UrlBlocked : FilmEventDescription
    data class RuleBlocked(val ruleName: String) : FilmEventDescription
    data object SelectorBlocked : FilmEventDescription
}

internal data class ResolvedFilmRecord(
    val iconMode: FilmIconMode,
    val iconAppId: String,
    val title: String,
    val description: FilmEventDescription,
)

private const val SELECTOR_EVENT_PREFIX = "selector_intercept:v2:"

internal data class SelectorEventKey(
    val subsId: Long,
    val appId: String,
    val groupType: Int,
    val groupKey: Int,
)

internal fun parseSelectorEventKey(eventKey: String): SelectorEventKey? {
    if (!eventKey.startsWith(SELECTOR_EVENT_PREFIX)) return null
    val parts = eventKey.removePrefix(SELECTOR_EVENT_PREFIX).split(':', limit = 5)
    if (parts.size < 5) return null
    val subsId = parts[0].toLongOrNull() ?: return null
    val appId = parts[1]
    val groupType = parts[2].toIntOrNull() ?: return null
    val groupKey = parts[3].toIntOrNull() ?: return null
    if (groupType !in setOf(SubsConfig.GlobalGroupType, SubsConfig.AppGroupType)) return null
    return SelectorEventKey(
        subsId = subsId,
        appId = appId,
        groupType = groupType,
        groupKey = groupKey,
    )
}

internal object FilmRecordPresentation {
    private const val DISPLAY_SEPARATOR = " · "

    fun resolve(
        record: FilmRecord,
        appNames: Map<String, String>,
        badgeNames: Map<String, String>,
        ruleGroupNames: Map<Triple<Long, String, Int>, String>,
        webTitle: String,
        unknownTitle: String,
        ruleFallbackTitle: String,
        wakeTitle: String,
        bedTitle: String,
        napTitle: String = bedTitle,
    ): ResolvedFilmRecord {
        when (record.kind) {
            FilmRecord.NAP -> return ResolvedFilmRecord(FilmIconMode.Nap, "", napTitle, FilmEventDescription.Sleep)
            FilmRecord.WAKE -> return ResolvedFilmRecord(FilmIconMode.Wake, "", wakeTitle, FilmEventDescription.Sleep)
            FilmRecord.BED -> return ResolvedFilmRecord(FilmIconMode.Bed, "", bedTitle, FilmEventDescription.Sleep)
            FilmRecord.FOCUS -> return ResolvedFilmRecord(FilmIconMode.Focus, "", record.label, FilmEventDescription.Focus)
            FilmRecord.EARLY_EXIT -> return ResolvedFilmRecord(FilmIconMode.Exit, "", record.label, FilmEventDescription.EarlyExit)
        }
        if (record.kind == SelfControlAttempt.KIND_URL_INTERCEPT) {
            return ResolvedFilmRecord(
                iconMode = FilmIconMode.Web,
                iconAppId = "",
                title = webTitle,
                description = FilmEventDescription.UrlBlocked,
            )
        }

        if (record.kind == SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED &&
            UsageGuardPolicy.isRuleTargetKey(record.appId)
        ) {
            return resolveCancelledRuleRecord(
                record = record,
                appNames = appNames,
                badgeNames = badgeNames,
                ruleGroupNames = ruleGroupNames,
                ruleFallbackTitle = ruleFallbackTitle,
            )
        }

        if (record.kind == SelfControlAttempt.KIND_SELECTOR_INTERCEPT) {
            return resolveSelectorRecord(
                record = record,
                appNames = appNames,
                badgeNames = badgeNames,
                ruleGroupNames = ruleGroupNames,
                ruleFallbackTitle = ruleFallbackTitle,
            )
        }

        if (record.kind == FilmRecord.GRANTED &&
            UsageGuardPolicy.isRuleTargetKey(record.targetKey)
        ) {
            return resolveGrantedRuleRecord(
                record = record,
                appNames = appNames,
                badgeNames = badgeNames,
                ruleGroupNames = ruleGroupNames,
                unknownTitle = unknownTitle,
                ruleFallbackTitle = ruleFallbackTitle,
            )
        }

        val id = record.appId
        val iconMode = when {
            id in badgeNames -> FilmIconMode.Badge
            id.isEmpty() -> FilmIconMode.Web
            else -> FilmIconMode.App
        }
        val title = when {
            record.kind == FilmRecord.MANAGED_USE -> cleanDisplayLabel(record.label, setOf(id))
                ?: appNames[id] ?: unknownTitle
            id.isEmpty() -> webTitle
            else -> badgeNames[id]
                ?: cleanDisplayLabel(record.label, excluded = setOf(id))
                ?: appNames[id]
                ?: unknownTitle
        }
        val description = when (record.kind) {
            FilmRecord.GRANTED -> FilmEventDescription.Granted(record.minutes)
            FilmRecord.MANAGED_USE -> FilmEventDescription.ManagedUse
            SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED -> FilmEventDescription.Cancelled
            SelfControlAttempt.KIND_APP_BLOCKER -> FilmEventDescription.AppBlocked
            SelfControlAttempt.KIND_FOCUS_INTERCEPT -> FilmEventDescription.FocusBlocked
            else -> FilmEventDescription.SelectorBlocked
        }
        return ResolvedFilmRecord(
            iconMode = iconMode,
            iconAppId = id,
            title = title,
            description = description,
        )
    }

    private fun resolveCancelledRuleRecord(
        record: FilmRecord,
        appNames: Map<String, String>,
        badgeNames: Map<String, String>,
        ruleGroupNames: Map<Triple<Long, String, Int>, String>,
        ruleFallbackTitle: String,
    ): ResolvedFilmRecord {
        val parsed = UsageGuardPolicy.parseRuleTargetKey(record.appId)
        val liveRuleName = parsed
            ?.let { ruleGroupNames[Triple(it.subsId, it.appId, it.groupKey)] }
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val (snapshotAppName, snapshotRuleName) = splitRuleDisplayLabel(
            rawLabel = record.label,
            excluded = setOf(record.appId),
        )
        val resolvedAppId = when {
            parsed != null && parsed.appId.isNotEmpty() -> parsed.appId
            snapshotAppName != null -> findUniqueAppIdByName(snapshotAppName, appNames).orEmpty()
            else -> ""
        }
        val resolvedAppName = resolvedAppId.takeIf { it.isNotEmpty() }?.let { badgeNames[it] ?: appNames[it] }
        val resolvedRuleName = liveRuleName
            ?: stripLeadingAppPrefix(snapshotRuleName, resolvedAppName ?: snapshotAppName)
        val iconMode = when {
            resolvedAppId in badgeNames -> FilmIconMode.Badge
            resolvedAppId.isNotEmpty() -> FilmIconMode.App
            else -> FilmIconMode.Rule
        }
        val title = resolvedAppName
            ?: snapshotAppName
            ?: resolvedRuleName
            ?: ruleFallbackTitle
        val description = if (resolvedRuleName != null) {
            FilmEventDescription.RuleCancelled(resolvedRuleName)
        } else {
            FilmEventDescription.Cancelled
        }
        return ResolvedFilmRecord(
            iconMode = iconMode,
            iconAppId = resolvedAppId,
            title = title,
            description = description,
        )
    }

    private fun resolveSelectorRecord(
        record: FilmRecord,
        appNames: Map<String, String>,
        badgeNames: Map<String, String>,
        ruleGroupNames: Map<Triple<Long, String, Int>, String>,
        ruleFallbackTitle: String,
    ): ResolvedFilmRecord {
        val parsedSelector = parseSelectorEventKey(record.targetKey)
            ?: parseSelectorEventKey(record.appId)
        val parsedRule = UsageGuardPolicy.parseRuleTargetKey(record.appId)
        val resolvedAppId = when {
            record.appId in badgeNames || record.appId in appNames -> record.appId
            parsedSelector != null && parsedSelector.appId.isNotEmpty() -> parsedSelector.appId
            parsedRule != null && parsedRule.appId.isNotEmpty() -> parsedRule.appId
            record.appId.isNotEmpty() && !isSyntheticRuleId(record.appId) -> record.appId
            else -> ""
        }
        val liveRuleName = parsedSelector?.let { key ->
            val groupAppId = if (key.groupType == SubsConfig.GlobalGroupType) "" else key.appId
            ruleGroupNames[Triple(key.subsId, groupAppId, key.groupKey)]
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
        }
        val (snapshotAppName, snapshotRuleName) = splitRuleDisplayLabel(
            rawLabel = record.label,
            excluded = setOf(record.appId, resolvedAppId),
        )
        val effectiveAppId = resolvedAppId.ifEmpty {
            snapshotAppName?.let { findUniqueAppIdByName(it, appNames) }.orEmpty()
        }
        val resolvedAppName = effectiveAppId.takeIf { it.isNotEmpty() }?.let { badgeNames[it] ?: appNames[it] }
        val resolvedRuleName = liveRuleName
            ?: stripLeadingAppPrefix(snapshotRuleName, resolvedAppName ?: snapshotAppName)
                ?.takeUnless { it == resolvedAppName }
        val iconMode = when {
            effectiveAppId in badgeNames -> FilmIconMode.Badge
            effectiveAppId.isNotEmpty() -> FilmIconMode.App
            else -> FilmIconMode.Rule
        }
        val title = resolvedAppName
            ?: snapshotAppName
            ?: resolvedRuleName
            ?: ruleFallbackTitle
        val description = if (resolvedRuleName != null) {
            FilmEventDescription.RuleBlocked(resolvedRuleName)
        } else {
            FilmEventDescription.SelectorBlocked
        }
        return ResolvedFilmRecord(
            iconMode = iconMode,
            iconAppId = effectiveAppId,
            title = title,
            description = description,
        )
    }

    private fun resolveGrantedRuleRecord(
        record: FilmRecord,
        appNames: Map<String, String>,
        badgeNames: Map<String, String>,
        ruleGroupNames: Map<Triple<Long, String, Int>, String>,
        unknownTitle: String,
        ruleFallbackTitle: String,
    ): ResolvedFilmRecord {
        val parsed = UsageGuardPolicy.parseRuleTargetKey(record.targetKey)
        val liveRuleName = parsed
            ?.let { ruleGroupNames[Triple(it.subsId, it.appId, it.groupKey)] }
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val (snapshotAppName, snapshotRuleName) = splitRuleDisplayLabel(
            rawLabel = record.label,
            excluded = setOf(record.appId, record.targetKey),
        )
        val resolvedAppId = record.appId.ifBlank {
            parsed?.appId?.takeIf { it.isNotEmpty() }
                ?: snapshotAppName?.let { findUniqueAppIdByName(it, appNames) }.orEmpty()
        }
        val resolvedAppName = resolvedAppId.takeIf { it.isNotEmpty() }?.let { badgeNames[it] ?: appNames[it] }
        val resolvedRuleName = liveRuleName
            ?: stripLeadingAppPrefix(snapshotRuleName, resolvedAppName ?: snapshotAppName)
                ?.takeUnless { it == resolvedAppName }
        val iconMode = when {
            resolvedAppId in badgeNames -> FilmIconMode.Badge
            resolvedAppId.isNotEmpty() -> FilmIconMode.App
            else -> FilmIconMode.Rule
        }
        val title = resolvedAppName
            ?: snapshotAppName
            ?: resolvedRuleName
            ?: if (parsed != null) ruleFallbackTitle else unknownTitle
        val description = if (resolvedRuleName != null) {
            FilmEventDescription.RuleGranted(resolvedRuleName, record.minutes)
        } else {
            FilmEventDescription.Granted(record.minutes)
        }
        return ResolvedFilmRecord(
            iconMode = iconMode,
            iconAppId = resolvedAppId,
            title = title,
            description = description,
        )
    }

    private fun splitRuleDisplayLabel(
        rawLabel: String,
        excluded: Set<String>,
    ): Pair<String?, String?> {
        val cleaned = cleanDisplayLabel(rawLabel, excluded) ?: return null to null
        val sepIndex = cleaned.indexOf(DISPLAY_SEPARATOR)
        if (sepIndex < 0) return null to cleaned
        val appPart = cleaned.substring(0, sepIndex).trim().takeIf { it.isNotEmpty() }
        val rulePart = cleaned.substring(sepIndex + DISPLAY_SEPARATOR.length).trim().takeIf { it.isNotEmpty() }
        return appPart to (rulePart ?: appPart)
    }

    private fun stripLeadingAppPrefix(ruleName: String?, appName: String?): String? {
        val cleaned = ruleName?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (appName.isNullOrBlank()) return cleaned
        val prefix = "$appName$DISPLAY_SEPARATOR"
        return if (cleaned.startsWith(prefix)) {
            cleaned.removePrefix(prefix).trim().takeIf { it.isNotEmpty() }
        } else {
            cleaned
        }
    }

    private fun cleanDisplayLabel(rawLabel: String, excluded: Set<String>): String? {
        val trimmed = rawLabel.trim()
        if (trimmed.isEmpty() || trimmed in excluded || isSyntheticRuleId(trimmed)) return null
        return trimmed
    }

    private fun isSyntheticRuleId(value: String): Boolean =
        UsageGuardPolicy.isRuleTargetKey(value) || value.startsWith(SELECTOR_EVENT_PREFIX)

    private fun findUniqueAppIdByName(name: String, appNames: Map<String, String>): String? {
        var match: String? = null
        for ((appId, appName) in appNames) {
            if (appName == name) {
                if (match != null) return null
                match = appId
            }
        }
        return match
    }
}
