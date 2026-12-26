package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.widget.WidgetRefreshCoordinator
import io.github.wskeei.swipegap.widget.RefreshScope
import io.github.wskeei.swipegap.policy.DecisionSource
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.policy.RuntimeSnapshot
import android.content.Intent
import android.os.SystemClock
import android.util.Log
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.service.AppBlockerOverlayService
import io.github.wskeei.swipegap.service.AppBlockerUsageOverlayContract.OverlayPayload
import io.github.wskeei.swipegap.service.AppBlockerUsageOverlayService
import io.github.wskeei.swipegap.util.ActiveAllowedTarget
import io.github.wskeei.swipegap.util.AppBlockerBlockReason
import io.github.wskeei.swipegap.util.AppBlockerDecision
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

object AppBlockerEngine {
    private const val TAG = "AppBlockerEngine"

    private val tracker = AppBlockerUsageSessionTracker(
        SystemClock::elapsedRealtime, System::currentTimeMillis, ZoneId::systemDefault,
    ) { logs, overrides ->
        // Submit in transition order; service destruction must not cancel a flush.
        appScope.launch(start = CoroutineStart.UNDISPATCHED) {
            try {
                DbSet.withTransaction {
                    if (logs.isNotEmpty()) DbSet.appBlockerUsageLogDao.insertAll(logs)
                    val valid = overrides.filter { row ->
                        val rule = DbSet.blockTimeRuleDao.getById(row.ruleId)
                        rule?.targetType == row.targetType && rule.targetId == row.targetId
                    }
                    if (valid.isNotEmpty()) DbSet.appBlockerWindowOverrideDao.upsertAll(valid)
                    pruneUsage()
                }
                if (logs.isNotEmpty()) WidgetRefreshCoordinator.requestRefresh(RefreshScope.DAILY_RHYTHM, RefreshScope.PAUSE_ANCHOR)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.w(TAG, "Usage write failed: ${error.javaClass.simpleName}")
            }
        }
    }
    val activeUsageSessionFlow = tracker.activeSessionFlow
    @Volatile
    private var overlayToken: Long? = null
    private var interactive = isInteractive
    @Volatile
    private var cachedSnapshot = tracker.snapshot
    private val initialSnapshot = cachedSnapshot

    private suspend fun pruneUsage() {
        val now = System.currentTimeMillis()
        DbSet.appBlockerUsageLogDao.prune(now)
        DbSet.appBlockerWindowOverrideDao.deleteExpired(now)
    }

    private val cooldown = AppBlockerCooldown(SystemClock::elapsedRealtime, System::currentTimeMillis)

    // 是否启用应用拦截引擎
    val enabledFlow = MutableStateFlow(true)

    // 全局锁定状态
    val globalLockFlow = DbSet.appBlockerLockDao.getLock()
        .stateIn(appScope, SharingStarted.Eagerly, null)

