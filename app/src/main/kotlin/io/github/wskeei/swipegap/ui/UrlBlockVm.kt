package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.a11y.UrlBlockerEngine
import io.github.wskeei.swipegap.data.BrowserConfig
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.data.RuleLifecycleRepository
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlBlockerLock
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.AutoReenableDisableGuard
import io.github.wskeei.swipegap.util.toast

class UrlBlockVm : BaseViewModel() {

    // ======================== Flows ========================

    // 所有的规则组
    val allGroupsFlow = DbSet.urlRuleGroupDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // 所有的时间规则
    val allTimeRulesFlow = DbSet.urlTimeRuleDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // 所有的网址规则
    val allUrlRulesFlow = DbSet.urlBlockRuleDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // 全局锁定状态
    val globalLockFlow = DbSet.urlBlockerLockDao.getLock()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // 浏览器配置（原有功能保留）
    val browsersFlow = DbSet.browserConfigDao.queryAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ======================== UI States ========================

    // 编辑器显示状态
    var showGroupEditor by mutableStateOf(false)
    var showUrlEditor by mutableStateOf(false)
    var showTimeRuleEditor by mutableStateOf(false)
    var showBrowserEditor by mutableStateOf(false)
    var showBrowserList by mutableStateOf(false)

    // 当前编辑的对象
    var editingGroup by mutableStateOf<UrlRuleGroup?>(null)
    var editingUrlRule by mutableStateOf<UrlBlockRule?>(null)
    var editingTimeRule by mutableStateOf<UrlTimeRule?>(null)
    var editingBrowser by mutableStateOf<BrowserConfig?>(null)

    // 锁定时长选择
    internal val lockState = BlockerLockState()

    // --- 规则组表单 ---
    var groupName by mutableStateOf("")
    var groupQuickUrls by mutableStateOf("")

    // --- 网址规则表单 ---
    var urlPattern by mutableStateOf("")
    var urlMatchType by mutableIntStateOf(UrlBlockRule.MATCH_TYPE_DOMAIN)
    var urlName by mutableStateOf("")
    var urlRedirectUrl by mutableStateOf(UrlBlockRule.DEFAULT_REDIRECT_URL)
    var urlShowIntercept by mutableStateOf(true)
    var urlInterceptMessage by mutableStateOf(pagesText(R.string.i18n_pages_does_this_really_matter))
    var urlGroupId by mutableStateOf(0L)  // 0 表示未分组

    // --- 时间规则表单 ---
    var timeRuleTargetType by mutableIntStateOf(UrlTimeRule.TARGET_TYPE_RULE)
    var timeRuleTargetId by mutableStateOf(0L)
    var timeRuleStartTime by mutableStateOf("22:00")
    var timeRuleEndTime by mutableStateOf("08:00")
    var timeRuleDaysOfWeek by mutableStateOf(listOf(1, 2, 3, 4, 5, 6, 7))
    var timeRuleInterceptMsg by mutableStateOf(pagesText(R.string.i18n_pages_does_this_really_matter))
    var timeRuleIsAllowMode by mutableStateOf(false)

    // --- 浏览器表单 ---
    var browserName by mutableStateOf("")
    var browserPackageName by mutableStateOf("")
    var browserUrlBarId by mutableStateOf("")

    private suspend fun editPolicy() = UrlEditPolicy(
        globallyLocked = DbSet.urlBlockerLockDao.getLockNow()?.isCurrentlyLocked == true,
        groups = DbSet.urlRuleGroupDao.getAllNow(),
        rules = DbSet.urlBlockRuleDao.getAllNow(),
        times = DbSet.urlTimeRuleDao.getAllNow(),
        now = System.currentTimeMillis(),
    )

