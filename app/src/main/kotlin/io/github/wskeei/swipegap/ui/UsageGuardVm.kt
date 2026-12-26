package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.util.UsageGuardIntentReminderPolicy
import io.github.wskeei.swipegap.util.UsageGuardIntentReminderPolicy.ReminderConfig
import io.github.wskeei.swipegap.store.intentReminder
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.AllowedRequestWindow
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.WINDOW_MODE_ALWAYS_BLOCK
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.WINDOW_MODE_CUSTOM
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy.resolveEffectiveConfig
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.scheduleClock
import io.github.wskeei.swipegap.data.UsageGuardLock
import io.github.wskeei.swipegap.util.UsageGuardLockPolicy
import io.github.wskeei.swipegap.util.UsageGuardLockPolicy.LockCheckResult
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy.normalizePositiveOrNull
import kotlinx.coroutines.flow.distinctUntilChanged

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import java.time.LocalDate
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.data.RuleLifecycleRepository
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardTag
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.SettingsStore
import io.github.wskeei.swipegap.util.FocusLockUtils
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.UsageGuardHistoryPolicy
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardUiStatePolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.toast

class UsageGuardVm : BaseViewModel() {
    val globalLockFlow = DbSet.usageGuardLockDao.getLock().stateInit(null)
    val enabledRuleUsageConfigsFlow = DbSet.ruleUsageRequestConfigDao.queryEnabled().stateInit(emptyList())
    private val dailyRefresh = MutableStateFlow(0)
    val todayUsageByTargetFlow = combine(scheduleClock, dailyRefresh) { _, refresh ->
        UsageGuardQuotaPolicy.localDayRange(System.currentTimeMillis()) to refresh
    }.distinctUntilChanged().flatMapLatest { (range, _) ->
        DbSet.usageGuardRecordDao.queryDailyUsageByTarget(range.first, range.second)
    }.map { rows -> rows.associateBy { it.targetKey } }.stateInit(emptyMap())

    fun refreshTodayUsage() = dailyRefresh.update { it + 1 }

