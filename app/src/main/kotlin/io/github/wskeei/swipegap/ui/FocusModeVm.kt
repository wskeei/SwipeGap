package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.data.RuleLifecycleRepository
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.json
import io.github.wskeei.swipegap.util.toast

class FocusModeVm : BaseViewModel() {
    companion object {
        fun ensureSelfWhitelisted(packages: List<String>, selfPackage: String = META.appId): List<String> {
            if (packages.contains(selfPackage)) return packages
            return listOf(selfPackage) + packages
        }
    }

    val allRulesFlow = FocusModeEngine.allRulesFlow
    internal val effectiveFocusFlow = FocusModeEngine.focusFlow
    val activeSessionFlow = FocusModeEngine.activeSessionFlow
    val isActiveFlow = FocusModeEngine.isActiveFlow
    val currentWhitelistFlow = FocusModeEngine.currentWhitelistFlow

    val readinessFlow = combine(
        sdpRuntimeFeatureCoordinator.statusFlow, canDrawOverlaysState.stateFlow,
    ) { runtime, overlay ->
        SelfControlRuntimeReadiness.evaluate(runtime.mode, runtime.connected, runtime.switching, overlay)
    }

    // 编辑状态
    var editingRule by mutableStateOf<FocusRule?>(null)
    var showRuleEditor by mutableStateOf(false)

    // 规则表单字段
    var ruleName by mutableStateOf("")
    var ruleType by mutableIntStateOf(FocusRule.RULE_TYPE_QUICK_START)  // 默认快速启动
    var ruleStartTime by mutableStateOf("22:00")
    var ruleEndTime by mutableStateOf("23:00")
    var ruleDaysOfWeek by mutableStateOf(listOf(1, 2, 3, 4, 5, 6, 7))
    var ruleDurationHours by mutableIntStateOf(0)
    var ruleDurationMinutes by mutableIntStateOf(30)
    var ruleWhitelistApps by mutableStateOf(ensureSelfWhitelisted(emptyList()))
    var ruleInterceptMessage by mutableStateOf(pagesText(R.string.i18n_pages_focus_on_the_present))
    var ruleIsLocked by mutableStateOf(false)

    val ruleTotalDurationMinutes: Int
        get() = ruleDurationHours * 60 + ruleDurationMinutes

    // 手动启动表单
    var manualHours by mutableIntStateOf(0)
    var manualMinutes by mutableIntStateOf(30)
    val totalDurationMinutes: Int
        get() = manualHours * 60 + manualMinutes

    var manualWhitelistApps by mutableStateOf(ensureSelfWhitelisted(emptyList()))
    var manualMessage by mutableStateOf(pagesText(R.string.i18n_pages_focus_on_the_present))
    var manualIsLocked by mutableStateOf(false)

    // 锁定时长选择
    internal val lockState = BlockerLockState()

    // 白名单选择器搜索和过滤
    var whitelistSearchQuery by mutableStateOf("")
    var showSystemAppsInWhitelist by mutableStateOf(false)

    fun resetRuleForm() {
        editingRule = null
        ruleName = ""
        ruleType = FocusRule.RULE_TYPE_QUICK_START
        ruleStartTime = "22:00"
        ruleEndTime = "23:00"
        ruleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
        ruleDurationHours = 0
        ruleDurationMinutes = 30
        ruleWhitelistApps = ensureSelfWhitelisted(emptyList())
        ruleInterceptMessage = pagesText(R.string.i18n_pages_focus_on_the_present)
        ruleIsLocked = false
        showRuleEditor = false
    }

    fun loadRuleForEdit(rule: FocusRule) {
        editingRule = rule
        ruleName = rule.name
        ruleType = rule.ruleType
        ruleStartTime = rule.startTime
        ruleEndTime = rule.endTime
        ruleDaysOfWeek = rule.getDaysOfWeekList()
        ruleDurationHours = rule.durationMinutes / 60
        ruleDurationMinutes = rule.durationMinutes % 60
        ruleWhitelistApps = rule.getWhitelistPackages()
        ruleInterceptMessage = rule.interceptMessage
        ruleIsLocked = rule.isQuickStart && rule.isLocked
        showRuleEditor = true
    }

