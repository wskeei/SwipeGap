package io.github.wskeei.swipegap.service

import io.github.wskeei.swipegap.widget.WidgetRefreshCoordinator
import io.github.wskeei.swipegap.widget.RefreshScope
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.R
import android.content.Intent
import android.graphics.PixelFormat
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import io.github.wskeei.swipegap.a11y.A11yRuleEngine
import io.github.wskeei.swipegap.a11y.InterventionExecutor
import io.github.wskeei.swipegap.policy.InterventionVerdict
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.util.LogUtils
import io.github.wskeei.swipegap.a11y.UsageGuardEngine
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageGuardRecordRepository
import io.github.wskeei.swipegap.data.UsageGuardRecordRepository.SubmitRequestResult
import io.github.wskeei.swipegap.data.UsageGuardTag
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassButtonHaptic
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.ui.component.OverlayDailyCountText
import io.github.wskeei.swipegap.ui.component.OverlayAppIdentityHeader
import io.github.wskeei.swipegap.ui.component.OverlayDesignPolicy
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.OverlayMessageBanner
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.SelfControlElapsedCard
import io.github.wskeei.swipegap.ui.component.UsageDurationRatioFeedback
import io.github.wskeei.swipegap.ui.component.UsageRequestRhythmPresentation
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveContainer
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningContainer
import io.github.wskeei.swipegap.ui.style.AppTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.SwipeGapHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy
import io.github.wskeei.swipegap.util.SelfControlInsightWindowPolicy
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.UsageGuardQuotaPolicy
import io.github.wskeei.swipegap.util.UsageGuardRequestWindowPolicy
import io.github.wskeei.swipegap.util.UsageGuardUiStatePolicy
import io.github.wskeei.swipegap.data.formatScheduleTimeRange
import io.github.wskeei.swipegap.data.formatWeekdays
import io.github.wskeei.swipegap.data.parseWeekdays
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.time.ZoneId

internal val USAGE_GUARD_REQUEST_OVERLAY_FLAGS =
    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
        WindowManager.LayoutParams.FLAG_SECURE

internal val USAGE_GUARD_REQUEST_OVERLAY_SOFT_INPUT_MODE =
    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE

sealed interface UsageRequestDatasetState {
    data object Loading : UsageRequestDatasetState
    data class Ready(val data: SelfControlIntervalRepository.UsageRequestOverlayData) : UsageRequestDatasetState
    data object Unavailable : UsageRequestDatasetState
}

class UsageGuardRequestOverlayService : LifecycleService(), SavedStateRegistryOwner {
    companion object {
        const val EXTRA_TARGET_KEY = "targetKey"
        const val EXTRA_REQUEST_SOURCE = "requestSource"
        const val EXTRA_DAILY_MAX_REQUESTS = "dailyMaxRequests"
        const val EXTRA_DAILY_MAX_MINUTES = "dailyMaxMinutes"
        const val EXTRA_RULE_SUBS_ID = "ruleSubsId"
        const val EXTRA_RULE_APP_ID = "ruleAppId"
        const val EXTRA_RULE_GROUP_KEY = "ruleGroupKey"
        const val EXTRA_RULE_GROUP_NAME = "ruleGroupName"
    }

    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private var view: ComposeView? = null
    private var launchToken: Long = 0L
    private var layoutParams: WindowManager.LayoutParams? = null
    private val blurController = LiquidGlassOverlayBlurController()

    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry = savedStateRegistryController.savedStateRegistry

