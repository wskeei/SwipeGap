package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.widget.WidgetRefreshCoordinator
import io.github.wskeei.swipegap.widget.focusAccess
import java.time.ZoneId
import io.github.wskeei.swipegap.widget.RefreshScope
import io.github.wskeei.swipegap.policy.DecisionSource
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.policy.RuntimeSnapshot
import io.github.wskeei.swipegap.R
import android.content.Intent
import android.util.Log
import android.os.SystemClock
import java.time.LocalDateTime
import io.github.wskeei.swipegap.util.mapState
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.FocusSessionLog
import io.github.wskeei.swipegap.data.FocusSessionLogRepository
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.service.FocusOverlayService
import io.github.wskeei.swipegap.notif.focusEndNotif
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.json
import java.util.concurrent.ConcurrentHashMap

internal fun scheduledEntry(previous: EffectiveFocus?, current: EffectiveFocus): FocusRule? =
    current.rule?.takeIf { previous?.active == false && current.session?.isActive != true }

object FocusModeEngine {
    private const val TAG = "FocusModeEngine"

    private val cooldownMap = ConcurrentHashMap<String, Long>()
    private const val COOLDOWN_MS = 2000L

    val enabledFlow = MutableStateFlow(true)

    val activeSessionFlow = DbSet.focusSessionDao.getSession()
        .stateIn(appScope, SharingStarted.Eagerly, null)

    val allRulesFlow = DbSet.focusRuleDao.queryAll()
        .stateIn(appScope, SharingStarted.Eagerly, emptyList())

    // A null snapshot means Room has not answered yet. An empty list is a real inactive schedule.
    private val loadedRules = DbSet.focusRuleDao.queryEnabled()
        .stateIn(appScope, SharingStarted.Eagerly, null)

    val enabledRulesFlow = loadedRules.mapState(appScope) { it.orEmpty() }

    private val focusIndex = FocusIndex()

    internal fun focusAt(local: LocalDateTime, epoch: Long) = if (enabledFlow.value) {
        focusIndex.resolve(activeSessionFlow.value, loadedRules.value.orEmpty(), local, epoch)
    } else EffectiveFocus()

    private val observedFocus = combine(activeSessionFlow, loadedRules, scheduleClock) { session, rules, _ ->
        val focus = effectiveFocus(session, rules.orEmpty(), LocalDateTime.now(), System.currentTimeMillis())
        focus.takeIf { rules != null || it.active }
    }.stateIn(appScope, SharingStarted.Eagerly, null)

    internal val focusFlow = observedFocus.mapState(appScope) { it ?: EffectiveFocus() }

    val isActiveFlow = focusFlow.mapState(appScope) { it.active }
    val currentWhitelistFlow = focusFlow.mapState(appScope) { it.whitelist }

