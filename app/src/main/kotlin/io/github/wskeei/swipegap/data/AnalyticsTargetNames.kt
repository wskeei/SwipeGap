package io.github.wskeei.swipegap.data

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.util.MANUAL_FOCUS_SUBJECT
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.displayName
import io.github.wskeei.swipegap.util.manualFocusLabel
import kotlinx.coroutines.flow.combine

/** Historical snapshots take precedence. Today's group membership never establishes past attribution. */
internal class AnalyticsTargetNames(
    groups: List<AppGroup>,
    rules: List<UrlBlockRule>,
    urlGroups: List<UrlRuleGroup>,
    private val appName: (String) -> String?,
    private val groupFallback: String,
    private val webFallback: String,
    resolveManualFocus: () -> String,
) {
    private val manualFocusLabel by lazy(resolveManualFocus)
    private val appGroups = groups.associate { it.id.toString() to it.name.displayName() }
    private val webGroups = urlGroups.associate { it.id to it.name.displayName() }
    private val websites = rules.associate { it.id.toString() to (it.name.displayName() ?: webGroups[it.groupId]) }

    fun attempt(event: SelfControlAttemptEvent): SelfControlAttemptEvent {
        val id = event.subjectId
        // Manual entry has a synthetic package ID. Keep IDs intact for attribution.
        if (event.eventKind == SelfControlAttempt.KIND_FOCUS_INTERCEPT && id == MANUAL_FOCUS_SUBJECT &&
            (event.subjectLabel.isBlank() || event.subjectLabel == id)
        ) {
            return event.copy(subjectLabel = manualFocusLabel)
        }
        val label = event.subjectLabel.displayName()?.takeUnless { it == id }
            ?: when (event.eventKind) {
                SelfControlAttempt.KIND_URL_INTERCEPT -> websites[id] ?: webFallback
                SelfControlAttempt.KIND_SELECTOR_INTERCEPT -> appName(id) ?: event.subjectLabel.displayName() ?: groupFallback
                else -> appName(id) ?: id.displayName() ?: groupFallback
            }
        return if (label == event.subjectLabel) event else event.copy(subjectLabel = label)
    }

    fun window(log: AppBlockerUsageLog): AppBlockerUsageLog {
        val label = log.targetLabel.displayName() ?: if (log.targetType == BlockTimeRule.TARGET_TYPE_GROUP) {
            appGroups[log.targetId] ?: groupFallback
        } else appName(log.packageName) ?: log.packageName
        return if (label == log.targetLabel) log else log.copy(targetLabel = label)
    }

    fun positive(event: PositiveReinforcementEvent): PositiveReinforcementEvent {
        if (event.eventType != PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END ||
            event.targetLabel.displayName() != null
        ) return event
        val id = event.targetKey.removePrefix("group:")
        val label = if (event.isGroupExit) appGroups[id] ?: groupFallback else appName(id) ?: id.displayName() ?: groupFallback
        return event.copy(targetLabel = label)
    }
}

internal val PositiveReinforcementEvent.isGroupExit: Boolean
    get() = targetKey.startsWith("group:") || targetKey.toLongOrNull() != null

internal fun analyticsTargetNames(includeWeb: Boolean = true) = combine(
    DbSet.appGroupDao.queryAll(),
    if (includeWeb) DbSet.urlBlockRuleDao.queryAll() else kotlinx.coroutines.flow.flowOf(emptyList()),
    if (includeWeb) DbSet.urlRuleGroupDao.queryAll() else kotlinx.coroutines.flow.flowOf(emptyList()),
    appInfoMapFlow,
) { groups, rules, webGroups, apps ->
    AnalyticsTargetNames(
        groups, rules, webGroups, { apps[it]?.name },
        app.getString(R.string.i18n_overlay_app_group), app.getString(R.string.film_web),
        ::manualFocusLabel,
    )
}