    // 所有应用组
    val allGroupsFlow = DbSet.appGroupDao.queryAll()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    // 启用的应用组
    val enabledGroupsFlow = DbSet.appGroupDao.queryEnabled()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    // 所有规则
    val allRulesFlow = DbSet.blockTimeRuleDao.queryAll()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    // 启用的规则
    val enabledRulesFlow = DbSet.blockTimeRuleDao.queryEnabled()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    init {
        appScope.launch(Dispatchers.Default) {
            scheduleClock.collectScheduleChanges { before, now ->
                if (enabledFlow.value) {
                    sdpRuntimeFeatureCoordinator.reconcileSchedule { pkg ->
                        val session = activeUsageSessionFlow.value
                        cachedSnapshot.blockingChanged(pkg, before, now) ||
                            (session != null && session.packageName == pkg &&
                                (session.zoneId != ZoneId.systemDefault() || overlayToken == null ||
                                    kotlin.math.abs(System.currentTimeMillis() - session.startedAtEpochMs -
                                        (SystemClock.elapsedRealtime() - session.segmentStartedElapsedMs)) >= 1_000))
                    }
                }
            }
        }
        appScope.launch(Dispatchers.Default) {
            activeUsageSessionFlow.collectLatest { session ->
                if (session == null) return@collectLatest
                scheduleClock.awaitDeadline(session.deadlineEpochMs) {
                    session.deadlineEpochMs - session.remainingUntilDeadlineMs(
                        System.currentTimeMillis(), SystemClock.elapsedRealtime(),
                    )
                }
                sdpRuntimeFeatureCoordinator.reconcileSchedule {
                    it == session.packageName && activeUsageSessionFlow.value === session
                }
            }
        }
        appScope.launch(Dispatchers.IO) {
            scheduleClock.map { it.toLocalDate() }.distinctUntilChanged().collect { pruneUsage() }
        }
        appScope.launch(Dispatchers.IO) {
            var lastEnabled = enabledFlow.value
            val totals = scheduleClock.map { it.toLocalDate() }.distinctUntilChanged().flatMapLatest {
                DbSet.appBlockerUsageLogDao.queryWindowTotalsSince(System.currentTimeMillis() - 48L * 3_600_000)
            }
            val plans = combine(
                DbSet.blockTimeRuleDao.queryAll(),
                DbSet.appGroupDao.queryAll(),
            ) { rules, groups -> AppBlockerDecisionPolicy.Plan(rules, groups) }
            combine(
                plans,
                totals,
                DbSet.appBlockerWindowOverrideDao.queryAll(),
                enabledFlow,
            ) { plan, usage, overrides, enabled ->
                AppBlockerDecisionPolicy.Snapshot(
                    plan, usage.associate {
                        AppBlockerDecisionPolicy.usageKey(it.targetType, it.targetId, it.windowKey) to it.totalMs
                    }, overrides,
                ) to enabled
            }.distinctUntilChanged().collect { (snapshot, enabled) ->
                val enabledChanged = lastEnabled != enabled
                lastEnabled = enabled
                val configChanged = synchronized(this@AppBlockerEngine) {
                    val old = cachedSnapshot
                    tracker.acceptRoom(snapshot)
                    cachedSnapshot = tracker.snapshot
                    if (!enabled) stopTracking()
                    when {
                        old === initialSnapshot || old.rules != snapshot.rules || old.groups != snapshot.groups -> true
                        !enabledChanged && old == cachedSnapshot -> return@collect
                        else -> false
                    }
                }
                if (configChanged) {
                    sdpRuntimeFeatureCoordinator.reconcileCurrentApp("app-blocker-rules-updated")
                } else if (enabled) {
                    // Room acknowledgements must never revive a dismissed visit.
                    sdpRuntimeFeatureCoordinator.reconcileSchedule { pkg ->
                        enabledChanged || activeUsageSessionFlow.value?.packageName == pkg ||
                            evaluate(pkg) is AppBlockerDecision.Block
                    }
                }
            }
        }
    }

    private fun stopTracking() {
        tracker.stop()
        cachedSnapshot = tracker.snapshot
        stopUsageOverlay()
    }

    private fun stopUsageOverlay() {
        if (overlayToken == null) return
        overlayToken = null
        selfControlOverlayLauncher.stop(Intent(app, AppBlockerUsageOverlayService::class.java))
    }

    @Synchronized
    fun onRuntimeDisconnected(generation: Long? = null) {
        if (generation != null && activeUsageSessionFlow.value?.runtimeGeneration != generation) return
        stopTracking()
    }

    @Synchronized
    internal fun onForegroundLost(owner: SdpRuntimeFeatureCoordinator.RuntimeOwner) {
        if (sdpRuntimeFeatureCoordinator.isCurrent(owner) &&
            sdpRuntimeFeatureCoordinator.statusFlow.value.packageName.isEmpty()
        ) stopTracking()
    }

    fun onScreenInteractiveChanged(interactive: Boolean) {
        synchronized(this) {
            this.interactive = interactive
            if (!interactive) stopTracking()
        }
        if (interactive) sdpRuntimeFeatureCoordinator.reconcileSchedule { true }
    }

    fun endAllowedWindowEarly(sessionToken: Long) {
        val target: ActiveAllowedTarget
        val now: Long
        val durations: PositiveReinforcementPolicy.DurationBreakdown
        val endedSession = synchronized(this) {
            val session = activeUsageSessionFlow.value ?: return
            if (sdpRuntimeFeatureCoordinator.currentOwner()?.generation != session.runtimeGeneration ||
                sdpRuntimeFeatureCoordinator.statusFlow.value.packageName != session.packageName
            ) return
            target = session.primary
            now = System.currentTimeMillis()
            durations = PositiveReinforcementPolicy.computeAppBlockerEarlyEndDurations(
                usedMs = session.baseUsedMs + session.durationMs(SystemClock.elapsedRealtime()),
                allowedDurationMs = target.allowedDurationMs,
                windowEndEpochMs = target.window.windowEndEpochMs,
                nowEpochMs = now,
            )
            if (!tracker.endCurrentAllowedWindowEarly(sessionToken)) return
            cachedSnapshot = tracker.snapshot
            stopUsageOverlay()
            session
        }
        val endedPackage = endedSession.packageName
        val homeSucceeded = A11yRuleEngine.performActionHome()
        if (homeSucceeded) {
            sdpRuntimeFeatureCoordinator.invalidateCurrentApp("app-blocker-early-end", endedPackage)
        } else {
            sdpRuntimeFeatureCoordinator.reconcileSchedule { it == endedPackage }
        }
        PositiveReinforcementDispatcher.dispatch(
            eventType = PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END,
            targetKey = target.targetId,
            targetLabel = target.targetLabel,
            isGroupTarget = target.targetType == BlockTimeRule.TARGET_TYPE_GROUP,
            usedDurationMs = durations.usedDurationMs,
            savedDurationMs = durations.savedDurationMs,
            plannedDurationMs = durations.plannedDurationMs,
            occurredAt = now,
            allowOverlay = homeSucceeded,
            zoneId = endedSession.zoneId,
        )
    }