    fun saveRule() = viewModelScope.launch(Dispatchers.IO) {
        val original = editingRule
        focusRuleError(ruleName, ruleType, ruleTotalDurationMinutes, ruleStartTime, ruleEndTime, ruleDaysOfWeek)?.let {
            toast(pagesText(it))
            return@launch
        }

        val rule = (original ?: FocusRule(name = ruleName)).copy(
            name = ruleName.trim(),
            ruleType = ruleType,
            startTime = ruleStartTime,
            endTime = ruleEndTime,
            durationMinutes = ruleTotalDurationMinutes,
            daysOfWeek = ruleDaysOfWeek.joinToString(","),
            whitelistApps = json.encodeToString(ruleWhitelistApps),
            interceptMessage = ruleInterceptMessage.ifBlank { pagesText(R.string.i18n_pages_focus_on_the_present) },
        ).withTemplateLock(ruleIsLocked)

        val insertedId = DbSet.withTransaction {
            if (original != null) {
                val latest = DbSet.focusRuleDao.getById(original.id)
                if (!canEditFocusRule(original, latest, System.currentTimeMillis())) return@withTransaction null
            }
            DbSet.focusRuleDao.insert(rule)
        }
        if (insertedId == null) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot))
            return@launch
        }
        if (original == null && rule.enabled) {
            RuleLifecycleRepository.record(
                ruleKey = RuleLifecycleEvent.focusRuleKey(insertedId),
                ruleKind = RuleLifecycleEvent.KIND_FOCUS_RULE,
                ruleLabel = rule.name,
                targetId = insertedId.toString(),
                action = RuleLifecycleEvent.ACTION_ENABLED,
            )
        }
        toast(if (editingRule != null) pagesText(R.string.i18n_pages_rule_updated) else pagesText(R.string.i18n_pages_rule_added))
        resetRuleForm()
    }

    fun deleteRule(rule: FocusRule) = viewModelScope.launch(Dispatchers.IO) {
        val deleted = DbSet.withTransaction {
            val latest = DbSet.focusRuleDao.getById(rule.id)
            if (!canEditFocusRule(rule, latest, System.currentTimeMillis())) return@withTransaction false
            DbSet.focusRuleDao.delete(rule)
            true
        }
        if (!deleted) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_7e2a34))
            return@launch
        }
        toast(pagesText(R.string.i18n_pages_rule_deleted))
    }

    fun toggleRuleEnabled(rule: FocusRule) = viewModelScope.launch(Dispatchers.IO) {
        val nextEnabled = !rule.enabled
        val updated = DbSet.withTransaction {
            val latest = DbSet.focusRuleDao.getById(rule.id)
            if (!canEditFocusRule(rule, latest, System.currentTimeMillis())) return@withTransaction false
            DbSet.focusRuleDao.update(rule.copy(enabled = nextEnabled))
            true
        }
        if (!updated) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_e27c08))
            return@launch
        }
        RuleLifecycleRepository.record(
            ruleKey = RuleLifecycleEvent.focusRuleKey(rule.id),
            ruleKind = RuleLifecycleEvent.KIND_FOCUS_RULE,
            ruleLabel = rule.name,
            targetId = rule.id.toString(),
            action = if (nextEnabled) RuleLifecycleEvent.ACTION_ENABLED else RuleLifecycleEvent.ACTION_DISABLED,
        )
    }

    fun startManualSession() = viewModelScope.launch(Dispatchers.IO) {
        if (totalDurationMinutes < 5) {
            toast(pagesText(R.string.i18n_pages_focus_sessions_must_last_at_least))
            return@launch
        }

        val started = FocusModeEngine.startManualSession(
            durationMinutes = totalDurationMinutes,
            whitelistApps = manualWhitelistApps,
            interceptMessage = manualMessage.ifBlank { pagesText(R.string.i18n_pages_focus_on_the_present) },
            isLocked = manualIsLocked,
        )
        toast(pagesText(
            if (started) R.string.i18n_pages_focus_session_started
            else R.string.pause_focus_already_active_toast
        ))
    }

    fun stopManualSession(expectedStart: Long) = viewModelScope.launch(Dispatchers.IO) {
        val session = activeSessionFlow.value
        if (session?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_this_focus_session_is_locked_and))
            return@launch
        }
        if (FocusModeEngine.stopManualSession(expectedStart)) {
            toast(pagesText(R.string.i18n_pages_focus_session_ended))
        }
    }

    fun lockRule(rule: FocusRule) = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val updated = DbSet.withTransaction {
            val current = DbSet.focusRuleDao.getById(rule.id) ?: return@withTransaction false
            if (current.isQuickStart || current != rule) return@withTransaction false
            val now = System.currentTimeMillis()
            val until = if (current.isCurrentlyLocked) current.lockEndTime else now
            DbSet.focusRuleDao.update(current.copy(isLocked = true, lockEndTime = until + durationMillis, enabled = true))
            true
        }
        toast(pagesText(if (updated) R.string.i18n_pages_rule_locked else R.string.i18n_pages_this_rule_is_locked_and_cannot))
    }

    fun removeFromRuleWhitelist(packageName: String) {
        ruleWhitelistApps = ruleWhitelistApps - packageName
    }

    fun removeFromManualWhitelist(packageName: String) {
        manualWhitelistApps = manualWhitelistApps - packageName
    }

    /**
     * 从当前会话白名单中移除应用
     */
    fun removeFromSessionWhitelist(packageName: String, expectedStart: Long) = viewModelScope.launch(Dispatchers.IO) {
        FocusModeEngine.removeFromWhitelist(packageName, expectedStart)
    }

    /**
     * 从快速启动模板启动专注会话
     */
    fun startQuickRule(rule: FocusRule) = viewModelScope.launch(Dispatchers.IO) {
        if (!rule.isQuickStart || !rule.enabled || DbSet.focusRuleDao.getById(rule.id) != rule) {
            toast(pagesText(R.string.i18n_pages_not_a_quick_start_template))
            return@launch
        }

        if (rule.durationMinutes < 5) {
            toast(pagesText(R.string.i18n_pages_focus_sessions_must_last_at_least))
            return@launch
        }

        val started = FocusModeEngine.startManualSession(
            durationMinutes = rule.durationMinutes,
            whitelistApps = rule.getWhitelistPackages(),
            interceptMessage = rule.interceptMessage,
            isLocked = rule.isLocked,
            sessionName = rule.name,
            ruleId = rule.id,
            expectedRule = rule,
        )
        toast(pagesText(
            if (started) R.string.i18n_pages_focus_session_started
            else R.string.pause_focus_already_active_toast
        ))
    }
}

internal fun FocusRule.withTemplateLock(locked: Boolean): FocusRule = copy(
    isLocked = isQuickStart && locked,
    lockDurationMinutes = if (isQuickStart && locked) durationMinutes else 0,
    lockEndTime = 0L,
)

internal fun canEditFocusRule(original: FocusRule, latest: FocusRule?, now: Long): Boolean =
    latest == original && !(original.isLocked && original.lockEndTime > now)
