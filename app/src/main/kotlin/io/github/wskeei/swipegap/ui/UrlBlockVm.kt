package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

internal fun canToggleUrl(error: UrlEditError?, enabled: Boolean, consume: () -> Boolean): Boolean =
    error == null && (!UrlBlockVm.shouldConsumeDisableQuota(enabled, !enabled) || consume())

// Editor events and completion are serialized on Main.
internal class UrlSaveGate {
    var saving by mutableStateOf(false)
        private set

    fun begin(): Boolean {
        if (saving) return false
        saving = true
        return true
    }

    fun finish() {
        saving = false
    }
}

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

    private val gate = UrlSaveGate()
    val saving get() = gate.saving
    internal var saveError by mutableStateOf<UrlEditError?>(null)
        private set
    var addOwnSchedule by mutableStateOf(false)

    fun clearSaveError() {
        if (!saving) saveError = null
    }

    internal fun scheduleDraft() = UrlScheduleDraft(
        timeRuleStartTime, timeRuleEndTime, timeRuleDaysOfWeek, timeRuleIsAllowMode,
    )

    internal fun reloadAction(): (() -> Unit)? = when {
        showUrlEditor -> allUrlRulesFlow.value.find { it.id == editingUrlRule?.id }?.let { { loadUrlForEdit(it) } }
        showGroupEditor -> allGroupsFlow.value.find { it.id == editingGroup?.id }?.let { { loadGroupForEdit(it) } }
        showTimeRuleEditor -> allTimeRulesFlow.value.find { it.id == editingTimeRule?.id }?.let { { loadTimeRuleForEdit(it) } }
        showBrowserEditor -> browsersFlow.value.find { it.packageName == editingBrowser?.packageName }?.let { { loadBrowserForEdit(it) } }
        else -> null
    }

    private fun save(
        success: Int,
        reset: () -> Unit,
        write: suspend () -> UrlEditError?,
    ) {
        if (!gate.begin()) return
        saveError = null
        viewModelScope.launch {
            try {
                saveError = try {
                    DbSet.withTransaction(write)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    UrlEditError.SAVE_FAILED
                }
                if (saveError == null) {
                    toast(pagesText(success))
                    reset()
                }
            } finally {
                gate.finish()
            }
        }
    }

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

    private fun rejected(error: UrlEditError) = toast(pagesText(error.messageId()))

    private fun allowToggle(error: UrlEditError?, enabled: Boolean): Boolean {
        if (error != null) rejected(error)
        return canToggleUrl(error, enabled) {
            val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
            if (!attempt.allowed) toast(quotaBlockedToast(attempt.limit))
            attempt.allowed
        }
    }

    // ======================== 规则组 Logic ========================

    fun resetGroupForm() {
        saveError = null
        editingGroup = null
        groupName = ""
        groupQuickUrls = ""
        showGroupEditor = false
    }

    fun loadGroupForEdit(group: UrlRuleGroup) {
        saveError = null
        groupQuickUrls = ""
        editingGroup = group
        groupName = group.name
        showGroupEditor = true
    }

    fun saveGroup() {
        val original = editingGroup
        val batch = UrlBatchDraft(groupQuickUrls)
        val batchMessage = pagesText(R.string.i18n_pages_does_this_really_matter)
        if (groupName.isBlank()) {
            saveError = UrlEditError.MISSING_GROUP_NAME
            return
        }
        if (batch.errors.isNotEmpty()) return
        val group = (original ?: UrlRuleGroup(name = groupName)).copy(name = groupName.trim())
        save(
            if (original != null) R.string.i18n_pages_rule_group_updated else R.string.i18n_pages_rule_group_added,
            ::resetGroupForm,
        ) {
            editPolicy().groupError(original)?.let { return@save it }
            val id = if (original == null) DbSet.urlRuleGroupDao.insert(group) else {
                DbSet.urlRuleGroupDao.update(group)
                group.id
            }
            batch.rules(id, batchMessage).forEach { insertDraft(it) }
            null
        }
    }

    fun deleteGroup(group: UrlRuleGroup) = viewModelScope.launch(Dispatchers.IO) {
        val error = DbSet.withTransaction {
            val access = editPolicy()
            access.groupError(group)?.let { return@withTransaction it }
            DbSet.urlTimeRuleDao.deleteByTarget(UrlTimeRule.TARGET_TYPE_GROUP, group.id)
            access.children(group.id).forEach { rule ->
                DbSet.urlTimeRuleDao.deleteByTarget(UrlTimeRule.TARGET_TYPE_RULE, rule.id)
                DbSet.urlBlockRuleDao.delete(rule)
            }
            DbSet.urlRuleGroupDao.delete(group)
            null
        }
        if (error == null) toast(pagesText(R.string.i18n_pages_rule_group_deleted)) else rejected(error)
    }

    fun toggleGroupEnabled(group: UrlRuleGroup) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            if (!allowToggle(editPolicy().groupError(group), group.enabled)) return@withTransaction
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
        saveError = null
        editingUrlRule = null
        editingTimeRule = null
        urlPattern = ""
        urlMatchType = UrlBlockRule.MATCH_TYPE_DOMAIN
        urlName = ""
        urlRedirectUrl = UrlBlockRule.DEFAULT_REDIRECT_URL
        urlShowIntercept = true
        urlInterceptMessage = pagesText(R.string.i18n_pages_does_this_really_matter)
        urlGroupId = 0L
        
        addOwnSchedule = false
        timeRuleStartTime = "00:00"
        timeRuleEndTime = "23:59"
        timeRuleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
        timeRuleIsAllowMode = false
        
        showUrlEditor = false
    }

    fun loadUrlForEdit(rule: UrlBlockRule) {
        saveError = null
        editingUrlRule = rule
        urlPattern = rule.pattern
        urlMatchType = rule.matchType
        urlName = rule.name
        urlRedirectUrl = rule.redirectUrl
        urlShowIntercept = rule.showIntercept
        urlInterceptMessage = rule.interceptMessage
        urlGroupId = rule.groupId
        
        addOwnSchedule = false
        showUrlEditor = true
    }

    private suspend fun insertDraft(draft: UrlRuleDraft): Long {
        val id = DbSet.urlBlockRuleDao.insert(draft.rule)
        draft.ownRow(id, System.currentTimeMillis())?.let { DbSet.urlTimeRuleDao.insert(it) }
        return id
    }

    fun saveUrlRule() {
        val original = editingUrlRule
        val schedule = if (original == null && addOwnSchedule) scheduleDraft() else null
        saveError = urlPatternError(urlPattern, urlMatchType) ?: schedule?.error()
        if (saveError != null) return
        val rule = (original ?: UrlBlockRule(pattern = urlPattern.trim())).copy(
            pattern = urlPattern.trim(),
            matchType = urlMatchType,
            name = urlName.ifBlank { urlPattern.trim() },
            redirectUrl = urlRedirectUrl.ifBlank { UrlBlockRule.DEFAULT_REDIRECT_URL },
            showIntercept = urlShowIntercept,
            interceptMessage = urlInterceptMessage.ifBlank { pagesText(R.string.i18n_pages_does_this_really_matter) },
            groupId = urlGroupId,
        )
        save(
            if (original != null) R.string.i18n_pages_rule_updated else R.string.i18n_pages_rule_added,
            ::resetUrlForm,
        ) {
            editPolicy().ruleError(original, rule.groupId)?.let { return@save it }
            if (original != null) {
                if (rule != original) DbSet.urlBlockRuleDao.update(rule)
            } else {
                val ruleId = insertDraft(UrlRuleDraft(rule, schedule))
                RuleLifecycleRepository.record(
                    ruleKey = RuleLifecycleEvent.urlRuleKey(ruleId),
                    ruleKind = RuleLifecycleEvent.KIND_URL_RULE,
                    ruleLabel = rule.name,
                    targetId = ruleId.toString(),
                    action = RuleLifecycleEvent.ACTION_ENABLED,
                )
            }
            null
        }
    }

    fun deleteUrlRule(rule: UrlBlockRule) = viewModelScope.launch(Dispatchers.IO) {
        val error = DbSet.withTransaction {
            editPolicy().ruleError(rule, rule.groupId)?.let { return@withTransaction it }
            DbSet.urlTimeRuleDao.deleteByTarget(UrlTimeRule.TARGET_TYPE_RULE, rule.id)
            DbSet.urlBlockRuleDao.delete(rule)
            null
        }
        if (error == null) toast(pagesText(R.string.i18n_pages_rule_deleted)) else rejected(error)
    }

    fun toggleUrlRuleEnabled(rule: UrlBlockRule) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            if (!allowToggle(editPolicy().ruleError(rule, rule.groupId), rule.enabled)) return@withTransaction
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
        saveError = null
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

    fun addOwnTime(rule: UrlBlockRule) {
        resetTimeRuleForm()
        timeRuleTargetId = rule.id
        showTimeRuleEditor = true
    }

    fun loadTimeRuleForEdit(rule: UrlTimeRule) {
        saveError = null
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

    fun saveTimeRule() {
        val schedule = scheduleDraft()
        saveError = schedule.error()
        if (saveError != null) return
        val original = editingTimeRule
        val rule = original?.withSchedule(schedule.start, schedule.end, schedule.days, schedule.allow) ?: UrlTimeRule(
            targetType = timeRuleTargetType,
            targetId = timeRuleTargetId,
            startTime = schedule.start,
            endTime = schedule.end,
            daysOfWeek = schedule.days.joinToString(","),
            interceptMessage = timeRuleInterceptMsg,
            isAllowMode = schedule.allow,
        )
        save(
            if (original != null) R.string.i18n_pages_time_rule_updated else R.string.i18n_pages_time_rule_added,
            ::resetTimeRuleForm,
        ) {
            editPolicy().timeError(original, rule.targetType, rule.targetId)?.let { return@save it }
            if (original == null) DbSet.urlTimeRuleDao.insert(rule) else DbSet.urlTimeRuleDao.update(rule)
            null
        }
    }

    fun deleteTimeRule(rule: UrlTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        val error = DbSet.withTransaction {
            editPolicy().timeError(rule, rule.targetType, rule.targetId)?.let { return@withTransaction it }
            DbSet.urlTimeRuleDao.delete(rule)
            null
        }
        if (error == null) toast(pagesText(R.string.i18n_pages_time_rule_deleted)) else rejected(error)
    }

    fun toggleTimeRuleEnabled(rule: UrlTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            val error = editPolicy().timeError(rule, rule.targetType, rule.targetId)
            if (!allowToggle(error, rule.enabled)) return@withTransaction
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

        val error = DbSet.withTransaction {
            val access = editPolicy()
            if (!access.canLock(group)) {
                return@withTransaction access.groupError(group) ?: UrlEditError.LOCKED
            }
            val latest = group
            val now = System.currentTimeMillis()
            val until = if (latest.isCurrentlyLocked) latest.lockEndTime else now
            DbSet.urlRuleGroupDao.update(
                latest.copy(isLocked = true, lockEndTime = until + durationMillis, enabled = true),
            )
            null
        }
        if (error != null) {
            rejected(error)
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

        val error = DbSet.withTransaction {
            val access = editPolicy()
            if (!access.canLock(rule)) {
                return@withTransaction access.ruleError(rule, rule.groupId) ?: UrlEditError.LOCKED
            }
            val latest = rule
            val now = System.currentTimeMillis()
            val until = if (latest.isCurrentlyLocked) latest.lockEndTime else now
            DbSet.urlBlockRuleDao.update(
                latest.copy(isLocked = true, lockEndTime = until + durationMillis, enabled = true),
            )
            null
        }
        if (error != null) {
            rejected(error)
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

        val error = DbSet.withTransaction {
            val access = editPolicy()
            if (!access.canLock(rule)) {
                return@withTransaction access.timeError(rule, rule.targetType, rule.targetId) ?: UrlEditError.LOCKED
            }
            val latest = rule
            val now = System.currentTimeMillis()
            val until = if (latest.isCurrentlyLocked) latest.lockEndTime else now
            DbSet.urlTimeRuleDao.update(
                latest.copy(isLocked = true, lockEndTime = until + durationMillis, enabled = true),
            )
            null
        }
        if (error != null) {
            rejected(error)
            return@launch
        }
        toast(pagesText(R.string.i18n_pages_time_rule_locked))
    }

    // ======================== 浏览器 Logic (保留) ========================
    
    fun resetBrowserForm() {
        saveError = null
        editingBrowser = null
        browserName = ""
        browserPackageName = ""
        browserUrlBarId = ""
        showBrowserEditor = false
    }

    fun loadBrowserForEdit(browser: BrowserConfig) {
        saveError = null
        editingBrowser = browser
        browserName = browser.name
        browserPackageName = browser.packageName
        browserUrlBarId = browser.urlBarId
        showBrowserEditor = true
    }

    fun saveBrowser() {
        if (browserPackageName.isBlank() || browserUrlBarId.isBlank()) {
            saveError = UrlEditError.MISSING_BROWSER_FIELDS
            return
        }

        val original = editingBrowser
        val browser = BrowserConfig(
            packageName = browserPackageName.trim(),
            name = browserName.ifBlank { browserPackageName.trim() },
            urlBarId = browserUrlBarId.trim(),
            enabled = original?.enabled ?: true,
            isBuiltin = original?.isBuiltin ?: false
        )

        save(
            if (original != null) R.string.i18n_pages_browser_settings_updated else R.string.i18n_pages_browser_added,
            ::resetBrowserForm,
        ) {
            browserSaveError(
                original,
                original?.let { DbSet.browserConfigDao.getByPackageName(it.packageName) },
                DbSet.browserConfigDao.getByPackageName(browser.packageName),
                DbSet.urlBlockerLockDao.getLockNow()?.isCurrentlyLocked == true,
            )?.let { return@save it }
            if (original != null && original.packageName != browser.packageName) {
                if (original.isBuiltin) return@save UrlEditError.LOCKED
                DbSet.browserConfigDao.delete(original)
            }
            DbSet.browserConfigDao.insert(browser)
            null
        }
    }

    fun deleteBrowser(browser: BrowserConfig) = viewModelScope.launch(Dispatchers.IO) {
        if (browser.isBuiltin) {
            toast(pagesText(R.string.i18n_pages_built_in_browsers_cannot_be_deleted))
            return@launch
        }
        val error = DbSet.withTransaction {
            browserError(browser)?.let { return@withTransaction it }
            DbSet.browserConfigDao.delete(browser)
            null
        }
        if (error == null) toast(pagesText(R.string.i18n_pages_browser_settings_deleted)) else rejected(error)
    }

    private suspend fun browserError(browser: BrowserConfig) = browserSaveError(
        browser,
        DbSet.browserConfigDao.getByPackageName(browser.packageName),
        null,
        DbSet.urlBlockerLockDao.getLockNow()?.isCurrentlyLocked == true,
    )

    fun toggleBrowserEnabled(browser: BrowserConfig) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            val error = browserError(browser)
            if (error == null) {
                DbSet.browserConfigDao.update(browser.copy(enabled = !browser.enabled))
            } else rejected(error)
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
