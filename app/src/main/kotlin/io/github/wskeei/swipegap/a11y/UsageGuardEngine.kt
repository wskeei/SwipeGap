package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.widget.WidgetRefreshCoordinator
import io.github.wskeei.swipegap.widget.RefreshScope
import io.github.wskeei.swipegap.util.UsageGuardIntentReminderPolicy as Reminders
import io.github.wskeei.swipegap.store.intentReminder
import java.util.concurrent.ConcurrentHashMap
import io.github.wskeei.swipegap.policy.DecisionSource
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.policy.RuntimeSnapshot
import android.content.Intent
import android.os.SystemClock
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageGuardRecordRepository
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.service.UsageGuardCountdownOverlayService
import io.github.wskeei.swipegap.service.UsageGuardRequestOverlayService
import io.github.wskeei.swipegap.service.UsageGuardTimeoutOverlayService
import io.github.wskeei.swipegap.util.UsageGuardCountdownOverlayCapturePolicy
import io.github.wskeei.swipegap.util.UsageGuardCountdownOverlayLease
import io.github.wskeei.swipegap.util.UsageGuardCountdownOverlayPolicy
import io.github.wskeei.swipegap.util.UsageGuardCountdownOverlaySession
import io.github.wskeei.swipegap.util.UsageGuardUsageEndPolicy
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy
import io.github.wskeei.swipegap.util.systemUiAppId
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

object UsageGuardEngine {
    // IO reconciliation and main-thread window callbacks share immutable acknowledgements.
    private data class ReminderAck(val key: String, val at: Long, val expiresAt: Long)
    private val reminders = ConcurrentHashMap<Long, ReminderAck>()

    internal fun nextIntentReminder(
        session: UsageGuardCountdownOverlaySession,
        grantedAt: Long,
        returning: Boolean,
        now: Long,
    ): Reminders.Milestone? {
        if (!canRestoreCountdownOverlay(session) || now < grantedAt || now >= session.expiresAt - 45_000) return null
        val config = storeFlow.value.intentReminder
        if (config.mode == Reminders.MODE_OFF) return null
        val last = reminders[session.recordId]
        if (returning && config.remindOnReturn && (last == null || now - last.at >= 60_000)) {
            return Reminders.Milestone("return:${session.leaseId}", now, Reminders.TriggerKind.RETURN_TO_APP)
                .takeUnless { it.key == last?.key }
        }
        // The timestamp also covers earlier missed nodes, even after a clock rollback.
        return Reminders.nextDueMilestone(
            Reminders.computeMilestones(grantedAt, session.expiresAt, config),
            last?.let { setOf(it.key) }.orEmpty(), now, session.expiresAt,
        )?.takeIf { last == null || it.triggerAtMs > last.at }
    }

    internal fun onIntentReminderFired(session: UsageGuardCountdownOverlaySession, key: String, firedAt: Long) {
        if (canRestoreCountdownOverlay(session)) {
            reminders[session.recordId] = ReminderAck(key, firedAt, session.expiresAt)
        }
    }

    private val stateMutex = Mutex()

    private var lastProtectedAppId: String? = null
    private val blockingOverlayState = UsageGuardBlockingOverlayState()
    private var countdownOverlayAppId: String? = null
    private var countdownOverlayRecordId: Long? = null
    private var countdownOverlayExpiresAt: Long = 0L
    private val countdownOverlayLeaseSequence = AtomicLong()
    private val countdownOverlayLease = AtomicReference<UsageGuardCountdownOverlayLease?>(null)

    private var expiryWatchAppId: String? = null
    private var expiryWatchRecordId: Long? = null
    private var expiryWatchExpiresAt: Long = 0L
    private var expiryWatchToken: Long = -1L
    private var expiryWatchJob: Job? = null
    private val appChangeToken = AtomicLong()

    private val configurationReconciler = UsageGuardConfigurationReconciler { reason ->
        sdpRuntimeFeatureCoordinator.reconcileCurrentApp(reason)
    }