    private fun rejected() = toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot))

    private fun allowToggle(allowed: Boolean, enabled: Boolean): Boolean {
        if (!allowed) {
            rejected()
            return false
        }
        if (!shouldConsumeDisableQuota(enabled, !enabled)) return true
        val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
        if (!attempt.allowed) toast(quotaBlockedToast(attempt.limit))
        return attempt.allowed
    }

    // ======================== 规则组 Logic ========================

    fun resetGroupForm() {
        editingGroup = null
        groupName = ""
        groupQuickUrls = ""
        showGroupEditor = false
    }

    fun loadGroupForEdit(group: UrlRuleGroup) {
        editingGroup = group
        groupName = group.name
        showGroupEditor = true
    }

    fun saveGroup() = viewModelScope.launch(Dispatchers.IO) {
        if (groupName.isBlank()) {
            toast(pagesText(R.string.i18n_pages_enter_a_rule_group_name))
            return@launch
        }

        val original = editingGroup
        val group = (original ?: UrlRuleGroup(name = groupName)).copy(name = groupName.trim())
        val urls = groupQuickUrls.lines().map { it.trim() }.filter { it.isNotBlank() }
        val saved = DbSet.withTransaction {
            if (!editPolicy().canSaveGroup(original)) return@withTransaction false
            val groupId = DbSet.urlRuleGroupDao.insert(group)
            urls.forEach { url ->
                DbSet.urlBlockRuleDao.insert(UrlBlockRule(pattern = url, name = url, groupId = groupId))
            }
            true
        }
        if (!saved) {
            rejected()
            return@launch
        }
        toast(if (original != null) pagesText(R.string.i18n_pages_rule_group_updated) else pagesText(R.string.i18n_pages_rule_group_added))
        resetGroupForm()
    }

    fun deleteGroup(group: UrlRuleGroup) = viewModelScope.launch(Dispatchers.IO) {
        val deleted = DbSet.withTransaction {
            val access = editPolicy()
            if (!access.canSaveGroup(group)) return@withTransaction false
            DbSet.urlTimeRuleDao.deleteByTarget(UrlTimeRule.TARGET_TYPE_GROUP, group.id)
            access.children(group.id).forEach { rule ->
                DbSet.urlTimeRuleDao.deleteByTarget(UrlTimeRule.TARGET_TYPE_RULE, rule.id)
                DbSet.urlBlockRuleDao.delete(rule)
            }
            DbSet.urlRuleGroupDao.delete(group)
            true
        }
        if (deleted) toast(pagesText(R.string.i18n_pages_rule_group_deleted)) else rejected()
    }

    fun toggleGroupEnabled(group: UrlRuleGroup) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            if (!allowToggle(editPolicy().canSaveGroup(group), group.enabled)) return@withTransaction
            DbSet.urlRuleGroupDao.update(group.copy(enabled = !group.enabled))
            RuleLifecycleRepository.record(
                ruleKey = RuleLifecycleEvent.urlGroupKey(group.id),
                ruleKind = RuleLifecycleEvent.KIND_URL_GROUP,
                ruleLabel = group.name,
                targetId = group.id.toString(),
                action = if (group.enabled) RuleLifecycleEvent.ACTION_DISABLED else RuleLifecycleEvent.ACTION_ENABLED,
            )
        }
    }

    // ======================== URL 规则 Logic ========================

    fun resetUrlForm() {
        editingUrlRule = null
        editingTimeRule = null
        urlPattern = ""
        urlMatchType = UrlBlockRule.MATCH_TYPE_DOMAIN
        urlName = ""
        urlRedirectUrl = UrlBlockRule.DEFAULT_REDIRECT_URL
        urlShowIntercept = true
        urlInterceptMessage = pagesText(R.string.i18n_pages_does_this_really_matter)
        urlGroupId = 0L
        
        // 重置时间规则字段为默认值 (全天拦截)
        timeRuleStartTime = "00:00"
        timeRuleEndTime = "23:59"
        timeRuleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
        timeRuleIsAllowMode = false
        
        showUrlEditor = false
    }

    fun loadUrlForEdit(rule: UrlBlockRule) = viewModelScope.launch {
        editingUrlRule = rule
        urlPattern = rule.pattern
        urlMatchType = rule.matchType
        urlName = rule.name
        urlRedirectUrl = rule.redirectUrl
        urlShowIntercept = rule.showIntercept
        urlInterceptMessage = rule.interceptMessage
        urlGroupId = rule.groupId
        
        // 尝试加载该规则下的第一个时间规则
        val timeRules = DbSet.urlTimeRuleDao.queryByTarget(UrlTimeRule.TARGET_TYPE_RULE, rule.id).firstOrNull() ?: emptyList()
        if (timeRules.isNotEmpty()) {
            val tr = timeRules.first()
            editingTimeRule = tr
            timeRuleStartTime = tr.startTime
            timeRuleEndTime = tr.endTime
            timeRuleDaysOfWeek = tr.getDaysOfWeekList()
            timeRuleInterceptMsg = tr.interceptMessage
            timeRuleIsAllowMode = tr.isAllowMode
        } else {
            // 如果没有时间规则，重置为默认值
            editingTimeRule = null
            timeRuleStartTime = "00:00"
            timeRuleEndTime = "23:59"
            timeRuleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
            timeRuleIsAllowMode = false
        }
        
        showUrlEditor = true
    }

    fun saveUrlRule() = viewModelScope.launch(Dispatchers.IO) {
        if (urlPattern.isBlank()) {
            toast(pagesText(R.string.i18n_pages_enter_a_url_match_pattern))
            return@launch
        }

        val days = timeRuleDaysOfWeek
        if (!validUrlDays(days)) {
            toast(pagesText(R.string.i18n_pages_choose_at_least_one_active_day))
            return@launch
        }
        val original = editingUrlRule
        val originalTime = editingTimeRule
        val rule = (original ?: UrlBlockRule(pattern = urlPattern.trim())).copy(
            pattern = urlPattern.trim(),
            matchType = urlMatchType,
            name = urlName.ifBlank { urlPattern.trim() },
            redirectUrl = urlRedirectUrl.ifBlank { UrlBlockRule.DEFAULT_REDIRECT_URL },
            showIntercept = urlShowIntercept,
            interceptMessage = urlInterceptMessage.ifBlank { pagesText(R.string.i18n_pages_does_this_really_matter) },
            groupId = urlGroupId,
        )
        val schedule = (originalTime ?: UrlTimeRule(
            targetType = UrlTimeRule.TARGET_TYPE_RULE, targetId = rule.id,
            startTime = "00:00", endTime = "23:59", daysOfWeek = "1,2,3,4,5,6,7",
            interceptMessage = rule.interceptMessage,
        )).withSchedule(timeRuleStartTime, timeRuleEndTime, days, timeRuleIsAllowMode)
        val saved = DbSet.withTransaction {
            val access = editPolicy()
            if (!access.canSaveRule(original, rule.groupId)) return@withTransaction false
            if (originalTime != access.latestSchedule(rule.id)) return@withTransaction false
            val ruleId = if (original == null) {
                DbSet.urlBlockRuleDao.insert(rule)
            } else {
                if (rule != original) DbSet.urlBlockRuleDao.update(rule)
                rule.id
            }
            if (originalTime != null) {
                if (originalTime != schedule) DbSet.urlTimeRuleDao.update(schedule)
            } else if (original == null || !schedule.isDefaultSchedule()) {
                DbSet.urlTimeRuleDao.insert(schedule.copy(targetId = ruleId))
            }
            if (original == null && rule.enabled) {
                RuleLifecycleRepository.record(
                    ruleKey = RuleLifecycleEvent.urlRuleKey(ruleId),
                    ruleKind = RuleLifecycleEvent.KIND_URL_RULE,
                    ruleLabel = rule.name,
                    targetId = ruleId.toString(),
                    action = RuleLifecycleEvent.ACTION_ENABLED,
                )
            }
            true
        }
        if (!saved) {
            rejected()
            return@launch
        }
        toast(if (original != null) pagesText(R.string.i18n_pages_rule_updated) else pagesText(R.string.i18n_pages_rule_added))
        resetUrlForm()
    }

    fun deleteUrlRule(rule: UrlBlockRule) = viewModelScope.launch(Dispatchers.IO) {
        val deleted = DbSet.withTransaction {
            if (!editPolicy().canSaveRule(rule, rule.groupId)) return@withTransaction false
            DbSet.urlTimeRuleDao.deleteByTarget(UrlTimeRule.TARGET_TYPE_RULE, rule.id)
            DbSet.urlBlockRuleDao.delete(rule)
            true
        }
        if (deleted) toast(pagesText(R.string.i18n_pages_rule_deleted)) else rejected()
    }

    fun toggleUrlRuleEnabled(rule: UrlBlockRule) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            if (!allowToggle(editPolicy().canSaveRule(rule, rule.groupId), rule.enabled)) return@withTransaction
            DbSet.urlBlockRuleDao.update(rule.copy(enabled = !rule.enabled))
            RuleLifecycleRepository.record(
                ruleKey = RuleLifecycleEvent.urlRuleKey(rule.id),
                ruleKind = RuleLifecycleEvent.KIND_URL_RULE,
                ruleLabel = rule.name.ifBlank { "URL #${rule.id}" },
                targetId = rule.id.toString(),
                action = if (rule.enabled) RuleLifecycleEvent.ACTION_DISABLED else RuleLifecycleEvent.ACTION_ENABLED,
            )
        }
    }

    // ======================== 时间规则 Logic ========================

    fun resetTimeRuleForm() {
        editingTimeRule = null
        timeRuleTargetType = UrlTimeRule.TARGET_TYPE_RULE
        timeRuleTargetId = 0L
        timeRuleStartTime = "22:00"
        timeRuleEndTime = "08:00"
        timeRuleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
        timeRuleInterceptMsg = pagesText(R.string.i18n_pages_does_this_really_matter)
        timeRuleIsAllowMode = false
        showTimeRuleEditor = false
    }

    fun loadTimeRuleForEdit(rule: UrlTimeRule) {
        editingTimeRule = rule
        timeRuleTargetType = rule.targetType
        timeRuleTargetId = rule.targetId
        timeRuleStartTime = rule.startTime
        timeRuleEndTime = rule.endTime
        timeRuleDaysOfWeek = rule.getDaysOfWeekList()
        timeRuleInterceptMsg = rule.interceptMessage
        timeRuleIsAllowMode = rule.isAllowMode
        showTimeRuleEditor = true
    }

    fun applyTimeTemplate(template: TimeTemplate) {
        timeRuleStartTime = template.startTime
        timeRuleEndTime = template.endTime
        timeRuleDaysOfWeek = template.daysOfWeek.split(",").mapNotNull { it.toIntOrNull() }
    }

    fun saveTimeRule() = viewModelScope.launch(Dispatchers.IO) {
        if (timeRuleTargetId == 0L) {
            toast(pagesText(R.string.i18n_pages_choose_what_to_block))
            return@launch
        }

        val days = timeRuleDaysOfWeek
        if (!validUrlDays(days)) {
            toast(pagesText(R.string.i18n_pages_choose_at_least_one_active_day))
            return@launch
        }
        val original = editingTimeRule
        val rule = UrlTimeRule(
            id = original?.id ?: 0,
            targetType = timeRuleTargetType,
            targetId = timeRuleTargetId,
            startTime = timeRuleStartTime,
            endTime = timeRuleEndTime,
            daysOfWeek = days.joinToString(","),
            enabled = original?.enabled ?: true,
            isLocked = original?.isLocked ?: false,
            lockEndTime = original?.lockEndTime ?: 0,
            createdAt = original?.createdAt ?: System.currentTimeMillis(),
            interceptMessage = timeRuleInterceptMsg.ifBlank { pagesText(R.string.i18n_pages_does_this_really_matter) },
            isAllowMode = timeRuleIsAllowMode,
        )
        val saved = DbSet.withTransaction {
            if (!editPolicy().canSaveTime(original, rule.targetType, rule.targetId)) return@withTransaction false
            DbSet.urlTimeRuleDao.insert(rule)
            true
        }
        if (!saved) {
            rejected()
            return@launch
        }
        toast(if (original != null) pagesText(R.string.i18n_pages_time_rule_updated) else pagesText(R.string.i18n_pages_time_rule_added))
        resetTimeRuleForm()
    }

    fun deleteTimeRule(rule: UrlTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        val deleted = DbSet.withTransaction {
            if (!editPolicy().canSaveTime(rule, rule.targetType, rule.targetId)) return@withTransaction false
            DbSet.urlTimeRuleDao.delete(rule)
            true
        }
        if (deleted) toast(pagesText(R.string.i18n_pages_time_rule_deleted)) else rejected()
    }

    fun toggleTimeRuleEnabled(rule: UrlTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            val allowed = editPolicy().canSaveTime(rule, rule.targetType, rule.targetId)
            if (!allowToggle(allowed, rule.enabled)) return@withTransaction
            DbSet.urlTimeRuleDao.update(rule.copy(enabled = !rule.enabled))
        }
    }

    // ======================== 锁定 Logic ========================

    fun lockGlobal() = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        DbSet.withTransaction {
            val now = System.currentTimeMillis()
            val current = DbSet.urlBlockerLockDao.getLockNow()
            val until = maxOf(current?.lockEndTime ?: 0L, now)
            DbSet.urlBlockerLockDao.insert(UrlBlockerLock(isLocked = true, lockEndTime = until + durationMillis))
        }
        toast(pagesText(R.string.i18n_pages_global_lock_set))
    }

    fun lockGroup(group: UrlRuleGroup) = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val updated = DbSet.withTransaction {
            if (!editPolicy().canLock(group)) return@withTransaction false
            val latest = group
            val now = System.currentTimeMillis()
            val until = if (latest.isCurrentlyLocked) latest.lockEndTime else now
            DbSet.urlRuleGroupDao.update(
                latest.copy(isLocked = true, lockEndTime = until + durationMillis, enabled = true),
            )
            true
        }
        if (!updated) {
            rejected()
            return@launch
        }
        toast(pagesText(R.string.i18n_pages_rule_group_locked))
    }

    fun lockUrlRule(rule: UrlBlockRule) = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val updated = DbSet.withTransaction {
            if (!editPolicy().canLock(rule)) return@withTransaction false
            val latest = rule
            val now = System.currentTimeMillis()
            val until = if (latest.isCurrentlyLocked) latest.lockEndTime else now
            DbSet.urlBlockRuleDao.update(
                latest.copy(isLocked = true, lockEndTime = until + durationMillis, enabled = true),
            )
            true
        }
        if (!updated) {
            rejected()
            return@launch
        }
        toast(pagesText(R.string.i18n_pages_rule_locked))
    }

    fun lockTimeRule(rule: UrlTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
             toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val updated = DbSet.withTransaction {
            if (!editPolicy().canLock(rule)) return@withTransaction false
            val latest = rule
            val now = System.currentTimeMillis()
            val until = if (latest.isCurrentlyLocked) latest.lockEndTime else now
            DbSet.urlTimeRuleDao.update(
                latest.copy(isLocked = true, lockEndTime = until + durationMillis, enabled = true),
            )
            true
        }
        if (!updated) {
            rejected()
            return@launch
        }
        toast(pagesText(R.string.i18n_pages_time_rule_locked))
    }

    // ======================== 浏览器 Logic (保留) ========================
    
    fun resetBrowserForm() {
        editingBrowser = null
        browserName = ""
        browserPackageName = ""
        browserUrlBarId = ""
        showBrowserEditor = false
    }

    fun loadBrowserForEdit(browser: BrowserConfig) {
        editingBrowser = browser
        browserName = browser.name
        browserPackageName = browser.packageName
        browserUrlBarId = browser.urlBarId
        showBrowserEditor = true
    }

    fun saveBrowser() = viewModelScope.launch(Dispatchers.IO) {
        if (browserPackageName.isBlank() || browserUrlBarId.isBlank()) {
            toast(pagesText(R.string.i18n_pages_complete_the_browser_details))
            return@launch
        }

        val original = editingBrowser
        val browser = BrowserConfig(
            packageName = browserPackageName.trim(),
            name = browserName.ifBlank { browserPackageName.trim() },
            urlBarId = browserUrlBarId.trim(),
            enabled = original?.enabled ?: true,
            isBuiltin = original?.isBuiltin ?: false
        )

        val saved = DbSet.withTransaction {
            val current = DbSet.browserConfigDao.getByPackageName(browser.packageName)
            if (original == null) {
                if (current != null) return@withTransaction false
            } else {
                if (!browserEditable(original)) return@withTransaction false
                if (original.packageName != browser.packageName) {
                    if (original.isBuiltin || current != null) return@withTransaction false
                    DbSet.browserConfigDao.delete(original)
                }
            }
            DbSet.browserConfigDao.insert(browser)
            true
        }
        if (!saved) {
            rejected()
            return@launch
        }
        toast(if (original != null) pagesText(R.string.i18n_pages_browser_settings_updated) else pagesText(R.string.i18n_pages_browser_added))
        resetBrowserForm()
    }

    fun deleteBrowser(browser: BrowserConfig) = viewModelScope.launch(Dispatchers.IO) {
        if (browser.isBuiltin) {
            toast(pagesText(R.string.i18n_pages_built_in_browsers_cannot_be_deleted))
            return@launch
        }
        val deleted = DbSet.withTransaction {
            if (!browserEditable(browser)) return@withTransaction false
            DbSet.browserConfigDao.delete(browser)
            true
        }
        if (deleted) toast(pagesText(R.string.i18n_pages_browser_settings_deleted)) else rejected()
    }

    private suspend fun browserEditable(browser: BrowserConfig): Boolean =
        DbSet.urlBlockerLockDao.getLockNow()?.isCurrentlyLocked != true &&
            DbSet.browserConfigDao.getByPackageName(browser.packageName) == browser

    fun toggleBrowserEnabled(browser: BrowserConfig) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            if (browserEditable(browser)) {
                DbSet.browserConfigDao.update(browser.copy(enabled = !browser.enabled))
            } else rejected()
        }
    }

    companion object {
        fun shouldConsumeDisableQuota(currentEnabled: Boolean, requestedEnabled: Boolean): Boolean {
            return currentEnabled && !requestedEnabled
        }

        private fun quotaBlockedToast(limit: Int): String {
            return pagesText(R.string.i18n_pages_daily_turn_off_limit_reached_resets, limit)
        }
    }
}