    val appProfilesFlow = DbSet.usageGuardAppProfileDao.queryAll().stateInit(emptyList())
    val tagsFlow = DbSet.usageGuardTagDao.queryAll().stateInit(emptyList())
    val selectedAppSectionsFlow = combine(appProfilesFlow, storeFlow) { profiles, settings ->
        UsageGuardUiStatePolicy.groupSelectedApps(
            profiles = profiles,
            defaultGrantMode = settings.usageGuardDefaultGrantMode,
        )
    }.stateInit(
        UsageGuardUiStatePolicy.groupSelectedApps(
            profiles = emptyList(),
            defaultGrantMode = storeFlow.value.usageGuardDefaultGrantMode,
        )
    )
    val durationOptionsFlow = storeFlow.map { settings ->
        UsageGuardUiStatePolicy.normalizeDurationOptions(settings.usageGuardDurationOptionsMinutes)
    }.stateInit(UsageGuardUiStatePolicy.defaultDurationOptions)
    private val selectedHistoryDateFlow = MutableStateFlow(LocalDate.now())
    val historyFlow = selectedHistoryDateFlow.flatMapLatest { date ->
        val (startAt, endAt) = UsageGuardHistoryPolicy.dayRange(date)
        DbSet.usageGuardRecordDao.queryByRequestedAtRange(startAt, endAt)
    }.stateInit(emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            if (DbSet.usageGuardTagDao.count() > 0) return@launch
            presetTags.forEach { name ->
                DbSet.usageGuardTagDao.insert(
                    UsageGuardTag(name = name, isPreset = true),
                )
            }
        }
    }

    private val profiles get() = DbSet.usageGuardAppProfileDao

    private fun blocked() = toast(pagesText(R.string.i18n_pages_usage_config_locked))

    private fun mutate(
        allowGlobalLock: Boolean = false,
        block: suspend (Long) -> Unit,
    ) = viewModelScope.launch(Dispatchers.IO) {
        DbSet.withTransaction {
            val now = System.currentTimeMillis()
            val end = DbSet.usageGuardLockDao.getLockNow()?.takeIf { it.isLocked }?.lockEndTime ?: 0L
            if (!allowGlobalLock && UsageGuardLockPolicy.canModifyGlobalConfig(end, now) != LockCheckResult.Allowed) {
                blocked()
                return@withTransaction
            }
            block(now)
        }
    }

    fun updateEnabled(enabled: Boolean) = mutate(allowGlobalLock = enabled) { now ->
        if (!enabled && profiles.getAllNow().any { it.isCurrentlyLocked(now) }) return@mutate blocked()
        val previous = storeFlow.value.usageGuardEnabled
        storeFlow.update { it.copy(usageGuardEnabled = enabled) }
        if (previous != enabled) {
            RuleLifecycleRepository.record(
                ruleKey = RuleLifecycleEvent.usageGuardGlobalKey(),
                ruleKind = RuleLifecycleEvent.KIND_USAGE_GUARD_GLOBAL,
                ruleLabel = pagesText(R.string.i18n_pages_usage_requests),
                targetId = "global",
                action = if (enabled) RuleLifecycleEvent.ACTION_ENABLED else RuleLifecycleEvent.ACTION_DISABLED,
                occurredAt = now,
            )
        }
    }

    fun updateScopeMode(scopeMode: Int) = mutate { now ->
        if (profiles.getAllNow().any { it.isCurrentlyLocked(now) }) return@mutate blocked()
        storeFlow.update { it.copy(usageGuardScopeMode = scopeMode) }
    }

    fun updateDefaultGrantMode(grantMode: Int) = mutate { now ->
        if (storeFlow.value.usageGuardDefaultGrantMode == UsageGuardPolicy.GRANT_MODE_STRICT &&
            grantMode != UsageGuardPolicy.GRANT_MODE_STRICT
        ) {
            val constraints = DbSet.constraintConfigDao.getAllNow()
            val followsLockedRule = DbSet.ruleUsageRequestConfigDao.followingDefaultNow().any {
                FocusLockUtils.ruleLockEndTime(it.subsId, it.appId, it.groupKey, constraints) > now
            }
            if (followsLockedRule) return@mutate blocked()
        }
        storeFlow.update { it.copy(usageGuardDefaultGrantMode = grantMode) }
        profiles.deleteUnusedProfiles(grantMode)
    }

    fun updateIntentReminderConfig(next: ReminderConfig) = mutate(allowGlobalLock = true) { now ->
        val end = DbSet.usageGuardLockDao.getLockNow()?.takeIf { it.isLocked }?.lockEndTime ?: 0L
        val locked = UsageGuardLockPolicy.canModifyGlobalConfig(end, now) != LockCheckResult.Allowed
        val config = next.normalized()
        if (!canSaveReminder(storeFlow.value.intentReminder, config, locked)) return@mutate blocked()
        storeFlow.update {
            it.copy(
                usageGuardIntentReminderMode = config.mode,
                usageGuardIntentReminderIntervalMinutes = config.intervalMinutes,
                usageGuardIntentReminderStyle = config.style,
                usageGuardIntentReminderOnReturn = config.remindOnReturn,
                usageGuardIntentReminderAutoDismissSeconds = config.autoDismissSeconds,
            )
        }
        toast(pagesText(R.string.intent_reminder_saved))
    }

    fun updateMinReasonLength(minLength: Int) = mutate {
        storeFlow.update { it.copy(usageGuardMinReasonLength = minLength.coerceAtLeast(1)) }
        toast(pagesText(R.string.i18n_pages_minimum_reason_length_saved))
    }

    fun updateDurationOptions(raw: List<Int>) = mutate {
        val normalized = UsageGuardUiStatePolicy.normalizeDurationOptions(raw)
        storeFlow.update { it.copy(usageGuardDurationOptionsMinutes = normalized) }
        toast(pagesText(R.string.i18n_pages_duration_options_saved))
    }

    fun updateDefaultDailyLimits(maxRequests: Int?, maxMinutes: Int?) = mutate { now ->
        val next = storeFlow.value.copy(
            usageGuardDefaultDailyMaxRequests = normalizePositiveOrNull(maxRequests),
            usageGuardDefaultDailyMaxMinutes = normalizePositiveOrNull(maxMinutes),
        )
        if (profiles.getAllNow().any {
                it.isCurrentlyLocked(now) && relaxes(effective(it), effective(it, next))
            }) return@mutate blocked()
        storeFlow.update { it.copy(
            usageGuardDefaultDailyMaxRequests = next.usageGuardDefaultDailyMaxRequests,
            usageGuardDefaultDailyMaxMinutes = next.usageGuardDefaultDailyMaxMinutes,
        ) }
        toast(pagesText(R.string.i18n_pages_usage_quota_saved))
    }

    private fun effective(profile: UsageGuardAppProfile, settings: SettingsStore = storeFlow.value) =
        UsageGuardQuotaPolicy.effectiveLimit(
            profile.dailyMaxRequests, profile.dailyMaxMinutes,
            settings.usageGuardDefaultDailyMaxRequests, settings.usageGuardDefaultDailyMaxMinutes,
        )

    private fun relaxes(old: UsageGuardQuotaPolicy.QuotaLimit, next: UsageGuardQuotaPolicy.QuotaLimit) =
        UsageGuardLockPolicy.isLimitRelaxation(old.maxRequests, next.maxRequests) ||
            UsageGuardLockPolicy.isLimitRelaxation(old.maxMinutes, next.maxMinutes)

    fun saveSelectedTargets(appIds: List<String>) = mutate { now ->
        val existing = profiles.getAllNow()
        if (existing.any { it.isCurrentlyLocked(now) && it.selectedTarget && it.appId !in appIds }) {
            return@mutate blocked()
        }
        val beforeSelected = existing.filter { it.selectedTarget }.map { it.appId }.toSet()
        val afterSelected = appIds.toSet()
        saveProfileFlags(appIds, { p, selected -> p.copy(selectedTarget = selected, updatedAt = now) }) {
            newProfile(it).copy(selectedTarget = true)
        }
        val added = afterSelected - beforeSelected
        val removed = beforeSelected - afterSelected
        val events = buildList {
            added.forEach { appId ->
                add(
                    RuleLifecycleEvent(
                        ruleKey = RuleLifecycleEvent.usageGuardAppKey(appId),
                        ruleKind = RuleLifecycleEvent.KIND_USAGE_GUARD_APP,
                        ruleLabel = appInfoMapFlow.value[appId]?.name ?: appId,
                        targetId = appId,
                        action = RuleLifecycleEvent.ACTION_ENABLED,
                        occurredAt = now,
                    ),
                )
            }
            removed.forEach { appId ->
                add(
                    RuleLifecycleEvent(
                        ruleKey = RuleLifecycleEvent.usageGuardAppKey(appId),
                        ruleKind = RuleLifecycleEvent.KIND_USAGE_GUARD_APP,
                        ruleLabel = appInfoMapFlow.value[appId]?.name ?: appId,
                        targetId = appId,
                        action = RuleLifecycleEvent.ACTION_DISABLED,
                        occurredAt = now,
                    ),
                )
            }
        }
        RuleLifecycleRepository.recordBatch(events, now)
        toast(pagesText(R.string.i18n_pages_controlled_apps_saved))
    }

    fun saveWhitelist(appIds: List<String>) = mutate { now ->
        if (profiles.getAllNow().any { it.isCurrentlyLocked(now) && it.appId in appIds }) return@mutate blocked()
        saveProfileFlags(appIds, { p, selected -> p.copy(globalWhitelist = selected, updatedAt = now) }) {
            newProfile(it).copy(globalWhitelist = true)
        }
        toast(pagesText(R.string.i18n_pages_allowlist_saved))
    }

    private fun newProfile(appId: String) =
        UsageGuardAppProfile(appId = appId, grantMode = storeFlow.value.usageGuardDefaultGrantMode)

    fun saveAppGrantMode(appId: String, grantMode: Int) = saveModes(listOf(appId)) { grantMode }

    fun moveSelectedAppToGrantMode(appId: String, grantMode: Int) {
        saveAppGrantMode(appId, grantMode)
    }

    fun saveGrantModeOverrideApps(original: List<String>, selected: List<String>) = mutate { now ->
        val defaultMode = storeFlow.value.usageGuardDefaultGrantMode
        val changes = modeOverrideChanges(original, selected, defaultMode).mapNotNull { (id, mode) ->
            val profile = profiles.getByAppId(id) ?: newProfile(id)
            if (profile.globalWhitelist || profile.grantMode == mode) null else profile to mode
        }
        if (changes.any { (profile, _) -> profile.isCurrentlyLocked(now) }) return@mutate blocked()
        changes.forEach { (profile, mode) -> profiles.insert(profile.copy(grantMode = mode, updatedAt = now)) }
        profiles.deleteUnusedProfiles(defaultMode)
        toast(pagesText(R.string.i18n_pages_app_mode_saved))
    }

    fun clearAppGrantModeOverride(appId: String) = saveModes(listOf(appId)) { it }

    private fun saveModes(appIds: List<String>, mode: (Int) -> Int) = mutate { now ->
        val targets = appIds.distinct().map { profiles.getByAppId(it) ?: newProfile(it) }
        if (targets.any { UsageGuardLockPolicy.canModifyAppConfig(0L, it.lockEndTime, now) != LockCheckResult.Allowed }) {
            return@mutate blocked()
        }
        val default = storeFlow.value.usageGuardDefaultGrantMode
        targets.forEach { profiles.insert(it.copy(grantMode = mode(default), updatedAt = now)) }
        profiles.deleteUnusedProfiles(default)
        toast(pagesText(R.string.i18n_pages_app_mode_saved))
    }

    fun updateDefaultAllowedRequestWindows(windows: List<AllowedRequestWindow>) = mutate { now ->
        val normalized = UsageGuardRequestWindowPolicy.normalizeWindows(windows)
        val old = storeFlow.value.usageGuardDefaultAllowedRequestWindows
        if (profiles.getAllNow().any { it.isCurrentlyLocked(now) && it.followsWindowDefault() } &&
            UsageGuardRequestWindowPolicy.isWindowRelaxation(
                resolveEffectiveConfig(WINDOW_MODE_FOLLOW_DEFAULT, emptyList(), old),
                resolveEffectiveConfig(WINDOW_MODE_FOLLOW_DEFAULT, emptyList(), normalized),
            )
        ) return@mutate blocked()
        storeFlow.update { it.copy(usageGuardDefaultAllowedRequestWindows = normalized) }
        toast(pagesText(R.string.i18n_pages_usage_window_saved))
    }

    fun saveAppRequestWindows(appId: String, mode: Int, windows: List<AllowedRequestWindow>) = mutate { now ->
        val current = profiles.getByAppId(appId) ?: newProfile(appId)
        val next = current.copy(
            requestWindowMode = mode.takeIf { it in WINDOW_MODE_CUSTOM..WINDOW_MODE_ALWAYS_BLOCK }
                ?: WINDOW_MODE_FOLLOW_DEFAULT,
            allowedRequestWindowsJson = if (mode == WINDOW_MODE_CUSTOM) {
                UsageGuardRequestWindowPolicy.encodeWindows(windows)
            } else "",
            updatedAt = now,
        )
        val defaults = storeFlow.value.usageGuardDefaultAllowedRequestWindows
        if (current.isCurrentlyLocked(now) && UsageGuardRequestWindowPolicy.isWindowRelaxation(
                resolveEffectiveConfig(current.requestWindowMode, current.allowedRequestWindows, defaults),
                resolveEffectiveConfig(next.requestWindowMode, next.allowedRequestWindows, defaults),
            )
        ) return@mutate blocked()
        profiles.insert(next)
        profiles.deleteUnusedProfiles(storeFlow.value.usageGuardDefaultGrantMode)
        toast(pagesText(R.string.i18n_pages_usage_window_saved))
    }

    fun saveAppQuota(appId: String, dailyMaxRequests: Int?, dailyMaxMinutes: Int?) = mutate { now ->
        val current = profiles.getByAppId(appId) ?: newProfile(appId)
        val next = current.copy(
            dailyMaxRequests = normalizePositiveOrNull(dailyMaxRequests),
            dailyMaxMinutes = normalizePositiveOrNull(dailyMaxMinutes),
            updatedAt = now,
        )
        if (current.isCurrentlyLocked(now) && (relaxes(effective(current), effective(next)) ||
                relaxes(UsageGuardQuotaPolicy.QuotaLimit(current.dailyMaxRequests, current.dailyMaxMinutes),
                    UsageGuardQuotaPolicy.QuotaLimit(next.dailyMaxRequests, next.dailyMaxMinutes)))) {
            return@mutate blocked()
        }
        profiles.insert(next)
        profiles.deleteUnusedProfiles(storeFlow.value.usageGuardDefaultGrantMode)
        toast(pagesText(R.string.i18n_pages_usage_quota_saved))
    }

    fun lockGlobal(
        preset: UsageGuardLockPolicy.LockPreset, customDays: Int = 0, customHours: Int = 0,
    ) = mutate(allowGlobalLock = true) { now ->
        val current = DbSet.usageGuardLockDao.getLockNow()?.takeIf { it.isLocked }?.lockEndTime ?: 0L
        val end = UsageGuardLockPolicy.computeLockEndTime(preset, current, now, customDays, customHours)
            ?: return@mutate
        storeFlow.update { it.copy(usageGuardEnabled = true) }
        DbSet.usageGuardLockDao.insert(UsageGuardLock(isLocked = true, lockEndTime = end))
        toast(pagesText(R.string.i18n_pages_usage_lock_saved))
    }

    fun lockApp(
        appId: String, preset: UsageGuardLockPolicy.LockPreset, customDays: Int = 0, customHours: Int = 0,
    ) = mutate { now ->
        val current = profiles.getByAppId(appId) ?: newProfile(appId)
        val end = UsageGuardLockPolicy.computeLockEndTime(preset, current.lockEndTime, now, customDays, customHours)
            ?: return@mutate
        storeFlow.update { it.copy(usageGuardEnabled = true) }
        profiles.insert(current.copy(
            selectedTarget = current.selectedTarget || storeFlow.value.usageGuardScopeMode == UsageGuardPolicy.SCOPE_SELECTED_ONLY,
            globalWhitelist = false,
            lockEndTime = end,
            updatedAt = now,
        ))
        toast(pagesText(R.string.i18n_pages_usage_lock_saved))
    }

    fun addCustomTag(name: String) = mutate {
        val normalized = name.trim()
        if (normalized.isBlank()) return@mutate
        val duplicated = tagsFlow.value.any { it.name.equals(normalized, ignoreCase = true) }
        if (duplicated) return@mutate
        DbSet.usageGuardTagDao.insert(
            UsageGuardTag(name = normalized, isPreset = false),
        )
    }

    fun deleteCustomTag(tag: UsageGuardTag) = mutate {
        if (tag.isPreset) return@mutate
        DbSet.usageGuardTagDao.deleteCustomTag(tag.id)
    }

    fun updateSelectedHistoryDate(date: LocalDate) {
        selectedHistoryDateFlow.value = date
    }

    private suspend fun saveProfileFlags(
        appIds: List<String>,
        updateProfile: (UsageGuardAppProfile, Boolean) -> UsageGuardAppProfile,
        createProfile: (String) -> UsageGuardAppProfile,
    ) {
        val targetSet = appIds.toSet()
        val profilesByAppId = profiles.getAllNow().associateBy { it.appId }

        profilesByAppId.values.forEach { profile ->
            DbSet.usageGuardAppProfileDao.insert(
                updateProfile(profile, targetSet.contains(profile.appId))
            )
        }
        targetSet.filterNot(profilesByAppId::containsKey).forEach { appId ->
            DbSet.usageGuardAppProfileDao.insert(createProfile(appId))
        }
        DbSet.usageGuardAppProfileDao.deleteUnusedProfiles(storeFlow.value.usageGuardDefaultGrantMode)
    }

    companion object {
        internal fun canSaveReminder(old: ReminderConfig, next: ReminderConfig, locked: Boolean) =
            !locked || !UsageGuardIntentReminderPolicy.isConfigRelaxation(old, next.normalized())

        val presetTags = listOf("联系工作", "回复消息", "查资料", "支付", "其他")

        // Unknown persisted modes inherit defaults just like FOLLOW_DEFAULT.
        internal fun UsageGuardAppProfile.followsWindowDefault() =
            requestWindowMode !in WINDOW_MODE_CUSTOM..WINDOW_MODE_ALWAYS_BLOCK

        fun shouldRetainProfile(profile: UsageGuardAppProfile, defaultGrantMode: Int): Boolean {
            return profile.selectedTarget ||
                profile.globalWhitelist ||
                profile.requestWindowMode != WINDOW_MODE_FOLLOW_DEFAULT ||
                profile.allowedRequestWindowsJson.isNotBlank() ||
                profile.grantMode != defaultGrantMode ||
                profile.dailyMaxRequests != null || profile.dailyMaxMinutes != null || profile.lockEndTime > 0L
        }

        internal fun modeOverrideChanges(
            original: List<String>, selected: List<String>, defaultMode: Int,
        ): Map<String, Int> {
            val before = original.toSet()
            val after = selected.toSet()
            return buildMap {
                (after - before).forEach { put(it, oppositeGrantMode(defaultMode)) }
                (before - after).forEach { put(it, defaultMode) }
            }
        }

        fun oppositeGrantMode(defaultGrantMode: Int): Int {
            return if (defaultGrantMode == UsageGuardPolicy.GRANT_MODE_STRICT) {
                UsageGuardPolicy.GRANT_MODE_RESUMABLE
            } else {
                UsageGuardPolicy.GRANT_MODE_STRICT
            }
        }
    }
}
