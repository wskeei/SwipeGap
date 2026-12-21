package io.github.wskeei.swipegap.ui

import androidx.lifecycle.viewModelScope
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppConfig
import io.github.wskeei.swipegap.data.AppInfo
import io.github.wskeei.swipegap.data.CategoryConfig
import io.github.wskeei.swipegap.data.ConstraintConfig
import io.github.wskeei.swipegap.data.RawSubscription
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.ShowGroupState
import io.github.wskeei.swipegap.ui.component.batchUpdateGroupEnable
import io.github.wskeei.swipegap.util.AutoReenableDisableGuard
import io.github.wskeei.swipegap.ui.home.PauseSubscriptionPolicy
import io.github.wskeei.swipegap.ui.home.SubscriptionDetailTab
import io.github.wskeei.swipegap.ui.home.SubscriptionProtectionSummary
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.FocusLockUtils
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.getGroupEnable
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.subsItemsFlow
import io.github.wskeei.swipegap.util.subsLoadErrorsFlow
import io.github.wskeei.swipegap.util.subsMapFlow
import io.github.wskeei.swipegap.util.subsRefreshErrorsFlow
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailRuleItem(
    val subsId: Long,
    val appId: String?,
    val group: RawSubscription.RawGroupProps,
    val displayName: String,
    val displayDesc: String?,
    val enabled: Boolean,
    val valid: Boolean,
    val subsConfig: SubsConfig?,
    val isLocked: Boolean,
    val lockEndTime: Long,
    val lockedBy: Int, // 0=None, 1=Self, 2=Parent(App), 3=Parent(Subs)
    val usageRequestConfig: RuleUsageRequestConfig?,
) {
    val hasProtectionOrRequest: Boolean
        get() = isLocked || usageRequestConfig?.enabled == true
}

data class DetailAppSection(
    val appId: String,
    val appName: String,
    val appInfo: AppInfo?,
    val appConfig: AppConfig?,
    val appEnabled: Boolean,
    val disableLockEndTime: Long,
    val isLocked: Boolean,
    val lockEndTime: Long,
    val enabledRuleCount: Int,
    val totalRuleCount: Int,
    val allUsageRequestEnabled: Boolean,
    val rules: List<DetailRuleItem>,
) {
    val hasProtectionOrRequest: Boolean
        get() = isLocked || rules.any { it.hasProtectionOrRequest }
}

data class SubscriptionDetailUiState(
    val loading: Boolean = false,
    val subsItem: SubsItem? = null,
    val subscription: RawSubscription? = null,
    val loadError: Exception? = null,
    val refreshError: Exception? = null,
    val protectionSummary: SubscriptionProtectionSummary = SubscriptionProtectionSummary(),
    val apps: List<DetailAppSection> = emptyList(),
    val globalRules: List<DetailRuleItem> = emptyList(),
    val allUsageRequestEnabled: Boolean = false,
    val availableTabs: List<SubscriptionDetailTab> = listOf(
        SubscriptionDetailTab.Apps,
        SubscriptionDetailTab.Protected,
    ),
)

class SubscriptionDetailVm(val route: SubscriptionDetailRoute) : BaseViewModel() {
    val subsId: Long = route.subsItemId
    internal val lockState = BlockerLockState()

    val searchQueryFlow = MutableStateFlow("")
    val selectedTabFlow = MutableStateFlow(SubscriptionDetailTab.Apps)
    val expandedAppsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val clockTickFlow = MutableStateFlow(System.currentTimeMillis())

    private val appConfigsFlow = DbSet.appConfigDao.queryAppTypeConfig(subsId)
    private val appGroupConfigsFlow = DbSet.subsConfigDao.querySubsGroupTypeConfig(subsId)
    private val globalGroupConfigsFlow = DbSet.subsConfigDao.queryGlobalGroupTypeConfig(subsId)
    private val categoryConfigsFlow = DbSet.categoryConfigDao.queryConfig(subsId)

    private data class CoreSubsBundle(
        val subsItem: SubsItem?,
        val subscription: RawSubscription?,
        val loadError: Exception?,
        val refreshError: Exception?,
        val appInfoMap: Map<String, AppInfo>,
    )

    private data class ConfigBundle(
        val appConfigs: List<AppConfig>,
        val appGroupConfigs: List<SubsConfig>,
        val globalGroupConfigs: List<SubsConfig>,
        val categoryConfigs: List<CategoryConfig>,
    )