    val appProfilesFlow = DbSet.usageGuardAppProfileDao.queryAll()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    val ruleUsageConfigsFlow = DbSet.ruleUsageRequestConfigDao.queryAll()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())
    val globalLockFlow = DbSet.usageGuardLockDao.getLock()
        .stateIn(appScope, SharingStarted.Eagerly, null)

    val tagsFlow = DbSet.usageGuardTagDao.queryAll()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    init {
        appScope.launch(Dispatchers.IO) {
            combine(
                storeFlow,
                DbSet.usageGuardAppProfileDao.queryAll(),
            ) { settings, profiles ->
                UsageGuardRuntimeConfiguration.from(settings, profiles)
            }.collect(configurationReconciler::accept)
        }
    }

    internal fun onAppChanged(
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner,
        priority: InterventionVerdict,
    ) {
        val token = appChangeToken.incrementAndGet()
        appScope.launch(Dispatchers.IO) {
            stateMutex.withLock {
                if (!isCurrentRequest(packageName, owner, token)) return@withLock
                try {
                    handleAppChanged(packageName, owner, token, priority)
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Throwable) {
                    LogUtils.d("usage guard app reconciliation failed", error::class.java.simpleName)
                }
            }
        }
    }

    fun canRestoreCountdownOverlay(
        session: UsageGuardCountdownOverlaySession,
    ): Boolean {
        return UsageGuardCountdownOverlayCapturePolicy.isLeaseActive(
            lease = countdownOverlayLease.get(),
            session = session,
            foregroundAppId = topActivityFlow.value.appId,
            currentRuntimeGeneration = sdpRuntimeFeatureCoordinator.currentOwner()?.generation,
        )
    }

    fun onRequestOverlayStopped(targetKey: String?, appId: String? = targetKey) {
        appScope.launch(Dispatchers.IO) {
            stateMutex.withLock {
                val cleared = blockingOverlayState.clearRequest(targetKey)
                if (targetKey == null || appId == null) return@withLock
                val granted = DbSet.usageGuardRecordDao.getActiveRecord(targetKey) != null
                if (!granted && cleared && UsageGuardPolicy.isRuleTargetKey(targetKey)) {
                    blockingOverlayState.markRuleCancelled(targetKey, SystemClock.elapsedRealtime())
                }
                if (topActivityFlow.value.appId != appId && cleared) {
                    syncAfterRequest(topActivityFlow.value.appId)
                } else if (granted || UsageGuardPolicy.isRuleTargetKey(targetKey)) {
                    syncAfterRequest(appId)
                }
            }
        }
    }

    private suspend fun syncAfterRequest(appId: String) {
        val owner = sdpRuntimeFeatureCoordinator.currentOwner() ?: return
        val token = appChangeToken.get()
        if (isCurrentRequest(appId, owner, token)) handleAppChanged(appId, owner, token)
    }

    fun onTimeoutOverlayStopped(appId: String?) {
        appScope.launch {
            stateMutex.withLock {
                val cleared = blockingOverlayState.clearTimeout(appId)
                val foreground = topActivityFlow.value.appId
                if (cleared && foreground != appId) syncAfterRequest(foreground)
            }
        }
    }

    fun onCountdownOverlayStopped(appId: String?, leaseId: Long?) {
        appScope.launch {
            stateMutex.withLock {
                val activeLease = countdownOverlayLease.get() ?: return@withLock
                if (
                    appId != null &&
                    leaseId != null &&
                    activeLease.appId == appId &&
                    activeLease.leaseId == leaseId
                ) {
                    clearCountdownOverlayState()
                }
            }
        }
    }

    fun onRuntimeDisconnected() {
        appChangeToken.incrementAndGet()
        appScope.launch {
            stateMutex.withLock {
                // A detached handler can finish asynchronously after a new
                // runtime has already attached. Never tear down state owned by
                // that new runtime.
                if (sdpRuntimeFeatureCoordinator.currentOwner() != null) return@withLock
                reminders.clear()
                val disconnectedAppId = lastProtectedAppId
                // A runtime handoff is not evidence of a real departure.
                if (disconnectedAppId != null) {
                    DbSet.usageGuardRecordDao.getActiveRecordsForApp(disconnectedAppId).forEach {
                        DbSet.usageGuardRecordDao.markUsageStarted(it.id)
                    }
                }
                lastProtectedAppId = null
                cancelExpiryWatch()
                blockingOverlayState.clearAll()
                stopCountdownOverlay()
                // The service may still be alive even if its bookkeeping was
                // lost during a previous teardown, so stop it unconditionally
                // as part of the runtime-disconnect boundary.
                selfControlOverlayLauncher.stop(
                    Intent(app, UsageGuardCountdownOverlayService::class.java),
                )
                selfControlOverlayLauncher.stop(
                    Intent(app, UsageGuardRequestOverlayService::class.java),
                )
                selfControlOverlayLauncher.stop(
                    Intent(app, UsageGuardTimeoutOverlayService::class.java),
                )
                InterventionExecutor.release(InterventionVerdict.Request)
            }
        }
    }

    fun onOverlayMountFailed(
        kind: String,
        appId: String?,
        countdownLeaseId: Long? = null,
    ) {
        appScope.launch {
            stateMutex.withLock {
                when (kind) {
                    "request" -> blockingOverlayState.requestMountFailed(appId)
                    "timeout" -> blockingOverlayState.clearTimeout(appId)
                    "countdown" -> {
                        val activeLease = countdownOverlayLease.get()
                        if (
                            countdownLeaseId != null &&
                            activeLease != null &&
                            activeLease.appId == appId &&
                            activeLease.leaseId == countdownLeaseId
                        ) {
                            clearCountdownOverlayState()
                        }
                    }
                }
            }
            sdpRuntimeFeatureCoordinator.invalidateCurrentApp("usage-guard-overlay-mount-failed")
        }
        LogUtils.d("usage guard overlay mount failed", "kind=$kind")
    }

    fun onRequestGranted(targetKey: String, appId: String = targetKey) {
        appScope.launch(Dispatchers.IO) {
            stateMutex.withLock {
                blockingOverlayState.clearRequest(targetKey)
                val foreground = topActivityFlow.value.appId
                if (foreground != appId && lastProtectedAppId != appId) {
                    // The persistence callback can arrive after the foreground changed.
                    val record = DbSet.usageGuardRecordDao.getActiveRecord(targetKey)
                    if (record != null && record.appId == appId && record.lastUsageEndedAt == null) {
                        leaveRecord(record, System.currentTimeMillis())
                        WidgetRefreshCoordinator.requestRefresh(RefreshScope.DAILY_RHYTHM, RefreshScope.PAUSE_ANCHOR)
                    }
                }
                syncAfterRequest(foreground)
            }
        }
    }

    fun markRecordHomeButton(recordId: Long) {
        if (recordId <= 0L) return
        appScope.launch(Dispatchers.IO) {
            DbSet.usageGuardRecordDao.updateEndReason(
                id = recordId,
                endReason = UsageGuardRecord.END_REASON_HOME_BUTTON,
            )
            WidgetRefreshCoordinator.requestRefresh(RefreshScope.DAILY_RHYTHM, RefreshScope.PAUSE_ANCHOR)
        }
    }

    fun terminateActiveUsage(targetKey: String, recordId: Long) {
        if (targetKey.isBlank() || recordId <= 0L) return
        appScope.launch(Dispatchers.IO) {
            stateMutex.withLock {
                val activeRecord = DbSet.usageGuardRecordDao.getActiveRecord(targetKey) ?: return@withLock
                val appId = activeRecord.appId
                if (activeRecord.id != recordId) return@withLock

                val now = System.currentTimeMillis()
                val changed = UsageGuardRecordRepository.closeRecordFromActiveUse(
                    id = activeRecord.id,
                    endedAt = now,
                    endReason = UsageGuardRecord.END_REASON_USER_TERMINATED,
                )
                reminders.remove(recordId)
                WidgetRefreshCoordinator.requestRefresh(RefreshScope.DAILY_RHYTHM, RefreshScope.PAUSE_ANCHOR)
                cancelExpiryWatch(appId)
                stopCountdownOverlay(appId = appId)
                val homeSucceeded = A11yRuleEngine.performActionHome()
                if (changed <= 0) return@withLock
                val durations = PositiveReinforcementPolicy.computeUsageGuardEarlyExitDurations(
                    activeRecord.grantedAt, activeRecord.expiresAt, activeRecord.requestedDurationMinutes, now,
                )
                if (durations.savedDurationMs <= 0L) return@withLock
                PositiveReinforcementDispatcher.dispatch(
                    eventType = if (activeRecord.isRuleTarget) {
                        PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT
                    } else {
                        PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT
                    },
                    targetKey = activeRecord.effectiveTargetKey,
                    targetLabel = activeRecord.appName.ifBlank { targetKey },
                    usedDurationMs = durations.usedDurationMs,
                    savedDurationMs = durations.savedDurationMs,
                    plannedDurationMs = durations.plannedDurationMs,
                    occurredAt = now,
                    allowOverlay = homeSucceeded,
                )
            }
        }
    }

    fun recordRequestResisted(
        targetKey: String,
        displayLabel: String,
        isRuleTarget: Boolean,
        occurredAt: Long = System.currentTimeMillis(),
        allowOverlay: Boolean = true,
    ) {
        PositiveReinforcementDispatcher.dispatch(
            eventType = if (isRuleTarget) {
                PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED
            } else {
                PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED
            },
            targetKey = targetKey,
            targetLabel = displayLabel,
            occurredAt = occurredAt,
            allowOverlay = allowOverlay,
        )
    }

    private suspend fun handleAppChanged(
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        token: Long,
        priority: InterventionVerdict = ForegroundFrame(packageName).verdict,
        resumedRule: UsageGuardRecord? = null,
    ) {
        if (!isCurrentRequest(packageName, owner, token)) return
        closePreviousSessionIfNeeded(packageName, owner, token)
        if (!isCurrentRequest(packageName, owner, token)) return

        if (shouldSkipApp(packageName)) {
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "usage-guard", packageName, "ignored_system_app")
            stopCountdownOverlay(owner = owner, token = token)
            lastProtectedAppId = null
            return
        }

        val settings = storeFlow.value
        if (priority != InterventionVerdict.Allow) {
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "usage-guard", packageName, "priority_$priority")
            stopCountdownOverlay(owner = owner, token = token)
            return
        }
        val profile = DbSet.usageGuardAppProfileDao.getByAppId(packageName)
        if (!isCurrentRequest(packageName, owner, token)) return
        val shouldProtect = UsageGuardPolicy.shouldProtectApp(
            enabled = settings.usageGuardEnabled,
            scopeMode = settings.usageGuardScopeMode,
            appProfile = profile?.toSnapshot(),
        )
        val allRecords = DbSet.usageGuardRecordDao.getActiveRecordsForApp(packageName)
        val records = allRecords.filter { it.isRuleTarget || shouldProtect }
        if (!isCurrentRequest(packageName, owner, token)) return
        lastProtectedAppId = packageName.takeIf { shouldProtect || allRecords.isNotEmpty() }
        if (blockingOverlayState.hasBlockingOverlay) {
            stopCountdownOverlay(owner = owner, token = token)
            return
        }
        val refreshed = ForegroundFrame(packageName, DecisionSource.UsageGrant)
        val now = refreshed.snapshot.nowMs
        if (refreshed.verdict != InterventionVerdict.Allow) {
            stopCountdownOverlay(owner = owner, token = token)
            return
        }
        val valid = records.filter { record ->
            if (!isCurrentRequest(packageName, owner, token)) return
            if (record.expiresAt > now) true else {
                expire(record, now, owner, token)
                false
            }
        }
        if (!isCurrentRequest(packageName, owner, token) || blockingOverlayState.hasBlockingOverlay) return
        val first = UsageGuardUsageEndPolicy.countdownRecord(valid, packageName, shouldProtect, now)
        val snapshot = refreshed.snapshot.copy(
            protected = shouldProtect, grantUntilMs = first?.expiresAt ?: 0L,
        )
        val verdict = InterventionExecutor.evaluate(snapshot, DecisionSource.UsageGrant)
        if (verdict == InterventionVerdict.Request && first == null) {
            cancelExpiryWatch(packageName)
            val result = showRequestOverlay(
                verdict = verdict,
                appId = packageName,
                profile = profile,
                minReasonLength = settings.usageGuardMinReasonLength,
                owner = owner,
                token = token,
                snapshot = snapshot,
            )
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "usage-guard", packageName, "request_${result::class.simpleName}")
            if (result == OverlayLaunchResult.Accepted) blockingOverlayState.markRequestStarted(packageName)
            return
        }
        if (first == null) {
            cancelExpiryWatch(packageName)
            stopCountdownOverlay(owner = owner, token = token)
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "usage-guard", packageName, "outside_scope")
            return
        }
        reminders.entries.removeIf { it.value.expiresAt <= now }
        val returning = Reminders.shouldTriggerOnReturn(
            first.grantMode, first.lastUsageEndedAt ?: resumedRule?.takeIf { it.id == first.id }?.lastUsageEndedAt,
            now, reminders[first.id]?.at, first.expiresAt, settings.intentReminder,
        )
        for (record in valid) {
            if (!isCurrentRequest(packageName, owner, token)) return
            if (record.lastUsageEndedAt != null && UsageGuardUsageEndPolicy.shouldClearCandidateOnReturn(record.grantMode)) {
                DbSet.usageGuardRecordDao.markUsageStarted(record.id)
            }
        }
        scheduleExpiryWatch(first, owner, token)
        syncCountdownOverlay(first, packageName, now, owner, token, returning)
        sdpRuntimeFeatureCoordinator.recordDecision(owner, "usage-guard", packageName, "countdown")
    }

    private suspend fun expire(
        record: UsageGuardRecord, now: Long, owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?, token: Long,
    ) {
        reminders.remove(record.id)
        val away = UsageGuardUsageEndPolicy.expiredWhileAway(record, now)
        val changed = if (away) {
            DbSet.usageGuardRecordDao.closeRecord(record.id, record.expiresAt, UsageGuardRecord.END_REASON_EXPIRED)
        } else {
            UsageGuardRecordRepository.closeRecordFromActiveUse(record.id, now, UsageGuardRecord.END_REASON_EXPIRED)
        }
        if (changed == 0) return
        WidgetRefreshCoordinator.requestRefresh(RefreshScope.DAILY_RHYTHM, RefreshScope.PAUSE_ANCHOR)
        if (away || blockingOverlayState.hasBlockingOverlay || !isCurrentRequest(record.appId, owner, token)) return
        cancelExpiryWatch(record.appId)
        val result = showTimeoutOverlay(record, owner, token)
        if (result == OverlayLaunchResult.Accepted) blockingOverlayState.markTimeoutStarted(record.appId)
        sdpRuntimeFeatureCoordinator.recordDecision(owner, "usage-guard", record.appId, "timeout_${result::class.simpleName}")
    }

    suspend fun isRuleTemporarilyAllowed(
        subsId: Long, ruleAppId: String?, groupKey: Int, actualAppId: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
    ): Boolean = stateMutex.withLock {
        val token = appChangeToken.get()
        if (!isCurrentRequest(actualAppId, owner, token)) return@withLock false
        closePreviousSessionIfNeeded(actualAppId, owner, token)
        val key = UsageGuardPolicy.ruleTargetKey(subsId, ruleAppId, groupKey)
        val dao = DbSet.usageGuardRecordDao
        val record = dao.getActiveRecord(key) ?: return@withLock false
        val now = System.currentTimeMillis()
        if (!isCurrentRequest(actualAppId, owner, token)) return@withLock false
        if (record.expiresAt <= now) {
            expire(record, now, owner, token)
            return@withLock false
        }
        if (DbSet.ruleUsageRequestConfigDao.get(subsId, ruleAppId.orEmpty(), groupKey)?.enabled != true) {
            return@withLock false
        }
        if (!isCurrentRequest(actualAppId, owner, token)) return@withLock false
        if (record.appId != actualAppId) {
            if (!ruleAppId.isNullOrEmpty() || dao.resumeGlobalRule(record.id, actualAppId) == 0) return@withLock false
        } else if (record.lastUsageEndedAt != null && UsageGuardUsageEndPolicy.shouldClearCandidateOnReturn(record.grantMode)) {
            dao.markUsageStarted(record.id)
        }
        lastProtectedAppId = actualAppId
        handleAppChanged(actualAppId, owner, token, resumedRule = record)
        isCurrentRequest(actualAppId, owner, token) && record.expiresAt > System.currentTimeMillis()
    }

    /** Rule quotas are explicit. The application defaults never restrict a subscription group. */
    fun onRuleTriggeredForUsageRequest(
        subsId: Long, ruleAppId: String?, groupKey: Int, actualAppId: String, groupName: String,
        config: RuleUsageRequestConfig, owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
    ) {
        appScope.launch(Dispatchers.IO) {
            stateMutex.withLock {
                val token = appChangeToken.get()
                val key = UsageGuardPolicy.ruleTargetKey(subsId, ruleAppId, groupKey)
                if (!config.enabled || blockingOverlayState.hasBlockingOverlay ||
                    !isCurrentRequest(actualAppId, owner, token) || shouldSkipApp(actualAppId)
                ) return@withLock
                if (!blockingOverlayState.canLaunchRule(key, SystemClock.elapsedRealtime())) return@withLock
                val active = DbSet.usageGuardRecordDao.getActiveRecord(key)
                if (active != null && active.expiresAt > System.currentTimeMillis()) return@withLock
                if (DbSet.ruleUsageRequestConfigDao.get(subsId, ruleAppId.orEmpty(), groupKey) != config ||
                    !isCurrentRequest(actualAppId, owner, token)
                ) return@withLock
                val settings = storeFlow.value
                val title = UsageGuardPolicy.formatRuleDisplayName(appInfoMapFlow.value[actualAppId]?.name, groupName)
                val limit = UsageGuardQuotaPolicy.effectiveLimit(config.dailyMaxRequests, config.dailyMaxMinutes, null, null)
                val intent = Intent(app, UsageGuardRequestOverlayService::class.java).apply {
                    putExtra("appId", actualAppId)
                    putExtra("appName", title)
                    putExtra("grantMode", UsageGuardPolicy.resolveGrantMode(config.grantMode, settings.usageGuardDefaultGrantMode))
                    putExtra("minReasonLength", settings.usageGuardMinReasonLength)
                    putExtra(UsageGuardRequestOverlayService.EXTRA_TARGET_KEY, key)
                    putExtra(UsageGuardRequestOverlayService.EXTRA_REQUEST_SOURCE, UsageGuardPolicy.REQUEST_SOURCE_RULE)
                    putExtra(UsageGuardRequestOverlayService.EXTRA_DAILY_MAX_REQUESTS, limit.maxRequests ?: 0)
                    putExtra(UsageGuardRequestOverlayService.EXTRA_DAILY_MAX_MINUTES, limit.maxMinutes ?: 0)
                    putExtra(UsageGuardRequestOverlayService.EXTRA_RULE_SUBS_ID, subsId)
                    putExtra(UsageGuardRequestOverlayService.EXTRA_RULE_APP_ID, ruleAppId.orEmpty())
                    putExtra(UsageGuardRequestOverlayService.EXTRA_RULE_GROUP_KEY, groupKey)
                    putExtra(UsageGuardRequestOverlayService.EXTRA_RULE_GROUP_NAME, groupName)
                }
                val ruleSnapshot = ForegroundFrame(actualAppId, DecisionSource.RuleRequest)
                    .snapshot.copy(protected = true)
                val verdict = InterventionExecutor.evaluate(ruleSnapshot, DecisionSource.RuleRequest)
                val result = InterventionExecutor.launch(
                    verdict = verdict,
                    expected = InterventionVerdict.Request,
                    owner = owner,
                    intent = intent,
                    expectedPackage = actualAppId,
                    visitToken = token,
                    isVisitValid = { appChangeToken.get() == it },
                    snapshot = ruleSnapshot,
                    source = DecisionSource.RuleRequest,
                )
                if (result == OverlayLaunchResult.Accepted) {
                    stopCountdownOverlay(owner = owner, token = token)
                    blockingOverlayState.markRuleRequestStarted(key, SystemClock.elapsedRealtime())
                }
                sdpRuntimeFeatureCoordinator.recordDecision(owner, "usage-guard", actualAppId, "rule_request_${result::class.simpleName}")
            }
        }
    }

    private suspend fun closePreviousSessionIfNeeded(
        nextAppId: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        token: Long,
    ) {
        val previousAppId = lastProtectedAppId ?: return
        if (previousAppId == nextAppId) return
        if (!isCurrentRequest(nextAppId, owner, token)) return

        stopCountdownOverlay(appId = previousAppId)
        cancelExpiryWatch(previousAppId)

        val records = DbSet.usageGuardRecordDao.getActiveRecordsForApp(previousAppId)
        if (!isCurrentRequest(nextAppId, owner, token)) return
        val endedAt = System.currentTimeMillis()
        lastProtectedAppId = null
        var changed = false
        for (active in records) {
            val rows = leaveRecord(active, endedAt)
            if (UsageGuardUsageEndPolicy.onLeave(active.grantMode) != UsageGuardUsageEndPolicy.LeaveDecision.MARK_ONLY) {
                reminders.remove(active.id)
            }
            if (rows > 0) changed = true
        }
        if (changed) WidgetRefreshCoordinator.requestRefresh(RefreshScope.DAILY_RHYTHM, RefreshScope.PAUSE_ANCHOR)
    }

    private suspend fun leaveRecord(active: UsageGuardRecord, endedAt: Long) =
        when (UsageGuardUsageEndPolicy.onLeave(active.grantMode)) {
            UsageGuardUsageEndPolicy.LeaveDecision.MARK_AND_CLOSE ->
                UsageGuardRecordRepository.closeRecordFromActiveUse(active.id, endedAt, UsageGuardRecord.END_REASON_LEFT_APP)
            UsageGuardUsageEndPolicy.LeaveDecision.MARK_ONLY ->
                DbSet.usageGuardRecordDao.markUsageEnded(active.id, endedAt)
            UsageGuardUsageEndPolicy.LeaveDecision.CLOSE_ONLY ->
                DbSet.usageGuardRecordDao.closeRecord(active.id, endedAt, UsageGuardRecord.END_REASON_LEFT_APP)
        }

    private fun shouldSkipApp(packageName: String): Boolean {
        if (packageName.isBlank()) return true
        return packageName == META.appId ||
            packageName == launcherAppId ||
            packageName == imeAppId ||
            packageName == systemUiAppId
    }

    private fun scheduleExpiryWatch(
        record: UsageGuardRecord,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
        token: Long = appChangeToken.get(),
    ) {
        if (!isCurrentRequest(record.appId, owner, token)) return
        if (topActivityFlow.value.appId != record.appId) {
            stopCountdownOverlay(appId = record.appId, owner = owner, token = token)
            cancelExpiryWatch(record.appId)
            return
        }
        if (
            expiryWatchAppId == record.appId &&
            expiryWatchRecordId == record.id &&
            expiryWatchExpiresAt == record.expiresAt &&
            expiryWatchToken == token && expiryWatchJob?.isActive == true
        ) {
            return
        }

        cancelExpiryWatch()
        expiryWatchAppId = record.appId
        expiryWatchRecordId = record.id
        expiryWatchExpiresAt = record.expiresAt
        expiryWatchToken = token
        expiryWatchJob = appScope.launch(Dispatchers.IO) {
            scheduleClock.awaitDeadline(record.expiresAt)
            stateMutex.withLock {
                if (!isCurrentRequest(record.appId, owner, token)) return@withLock
                if (topActivityFlow.value.appId != record.appId) return@withLock
                if (blockingOverlayState.timeoutAppId == record.appId) return@withLock

                expiryWatchJob = null
                handleAppChanged(record.appId, owner, token)
            }
        }
    }

    private fun cancelExpiryWatch(appId: String? = null) {
        if (appId != null && expiryWatchAppId != appId) return
        expiryWatchJob?.cancel()
        expiryWatchJob = null
        expiryWatchAppId = null
        expiryWatchRecordId = null
        expiryWatchExpiresAt = 0L
    }

    private fun isCurrentRequest(
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        token: Long,
    ): Boolean {
        if (appChangeToken.get() != token) return false
        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return false
        if (sdpRuntimeFeatureCoordinator.currentOwner() == null) return false
        return topActivityFlow.value.appId == packageName
    }

    private fun syncCountdownOverlay(
        activeRecord: UsageGuardRecord?,
        foregroundAppId: String,
        now: Long = System.currentTimeMillis(),
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
        token: Long = appChangeToken.get(),
        returning: Boolean = false,
    ) {
        if (!isCurrentRequest(foregroundAppId, owner, token)) return
        val record = activeRecord
        if (
            record == null ||
            !UsageGuardCountdownOverlayPolicy.shouldDisplay(
                record,
                foregroundAppId,
                blockingOverlayState.requestAppId,
                blockingOverlayState.timeoutAppId,
                now,
            )
        ) {
            stopCountdownOverlay(
                appId = activeRecord?.appId ?: foregroundAppId,
                owner = owner,
                token = token,
            )
            return
        }
        showCountdownOverlay(record, owner, token, returning)
    }

    private fun showCountdownOverlay(
        record: UsageGuardRecord,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        token: Long,
        returning: Boolean,
    ) {
        if (!isCurrentRequest(record.appId, owner, token)) return
        val runtimeGeneration = (
            owner ?: sdpRuntimeFeatureCoordinator.currentOwner() ?: return
        ).generation
        val sameOverlayRecord =
            countdownOverlayAppId == record.appId &&
                countdownOverlayRecordId == record.id &&
                countdownOverlayExpiresAt == record.expiresAt
        val activeLease = countdownOverlayLease.get()
        if (
            sameOverlayRecord &&
            activeLease != null &&
            activeLease.appId == record.appId &&
            activeLease.recordId == record.id &&
            activeLease.expiresAt == record.expiresAt &&
            activeLease.runtimeGeneration == runtimeGeneration
        ) {
            return
        }

        if (!sameOverlayRecord) {
            stopCountdownOverlay(owner = owner, token = token)
        }
        val leaseId = countdownOverlayLeaseSequence.incrementAndGet()
        val lease = UsageGuardCountdownOverlayLease(
            appId = record.appId,
            recordId = record.id,
            expiresAt = record.expiresAt,
            leaseId = leaseId,
            runtimeGeneration = runtimeGeneration,
        )
        val result = selfControlOverlayLauncher.launch(Intent(app, UsageGuardCountdownOverlayService::class.java).apply {
            putExtra(UsageGuardCountdownOverlayService.EXTRA_GRANTED_AT, record.grantedAt)
            putStringArrayListExtra(UsageGuardCountdownOverlayService.EXTRA_TAG_NAMES, ArrayList(record.tagNames))
            putExtra(UsageGuardCountdownOverlayService.EXTRA_TRIGGER_RETURN_REMINDER, returning)
            putExtra(UsageGuardCountdownOverlayService.EXTRA_TARGET_KEY, record.effectiveTargetKey)
            putExtra(UsageGuardCountdownOverlayService.EXTRA_DISPLAY_TITLE, record.appName)
            putExtra("appId", record.appId)
            putExtra("recordId", record.id)
            putExtra("expiresAt", record.expiresAt)
            putExtra(UsageGuardCountdownOverlayService.EXTRA_OVERLAY_LEASE_ID, leaseId)
            putExtra(UsageGuardCountdownOverlayService.EXTRA_RUNTIME_GENERATION, runtimeGeneration)
            putExtra(
                UsageGuardCountdownOverlayService.EXTRA_REASON_TEXT,
                record.reasonText,
            )
        })
        if (result == OverlayLaunchResult.Accepted) {
            if (isCurrentRequest(record.appId, owner, token)) {
                countdownOverlayAppId = record.appId
                countdownOverlayRecordId = record.id
                countdownOverlayExpiresAt = record.expiresAt
                countdownOverlayLease.set(lease)
            } else {
                selfControlOverlayLauncher.stop(
                    Intent(app, UsageGuardCountdownOverlayService::class.java),
                )
            }
        }
    }

    private fun stopCountdownOverlay(
        appId: String? = null,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
        token: Long = appChangeToken.get(),
    ) {
        if (owner != null && !isCurrentRequest(appId ?: topActivityFlow.value.appId, owner, token)) return
        if (appId != null && countdownOverlayAppId != appId) return
        val shouldStop = countdownOverlayAppId != null
        clearCountdownOverlayState()
        if (shouldStop) {
            selfControlOverlayLauncher.stop(Intent(app, UsageGuardCountdownOverlayService::class.java))
        }
    }

    private fun showRequestOverlay(
        verdict: InterventionVerdict,
        appId: String,
        profile: UsageGuardAppProfile?,
        minReasonLength: Int,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
        token: Long = appChangeToken.get(),
        snapshot: RuntimeSnapshot? = null,
    ): OverlayLaunchResult {
        stopCountdownOverlay(appId = appId, owner = owner, token = token)
        val appName = appInfoMapFlow.value[appId]?.name ?: appId
        val grantMode = profile?.grantMode ?: storeFlow.value.usageGuardDefaultGrantMode
        return InterventionExecutor.launch(
            verdict = verdict,
            expected = InterventionVerdict.Request,
            owner = owner,
            intent = Intent(app, UsageGuardRequestOverlayService::class.java).apply {
                putExtra("appId", appId)
                val settings = storeFlow.value
                val limit = UsageGuardQuotaPolicy.effectiveLimit(
                    profile?.dailyMaxRequests, profile?.dailyMaxMinutes,
                    settings.usageGuardDefaultDailyMaxRequests, settings.usageGuardDefaultDailyMaxMinutes,
                )
                putExtra(UsageGuardRequestOverlayService.EXTRA_TARGET_KEY, appId)
                putExtra(UsageGuardRequestOverlayService.EXTRA_REQUEST_SOURCE, UsageGuardPolicy.REQUEST_SOURCE_APP)
                putExtra(UsageGuardRequestOverlayService.EXTRA_DAILY_MAX_REQUESTS, limit.maxRequests ?: 0)
                putExtra(UsageGuardRequestOverlayService.EXTRA_DAILY_MAX_MINUTES, limit.maxMinutes ?: 0)
                putExtra("appName", appName)
                putExtra("grantMode", grantMode)
                putExtra("minReasonLength", minReasonLength)
            },
            expectedPackage = appId,
            visitToken = token,
            isVisitValid = { appChangeToken.get() == it },
            snapshot = snapshot,
            source = DecisionSource.UsageGrant,
        )
    }

    private fun showTimeoutOverlay(
        record: UsageGuardRecord,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        token: Long,
    ): OverlayLaunchResult {
        stopCountdownOverlay(appId = record.appId, owner = owner, token = token)
        val timeoutSnapshot = ForegroundFrame(record.appId, DecisionSource.UsageTimeout)
            .snapshot.copy(protected = true, grantUntilMs = 0L)
        val verdict = InterventionExecutor.evaluate(timeoutSnapshot, DecisionSource.UsageTimeout)
        return InterventionExecutor.launch(
            verdict = verdict,
            expected = InterventionVerdict.Request,
            owner = owner,
            intent = Intent(app, UsageGuardTimeoutOverlayService::class.java).apply {
                putExtra("appId", record.appId)
                putExtra("recordId", record.id)
                putExtra("reasonText", record.reasonText)
                putExtra(UsageGuardTimeoutOverlayService.EXTRA_TARGET_KEY, record.effectiveTargetKey)
                putExtra(UsageGuardTimeoutOverlayService.EXTRA_DISPLAY_TITLE, record.appName)
            },
            expectedPackage = record.appId,
            visitToken = token,
            isVisitValid = { appChangeToken.get() == it },
            snapshot = timeoutSnapshot,
            source = DecisionSource.UsageTimeout,
        )
    }

    private fun clearCountdownOverlayState() {
        countdownOverlayLease.set(null)
        countdownOverlayAppId = null
        countdownOverlayRecordId = null
        countdownOverlayExpiresAt = 0L
    }

    private fun UsageGuardAppProfile.toSnapshot(): UsageGuardPolicy.AppProfileSnapshot {
        return UsageGuardPolicy.AppProfileSnapshot(
            appId = appId,
            selectedTarget = selectedTarget,
            globalWhitelist = globalWhitelist,
            grantMode = grantMode,
            dailyMaxRequests = dailyMaxRequests,
            dailyMaxMinutes = dailyMaxMinutes,
            lockEndTime = lockEndTime,
            requestWindowMode = requestWindowMode,
            allowedRequestWindowsJson = allowedRequestWindowsJson,
        )
    }
}
