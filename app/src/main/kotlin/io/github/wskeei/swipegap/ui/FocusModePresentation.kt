package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.EffectiveFocus
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.parseTimeOrNull
import io.github.wskeei.swipegap.ui.home.HomeFocusSummaryPolicy
import java.time.Instant
import java.time.ZoneId

internal fun focusRuleError(name: String, type: Int, duration: Int, start: String, end: String, days: List<Int>): Int? =
    when {
        name.isBlank() -> R.string.i18n_pages_enter_a_rule_name
        type == FocusRule.RULE_TYPE_QUICK_START ->
            if (duration < 5) R.string.i18n_pages_focus_sessions_must_last_at_least else null
        parseTimeOrNull(start) == null || parseTimeOrNull(end) == null ->
            R.string.i18n_pages_use_hh_mm_format_for_example
        days.isEmpty() || days.any { it !in 1..7 } -> R.string.i18n_pages_choose_at_least_one_active_day
        else -> null
    }

internal data class FocusPresentation(
    val ruleName: String?,
    val endEpochMs: Long?,
    val remainingMs: Long,
    val locked: Boolean,
    val canStop: Boolean,
    val whitelist: List<String>,
) {
    val countdown get() = HomeFocusSummaryPolicy.formatCountdown(remainingMs)
}

internal fun focusPresentation(
    focus: EffectiveFocus,
    rules: List<FocusRule>,
    now: Long,
    zone: ZoneId,
): FocusPresentation? {
    val local = Instant.ofEpochMilli(now).atZone(zone).toLocalDateTime()
    val summary = HomeFocusSummaryPolicy.summarize(focus, local, now, zone) ?: return null
    val templateName = focus.session?.ruleId?.let { id -> rules.find { it.id == id && it.isQuickStart }?.name }
    return FocusPresentation(
        ruleName = summary.ruleName ?: templateName,
        endEpochMs = summary.endEpochMs,
        remainingMs = HomeFocusSummaryPolicy.remainingMillis(summary.endEpochMs, now),
        locked = summary.isLocked,
        canStop = summary.isManual && !summary.isLocked,
        whitelist = focus.whitelist.distinct(),
    )
}