    private val coreBundleFlow = combine(
        subsItemsFlow,
        subsMapFlow,
        subsLoadErrorsFlow,
        subsRefreshErrorsFlow,
        appInfoMapFlow,
    ) { items, rawMap, loadErrors, refreshErrors, appInfoMap ->
        CoreSubsBundle(
            subsItem = items.find { it.id == subsId },
            subscription = rawMap[subsId],
            loadError = loadErrors[subsId],
            refreshError = refreshErrors[subsId],
            appInfoMap = appInfoMap,
        )
    }

    private val configBundleFlow = combine(
        appConfigsFlow,
        appGroupConfigsFlow,
        globalGroupConfigsFlow,
        categoryConfigsFlow,
    ) { appConfigs, appGroupConfigs, globalGroupConfigs, categoryConfigs ->
        ConfigBundle(
            appConfigs = appConfigs,
            appGroupConfigs = appGroupConfigs,
            globalGroupConfigs = globalGroupConfigs,
            categoryConfigs = categoryConfigs,
        )
    }

    val uiStateFlow: StateFlow<SubscriptionDetailUiState> = combine(
        coreBundleFlow,
        configBundleFlow,
        FocusLockUtils.allConstraintsFlow,
        DbSet.ruleUsageRequestConfigDao.queryAll(),
        clockTickFlow,
    ) { core, configs, constraints, requests, tickNow ->
        val now = maxOf(tickNow, System.currentTimeMillis())
        val subsItem = core.subsItem
        val subscription = core.subscription

        if (subsItem == null) {
            return@combine SubscriptionDetailUiState(
                loadError = core.loadError,
                refreshError = core.refreshError,
            )
        }

        val summary = PauseSubscriptionPolicy.evaluateProtectionSummary(
            subsId = subsId,
            constraints = constraints,
            usageRequests = requests,
            now = now,
        )
        val constraintsByKey = firstConstraintByKey(constraints.sortedByDescending { it.lockEndTime })
        val requestsByKey = requests
            .filter { it.subsId == subsId }
            .associateBy { it.appId to it.groupKey }

        val appConfigMap = configs.appConfigs.associateBy { it.appId }
        val appGroupConfigMap = configs.appGroupConfigs.associateBy { it.appId to it.groupKey }
        val globalGroupConfigMap = configs.globalGroupConfigs.associateBy { it.groupKey }
        val categoryConfigMap = configs.categoryConfigs.associateBy { it.categoryKey }

        val (subsLocked, subsEndTime) = constraintsByKey.getLockStatus(
            ConstraintConfig.TYPE_SUBSCRIPTION,
            subsId,
            null,
            null,
            now,
        )

        val apps = subscription?.apps
            ?.filter { it.groups.isNotEmpty() }
            ?.map { rawApp ->
                val appInfo = core.appInfoMap[rawApp.id]
                val appConfig = appConfigMap[rawApp.id]
                val (appLocked, appEndTime) = constraintsByKey.getLockStatus(
                    ConstraintConfig.TYPE_APP,
                    subsId,
                    rawApp.id,
                    null,
                    now,
                )
                val effectiveAppLocked = subsLocked || appLocked
                val effectiveAppEndTime = maxOf(subsEndTime, appEndTime)
                val appEnabled = appConfig?.enable ?: (appInfo != null)

                val rules = rawApp.groups.map { group ->
                    val preset = builtInRulePreset(subsId, rawApp.id, group)
                    val category = subscription.getCategory(group.name)
                    val categoryConfig = category?.let { categoryConfigMap[it.key] }
                    val subsConfig = appGroupConfigMap[rawApp.id to group.key]
                    val (ruleLocked, ruleEndTime) = constraintsByKey.getLockStatus(
                        ConstraintConfig.TYPE_RULE_GROUP,
                        subsId,
                        rawApp.id,
                        group.key,
                        now,
                    )
                    val effectiveRuleLocked = effectiveAppLocked || ruleLocked
                    val effectiveRuleEndTime = maxOf(effectiveAppEndTime, ruleEndTime)
                    val lockedBy = when {
                        ruleLocked -> 1
                        appLocked -> 2
                        subsLocked -> 3
                        else -> 0
                    }
                    val enabled = getGroupEnable(group, subsConfig, category, categoryConfig)
                    DetailRuleItem(
                        subsId = subsId,
                        appId = rawApp.id,
                        group = group,
                        displayName = preset?.displayGroupName ?: group.name,
                        displayDesc = preset?.displayDescription(group.desc) ?: group.desc,
                        enabled = enabled,
                        valid = group.valid,
                        subsConfig = subsConfig,
                        isLocked = effectiveRuleLocked,
                        lockEndTime = effectiveRuleEndTime,
                        lockedBy = lockedBy,
                        usageRequestConfig = requestsByKey[rawApp.id to group.key],
                    )
                }

                DetailAppSection(
                    appId = rawApp.id,
                    appName = appInfo?.name ?: rawApp.name ?: rawApp.id,
                    appInfo = appInfo,
                    appConfig = appConfig,
                    appEnabled = appEnabled,
                    disableLockEndTime = maxOf(effectiveAppEndTime, rules.maxOfOrNull { it.lockEndTime } ?: 0L),
                    isLocked = effectiveAppLocked,
                    lockEndTime = effectiveAppEndTime,
                    enabledRuleCount = rules.count { it.enabled },
                    totalRuleCount = rules.size,
                    allUsageRequestEnabled = rules.isNotEmpty() && rules.all { it.usageRequestConfig?.enabled == true },
                    rules = rules,
                )
            }
            ?.sortedWith(
                compareByDescending<DetailAppSection> { it.hasProtectionOrRequest }
                    .thenByDescending { it.appInfo != null }
                    .thenBy { it.appName.lowercase() },
            )
            ?: emptyList()

        val globalRules = subscription?.globalGroups
            ?.map { group ->
                val subsConfig = globalGroupConfigMap[group.key]
                val (ruleLocked, ruleEndTime) = constraintsByKey.getLockStatus(
                    ConstraintConfig.TYPE_RULE_GROUP,
                    subsId,
                    null,
                    group.key,
                    now,
                )
                val effectiveRuleLocked = subsLocked || ruleLocked
                val effectiveRuleEndTime = maxOf(subsEndTime, ruleEndTime)
                val lockedBy = when {
                    ruleLocked -> 1
                    subsLocked -> 3
                    else -> 0
                }
                val enabled = getGroupEnable(group, subsConfig, null, null)
                DetailRuleItem(
                    subsId = subsId,
                    appId = null,
                    group = group,
                    displayName = group.name,
                    displayDesc = group.desc,
                    enabled = enabled,
                    valid = group.valid,
                    subsConfig = subsConfig,
                    isLocked = effectiveRuleLocked,
                    lockEndTime = effectiveRuleEndTime,
                    lockedBy = lockedBy,
                    usageRequestConfig = requestsByKey["" to group.key],
                )
            }
            ?: emptyList()

        val allRules = apps.flatMap { it.rules } + globalRules
        val allUsageRequestEnabled = allRules.isNotEmpty() && allRules.all { it.usageRequestConfig?.enabled == true }
        val tabs = PauseSubscriptionPolicy.availableDetailTabs(
            hasGlobalRules = globalRules.isNotEmpty(),
            isLocal = subsItem.isLocal,
        )

        SubscriptionDetailUiState(
            subsItem = subsItem,
            subscription = subscription,
            loadError = core.loadError,
            refreshError = core.refreshError,
            protectionSummary = summary,
            apps = apps,
            globalRules = globalRules,
            allUsageRequestEnabled = allUsageRequestEnabled,
            availableTabs = tabs,
        )
    }.flowOn(Dispatchers.Default).stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SubscriptionDetailUiState(loading = true),
    )

    fun refreshClock() {
        clockTickFlow.value = System.currentTimeMillis()
    }

    fun toggleExpandApp(appId: String) {
        val current = expandedAppsFlow.value
        expandedAppsFlow.value = if (appId in current) current - appId else current + appId
    }

    fun toggleAppEnable(appSection: DetailAppSection, enable: Boolean) = viewModelScope.launchTry(Dispatchers.IO) {
        DbSet.withTransaction {
            val appId = appSection.appId
            val now = System.currentTimeMillis()
            val existing = DbSet.appConfigDao.getNow(subsId, appId)
            if ((existing?.enable ?: (appInfoMapFlow.value[appId] != null)) == enable) return@withTransaction
            if (!enable) {
                if (PauseSubscriptionPolicy.appDisableLocked(subsId, appId, DbSet.constraintConfigDao.getAllNow(), now)) {
                    toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_e27c08))
                    return@withTransaction
                }
                val attempt = AutoReenableDisableGuard.tryConsumeForDisable()
                if (!attempt.allowed) {
                    toast(pagesText(R.string.i18n_pages_daily_turn_off_limit_reached_resets, attempt.limit))
                    return@withTransaction
                }
            }
            DbSet.appConfigDao.insert(existing?.copy(enable = enable) ?: AppConfig(enable = enable, subsId = subsId, appId = appId))
        }
    }

    fun toggleRuleEnable(rule: DetailRuleItem, enable: Boolean) = viewModelScope.launchTry(Dispatchers.IO) {
        DbSet.withTransaction {
            if (!enable && FocusLockUtils.ruleLockEndTime(
                    subsId, rule.appId, rule.group.key, DbSet.constraintConfigDao.getAllNow(),
                ) > System.currentTimeMillis()
            ) {
                toast(pagesText(R.string.i18n_pages_this_rule_is_locked_and_cannot_e27c08))
                return@withTransaction
            }
            // The existing editor owns live config, skips no-ops and charges the shared daily quota.
            batchUpdateGroupEnable(
                groups = listOf(ShowGroupState(subsId = subsId, appId = rule.appId, groupKey = rule.group.key)),
                enable = enable,
                allowLockedEnable = true,
            )
        }
    }

    fun lockTarget(targetType: Int, appId: String? = null, groupKey: Int? = null) = viewModelScope.launchTry(Dispatchers.IO) {
        val durationMillis = lockState.durationMillis()
        if (durationMillis == 0L) {
            toast(pagesText(R.string.i18n_pages_enter_a_valid_lock_duration))
            return@launchTry
        }
        val now = System.currentTimeMillis()
        val existing = FocusLockUtils.allConstraintsFlow.value.find {
            it.targetType == targetType &&
                it.subsId == subsId &&
                it.appId == appId &&
                it.groupKey == groupKey
        }
        val newEndTime = if (existing != null && existing.lockEndTime > now) {
            existing.lockEndTime + durationMillis
        } else {
            now + durationMillis
        }
        DbSet.constraintConfigDao.insert(
            ConstraintConfig(
                id = existing?.id ?: 0,
                targetType = targetType,
                subsId = subsId,
                appId = appId,
                groupKey = groupKey,
                lockEndTime = newEndTime,
            ),
        )
        toast(pagesText(R.string.i18n_pages_lock_settings_updated))
    }

    fun updateRuleUsageRequestConfig(
        appId: String?,
        groupKey: Int,
        enabled: Boolean,
        grantMode: Int,
        dailyMaxRequests: Int?,
        dailyMaxMinutes: Int?,
    ) = updateRequests(
        targets = listOf(appId.orEmpty() to groupKey),
        enabled = enabled,
        grantMode = grantMode,
        dailyMaxRequests = dailyMaxRequests,
        dailyMaxMinutes = dailyMaxMinutes,
    )

    fun batchUpdateRuleUsageRequestConfig(
        appId: String?,
        enabled: Boolean,
        grantMode: Int,
        dailyMaxRequests: Int?,
        dailyMaxMinutes: Int?,
    ) {
        val subscription = subsMapFlow.value[subsId] ?: return
        val targets = buildList {
            if (appId == null) {
                subscription.globalGroups.forEach { add("" to it.key) }
                subscription.apps.forEach { app ->
                    app.groups.forEach { add(app.id to it.key) }
                }
            } else {
                subscription.apps.find { it.id == appId }?.groups?.forEach { add(appId to it.key) }
            }
        }
        updateRequests(
            targets = targets,
            enabled = enabled,
            grantMode = grantMode,
            dailyMaxRequests = dailyMaxRequests,
            dailyMaxMinutes = dailyMaxMinutes,
        )
    }

    private fun updateRequests(
        targets: List<Pair<String, Int>>,
        enabled: Boolean,
        grantMode: Int,
        dailyMaxRequests: Int?,
        dailyMaxMinutes: Int?,
    ) = viewModelScope.launch(Dispatchers.IO) {
        val dao = DbSet.ruleUsageRequestConfigDao
        val skipped = DbSet.withTransaction {
            val now = System.currentTimeMillis()
            val globalEnd = DbSet.usageGuardLockDao.getLockNow()?.takeIf { it.isLocked }?.lockEndTime ?: 0L
            val constraints = DbSet.constraintConfigDao.getAllNow()
            targets.distinct().count { (id, key) ->
                val current = dao.get(subsId, id, key) ?: RuleUsageRequestConfig(
                    subsId = subsId,
                    appId = id,
                    groupKey = key,
                )
                val next = current.copy(
                    enabled = enabled,
                    grantMode = grantMode,
                    dailyMaxRequests = UsageGuardQuotaPolicy.normalizePositiveOrNull(dailyMaxRequests),
                    dailyMaxMinutes = UsageGuardQuotaPolicy.normalizePositiveOrNull(dailyMaxMinutes),
                    updatedAt = now,
                )
                val allowed = FocusLockVm.canSaveRequest(
                    current = current,
                    next = next,
                    globalEnd = globalEnd,
                    constraints = constraints,
                    now = now,
                    defaultGrantMode = storeFlow.value.usageGuardDefaultGrantMode,
                )
                if (allowed) dao.upsertByKey(next)
                !allowed
            }
        }
        if (skipped > 0) {
            toast(pagesText(R.string.i18n_pages_usage_rules_skipped, skipped))
        } else if (targets.isNotEmpty()) {
            toast(pagesText(R.string.i18n_pages_rule_request_saved))
        }
    }
}