    @Synchronized
    fun onUsageOverlayStopped(sessionToken: Long) {
        if (overlayToken == sessionToken) overlayToken = null
    }

    fun onUsageOverlayMountFailed(sessionToken: Long) {
        onUsageOverlayStopped(sessionToken)
        appScope.launch {
            kotlinx.coroutines.delay(2_000)
            sdpRuntimeFeatureCoordinator.reconcileSchedule {
                activeUsageSessionFlow.value?.sessionToken == sessionToken
            }
        }
    }

    private fun showUsageOverlay(session: ActiveUsageSessionSnapshot) {
        if (overlayToken == session.sessionToken) return
        val target = session.primary
        val format = DateTimeFormatter.ofPattern("HH:mm")
        val payload = OverlayPayload(
            sessionToken = session.sessionToken,
            packageName = session.packageName,
            targetType = target.targetType,
            targetId = target.targetId,
            targetLabel = target.targetLabel,
            baseUsedMs = session.baseUsedMs,
            segmentStartedElapsedMs = session.segmentStartedElapsedMs,
            allowedDurationMs = target.allowedDurationMs,
            windowStartTime = target.window.windowStart.format(format),
            windowEndTime = target.window.windowEnd.format(format),
            windowEndEpochMs = target.window.windowEndEpochMs,
            isAllowMode = target.rule.isAllowMode,
            groupMemberCount = if (target.targetType == BlockTimeRule.TARGET_TYPE_GROUP) {
                cachedSnapshot.groups
                    .firstOrNull { it.id.toString() == target.targetId }
                    ?.getAppList()?.distinct()?.size ?: 0
            } else 0,
            activeRuleCount = session.targets.size,
            runtimeGeneration = session.runtimeGeneration,
        )
        if (selfControlOverlayLauncher.launch(payload.toIntent(app)) == OverlayLaunchResult.Accepted) {
            overlayToken = session.sessionToken
        } else {
            stopUsageOverlay()
        }
    }

    @Synchronized
    fun evaluate(packageName: String, now: LocalDateTime = LocalDateTime.now()): AppBlockerDecision =
        AppBlockerDecisionPolicy.decide(
            packageName = packageName,
            snapshot = tracker.liveSnapshot(),
            now = now,
            enabled = enabledFlow.value,
        )