    init {
        appScope.launch(Dispatchers.Default) {
            var previous: EffectiveFocus? = null
            observedFocus.filterNotNull().collect { focus ->
                val prior = previous
                previous = focus
                val wasActive = prior?.active == true
                if (!wasActive && !focus.active) return@collect
                val previousScheduledRule = prior?.rule?.takeIf { prior.session?.isActive != true }
                if (previousScheduledRule != null &&
                    (!focus.active || focus.session?.isActive == true || focus.rule?.id != previousScheduledRule.id)
                ) {
                    val endedAt = System.currentTimeMillis()
                    withContext(Dispatchers.IO) {
                        runCatching {
                            FocusSessionLogRepository.closeActiveScheduledSession(
                                ruleId = previousScheduledRule.id,
                                endedAt = endedAt,
                                endReason = FocusSessionLog.END_RULE_ENDED,
                            )
                        }
                    }
                }
                val scheduledRule = focus.rule?.takeIf { focus.session?.isActive != true }
                if (scheduledRule != null && scheduledRule.id != previousScheduledRule?.id) {
                    val startedAt = System.currentTimeMillis()
                    val zone = java.time.ZoneId.systemDefault()
                    val now = java.time.Instant.ofEpochMilli(startedAt).atZone(zone).toLocalDateTime()
                    val plannedEnd = io.github.wskeei.swipegap.ui.home.HomeFocusSummaryPolicy
                        .summarize(focus, now, startedAt, zone)?.endEpochMs ?: startedAt
                    withContext(Dispatchers.IO) {
                        runCatching {
                            FocusSessionLogRepository.recordSessionStarted(
                                ruleId = scheduledRule.id,
                                sessionLabel = scheduledRule.name.ifBlank { app.getString(R.string.i18n_overlay_focus_mode) },
                                isManual = false,
                                startedAt = startedAt,
                                plannedEndAt = plannedEnd,
                            )
                        }
                    }
                }
                scheduledEntry(prior, focus)?.let { rule ->
                    val plannedDurationMs = PositiveReinforcementPolicy.scheduledWindowDurationMs(
                        rule.startTime, rule.endTime,
                    )
                    dispatchEntry(
                        targetKey = "focus_rule:${rule.id}",
                        name = rule.name,
                        plannedDurationMs = plannedDurationMs,
                    )
                }
                if (wasActive) {
                    closeFocusOverlay()
                    cooldownMap.clear()
                }
                sdpRuntimeFeatureCoordinator.reconcileSchedule { true }
            }
        }

        appScope.launch(Dispatchers.IO) {
            activeSessionFlow.collectLatest { session ->
                if (session?.isActive != true) return@collectLatest
                scheduleClock.awaitDeadline(session.endTime)
                // A newer session may have replaced this row while the timer was asleep.
                // The update itself emits a new session and cancels collectLatest.
                withContext(NonCancellable) {
                    val expired = DbSet.focusSessionDao.deactivateExpired(
                        session.startTime, session.endTime, System.currentTimeMillis(),
                    )
                    if (expired > 0) {
                        runCatching {
                            FocusSessionLogRepository.closeActiveManualSession(
                                endedAt = session.endTime,
                                endReason = FocusSessionLog.END_COMPLETED,
                            )
                        }
                        WidgetRefreshCoordinator.requestRefresh(RefreshScope.FOCUS, RefreshScope.DAILY_RHYTHM, RefreshScope.TILES)
                        focusEndNotif.notifySelf()
                        val duration = (session.endTime - session.startTime).coerceAtLeast(0L)
                        PositiveReinforcementDispatcher.dispatch(
                            eventType = PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED,
                            targetKey = "focus_session",
                            targetLabel = app.getString(R.string.i18n_overlay_focus_mode),
                            usedDurationMs = duration,
                            savedDurationMs = 0L,
                            plannedDurationMs = duration,
                            allowOverlay = isInteractive,
                        )
                    }
                }
            }
        }
    }

    private fun closeFocusOverlay() {
        try {
            val intent = Intent(app, FocusOverlayService::class.java)
            selfControlOverlayLauncher.stop(intent)
            InterventionExecutor.release(InterventionVerdict.Focus)
            LogUtils.d("Focus overlay service stopped")
        } catch (e: Exception) {
            LogUtils.d("Failed to stop focus overlay", e::class.java.simpleName)
        }
    }

