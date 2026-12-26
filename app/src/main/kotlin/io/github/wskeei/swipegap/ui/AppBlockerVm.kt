package io.github.wskeei.swipegap.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewModelScope
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.AppBlockerEngine
import io.github.wskeei.swipegap.a11y.scheduleClock
import io.github.wskeei.swipegap.data.AppBlockerAnalyticsRepository
import io.github.wskeei.swipegap.data.AppBlockerLock
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.data.RuleLifecycleRepository
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import io.github.wskeei.swipegap.util.AutoReenableDisableGuard
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import io.github.wskeei.swipegap.util.json
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppBlockerVm : BaseViewModel() {
    enum class GroupEditorMode {
        Create,
        Edit,
        AppendApps,
    }

    data class GroupPickerConfig(
        val initialSelection: List<String>,
        val excludedApps: Set<String>,
    )

    val allGroupsFlow = AppBlockerEngine.allGroupsFlow
    val allRulesFlow = AppBlockerEngine.allRulesFlow
    val globalLockFlow = AppBlockerEngine.globalLockFlow

    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)
    val activeOverridesFlow = combine(
        DbSet.appBlockerWindowOverrideDao.queryAll(), scheduleClock,
    ) { rows, _ ->
        val now = System.currentTimeMillis()
        rows.filter { it.suppressedUntil > now }
    }.stateIn(viewModelScope, whileVisible, emptyList())

    val todayUsageByTargetFlow = localDayState(viewModelScope).flatMapLatest { day ->
        AppBlockerAnalyticsRepository.observeSnapshot(Range.Today, day.date)
    }.map { snapshot ->
        snapshot.allItems.associate { (it.targetType to it.targetId) to it.currentMs }
    }.stateIn(viewModelScope, whileVisible, emptyMap())

    // 编辑状态
    var editingGroup by mutableStateOf<AppGroup?>(null)
    var editingRule by mutableStateOf<BlockTimeRule?>(null)
    var showGroupEditor by mutableStateOf(false)
    var showRuleEditor by mutableStateOf(false)

    // 应用组表单
    var groupName by mutableStateOf("")
    var groupApps by mutableStateOf<List<String>>(emptyList())
    var groupEditorMode by mutableStateOf(GroupEditorMode.Create)

    // 规则表单
    var ruleTargetType by mutableIntStateOf(BlockTimeRule.TARGET_TYPE_APP)
    var ruleTargetId by mutableStateOf("")
    var ruleStartTime by mutableStateOf("22:00")
    var ruleEndTime by mutableStateOf("08:00")
    var ruleDaysOfWeek by mutableStateOf(listOf(1, 2, 3, 4, 5, 6, 7))
    var ruleInterceptMessage by mutableStateOf(pagesText(R.string.i18n_pages_does_this_really_matter))
    var ruleAllowedDurationMinutes by mutableIntStateOf(60)
    val editingRuleHadNoDurationLimit get() = editingRule?.allowedDurationMinutes == 0
    var ruleIsAllowMode by mutableStateOf(false)  // 是否为允许模式（反选）

    // 锁定时长选择
    internal val lockState = BlockerLockState()

    fun resetGroupForm() {
        editingGroup = null
        groupEditorMode = GroupEditorMode.Create
        groupName = ""
        groupApps = emptyList()
        showGroupEditor = false
    }

    fun loadGroupForEdit(
        group: AppGroup,
        mode: GroupEditorMode = GroupEditorMode.Edit,
    ) {
        editingGroup = group
        groupEditorMode = mode
        groupName = group.name
        groupApps = group.getAppList()
        showGroupEditor = true
    }

    fun saveGroup() = viewModelScope.launch(Dispatchers.IO) {
        if (groupName.isBlank()) {
            toast(pagesText(R.string.i18n_pages_enter_an_app_group_name))
            return@launch
        }
        if (groupApps.isEmpty()) {
            toast(pagesText(R.string.i18n_pages_add_at_least_one_app))
            return@launch
        }

        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_edit_while_the_global_lock))
            return@launch
        }
        if (editingGroup?.let { groupProtected(it.id) } == true) {
            toast(pagesText(R.string.i18n_pages_this_group_is_locked_and_cannot))
            return@launch
        }

        val group = AppGroup(
            id = editingGroup?.id ?: 0,
            name = groupName.trim(),
            appIds = json.encodeToString(groupApps),
            enabled = editingGroup?.enabled ?: true,
            isLocked = editingGroup?.isLocked ?: false,
            lockEndTime = editingGroup?.lockEndTime ?: 0,
            orderIndex = editingGroup?.orderIndex ?: 0
        )

        val saved = DbSet.withTransaction {
            if (DbSet.appBlockerLockDao.getLockNow()?.isCurrentlyLocked == true) return@withTransaction false
            if (group.id != 0L && (groupProtected(group.id) ||
                    DbSet.appGroupDao.getById(group.id) != editingGroup)
            ) return@withTransaction false
            DbSet.appGroupDao.insert(group)
            true
        }
        if (!saved) {
            toast(pagesText(R.string.i18n_pages_this_group_is_locked_and_cannot))
            return@launch
        }
        toast(if (editingGroup != null) pagesText(R.string.i18n_pages_app_group_updated) else pagesText(R.string.i18n_pages_app_group_added))
        resetGroupForm()
    }

    fun deleteGroup(group: AppGroup) = viewModelScope.launch(Dispatchers.IO) {
        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_delete_while_the_global_lock))
            return@launch
        }
        if (group.isCurrentlyLocked) {
            toast(pagesText(R.string.i18n_pages_this_app_group_is_locked_and))
            return@launch
        }
        val deleted = DbSet.withTransaction {
            if (groupProtected(group.id)) return@withTransaction false
            DbSet.appGroupDao.delete(group)
            DbSet.blockTimeRuleDao.deleteByTarget(BlockTimeRule.TARGET_TYPE_GROUP, group.id.toString())
            DbSet.appBlockerWindowOverrideDao.deleteByTarget(BlockTimeRule.TARGET_TYPE_GROUP, group.id.toString())
            true
        }
        if (!deleted) {
            toast(pagesText(R.string.i18n_pages_this_app_group_is_locked_and))
            return@launch
        }
        toast(pagesText(R.string.i18n_pages_app_group_deleted))
    }

    fun toggleGroupEnabled(group: AppGroup) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            val current = DbSet.appGroupDao.getById(group.id) ?: return@withTransaction
            if (current.enabled != group.enabled) return@withTransaction
            if (current.enabled && (groupProtected(group.id) || globalLockFlow.value?.isCurrentlyLocked == true)) {
                toast(pagesText(R.string.i18n_pages_this_app_group_is_locked_and_19c7b9))
                return@withTransaction
            }
            if (shouldConsumeDisableQuota(current.enabled, !current.enabled)) {
                val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
                if (!attempt.allowed) {
                    toast(quotaBlockedToast(attempt.limit))
                    return@withTransaction
                }
            }
            val nextEnabled = !current.enabled
            DbSet.appGroupDao.update(current.copy(enabled = nextEnabled))
            RuleLifecycleRepository.record(
                ruleKey = RuleLifecycleEvent.appGroupKey(current.id),
                ruleKind = RuleLifecycleEvent.KIND_APP_GROUP,
                ruleLabel = current.name,
                targetId = current.id.toString(),
                action = if (nextEnabled) RuleLifecycleEvent.ACTION_ENABLED else RuleLifecycleEvent.ACTION_DISABLED,
            )
        }
    }

    fun applyPickedApps(pickedApps: List<String>) {
        groupApps = AppBlockerEditorPolicy.resolveGroupApps(
            existingApps = groupApps,
            pickedApps = pickedApps,
            appendOnly = groupEditorMode == GroupEditorMode.AppendApps,
        )
    }

    fun removeAppFromGroup(packageName: String) {
        groupApps = groupApps - packageName
    }

    fun resetRuleForm() {
        editingRule = null
        ruleTargetType = BlockTimeRule.TARGET_TYPE_APP
        ruleTargetId = ""
        ruleStartTime = "22:00"
        ruleEndTime = "08:00"
        ruleDaysOfWeek = listOf(1, 2, 3, 4, 5, 6, 7)
        ruleInterceptMessage = pagesText(R.string.i18n_pages_does_this_really_matter)
        ruleAllowedDurationMinutes = 60
        ruleIsAllowMode = false
        showRuleEditor = false
    }

    fun loadRuleForEdit(rule: BlockTimeRule) {
        editingRule = rule
        ruleTargetType = rule.targetType
        ruleTargetId = rule.targetId
        ruleStartTime = rule.startTime
        ruleEndTime = rule.endTime
        ruleDaysOfWeek = rule.getDaysOfWeekList()
        ruleInterceptMessage = rule.interceptMessage
        ruleAllowedDurationMinutes = rule.allowedDurationMinutes.takeIf { it > 0 } ?: 60
        ruleIsAllowMode = rule.isAllowMode
        showRuleEditor = true
    }

    fun applyTemplate(template: TimeTemplate) {
        ruleStartTime = template.startTime
        ruleEndTime = template.endTime
        ruleDaysOfWeek = template.daysOfWeek.split(",").mapNotNull { it.toIntOrNull() }
    }

    fun saveRule() = viewModelScope.launch(Dispatchers.IO) {
        val duration = ruleAllowedDurationMinutes
        if (duration !in 1..1440) {
            toast(pagesText(R.string.i18n_pages_choose_duration))
            return@launch
        }
        if (ruleTargetId.isBlank()) {
            toast(pagesText(R.string.i18n_pages_choose_what_to_block))
            return@launch
        }
        if (ruleTargetType != BlockTimeRule.TARGET_TYPE_APP &&
            ruleTargetType != BlockTimeRule.TARGET_TYPE_GROUP
        ) {
            toast(pagesText(R.string.i18n_pages_invalid_block_target_type))
            return@launch
        }
        if (!AppBlockerDecisionPolicy.isValidTime(ruleStartTime) ||
            !AppBlockerDecisionPolicy.isValidTime(ruleEndTime)
        ) {
            toast(pagesText(R.string.i18n_pages_use_hh_mm_format_for_example))
            return@launch
        }
        if (ruleDaysOfWeek.isEmpty() || ruleDaysOfWeek.any { it !in 1..7 }) {
            toast(pagesText(R.string.i18n_pages_choose_at_least_one_active_day))
            return@launch
        }

        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_edit_while_the_global_lock))
            return@launch
        }
        if (editingRule?.let { ruleProtected(it) } == true) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot))
            return@launch
        }

        // 检查目标对象是否锁定
        if (ruleTargetType == BlockTimeRule.TARGET_TYPE_GROUP) {
            val groupId = ruleTargetId.toLongOrNull()
            if (groupId == null || groupId <= 0L) {
                toast(pagesText(R.string.i18n_pages_choose_a_valid_app_group))
                return@launch
            }
            val group = DbSet.appGroupDao.getById(groupId)
            if (group == null) {
                toast(pagesText(R.string.i18n_pages_target_app_group_does_not_exist))
                return@launch
            }
            if (group.isCurrentlyLocked) {
                toast(pagesText(R.string.i18n_pages_the_target_group_is_locked_its))
                return@launch
            }
        }

        val rule = BlockTimeRule(
            id = editingRule?.id ?: 0,
            targetType = ruleTargetType,
            targetId = ruleTargetId,
            startTime = ruleStartTime,
            endTime = ruleEndTime,
            daysOfWeek = ruleDaysOfWeek.joinToString(","),
            enabled = editingRule?.enabled ?: true,
            isLocked = editingRule?.isLocked ?: false,
            lockEndTime = editingRule?.lockEndTime ?: 0,
            createdAt = editingRule?.createdAt ?: System.currentTimeMillis(),
            interceptMessage = ruleInterceptMessage.ifBlank { pagesText(R.string.i18n_pages_does_this_really_matter) },
            allowedDurationMinutes = duration,
            isAllowMode = ruleIsAllowMode,
        )

        val savedId = DbSet.withTransaction {
            if (ruleProtected(rule)) return@withTransaction null
            if (rule.id != 0L) {
                val original = DbSet.blockTimeRuleDao.getById(rule.id) ?: return@withTransaction null
                if (original != editingRule || ruleProtected(original)) return@withTransaction null
            }
            DbSet.blockTimeRuleDao.insert(rule)
        }
        if (savedId == null) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot))
            return@launch
        }
        if (editingRule == null && rule.enabled) {
            val label = if (rule.targetType == BlockTimeRule.TARGET_TYPE_GROUP) {
                rule.targetId.toLongOrNull()?.let { DbSet.appGroupDao.getById(it)?.name } ?: rule.targetId
            } else {
                appInfoMapFlow.value[rule.targetId]?.name ?: rule.targetId
            }
            RuleLifecycleRepository.record(
                ruleKey = RuleLifecycleEvent.appBlockerRuleKey(savedId),
                ruleKind = RuleLifecycleEvent.KIND_APP_BLOCKER_RULE,
                ruleLabel = label,
                targetId = rule.targetId,
                action = RuleLifecycleEvent.ACTION_ENABLED,
            )
        }
        toast(if (editingRule != null) pagesText(R.string.i18n_pages_rule_updated) else pagesText(R.string.i18n_pages_rule_added))
        resetRuleForm()
    }

    fun deleteRule(rule: BlockTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        val globalLock = globalLockFlow.value
        if (globalLock?.isCurrentlyLocked == true) {
            toast(pagesText(R.string.i18n_pages_cannot_delete_while_the_global_lock))
            return@launch
        }
        if (rule.isCurrentlyLocked) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_7e2a34))
            return@launch
        }
        val deleted = DbSet.withTransaction {
            val current = DbSet.blockTimeRuleDao.getById(rule.id) ?: return@withTransaction false
            if (ruleProtected(current)) return@withTransaction false
            DbSet.blockTimeRuleDao.delete(current)
            DbSet.appBlockerWindowOverrideDao.deleteByRuleId(rule.id)
            true
        }
        if (!deleted) {
            toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_7e2a34))
            return@launch
        }
        toast(pagesText(R.string.i18n_pages_rule_deleted))
    }

    private suspend fun ruleProtected(rule: BlockTimeRule): Boolean {
        if (rule.isCurrentlyLocked || globalLockFlow.value?.isCurrentlyLocked == true ||
            DbSet.appBlockerLockDao.getLockNow()?.isCurrentlyLocked == true
        ) return true
        if (rule.targetType != BlockTimeRule.TARGET_TYPE_GROUP) return false
        val id = rule.targetId.toLongOrNull() ?: return false
        return DbSet.appGroupDao.getById(id)?.isCurrentlyLocked == true
    }

    private suspend fun groupProtected(id: Long) =
        DbSet.appBlockerLockDao.getLockNow()?.isCurrentlyLocked == true ||
            DbSet.appGroupDao.getById(id)?.isCurrentlyLocked == true ||
            DbSet.blockTimeRuleDao.hasLockedGroupRule(id.toString(), System.currentTimeMillis())

    fun toggleGroupRuleEnabled(rule: BlockTimeRule) = toggleRuleEnabled(rule)

    fun toggleRuleEnabled(rule: BlockTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            val current = DbSet.blockTimeRuleDao.getById(rule.id) ?: return@withTransaction
            if (current.enabled != rule.enabled) return@withTransaction
            if (current.enabled && ruleProtected(current)) {
                toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot))
                return@withTransaction
            }
            if (shouldConsumeDisableQuota(current.enabled, !current.enabled)) {
                val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
                if (!attempt.allowed) {
                    toast(quotaBlockedToast(attempt.limit))
                    return@withTransaction
                }
            }
            val nextEnabled = !current.enabled
            DbSet.blockTimeRuleDao.update(current.copy(enabled = nextEnabled))
            val label = if (current.targetType == BlockTimeRule.TARGET_TYPE_GROUP) {
                current.targetId.toLongOrNull()?.let { DbSet.appGroupDao.getById(it)?.name } ?: current.targetId
            } else {
                appInfoMapFlow.value[current.targetId]?.name ?: current.targetId
            }
            RuleLifecycleRepository.record(
                ruleKey = RuleLifecycleEvent.appBlockerRuleKey(current.id),
                ruleKind = RuleLifecycleEvent.KIND_APP_BLOCKER_RULE,
                ruleLabel = label,
                targetId = current.targetId,
                action = if (nextEnabled) RuleLifecycleEvent.ACTION_ENABLED else RuleLifecycleEvent.ACTION_DISABLED,
            )
        }
    }

    fun lockGlobal() = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val now = System.currentTimeMillis()
        val currentLock = globalLockFlow.value
        val currentEndTime = currentLock?.lockEndTime ?: now

        val newEndTime = if (currentEndTime > now) {
            currentEndTime + durationMillis  // 延长锁定
        } else {
            now + durationMillis  // 新锁定
        }

        val lock = AppBlockerLock(
            id = 1,
            isLocked = true,
            lockEndTime = newEndTime
        )

        DbSet.appBlockerLockDao.insert(lock)
        toast(pagesText(R.string.i18n_pages_global_lock_set))
    }

    fun lockGroup(group: AppGroup) = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val now = System.currentTimeMillis()
        val currentEndTime = if (group.isCurrentlyLocked) group.lockEndTime else now

        val newEndTime = if (currentEndTime > now) {
            currentEndTime + durationMillis
        } else {
            now + durationMillis
        }

        val updatedGroup = group.copy(
            isLocked = true,
            lockEndTime = newEndTime,
            enabled = true  // 锁定时自动启用
        )

        DbSet.appGroupDao.update(updatedGroup)
        toast(pagesText(R.string.i18n_pages_app_group_locked))
    }

    fun lockRule(rule: BlockTimeRule) = viewModelScope.launch(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launch
        }

        val now = System.currentTimeMillis()
        val currentEndTime = if (rule.isCurrentlyLocked) rule.lockEndTime else now

        val newEndTime = if (currentEndTime > now) {
            currentEndTime + durationMillis
        } else {
            now + durationMillis
        }

        val updatedRule = rule.copy(
            isLocked = true,
            lockEndTime = newEndTime,
            enabled = true
        )

        DbSet.blockTimeRuleDao.update(updatedRule)
        toast(pagesText(R.string.i18n_pages_rule_locked))
    }

    companion object {
        fun buildGroupPickerConfig(
            currentApps: List<String>,
            mode: GroupEditorMode,
        ): GroupPickerConfig {
            return if (mode == GroupEditorMode.Create) {
                GroupPickerConfig(
                    initialSelection = currentApps,
                    excludedApps = emptySet(),
                )
            } else {
                GroupPickerConfig(
                    initialSelection = emptyList(),
                    excludedApps = currentApps.toSet(),
                )
            }
        }

        fun shouldConsumeDisableQuota(currentEnabled: Boolean, requestedEnabled: Boolean): Boolean {
            return currentEnabled && !requestedEnabled
        }

        private fun quotaBlockedToast(limit: Int): String {
            return pagesText(R.string.i18n_pages_daily_turn_off_limit_reached_resets, limit)
        }
    }
}