    /**
     * 处理应用切换事件
     */
    @Synchronized
    internal fun onAppChanged(
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        frame: ForegroundFrame,
    ) {
        LogUtils.d("$TAG: onAppChanged called for $packageName, enabled=${enabledFlow.value}")

        if (owner != null && (!sdpRuntimeFeatureCoordinator.isCurrent(owner) ||
                sdpRuntimeFeatureCoordinator.statusFlow.value.packageName != packageName)
        ) return
        // 即使新应用由专注模式接管或引擎暂时关闭，也已离开上一次访问。
        val eligible = enabledFlow.value && (frame.verdict == InterventionVerdict.Allow ||
            frame.verdict == InterventionVerdict.BlockApp)
        val visit = cooldown.onForeground(packageName, eligibleForEntry = eligible)
        if (!eligible || !interactive) {
            stopTracking()
            return
        }
        if (cachedSnapshot === initialSnapshot) return
        val session = tracker.reconcile(packageName, owner?.generation ?: 0) {
            appInfoMapFlow.value[it]?.name?.takeIf(String::isNotBlank)
        }
        cachedSnapshot = tracker.snapshot
        if (session == null) {
            stopUsageOverlay()
        } else if (owner != null && sdpRuntimeFeatureCoordinator.isCurrent(owner)) {
            showUsageOverlay(session)
        }

        if (visit == null) {
            InterventionExecutor.evaluate(frame.snapshot.copy(coolingDown = true), frame.source)
            return
        }

        val decision = frame.appDecision
        val verdict = frame.verdict
        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        cooldown.takeAllowedEntry(visit, decision)?.let { entry ->
            // Submit the suspending Room transaction before a rapid return can be blocked.
            appScope.launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    DbSet.selfControlAttemptDao.recordAndGetPrevious(entry)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    Log.w(TAG, "Allowed entry write failed: ${error.javaClass.simpleName}")
                }
            }
        }
        sdpRuntimeFeatureCoordinator.recordDecision(
            owner = owner,
            feature = "app-blocker",
            packageName = packageName,
            decision = decision::class.simpleName ?: "unknown",
        )
        LogUtils.d("$TAG: decision=${decision::class.simpleName} for $packageName, rules=${cachedSnapshot.rules.size}, groups=${cachedSnapshot.groups.size}")
        
        if (decision is AppBlockerDecision.Block && verdict == InterventionVerdict.BlockApp) {
            LogUtils.d("App blocker blocking: $packageName")
            if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
            val result = showBlockerOverlay(
                verdict = verdict,
                packageName = packageName,
                visit = visit,
                message = decision.message.ifBlank {
                    app.getString(R.string.i18n_overlay_does_this_really_matter_right_now)
                },
                rule = decision.ruleSnapshot,
                reason = decision.reason,
                owner = owner,
                snapshot = frame.snapshot,
                source = frame.source,
            )
            sdpRuntimeFeatureCoordinator.recordDecision(
                owner,
                "app-blocker",
                packageName,
                "overlay_${result::class.simpleName ?: "unknown"}",
            )
            if (result == OverlayLaunchResult.Accepted &&
                (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner))
            ) {
                cooldown.onLaunchAccepted(visit)
            }
        }
    }

    /**
     * 显示应用拦截全屏界面
     */
    private fun showBlockerOverlay(
        verdict: InterventionVerdict,
        packageName: String,
        visit: AppBlockerCooldown.Visit,
        message: String,
        rule: BlockTimeRule?,
        reason: AppBlockerBlockReason,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
        snapshot: RuntimeSnapshot? = null,
        source: DecisionSource = DecisionSource.Foreground,
    ): OverlayLaunchResult {
        val intent = android.content.Intent(app, AppBlockerOverlayService::class.java).apply {
            putExtra(AppBlockerOverlayService.EXTRA_BLOCK_REASON, reason.name)
            putExtra(AppBlockerOverlayService.EXTRA_VISIT_ID, visit.id)
            putExtra(AppBlockerOverlayService.EXTRA_CONTINUING_VISIT, visit.openedWhileAllowed)
            putExtra(AppBlockerOverlayService.EXTRA_MESSAGE, message)
            putExtra(AppBlockerOverlayService.EXTRA_BLOCKED_APP, packageName)
            putExtra(
                AppBlockerOverlayService.EXTRA_EVENT_KEY,
                SelfControlElapsedPolicy.appBlockerEventKey(packageName),
            )
            putExtra(
                AppBlockerOverlayService.EXTRA_EVENT_KIND,
                io.github.wskeei.swipegap.data.SelfControlAttempt.KIND_APP_BLOCKER,
            )
            val resolvedAppLabel = appInfoMapFlow.value[packageName]?.name
                ?.takeIf { it.isNotBlank() } ?: packageName
            putExtra(AppBlockerOverlayService.EXTRA_SUBJECT_ID, packageName)
            putExtra(AppBlockerOverlayService.EXTRA_SUBJECT_LABEL, resolvedAppLabel)
            rule?.let {
                putExtra(AppBlockerOverlayService.EXTRA_RULE_ID, it.id)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_TARGET_TYPE, it.targetType)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_TARGET_ID, it.targetId)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_START_TIME, it.startTime)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_END_TIME, it.endTime)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_DAYS, it.daysOfWeek)
                putExtra(AppBlockerOverlayService.EXTRA_RULE_ALLOW_MODE, it.isAllowMode)
            }
        }
        return if (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner)) {
            val result = InterventionExecutor.launch(
                verdict = verdict,
                expected = InterventionVerdict.BlockApp,
                owner = owner,
                intent = intent,
                expectedPackage = packageName,
                visitToken = visit.id,
                isVisitValid = { visitId -> cooldown.isCurrentVisit(packageName, visitId) },
                snapshot = snapshot,
                source = source,
            )
            if (result == OverlayLaunchResult.Accepted &&
                owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)
            ) {
                OverlayLaunchResult.RuntimeUnavailable
            } else {
                result
            }
        } else {
            OverlayLaunchResult.RuntimeUnavailable
        }
    }

    fun onBlockerDismissed(blockedApp: String, visitId: Long) {
        // The overlay can hide the launcher event after Home. Wait for a new
        // foreground report instead of immediately replaying the blocked app.
        if (!cooldown.clearIfCurrent(blockedApp, visitId)) return
        sdpRuntimeFeatureCoordinator.invalidateCurrentApp("app-blocker-dismissed", blockedApp)
    }

    /**
     * 清除冷却时间缓存
     */
    fun clearCooldown() {
        cooldown.clear()
        sdpRuntimeFeatureCoordinator.invalidateCurrentApp("app-blocker-overlay-mount-failed")
    }
}
