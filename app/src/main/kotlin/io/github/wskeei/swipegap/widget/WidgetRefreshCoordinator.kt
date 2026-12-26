package io.github.wskeei.swipegap.widget

import android.content.Context
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.a11y.scheduleClock
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.permission.appOpsRestrictedFlow
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.service.A11yService
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.shizuku.uiAutomationFlow
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.store.widgetConfigFlow
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.util.SleepGuardWidgetPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

enum class RefreshScope { ALL, DAILY_RHYTHM, FOCUS, PAUSE_ANCHOR, SLEEP, GARDEN, TILES }

// Conflate wakeups, never the scopes themselves. A continuous stream still makes progress.
internal class RefreshQueue(private val coalesce: suspend () -> Unit = { delay(200) }) {
    private val pending = mutableSetOf<RefreshScope>()
    private val signals = Channel<Unit>(Channel.CONFLATED)

    fun enqueue(scopes: Array<out RefreshScope>) {
        if (scopes.isEmpty()) return
        synchronized(pending) {
            pending.addAll(scopes)
            signals.trySend(Unit)
        }
    }

    suspend fun nextBatch(): Set<RefreshScope> {
        signals.receive()
        coalesce()
        return synchronized(pending) {
            signals.tryReceive()
            pending.toSet().also { pending.clear() }
        }
    }
}

object WidgetRefreshCoordinator {
    private val started = AtomicBoolean()
    private val handlers = ConcurrentHashMap<Pair<RefreshScope, String>, suspend (Context) -> Unit>()
    private val queue = RefreshQueue()

    fun registerRefresher(scope: RefreshScope, id: String, action: suspend (Context) -> Unit) {
        handlers[scope to id] = action
        if (started.get()) requestRefresh(scope)
    }

    fun requestRefresh(vararg scopes: RefreshScope) = queue.enqueue(scopes)

    fun onScreenInteractive() = requestRefresh(RefreshScope.ALL)
    fun onClockOrDateChanged() = requestRefresh(RefreshScope.ALL)

    private fun <T> observe(flow: Flow<T>, vararg scopes: RefreshScope) {
        appScope.launch(Dispatchers.IO) {
            flow.distinctUntilChanged().collect { requestRefresh(*scopes) }
        }
    }

    fun init(context: Context) {
        if (!started.compareAndSet(false, true)) return
        val application = context.applicationContext
        appScope.launch(Dispatchers.IO) {
            while (true) {
                val batch = queue.nextBatch()
                for ((key, refresh) in handlers) {
                    if (RefreshScope.ALL !in batch && key.first != RefreshScope.ALL && key.first !in batch) continue
                    try {
                        refresh(application)
                    } catch (error: CancellationException) {
                        currentCoroutineContext().ensureActive()
                    } catch (error: Exception) {
                        LogUtils.d("Widget refresh failed", error.javaClass.simpleName)
                    }
                }
            }
        }
        appScope.launch(Dispatchers.IO) { observeChanges() }
    }

    private fun observeChanges() {
        observe(scheduleClock.map { it.toLocalDate() }, RefreshScope.ALL)
        observe(storeFlow.map {
            listOf(it.reduceTransparency, it.enableDarkTheme, it.enableDynamicColor, it.enableDigitalGarden,
                it.enableMatch, it.automatorMode, it.enableAutomator)
        }, RefreshScope.ALL)
        observe(storeFlow.map {
            listOf(it.usageGuardScopeMode, it.usageGuardEnabled, it.usageGuardDefaultDailyMaxRequests,
                it.usageGuardDefaultDailyMaxMinutes)
        }, RefreshScope.PAUSE_ANCHOR)
        observe(widgetConfigFlow.map { it.focusPinnedRuleIds }, RefreshScope.FOCUS)
        observe(widgetConfigFlow.map { it.lastUsedQuickFocusRuleId }, RefreshScope.TILES)
        observe(widgetConfigFlow.map { it.pauseAnchorTargets }, RefreshScope.PAUSE_ANCHOR)
        val runtime = arrayOf(RefreshScope.DAILY_RHYTHM, RefreshScope.TILES)
        observe(A11yService.isRunning, *runtime)
        observe(uiAutomationFlow.map { it != null }, *runtime)
        observe(shizukuContextFlow.map { it.ok }, *runtime)
        observe(appOpsRestrictedFlow, *runtime)
        observe(canDrawOverlaysState.stateFlow, *runtime)
        observe(sdpRuntimeFeatureCoordinator.statusFlow.map { Triple(it.mode, it.connected, it.switching) }, *runtime)
        observe(FocusModeEngine.focusFlow, RefreshScope.FOCUS, RefreshScope.DAILY_RHYTHM, RefreshScope.TILES)
        observe(FocusModeEngine.allRulesFlow, RefreshScope.FOCUS, RefreshScope.TILES)
        observe(combine(scheduleClock, FocusModeEngine.activeSessionFlow, FocusModeEngine.enabledRulesFlow) { _, session, rules ->
            focusAccess(session, rules, System.currentTimeMillis(), ZoneId.systemDefault())
        }, RefreshScope.FOCUS, RefreshScope.TILES)
        observe(SleepModeEngine.configFlow, RefreshScope.SLEEP, RefreshScope.TILES)
        // Reuse Android's clock broadcasts. Only window/lock transitions invalidate the view.
        observe(scheduleClock.map {
            val config = SleepModeEngine.configFlow.value
            val now = System.currentTimeMillis()
            SleepGuardWidgetPolicy.evaluate(
                now, ZoneId.systemDefault(), SleepModeEngine.isActiveNow(now), config.activeEndEpochMs,
                SleepModeEngine.isLockedNow(now), config.reminderEnabled, config.reminderMinuteOfDay,
                config.autoExitMinuteOfDay, false, 0, null,
            ).let { state -> Triple(state.mode, state.isScheduleLocked, state.nextTargetBedtimeEpochMs) }
        }, RefreshScope.SLEEP, RefreshScope.TILES)
    }
}