    private var targetKey = ""
    private var ruleKey: Triple<Long, String, Int>? = null
    private var isRuleRequest by mutableStateOf(false)
    private var appId: String = ""
    private var appName: String = ""
    private var grantMode: Int = UsageGuardPolicy.GRANT_MODE_RESUMABLE
    private var quotaStatus by mutableStateOf<UsageGuardQuotaPolicy.QuotaStatus?>(null)
    private var quotaWindow: UsageGuardQuotaPolicy.DayWindow? = null
    private var datasetState by mutableStateOf<UsageRequestDatasetState>(UsageRequestDatasetState.Loading)
    private var selectedWindow by mutableStateOf(SelfControlInsightWindowPolicy.Window.LAST_24_HOURS)
    private var selectedMetric by mutableStateOf(SelfControlInsightWindowPolicy.Metric.INTERVAL)
    private var nowEpochMs by mutableLongStateOf(System.currentTimeMillis())
    private var isSubmitting by mutableStateOf(false)
    private var submitError by mutableStateOf<String?>(null)
    private val cancelHandled = AtomicBoolean(false)
    private var tickerJob: Job? = null
    private var triggerCountJob: Job? = null
    private var ruleTriggerCount by mutableStateOf<Long?>(null)

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performAttach()
        savedStateRegistryController.performRestore(null)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (view != null) return START_NOT_STICKY
        launchToken = intent?.getLongExtra(InterventionExecutor.EXTRA_LAUNCH_TOKEN, 0L) ?: 0L
        appId = intent?.getStringExtra("appId").orEmpty()
        targetKey = intent?.getStringExtra(EXTRA_TARGET_KEY).orEmpty().ifBlank { appId }
        ruleKey = null
        isRuleRequest = false
        if (intent?.getIntExtra(EXTRA_REQUEST_SOURCE, 0) == UsageGuardPolicy.REQUEST_SOURCE_RULE) {
            isRuleRequest = true
            ruleKey = Triple(
                intent.getLongExtra(EXTRA_RULE_SUBS_ID, 0),
                intent.getStringExtra(EXTRA_RULE_APP_ID).orEmpty(),
                intent.getIntExtra(EXTRA_RULE_GROUP_KEY, 0),
            )
        }
        val expectedKey = ruleKey?.let { UsageGuardPolicy.ruleTargetKey(it.first, it.second, it.third) } ?: appId
        if (appId.isBlank() || targetKey != expectedKey) {
            stopSelf()
            return START_NOT_STICKY
        }
        appName = intent?.getStringExtra("appName").orEmpty().ifBlank { appId }
        grantMode = intent?.getIntExtra("grantMode", UsageGuardPolicy.GRANT_MODE_RESUMABLE)
            ?: UsageGuardPolicy.GRANT_MODE_RESUMABLE
        quotaStatus = null
        quotaWindow = null
        datasetState = UsageRequestDatasetState.Loading
        selectedWindow = SelfControlInsightWindowPolicy.Window.LAST_24_HOURS
        selectedMetric = SelfControlInsightWindowPolicy.Metric.INTERVAL
        nowEpochMs = System.currentTimeMillis()
        isSubmitting = false
        submitError = null
        cancelHandled.set(false)
        if (showOverlay()) {
            startTicker()
            loadElapsedState()
        }
        return START_NOT_STICKY
    }

    private fun refreshQuotaForLocalDay(now: Long) {
        val zone = ZoneId.systemDefault()
        if (quotaWindow?.covers(now, zone) == true) return
        val window = UsageGuardQuotaPolicy.dayWindow(now, zone)
        quotaWindow = window
        quotaStatus = null
        val key = targetKey
        val activeRule = ruleKey
        val activeAppId = appId
        triggerCountJob?.cancel()
        ruleTriggerCount = null
        if (activeRule != null) {
            // Action logging is asynchronous. Observe the committed count, never add a speculative hit.
            triggerCountJob = lifecycleScope.launch {
                DbSet.actionLogDao.observeExecutedGroupCount(
                    startAt = window.start,
                    endAt = window.end,
                    subsId = activeRule.first,
                    appId = activeAppId,
                    groupType = if (activeRule.second.isEmpty()) SubsConfig.GlobalGroupType else SubsConfig.AppGroupType,
                    groupKey = activeRule.third,
                ).catch { ruleTriggerCount = null }.collect { count ->
                    ruleTriggerCount = count.takeIf { it > 0 }
                }
            }
        }
        lifecycleScope.launch {
            val status = runCatching {
                withContext(Dispatchers.IO) {
                    val settings = storeFlow.value
                    val limit = if (activeRule != null) {
                        val config = DbSet.ruleUsageRequestConfigDao.get(
                            activeRule.first,
                            activeRule.second,
                            activeRule.third,
                        )
                        UsageGuardQuotaPolicy.effectiveLimit(
                            config?.dailyMaxRequests,
                            config?.dailyMaxMinutes,
                            null,
                            null,
                        )
                    } else {
                        val profile = DbSet.usageGuardAppProfileDao.getByAppId(activeAppId)
                        UsageGuardQuotaPolicy.effectiveLimit(
                            profile?.dailyMaxRequests,
                            profile?.dailyMaxMinutes,
                            settings.usageGuardDefaultDailyMaxRequests,
                            settings.usageGuardDefaultDailyMaxMinutes,
                        )
                    }
                    UsageGuardRecordRepository.loadQuotaStatus(
                        targetKey = key,
                        quotaLimit = limit,
                        nowEpochMs = now,
                        zoneId = zone,
                    )
                }
            }.getOrNull()
            if (quotaWindow === window && targetKey == key && status != null) {
                quotaStatus = status
            }
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = lifecycleScope.launch {
            while (isActive) {
                nowEpochMs = System.currentTimeMillis()
                refreshQuotaForLocalDay(nowEpochMs)
                delay(1_000L)
            }
        }
    }

    private fun loadElapsedState() {
        lifecycleScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    SelfControlIntervalRepository.fromDb().loadUsageRequestOverlayData(
                        appId = targetKey,
                        insightAnchorAt = System.currentTimeMillis(),
                    )
                }
            }
            result.onSuccess { overlay ->
                datasetState = UsageRequestDatasetState.Ready(overlay)
            }.onFailure {
                datasetState = UsageRequestDatasetState.Unavailable
            }
        }
    }

    private fun elapsedStateFor(
        state: UsageRequestDatasetState,
        nowEpochMs: Long,
    ): SelfControlElapsedPolicy.ElapsedState = when (state) {
        UsageRequestDatasetState.Loading -> SelfControlElapsedPolicy.ElapsedState.Loading
        UsageRequestDatasetState.Unavailable -> SelfControlElapsedPolicy.ElapsedState.Unavailable
        is UsageRequestDatasetState.Ready -> when (state.data.anchorStatus) {
            SelfControlIntervalRepository.UsageGapAnchorStatus.NoPreviousRequest ->
                SelfControlElapsedPolicy.ElapsedState.NoHistory

            SelfControlIntervalRepository.UsageGapAnchorStatus.Available -> {
                val anchorAt = state.data.previousLastUsageEndedAt
                if (anchorAt == null || anchorAt > nowEpochMs) {
                    SelfControlElapsedPolicy.ElapsedState.Unavailable
                } else {
                    SelfControlElapsedPolicy.ElapsedState.Running(
                        anchorAtEpochMs = anchorAt,
                        firstOccurrence = false,
                    )
                }
            }

            SelfControlIntervalRepository.UsageGapAnchorStatus.MissingActualEnd ->
                SelfControlElapsedPolicy.ElapsedState.MissingActualEnd
        }
    }

    private fun showOverlay(): Boolean {
        if (view != null) return false

        view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@UsageGuardRequestOverlayService)
            setViewTreeSavedStateRegistryOwner(this@UsageGuardRequestOverlayService)
            setContent {
                AppTheme {
                    val tags by remember { DbSet.usageGuardTagDao.queryAll() }
                        .collectAsState(initial = emptyList())
                    val settings by storeFlow.collectAsState()
                    val isWindowBlurActive by blurController.isWindowBlurActiveFlow.collectAsState()
                    val profiles by UsageGuardEngine.appProfilesFlow.collectAsState()
                    val profile = remember(profiles, appId) { profiles.firstOrNull { it.appId == appId } }
                    val windows = remember(profile?.allowedRequestWindowsJson) { profile?.allowedRequestWindows.orEmpty() }
                    val zone = ZoneId.systemDefault()
                    val liveWindowStatus = remember(
                        isRuleRequest, profile?.requestWindowMode, windows,
                        settings.usageGuardDefaultAllowedRequestWindows, nowEpochMs / 60_000L, zone,
                    ) {
                        if (isRuleRequest) null else UsageGuardRequestWindowPolicy.evaluate(
                            appMode = profile?.requestWindowMode ?: UsageGuardRequestWindowPolicy.WINDOW_MODE_FOLLOW_DEFAULT,
                            appWindows = windows,
                            defaultWindows = settings.usageGuardDefaultAllowedRequestWindows,
                            nowEpochMs = nowEpochMs,
                            zoneId = zone,
                        )
                    }
                    UsageGuardRequestContent(
                        appId = appId,
                        appName = appName,
                        isRuleRequest = isRuleRequest,
                        ruleTriggerCount = ruleTriggerCount,
                        quotaStatus = quotaStatus,
                        windowStatus = liveWindowStatus,
                        tags = tags,
                        grantMode = grantMode,
                        minReasonLength = settings.usageGuardMinReasonLength,
                        elapsedState = elapsedStateFor(datasetState, nowEpochMs),
                        rhythmData = (datasetState as? UsageRequestDatasetState.Ready)?.data,
                        samples = (datasetState as? UsageRequestDatasetState.Ready)?.data?.samples.orEmpty(),
                        insightAnchorAt = (datasetState as? UsageRequestDatasetState.Ready)?.data?.insightAnchorAt,
                        selectedWindow = selectedWindow,
                        onWindowSelected = { selectedWindow = it },
                        selectedMetric = selectedMetric,
                        onMetricSelected = { selectedMetric = it },
                        nowEpochMs = nowEpochMs,
                        supportsUsageRatio = true,
                        durationOptions = UsageGuardUiStatePolicy.normalizeDurationOptions(
                            settings.usageGuardDurationOptionsMinutes,
                        ),
                        isWindowBlurActive = isWindowBlurActive,
                        onAddTag = { name, existing ->
                            lifecycleScope.launch(Dispatchers.IO) {
                                addCustomTag(name, existing)
                            }
                        },
                        isSubmitting = isSubmitting,
                        submitError = submitError,
                        onSubmit = { selectedTags, reason, requestedDurationMinutes ->
                            if (!isSubmitting && !cancelHandled.get()) {
                                isSubmitting = true
                                submitError = null
                                appScope.launch {
                                    val result = runCatching {
                                        withContext(Dispatchers.IO) {
                                            val now = System.currentTimeMillis()
                                            UsageGuardRecordRepository.submitConfiguredRequest(
                                                ruleKey = ruleKey,
                                                record = UsageGuardRecord(
                                                    appId = appId,
                                                    targetKey = targetKey,
                                                    appName = appName,
                                                    tagNames = selectedTags,
                                                    reasonText = reason.trim(),
                                                    grantMode = grantMode,
                                                    requestedDurationMinutes = requestedDurationMinutes,
                                                    requestedAt = now,
                                                    grantedAt = now,
                                                    expiresAt = now + requestedDurationMinutes.toLong() * 60_000L,
                                                ),
                                                replacedAt = now,
                                            )
                                        }
                                    }
                                    withContext(Dispatchers.Main) {
                                        result.onSuccess { submission ->
                                            when (submission) {
                                                is SubmitRequestResult.OutsideAllowedWindow -> {
                                                    isSubmitting = false
                                                    // Use the live clock and configuration; a denial is not permanent.
                                                    nowEpochMs = System.currentTimeMillis()
                                                    submitError = null
                                                    return@onSuccess
                                                }
                                                is SubmitRequestResult.QuotaExceeded -> {
                                                    isSubmitting = false
                                                    quotaStatus = submission.status
                                                    submitError = if (submission.status.isExhausted) {
                                                        null
                                                    } else {
                                                        app.getString(
                                                            R.string.i18n_overlay_usage_quota_remaining,
                                                            submission.status.remainingMinutes ?: 0,
                                                        )
                                                    }
                                                    return@onSuccess
                                                }
                                                is SubmitRequestResult.Accepted -> {
                                                    WidgetRefreshCoordinator.requestRefresh(RefreshScope.DAILY_RHYTHM, RefreshScope.PAUSE_ANCHOR)
                                                    UsageGuardEngine.onRequestGranted(targetKey, appId)
                                                    stopSelf()
                                                }
                                            }
                                        }.onFailure {
                                            isSubmitting = false
                                            submitError = app.getString(R.string.i18n_overlay_could_not_save_this_request_try_again_later)
                                        }
                                    }
                                }
                            }
                        },
                        onCancel = { voluntaryResist ->
                            if (isSubmitting || !cancelHandled.compareAndSet(false, true)) return@UsageGuardRequestContent
                            val cancelAppId = targetKey
                            val cancelAppName = appName
                            val cancelledAt = System.currentTimeMillis()
                            if (cancelAppId.isNotBlank()) {
                                // Record resisted open separately without creating UsageGuardRecord
                                // or resetting the previous usage gap anchor.
                                appScope.launch(Dispatchers.IO) {
                                    runCatching {
                                        SelfControlIntervalRepository.fromDb().recordIntercept(
                                            descriptor = SelfControlIntervalRepository.AttemptDescriptor(
                                                eventKey = SelfControlElapsedPolicy.usageGuardCancelledEventKey(cancelAppId),
                                                eventKind = SelfControlAttempt.KIND_USAGE_GUARD_CANCELLED,
                                                subjectId = cancelAppId,
                                                subjectLabel = cancelAppName.ifBlank { cancelAppId },
                                            ),
                                            occurredAt = cancelledAt,
                                        )
                                    }.onFailure { error ->
                                        LogUtils.d("usage guard cancel record failed", error::class.java.simpleName)
                                    }
                                }
                            }
                            val homeSucceeded = if (!isRuleRequest) {
                                A11yRuleEngine.performActionHome()
                            } else {
                                false
                            }
                            if (voluntaryResist && cancelAppId.isNotBlank()) {
                                UsageGuardEngine.recordRequestResisted(
                                    targetKey = cancelAppId,
                                    displayLabel = cancelAppName.ifBlank { cancelAppId },
                                    isRuleTarget = isRuleRequest,
                                    occurredAt = cancelledAt,
                                    allowOverlay = isRuleRequest || homeSucceeded,
                                )
                            }
                            stopSelf()
                        },
                    )
                }
            }
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            USAGE_GUARD_REQUEST_OVERLAY_FLAGS,
            PixelFormat.OPAQUE,
        ).apply {
            coverDisplayEdges()
            softInputMode = USAGE_GUARD_REQUEST_OVERLAY_SOFT_INPUT_MODE
        }
        blurController.applyToParams(this, windowManager, params)
        layoutParams = params
        runCatching { windowManager.addView(view, params) }.onSuccess {
            blurController.attachListener(this, windowManager, { view }, { layoutParams })
            SwipeGapHaptics.playOverlayCue(this)
        }.onFailure { error ->
            blurController.detach(windowManager)
            view?.let { runCatching { windowManager.removeViewImmediate(it) } }
            view = null
            layoutParams = null
            LogUtils.d("usage guard request overlay mount rejected", error::class.java.simpleName)
            InterventionExecutor.release(InterventionVerdict.Request, launchToken, mountFailed = true)
            UsageGuardEngine.onOverlayMountFailed("request", targetKey)
            stopSelf()
        }
        return view != null
    }

    private suspend fun addCustomTag(name: String, existing: List<UsageGuardTag>) {
        val normalized = name.trim()
        if (normalized.isBlank()) return
        val duplicated = existing.any { it.name.equals(normalized, ignoreCase = true) }
        if (duplicated) return
        DbSet.usageGuardTagDao.insert(
            UsageGuardTag(name = normalized, isPreset = false),
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        val token = launchToken
        launchToken = 0L
        InterventionExecutor.release(InterventionVerdict.Request, token)
        tickerJob?.cancel()
        blurController.detach(windowManager)
        view?.let { runCatching { windowManager.removeView(it) } }
        view = null
        layoutParams = null
        UsageGuardEngine.onRequestOverlayStopped(targetKey.ifBlank { null }, appId)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun rememberImeAwareBringIntoViewModifier(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    var isFocused by remember { mutableStateOf(false) }
    val imeVisible = WindowInsets.isImeVisible
    LaunchedEffect(isFocused, imeVisible) {
        if (isFocused) requester.bringIntoView()
    }
    return Modifier
        .bringIntoViewRequester(requester)
        .onFocusChanged { isFocused = it.isFocused }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsageGuardRequestContent(
    appId: String,
    appName: String,
    isRuleRequest: Boolean = false,
    ruleTriggerCount: Long? = null,
    quotaStatus: UsageGuardQuotaPolicy.QuotaStatus? = null,
    windowStatus: UsageGuardRequestWindowPolicy.WindowStatus? = null,
    tags: List<UsageGuardTag>,
    grantMode: Int,
    minReasonLength: Int,
    elapsedState: SelfControlElapsedPolicy.ElapsedState,
    rhythmData: SelfControlIntervalRepository.UsageRequestOverlayData?,
    samples: List<SelfControlInsightWindowPolicy.IntervalSample>,
    insightAnchorAt: Long?,
    selectedWindow: SelfControlInsightWindowPolicy.Window,
    onWindowSelected: (SelfControlInsightWindowPolicy.Window) -> Unit,
    selectedMetric: SelfControlInsightWindowPolicy.Metric,
    onMetricSelected: (SelfControlInsightWindowPolicy.Metric) -> Unit,
    nowEpochMs: Long,
    supportsUsageRatio: Boolean,
    durationOptions: List<Int>,
    isWindowBlurActive: Boolean = false,
    onAddTag: (String, List<UsageGuardTag>) -> Unit,
    isSubmitting: Boolean,
    submitError: String?,
    onSubmit: (List<String>, String, Int) -> Unit,
    onCancel: (voluntaryResist: Boolean) -> Unit,
) {
    val remainingMinutes = quotaStatus?.remainingMinutes
    val availableDurations = remember(durationOptions, remainingMinutes) {
        UsageGuardQuotaPolicy.availableQuickDurations(durationOptions, remainingMinutes)
    }
    var selectedTags by remember { mutableStateOf(setOf<String>()) }
    var reasonText by remember { mutableStateOf("") }
    var selectedDuration by remember(durationOptions) { mutableStateOf(durationOptions.firstOrNull() ?: 10) }
    var customMinutesText by remember { mutableStateOf("") }
    var newTagText by remember { mutableStateOf("") }
    var showAddTagEditor by remember { mutableStateOf(false) }
    var showCustomDuration by remember { mutableStateOf(false) }

    LaunchedEffect(availableDurations) {
        if (availableDurations.isNotEmpty() && selectedDuration !in availableDurations) {
            selectedDuration = availableDurations.first()
        }
    }

    var reasonError by remember { mutableStateOf<String?>(null) }
    var durationError by remember { mutableStateOf<String?>(null) }
    var tagsError by remember { mutableStateOf<String?>(null) }
    val formScrollState = rememberScrollState()
    val coroutineScope = rememberCoroutineScope()
    val view = LocalView.current
    val a11y = LocalLiquidGlassAccessibility.current
    val cs = MaterialTheme.colorScheme

    val newTagInputModifier = rememberImeAwareBringIntoViewModifier()
    val reasonInputModifier = rememberImeAwareBringIntoViewModifier()
    val customDurationInputModifier = rememberImeAwareBringIntoViewModifier()

    val effectiveRequestedDurationMinutes = if (showCustomDuration) {
        customMinutesText.toIntOrNull()?.takeIf { it > 0 }
    } else {
        selectedDuration
    }
    val rhythmHistory = remember(
        rhythmData?.insightAnchorAt,
        rhythmData?.samples,
    ) {
        UsageRequestRhythmPresentation.historicalStats(
            data = rhythmData,
            fallbackNowEpochMs = nowEpochMs,
        )
    }
    // Only the elapsed timer needs second-level updates. The feedback card uses a
    // stable sample but responds immediately when the duration or chart window changes.
    val previewTime = UsageRequestRhythmPresentation.previewTime(rhythmData?.insightAnchorAt, nowEpochMs)
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val rhythmPresentation = remember(
        rhythmData, previewTime, effectiveRequestedDurationMinutes, selectedWindow, rhythmHistory, configuration,
    ) {
        UsageRequestRhythmPresentation.from(
            data = rhythmData,
            nowEpochMs = previewTime,
            requestedDurationMinutes = effectiveRequestedDurationMinutes ?: 0,
            selectedWindow = selectedWindow,
            cachedHistory = rhythmHistory,
        )
    }
    val reasonProgress = OverlayDesignPolicy.reasonProgress(
        reasonText = reasonText,
        minLength = minReasonLength,
    )
    val animatedReasonFraction by animateFloatAsState(
        targetValue = reasonProgress.fraction,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "reason_progress",
    )

    val isStrictMode = grantMode == UsageGuardPolicy.GRANT_MODE_STRICT
    val isWindowBlocked = windowStatus != null && !windowStatus.isAllowed
    val isQuotaExhausted = quotaStatus?.isExhausted == true
    val (modeBadgeBg, modeBadgeFg) = when {
        isWindowBlocked -> overlaySemanticWarningContainer()
        isQuotaExhausted -> overlaySemanticWarningContainer()
        isStrictMode -> overlaySemanticWarningContainer()
        else -> cs.primaryContainer to cs.onPrimaryContainer
    }
    val headerBadgeText = when {
        isWindowBlocked -> app.getString(R.string.i18n_overlay_usage_window_blocked_badge)
        isQuotaExhausted -> app.getString(R.string.i18n_overlay_usage_quota_exhausted)
        isRuleRequest -> app.getString(R.string.i18n_overlay_rule_request_badge)
        isStrictMode -> app.getString(R.string.i18n_overlay_strict_mode)
        else -> app.getString(R.string.i18n_overlay_normal_mode)
    }
    val headerSubtitle = when {
        isWindowBlocked -> {
            val next = windowStatus?.nextAllowedAtEpochMs?.let {
                formatOverlayNextAllowedTime(it, nowEpochMs)
            }
            if (next != null) {
                app.getString(R.string.i18n_overlay_usage_window_next_open, next)
            } else {
                app.getString(R.string.i18n_overlay_usage_window_always_blocked_title)
            }
        }
        isQuotaExhausted -> app.getString(R.string.i18n_overlay_usage_quota_reset_tomorrow)
        isRuleRequest -> app.getString(R.string.i18n_overlay_rule_request_subtitle)
        isStrictMode -> app.getString(R.string.i18n_overlay_usage_request_request_again_after_leaving)
        else -> app.getString(R.string.i18n_overlay_usage_request_you_can_return_before_time_expires)
    }
    val inlineValidationHint = tagsError ?: reasonError ?: durationError

    LiquidGlassOverlayBackdrop(
        isWindowBlurActive = isWindowBlurActive,
        accentColor = when {
            isWindowBlocked -> overlaySemanticWarningColor()
            isQuotaExhausted -> overlaySemanticWarningColor()
            isStrictMode -> cs.secondary
            else -> cs.primary
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.displayCutout)
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(formScrollState)
                .padding(horizontal = 16.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LiquidGlassOverlayCard(maxWidth = 560.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Header: App / Rule Identity + Mode or Quota Badge
                    OverlayAppIdentityHeader(
                        title = appName.ifBlank { app.getString(R.string.i18n_overlay_protected_app) },
                        badgeText = headerBadgeText,
                        appId = appId.takeIf { it.isNotBlank() },
                        fallbackIcon = PerfIcon.Mindful,
                        subtitle = headerSubtitle,
                        badgeContainerColor = modeBadgeBg,
                        badgeContentColor = modeBadgeFg,
                        badgeIcon = when {
                            isQuotaExhausted -> PerfIcon.Lock
                            isStrictMode -> PerfIcon.Lock
                            else -> PerfIcon.Schedule
                        },
                    )

                    if (isRuleRequest && ruleTriggerCount != null) {
                        OverlayDailyCountText(app.getString(R.string.i18n_overlay_today_group_triggers, ruleTriggerCount))
                    }

                    // Compact Elapsed Hero + Expandable 30-day Trend Card
                    SelfControlElapsedCard(
                        context = SelfControlElapsedPolicy.Context.USAGE_REQUEST,
                        state = elapsedState,
                        samples = samples,
                        insightAnchorAt = insightAnchorAt,
                        selectedWindow = selectedWindow,
                        onWindowSelected = onWindowSelected,
                        selectedMetric = selectedMetric,
                        onMetricSelected = onMetricSelected,
                        supportsUsageRatio = supportsUsageRatio,
                        currentReference = null,
                        nowEpochMs = nowEpochMs,
                        defaultInsightExpanded = false,
                    )

                    // Allowed Window Status Strip (when restricted but currently open)
                    if (windowStatus != null && windowStatus.isRestricted && windowStatus.isAllowed) {
                        windowStatus.activeWindow?.let { active ->
                            val (posBg, posFg) = overlaySemanticPositiveContainer()
                            OverlayMessageBanner(
                                text = app.getString(
                                    R.string.i18n_overlay_usage_window_open_pill,
                                    formatScheduleTimeRange(active.startTime, active.endTime),
                                ),
                                containerColor = posBg,
                                contentColor = posFg,
                                leadingIcon = PerfIcon.Schedule,
                            )
                        }
                    }

                    // Daily Quota Status Strip (when count or total-minute cap is configured)
                    if (!isWindowBlocked && quotaStatus != null && quotaStatus.limit.hasAnyLimit) {
                        UsageQuotaStatusPanel(quotaStatus = quotaStatus)
                    }

                    if (isWindowBlocked && windowStatus != null) {
                        UsageWindowBlockedPanel(
                            windowStatus = windowStatus,
                            nowEpochMs = nowEpochMs,
                            onDismiss = { onCancel(false) },
                        )
                    } else if (quotaStatus != null && quotaStatus.isExhausted) {
                        UsageQuotaExhaustedPanel(
                            quotaStatus = quotaStatus,
                            isRuleRequest = isRuleRequest,
                            onDismiss = { onCancel(false) },
                        )
                    } else {

                    // Section 1: Purpose Tags
                    OverlayInsetPanel(
                        padding = 14.dp,
                        accentBorderColor = if (tagsError != null) cs.error.copy(alpha = 0.7f) else null,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(app.getString(R.string.i18n_overlay_choose_tags), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text(
                                    text = if (selectedTags.isEmpty()) app.getString(R.string.i18n_overlay_required) else app.getString(R.string.i18n_overlay_selected, selectedTags.size.toString()),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selectedTags.isEmpty()) cs.onSurfaceVariant else cs.primary,
                                    maxLines = 1,
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                tags.forEach { tag ->
                                    LiquidGlassChip(
                                        label = tag.displayName,
                                        selected = selectedTags.contains(tag.name),
                                        enabled = !isSubmitting,
                                        onClick = {
                                            tagsError = null
                                            selectedTags = if (selectedTags.contains(tag.name)) {
                                                selectedTags - tag.name
                                            } else {
                                                selectedTags + tag.name
                                            }
                                        },
                                    )
                                }
                                LiquidGlassChip(
                                    label = if (showAddTagEditor) app.getString(R.string.i18n_overlay_collapse) else app.getString(R.string.i18n_overlay_new_tag),
                                    selected = showAddTagEditor,
                                    enabled = !isSubmitting,
                                    leadingIcon = {
                                        PerfIcon(
                                            imageVector = if (showAddTagEditor) PerfIcon.Close else PerfIcon.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    },
                                    onClick = { showAddTagEditor = !showAddTagEditor },
                                )
                            }

                            AnimatedVisibility(visible = showAddTagEditor) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    LiquidGlassTextField(
                                        value = newTagText,
                                        onValueChange = { newTagText = it },
                                        modifier = Modifier
                                            .weight(1f)
                                            .then(newTagInputModifier),
                                        label = { Text(app.getString(R.string.i18n_overlay_add_tag)) },
                                        singleLine = true,
                                        enabled = !isSubmitting,
                                    )
                                    LiquidGlassButton(
                                        enabled = !isSubmitting && newTagText.isNotBlank(),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                                        onClick = {
                                            val canonical = OverlayDesignPolicy.resolveCanonicalTagName(
                                                rawInput = newTagText,
                                                existingTagNames = tags.map { it.name },
                                            ) ?: return@LiquidGlassButton
                                            onAddTag(canonical, tags)
                                            selectedTags = selectedTags + canonical
                                            tagsError = null
                                            newTagText = ""
                                            showAddTagEditor = false
                                        },
                                    ) {
                                        Text(app.getString(R.string.i18n_overlay_add))
                                    }
                                }
                            }

                            tagsError?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.error,
                                )
                            }
                        }
                    }

                    // Section 2: Reason Input with Live Character Progress
                    OverlayInsetPanel(
                        padding = 14.dp,
                        accentBorderColor = if (reasonError != null) cs.error.copy(alpha = 0.7f) else null,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = app.getString(R.string.i18n_overlay_why_open_this_app),
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                val (statusBg, statusFg) = if (reasonProgress.satisfied) {
                                    overlaySemanticPositiveContainer()
                                } else {
                                    cs.surfaceContainerHighest to cs.onSurfaceVariant
                                }
                                OverlayStatusPill(
                                    text = if (reasonProgress.satisfied) {
                                        app.getString(R.string.i18n_overlay_characters_requirement_met, reasonProgress.trimmedLength.toString())
                                    } else {
                                        app.getString(R.string.i18n_overlay_characters_still_needed, reasonProgress.remaining.toString())
                                    },
                                    containerColor = statusBg,
                                    contentColor = statusFg,
                                    leadingIcon = if (reasonProgress.satisfied) PerfIcon.Check else null,
                                    maxLines = 2,
                                )
                            }

                            LiquidGlassTextField(
                                value = reasonText,
                                onValueChange = {
                                    reasonError = null
                                    reasonText = it
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(reasonInputModifier),
                                label = { Text(app.getString(R.string.i18n_overlay_request_reason)) },
                                placeholder = { Text(app.getString(R.string.i18n_overlay_describe_what_you_want_to_do)) },
                                isError = reasonError != null,
                                singleLine = false,
                                minLines = 3,
                                enabled = !isSubmitting,
                            )

                            // Subtle live completion progress bar
                            if (minReasonLength > 0) {
                                val completionTint = if (reasonProgress.satisfied) overlaySemanticPositiveColor() else cs.primary
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(CircleShape)
                                        .background(cs.surfaceContainerHighest)
                                        .drawBehind {
                                            val width = size.width * animatedReasonFraction.coerceIn(0f, 1f)
                                            val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                                            val radius = minOf(width, size.height) / 2f
                                            drawRoundRect(completionTint, Offset(left, 0f), Size(width, size.height), CornerRadius(radius))
                                        },
                                )
                            }

                            reasonError?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.error,
                                )
                            }
                        }
                    }

                    // Section 3: Duration Picker + Inline Custom Input + Live Rhythm Feedback
                    OverlayInsetPanel(
                        padding = 14.dp,
                        accentBorderColor = if (durationError != null) cs.error.copy(alpha = 0.7f) else null,
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(app.getString(R.string.i18n_overlay_requested_time), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                effectiveRequestedDurationMinutes?.let { minutes ->
                                    Text(
                                        text = app.getString(R.string.i18n_overlay_min, minutes.toString()),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = cs.primary,
                                        maxLines = 1,
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                availableDurations.forEach { minutes ->
                                    val isRemainingCapChip = remainingMinutes != null &&
                                        minutes == remainingMinutes &&
                                        minutes !in durationOptions
                                    LiquidGlassChip(
                                        label = if (isRemainingCapChip) {
                                            app.getString(R.string.i18n_overlay_usage_quota_remaining_chip, minutes)
                                        } else {
                                            app.getString(R.string.i18n_overlay_duration_minutes_compact, minutes.toString())
                                        },
                                        selected = selectedDuration == minutes && !showCustomDuration,
                                        enabled = !isSubmitting,
                                        onClick = {
                                            durationError = null
                                            selectedDuration = minutes
                                            customMinutesText = ""
                                            showCustomDuration = false
                                        },
                                    )
                                }
                                LiquidGlassChip(
                                    label = app.getString(R.string.i18n_overlay_custom),
                                    selected = showCustomDuration,
                                    enabled = !isSubmitting,
                                    leadingIcon = {
                                        PerfIcon(
                                            imageVector = PerfIcon.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    },
                                    onClick = {
                                        durationError = null
                                        showCustomDuration = !showCustomDuration
                                    },
                                )
                            }

                            AnimatedVisibility(visible = showCustomDuration) {
                                LiquidGlassTextField(
                                    value = customMinutesText,
                                    onValueChange = {
                                        durationError = null
                                        customMinutesText = OverlayDesignPolicy.sanitizeCustomMinutesInput(it)
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(customDurationInputModifier),
                                    label = { Text(app.getString(R.string.i18n_overlay_custom_duration_minutes)) },
                                    placeholder = { Text(app.getString(R.string.i18n_overlay_for_example_15)) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    isError = durationError != null,
                                    enabled = !isSubmitting,
                                )
                            }

                            durationError?.let {
                                Text(
                                    text = it,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.error,
                                )
                            }
                        }
                    }

                    // Live Rhythm Ratio Feedback
                    UsageDurationRatioFeedback(
                        presentation = rhythmPresentation,
                    )

                    // Inline validation or submission error banner near the submit button
                    (submitError ?: inlineValidationHint)?.let { errorMessage ->
                        OverlayMessageBanner(
                            text = errorMessage,
                            containerColor = cs.errorContainer,
                            contentColor = cs.onErrorContainer,
                            leadingIcon = PerfIcon.WarningAmber,
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Action Buttons
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LiquidGlassButton(
                            enabled = !isSubmitting,
                            hapticStyle = LiquidGlassButtonHaptic.NONE,
                            onClick = {
                                val requestedDurationMinutes = if (showCustomDuration) {
                                    customMinutesText.toIntOrNull() ?: 0
                                } else {
                                    selectedDuration
                                }
                                val validation = UsageGuardPolicy.validateRequest(
                                    selectedTags = selectedTags.toList(),
                                    reason = reasonText,
                                    minReasonLength = minReasonLength,
                                    requestedDurationMinutes = requestedDurationMinutes,
                                )
                                val quotaDurationError = if (validation.accepted && quotaStatus != null) {
                                    when (val check = UsageGuardQuotaPolicy.checkRequestedDuration(requestedDurationMinutes, quotaStatus)) {
                                        UsageGuardQuotaPolicy.DurationQuotaCheck.Allowed -> null
                                        is UsageGuardQuotaPolicy.DurationQuotaCheck.QuotaExhausted ->
                                            app.getString(R.string.i18n_overlay_usage_quota_exhausted)
                                        is UsageGuardQuotaPolicy.DurationQuotaCheck.ExceedsRemainingMinutes ->
                                            app.getString(R.string.i18n_overlay_usage_quota_remaining, check.remainingMinutes)
                                    }
                                } else {
                                    null
                                }
                                tagsError = validation.tagsError
                                reasonError = validation.reasonError
                                durationError = validation.durationError ?: quotaDurationError
                                if (validation.accepted && quotaDurationError == null) {
                                    LiquidGlassHaptics.confirm(view)
                                    onSubmit(selectedTags.toList(), reasonText, requestedDurationMinutes)
                                } else {
                                    LiquidGlassHaptics.reject(view)
                                    if (validation.tagsError != null) {
                                        coroutineScope.launch {
                                            formScrollState.animateScrollTo(0)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp),
                        ) {
                            if (isSubmitting) {
                                Text(app.getString(R.string.i18n_overlay_saving))
                            } else {
                                Text(app.getString(R.string.i18n_overlay_start_using_app))
                            }
                        }

                        LiquidGlassTonalButton(
                            enabled = !isSubmitting,
                            onClick = { onCancel(true) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp),
                        ) {
                            if (isRuleRequest) {
                                Text(app.getString(R.string.i18n_overlay_rule_request_cancel_keep_blocking))
                            } else {
                                Text(app.getString(R.string.i18n_overlay_cancel))
                            }
                        }
                    }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsageQuotaStatusPanel(
    quotaStatus: UsageGuardQuotaPolicy.QuotaStatus,
) {
    val cs = MaterialTheme.colorScheme
    val (warnBg, warnFg) = overlaySemanticWarningContainer()
    val accentBorder = if (quotaStatus.isExhausted) overlaySemanticWarningColor().copy(alpha = 0.65f) else null

    OverlayInsetPanel(
        padding = 14.dp,
        accentBorderColor = accentBorder,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = app.getString(R.string.i18n_overlay_usage_quota_panel_title),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = app.getString(R.string.i18n_overlay_usage_quota_reset_tomorrow),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                quotaStatus.limit.maxRequests?.let { maxRequests ->
                    val lowOrOut = quotaStatus.isCountExhausted || (quotaStatus.remainingRequests ?: 0) <= 1
                    OverlayStatusPill(
                        text = app.getString(
                            R.string.i18n_overlay_usage_quota_requests_stat,
                            quotaStatus.usage.usedRequests,
                            maxRequests,
                        ),
                        containerColor = if (lowOrOut) warnBg else cs.surfaceContainerHighest,
                        contentColor = if (lowOrOut) warnFg else cs.onSurface,
                        leadingIcon = if (quotaStatus.isCountExhausted) PerfIcon.Lock else PerfIcon.Schedule,
                    )
                }
                quotaStatus.limit.maxMinutes?.let { maxMinutes ->
                    val lowOrOut = quotaStatus.isMinutesExhausted || (quotaStatus.remainingMinutes ?: 0) <= 5
                    OverlayStatusPill(
                        text = app.getString(
                            R.string.i18n_overlay_usage_quota_minutes_stat,
                            quotaStatus.usage.usedMinutes,
                            maxMinutes,
                        ),
                        containerColor = if (lowOrOut) warnBg else cs.surfaceContainerHighest,
                        contentColor = if (lowOrOut) warnFg else cs.onSurface,
                        leadingIcon = if (quotaStatus.isMinutesExhausted) PerfIcon.Lock else PerfIcon.Schedule,
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageQuotaExhaustedPanel(
    quotaStatus: UsageGuardQuotaPolicy.QuotaStatus,
    isRuleRequest: Boolean,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val message = when {
        quotaStatus.isCountExhausted && quotaStatus.isMinutesExhausted ->
            app.getString(R.string.i18n_overlay_usage_quota_exhausted_both_desc)
        quotaStatus.isCountExhausted ->
            app.getString(
                R.string.i18n_overlay_usage_quota_exhausted_count_desc,
                quotaStatus.limit.maxRequests ?: quotaStatus.usage.usedRequests,
            )
        else ->
            app.getString(
                R.string.i18n_overlay_usage_quota_exhausted_minutes_desc,
                quotaStatus.limit.maxMinutes ?: quotaStatus.usage.usedMinutes,
            )
    }

    OverlayInsetPanel(
        padding = 16.dp,
        accentBorderColor = overlaySemanticWarningColor().copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = app.getString(R.string.i18n_overlay_usage_quota_exhausted_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
        }
    }

    LiquidGlassButton(
        onClick = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
    ) {
        Text(
            if (isRuleRequest) {
                app.getString(R.string.i18n_overlay_rule_request_dismiss)
            } else {
                app.getString(R.string.i18n_overlay_return_to_home)
            },
        )
    }
}

private val overlayWindowTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val overlayWindowDateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm")

private fun formatOverlayNextAllowedTime(
    nextEpochMs: Long,
    nowEpochMs: Long,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    val target = Instant.ofEpochMilli(nextEpochMs).atZone(zoneId)
    val now = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId)
    val timeText = target.format(overlayWindowTimeFormatter)
    return when (target.toLocalDate()) {
        now.toLocalDate() -> app.getString(R.string.i18n_overlay_today, timeText)
        now.toLocalDate().plusDays(1) -> app.getString(R.string.i18n_overlay_usage_window_tomorrow, timeText)
        else -> target.format(overlayWindowDateTimeFormatter)
    }
}

@Composable
private fun UsageWindowBlockedPanel(
    windowStatus: UsageGuardRequestWindowPolicy.WindowStatus,
    nowEpochMs: Long,
    onDismiss: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val title = if (windowStatus.isAlwaysBlocked) {
        app.getString(R.string.i18n_overlay_usage_window_always_blocked_title)
    } else {
        app.getString(R.string.i18n_overlay_usage_window_blocked_title)
    }
    val description = if (windowStatus.isAlwaysBlocked) {
        app.getString(R.string.i18n_overlay_usage_window_always_blocked_desc)
    } else {
        app.getString(R.string.i18n_overlay_usage_window_blocked_desc)
    }

    OverlayInsetPanel(
        padding = 16.dp,
        accentBorderColor = overlaySemanticWarningColor().copy(alpha = 0.65f),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurfaceVariant,
            )
            windowStatus.nextAllowedAtEpochMs?.let { nextMs ->
                val (warnBg, warnFg) = overlaySemanticWarningContainer()
                OverlayMessageBanner(
                    text = app.getString(
                        R.string.i18n_overlay_usage_window_next_open,
                        formatOverlayNextAllowedTime(nextMs, nowEpochMs),
                    ),
                    containerColor = warnBg,
                    contentColor = warnFg,
                    leadingIcon = PerfIcon.Schedule,
                )
            }
            if (windowStatus.configuredWindows.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = app.getString(R.string.i18n_overlay_usage_window_allowed_list_title),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                    )
                    windowStatus.configuredWindows.forEach { window ->
                        val range = formatScheduleTimeRange(window.startTime, window.endTime)
                        val days = formatWeekdays(parseWeekdays(window.daysOfWeek))
                        Text(
                            text = "$range · $days",
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = cs.onSurface,
                        )
                    }
                }
            }
        }
    }

    LiquidGlassButton(
        onClick = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
    ) {
        Text(app.getString(R.string.i18n_overlay_return_to_home))
    }
}