    internal fun onAppChanged(
        packageName: String,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner?,
        frame: ForegroundFrame,
    ) {
        if (!enabledFlow.value) return
        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        val focus = frame.focus
        if (!focus.active) {
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "focus", packageName, "outside_schedule")
            if (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner)) {
                closeFocusOverlay()
            }
            return
        }

        val now = SystemClock.elapsedRealtime()
        val lastTriggerTime = cooldownMap[packageName]
        if (lastTriggerTime != null && now - lastTriggerTime < COOLDOWN_MS) {
            if (frame.verdict == InterventionVerdict.Focus) {
                InterventionExecutor.evaluate(frame.snapshot.copy(coolingDown = true), frame.source)
            }
            return
        }

        if (frame.snapshot.whitelisted) {
            sdpRuntimeFeatureCoordinator.recordDecision(owner, "focus", packageName, "whitelisted")
            if (META.debuggable) {
                Log.d(TAG, "Whitelisted app, allowing")
            }
            return
        }

        if (frame.verdict != InterventionVerdict.Focus) return
        LogUtils.d("Focus mode blocking")
        if (owner != null && !sdpRuntimeFeatureCoordinator.isCurrent(owner)) return
        val result = showFocusOverlay(
            packageName = packageName,
            focus = focus,
            verdict = frame.verdict,
            owner = owner,
            expectedPackage = packageName,
            snapshot = frame.snapshot,
            source = frame.source,
        )
        sdpRuntimeFeatureCoordinator.recordDecision(
            owner,
            "focus",
            packageName,
            "overlay_${result::class.simpleName ?: "unknown"}",
        )
        if (result == OverlayLaunchResult.Accepted &&
            (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner))
        ) {
            cooldownMap[packageName] = now
        }
    }

    private fun showFocusOverlay(
        packageName: String,
        focus: EffectiveFocus,
        verdict: InterventionVerdict,
        owner: SdpRuntimeFeatureCoordinator.RuntimeOwner? = null,
        expectedPackage: String? = null,
        snapshot: RuntimeSnapshot? = null,
        source: DecisionSource = DecisionSource.Foreground,
    ): OverlayLaunchResult {
        return try {
            val message = focus.message ?: app.getString(R.string.i18n_overlay_stay_focused)
            val whitelist = focus.whitelist
            val scheduled = focus.rule ?: loadedRules.value.orEmpty().firstOrNull { it.isActiveNow() }
            val isLocked = focus.session?.isCurrentlyLocked == true || scheduled?.isCurrentlyLocked == true
            val endTime = focus.session?.endTime ?: 0L

            val resolvedAppLabel = appInfoMapFlow.value[packageName]?.name
                ?.takeIf { it.isNotBlank() } ?: packageName
            val intent = Intent(app, FocusOverlayService::class.java).apply {
                putExtra("message", message)
                putExtra("whitelist", json.encodeToString(whitelist))
                putExtra("blockedApp", packageName)
                putExtra("isLocked", isLocked)
                putExtra("endTime", endTime)
                putExtra(
                    FocusOverlayService.EXTRA_EVENT_KEY,
                    SelfControlElapsedPolicy.focusInterceptEventKey(packageName),
                )
                putExtra(
                    FocusOverlayService.EXTRA_EVENT_KIND,
                    SelfControlAttempt.KIND_FOCUS_INTERCEPT,
                )
                putExtra(FocusOverlayService.EXTRA_SUBJECT_ID, packageName)
                putExtra(FocusOverlayService.EXTRA_SUBJECT_LABEL, resolvedAppLabel)
            }
            if (owner == null || sdpRuntimeFeatureCoordinator.isCurrent(owner)) {
                val result = InterventionExecutor.launch(
                    verdict = verdict,
                    expected = InterventionVerdict.Focus,
                    owner = owner,
                    intent = intent,
                    expectedPackage = expectedPackage,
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
        } catch (e: Exception) {
            LogUtils.d("focus overlay start rejected", e::class.java.simpleName)
            OverlayLaunchResult.Rejected(OverlayFailureCategory.UNKNOWN)
        }
    }

    suspend fun startManualSession(
        durationMinutes: Int,
        whitelistApps: List<String>,
        interceptMessage: String = app.getString(R.string.i18n_overlay_stay_focused),
        isLocked: Boolean = false,
        sessionName: String = "",
        ruleId: Long? = null,
        expectedRule: FocusRule? = null,
    ): Boolean {
        if (durationMinutes < 5) return false
        val now = System.currentTimeMillis()
        val endTime = now + durationMinutes * 60_000L
        val lockEndTime = focusLockDeadline(isLocked, endTime)

        val session = FocusSession(
            id = 1,
            isActive = true,
            ruleId = ruleId,
            startTime = now,
            endTime = endTime,
            whitelistApps = json.encodeToString(whitelistApps),
            interceptMessage = interceptMessage,
            isManual = true,
            isLocked = isLocked,
            lockEndTime = lockEndTime
        )

        val started = DbSet.withTransaction {
            val access = focusAccess(
                DbSet.focusSessionDao.getSessionNow(), DbSet.focusRuleDao.getEnabledList(),
                System.currentTimeMillis(), ZoneId.systemDefault(),
            )
            if (access.rejection(stopping = false) != null) return@withTransaction false
            if (expectedRule != null && DbSet.focusRuleDao.getById(expectedRule.id) != expectedRule) {
                return@withTransaction false
            }
            DbSet.focusSessionDao.insert(session)
            true
        }
        if (!started) return false
        runCatching {
            FocusSessionLogRepository.recordSessionStarted(
                ruleId = ruleId,
                sessionLabel = sessionName.ifBlank { app.getString(R.string.i18n_overlay_focus_mode) },
                isManual = true,
                startedAt = now,
                plannedEndAt = endTime,
            )
        }
        WidgetRefreshCoordinator.requestRefresh(RefreshScope.FOCUS, RefreshScope.DAILY_RHYTHM, RefreshScope.TILES)
        LogUtils.d("Manual focus session started: ${durationMinutes}min, whitelist: ${whitelistApps.size} apps")

        // Room may not have emitted the new session yet. Use the values just persisted.
        val manualSnapshot = ForegroundFrame("manual_start", DecisionSource.Manual)
            .snapshot.copy(focusActive = true, whitelisted = false)
        showFocusOverlay(
            packageName = "manual_start",
            focus = EffectiveFocus(session = session),
            verdict = InterventionExecutor.evaluate(manualSnapshot, DecisionSource.Manual),
            owner = null,
            expectedPackage = null,
            snapshot = manualSnapshot,
            source = DecisionSource.Manual,
        )
        dispatchEntry(
            targetKey = "focus_mode",
            name = sessionName,
            plannedDurationMs = (durationMinutes.toLong() * 60_000L).coerceAtLeast(0L),
        )
        return true
    }

    private fun dispatchEntry(targetKey: String, name: String, plannedDurationMs: Long) {
        PositiveReinforcementDispatcher.dispatch(
            eventType = PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED,
            targetKey = targetKey,
            targetLabel = name.ifBlank {
                app.getString(R.string.i18n_overlay_focus_mode)
            },
            usedDurationMs = 0L,
            savedDurationMs = 0L,
            plannedDurationMs = plannedDurationMs,
            allowOverlay = isInteractive,
        )
    }

    suspend fun stopManualSession(expectedStart: Long? = null): Boolean {
        val stopped = DbSet.withTransaction {
            val session = DbSet.focusSessionDao.getSessionNow()
            if (!canChangeFocusSession(session, expectedStart, System.currentTimeMillis())) return@withTransaction false
            DbSet.focusSessionDao.deactivate()
            true
        }
        if (stopped) {
            runCatching {
                FocusSessionLogRepository.closeActiveManualSession(
                    endedAt = System.currentTimeMillis(),
                    endReason = FocusSessionLog.END_MANUAL_STOP,
                )
            }
            WidgetRefreshCoordinator.requestRefresh(RefreshScope.FOCUS, RefreshScope.DAILY_RHYTHM, RefreshScope.TILES)
            LogUtils.d("Manual focus session stopped")
        }
        return stopped
    }

    suspend fun removeFromWhitelist(packageName: String, expectedStart: Long) = DbSet.withTransaction {
        val session = DbSet.focusSessionDao.getSessionNow() ?: return@withTransaction
        if (!canChangeFocusSession(session, expectedStart, System.currentTimeMillis())) return@withTransaction
        val currentWhitelist = session.getWhitelistPackages().toMutableList()
        if (currentWhitelist.remove(packageName)) {
            DbSet.focusSessionDao.updateWhitelist(json.encodeToString(currentWhitelist))
        }
    }

    fun clearCooldown() {
        cooldownMap.clear()
        sdpRuntimeFeatureCoordinator.invalidateCurrentApp("focus-overlay-mount-failed")
    }
}

internal fun focusLockDeadline(locked: Boolean, sessionEnd: Long): Long = if (locked) sessionEnd else 0L

internal fun canChangeFocusSession(session: FocusSession?, expectedStart: Long?, now: Long): Boolean =
    session?.isManual == true && session.isValidAt(now) &&
        (expectedStart == null || expectedStart == session.startTime) &&
        !(session.isLocked && session.lockEndTime > now)
