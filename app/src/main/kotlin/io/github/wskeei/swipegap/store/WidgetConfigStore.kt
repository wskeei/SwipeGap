package io.github.wskeei.swipegap.store

import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable

@Serializable
data class PauseAnchorTarget(val targetType: Int, val targetId: String, val fallbackLabel: String = "")

@Serializable
data class WidgetConfigState(
    val focusPinnedRuleIds: Map<Int, List<Long>> = emptyMap(),
    val lastUsedQuickFocusRuleId: Long? = null,
    val pauseAnchorTargets: Map<Int, PauseAnchorTarget> = emptyMap(),
)

val widgetConfigFlow by lazy {
    createAnyFlow(key = "widget_configs", default = { WidgetConfigState() }, private = true)
}

fun setFocusPinnedRules(widgetId: Int, ruleIds: List<Long>) = widgetConfigFlow.update {
    it.copy(focusPinnedRuleIds = it.focusPinnedRuleIds + (widgetId to ruleIds.distinct()))
}

fun removeFocusWidgetConfig(widgetId: Int) = widgetConfigFlow.update {
    it.copy(focusPinnedRuleIds = it.focusPinnedRuleIds - widgetId)
}

fun setLastUsedQuickFocusRuleId(ruleId: Long?) = widgetConfigFlow.update {
    it.copy(lastUsedQuickFocusRuleId = ruleId)
}

fun setPauseAnchorTarget(widgetId: Int, target: PauseAnchorTarget) = widgetConfigFlow.update {
    it.copy(pauseAnchorTargets = it.pauseAnchorTargets + (widgetId to target))
}

fun removePauseAnchorConfig(widgetId: Int) = widgetConfigFlow.update {
    it.copy(pauseAnchorTargets = it.pauseAnchorTargets - widgetId)
}
