package io.github.wskeei.swipegap.ui.home

import androidx.lifecycle.viewModelScope
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.a11y.scheduleClock
import io.github.wskeei.swipegap.data.analyticsTargetNames
import io.github.wskeei.swipegap.data.AnalyticsInsightsBundle
import io.github.wskeei.swipegap.data.AnalyticsInsightsRepository
import io.github.wskeei.swipegap.data.AppBlockerAnalyticsRepository
import io.github.wskeei.swipegap.data.PositiveReinforcementRepository
import io.github.wskeei.swipegap.data.SelfControlIntervalRepository
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.actionCountFlow
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.LocalDay
import io.github.wskeei.swipegap.ui.localDayState
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy.AppBlockerAnalyticsSnapshot
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.AttentionTimelinePolicy
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy
import io.github.wskeei.swipegap.util.EMPTY_RULE_TIP
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.enabledSubscriptionRules
import io.github.wskeei.swipegap.util.getSubsStatus
import io.github.wskeei.swipegap.util.ruleSummaryFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn

// Day changes drive both pages. Re-entering Today must also refresh ongoing usage and retry
// a previously failed query, but switching to or between historical ranges needs no Today restart.
internal fun todayDashboardRefreshes(
    days: StateFlow<LocalDay>,
    range: StateFlow<DigitalSelfDisciplineReviewPolicy.Range>,
) = merge(
    days,
    range.drop(1).filter { it == DigitalSelfDisciplineReviewPolicy.Range.Today }.map { days.value },
)

private typealias Range = DigitalSelfDisciplineReviewPolicy.Range
private typealias Snapshot = HomeDashboardPolicy.HomeDashboardSnapshot

sealed interface AppBlockerAnalyticsState {
    data object Loading : AppBlockerAnalyticsState
    data object Error : AppBlockerAnalyticsState
    data class Ready(val snapshot: AppBlockerAnalyticsSnapshot) : AppBlockerAnalyticsState
}

sealed interface AnalyticsInsightsState {
    data object Loading : AnalyticsInsightsState
    data object Error : AnalyticsInsightsState
    data class Ready(val bundle: AnalyticsInsightsBundle) : AnalyticsInsightsState
}

sealed interface DashboardState {
    data object Loading : DashboardState
    data class Ready(val snapshot: Snapshot) : DashboardState
    data class Error(val range: Range) : DashboardState

    fun forRange(range: Range): DashboardState = when (this) {
        Loading -> Loading
        is Ready -> if (snapshot.range == range) this else Loading
        is Error -> if (this.range == range) this else Loading
    }
}

internal fun dashboardStates(range: Range, source: () -> Flow<Snapshot>) = flow<DashboardState> {
    emit(DashboardState.Loading)
    emitAll(source().map { DashboardState.Ready(it) })
}.catch { emit(DashboardState.Error(range)) }

private fun <T> Flow<T>.optional(): Flow<T?> = map<T, T?> { it }.catch { emit(null) }

internal fun homeConfigurations(
    usageGuard: Flow<Boolean?>,
    activeFocus: Flow<Boolean?>,
    focusRules: Flow<Boolean?>,
    appRules: Flow<Boolean?>,
    urlRules: Flow<Boolean?>,
    subscriptions: Flow<Boolean?>,
) = combine(
    usageGuard.catch { emit(null) }, activeFocus.catch { emit(null) },
    focusRules.catch { emit(null) }, appRules.catch { emit(null) },
    urlRules.catch { emit(null) }, subscriptions.catch { emit(null) },
) { flags ->
    HomeConfigurationPolicy.resolve(flags[0], flags[1], flags[2], flags[3], flags[4], flags[5])
}.catch { emit(HomeOverviewPolicy.Configuration.Unknown) }

class HomeVm : BaseViewModel() {

    // Configuration changes can retain this ViewModel and its cached, formatted snapshot.
    private val languageTags = MutableStateFlow(java.util.Locale.getDefault().toLanguageTag())
    fun onLanguageChanged(tags: String) { languageTags.value = tags }

    val subsStatusFlow by lazy {
        combine(ruleSummaryFlow, actionCountFlow, languageTags) { ruleSummary, count, _ ->
            getSubsStatus(ruleSummary, count)
        }.stateInit(EMPTY_RULE_TIP)
    }

    private val todayFlow = localDayState(viewModelScope)
    private val reviewRepository by lazy { SelfControlIntervalRepository.fromDb() }

    val dashboardRangeFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.Range.Today)
    val selectedTimelineDateFlow = MutableStateFlow<LocalDate?>(null)
    val dashboardTrendMetricFlow = MutableStateFlow(DigitalSelfDisciplineReviewPolicy.ReviewMetric.USAGE_RATIO)
    val dashboardBreakdownTabFlow = MutableStateFlow(HomeDashboardPolicy.BreakdownTab.TopApps)

    val userSelectedTrendMetricFlow =
        MutableStateFlow<DigitalSelfDisciplineReviewPolicy.ReviewMetric?>(null)
    val userSelectedBreakdownTabFlow = MutableStateFlow<HomeDashboardPolicy.BreakdownTab?>(null)

    fun updateDashboardRange(range: DigitalSelfDisciplineReviewPolicy.Range) {
        dashboardRangeFlow.value = range
        userSelectedTrendMetricFlow.value = null
        userSelectedBreakdownTabFlow.value = null
    }

    fun selectTimelineDate(date: LocalDate) {
        selectedTimelineDateFlow.value = date
    }

    fun updateDashboardTrendMetric(metric: DigitalSelfDisciplineReviewPolicy.ReviewMetric) {
        dashboardTrendMetricFlow.value = metric
        userSelectedTrendMetricFlow.value = metric
    }

    fun updateDashboardBreakdownTab(tab: HomeDashboardPolicy.BreakdownTab) {
        dashboardBreakdownTabFlow.value = tab
        userSelectedBreakdownTabFlow.value = tab
    }

    private val briefRetry = MutableStateFlow(0)
    private val analyticsRetry = MutableStateFlow(0)

    fun retryBrief() { briefRetry.value++ }

    fun retryDashboard(range: Range) {
        if (range == dashboardRangeFlow.value) analyticsRetry.value++
    }

    // Only the selected tab composes its content. Drop cached results on exit so
    // a new collector never starts with an old date, time zone or range.
    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)

    internal val activeFocusSummaryFlow by lazy {
        combine(FocusModeEngine.focusFlow, scheduleClock) { focus, _ ->
            val now = Instant.now()
            val zone = ZoneId.systemDefault()
            HomeFocusSummaryPolicy.summarize(
                focus, now.atZone(zone).toLocalDateTime(), now.toEpochMilli(), zone,
            )
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, whileVisible, null)
    }

    internal val configurationFlow = flow {
        // Query Room directly so the engine's initial null / empty caches cannot imply setup.
        emitAll(homeConfigurations(
            usageGuard = storeFlow.map { it.usageGuardEnabled },
            activeFocus = combine(DbSet.focusSessionDao.getSession(), scheduleClock) { session, _ ->
                session?.isValidAt(System.currentTimeMillis()) == true
            },
            focusRules = DbSet.focusRuleDao.countEnabled().map { it > 0 },
            appRules = DbSet.blockTimeRuleDao.queryEnabled().map { it.isNotEmpty() },
            urlRules = DbSet.urlBlockRuleDao.countEnabled().map { it > 0 },
            subscriptions = enabledSubscriptionRules(),
        ))
    }.catch { emit(HomeOverviewPolicy.Configuration.Unknown) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, whileVisible, HomeOverviewPolicy.Configuration.Unknown)

    private val filmOffset = MutableStateFlow(0)
    private val filmRetry = MutableStateFlow(0)

    internal fun selectFilmDay(offset: Int) {
        filmOffset.value = offset.coerceIn(0, FilmWeek.LAST_DAY)
    }

    internal fun retryFilm() { filmRetry.value++ }

    internal val filmFlow by lazy {
        filmDays(todayFlow, filmOffset, filmRetry) { week ->
            AnalyticsInsightsRepository.observeFilm(week.date, week.today.date, week.today.zoneId)
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, whileVisible, null)
    }

    internal val briefFlow = homeBriefs(
        days = todayDashboardRefreshes(todayFlow, dashboardRangeFlow),
        retry = briefRetry,
        requests = { start, end -> DbSet.usageGuardRecordDao.countRequests(start, end) },
        eventKinds = { start, end -> DbSet.selfControlAttemptDao.eventKinds(start, end) },
    ).flowOn(Dispatchers.Default).stateIn(viewModelScope, whileVisible, HomeBrief.Loading)

    val appBlockerAnalyticsFlow = combine(todayFlow, dashboardRangeFlow, analyticsRetry) { day, range, _ ->
        day to range
    }.flatMapLatest { (day, range) ->
        flow<AppBlockerAnalyticsState> {
            emit(AppBlockerAnalyticsState.Loading)
            AppBlockerAnalyticsRepository.observeSnapshot(range, day.date) {
                appInfoMapFlow.value[it]?.name
            }.collect { emit(AppBlockerAnalyticsState.Ready(it)) }
        }.catch { emit(AppBlockerAnalyticsState.Error) }
    }.stateIn(viewModelScope, whileVisible, AppBlockerAnalyticsState.Loading)

    val positiveReinforcementSummaryFlow = todayFlow.flatMapLatest { day ->
        PositiveReinforcementRepository.observeSummaryFlow { day.date }
    }.catch { emit(PositiveReinforcementPolicy.Summary()) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, whileVisible, PositiveReinforcementPolicy.Summary())

    val analyticsInsightsFlow = combine(
        todayFlow,
        dashboardRangeFlow,
        selectedTimelineDateFlow,
        analyticsRetry,
        languageTags,
    ) { day, range, selectedDate, _, _ ->
        val visible = AttentionTimelinePolicy.visibleDate(selectedDate, day.date)
        if (selectedDate != null && visible != selectedDate) {
            selectedTimelineDateFlow.compareAndSet(selectedDate, null)
        }
        Triple(day, range, visible)
    }.flatMapLatest { (day, range, selectedDate) ->
        flow<AnalyticsInsightsState> {
            emit(AnalyticsInsightsState.Loading)
            AnalyticsInsightsRepository.observeDashboardInsights(
                range = range,
                today = day.date,
                selectedTimelineDate = selectedDate,
                zoneId = day.zoneId,
            ).collect { emit(AnalyticsInsightsState.Ready(it)) }
        }.catch { emit(AnalyticsInsightsState.Error) }
    }.stateIn(viewModelScope, whileVisible, AnalyticsInsightsState.Loading)

    val dashboardSnapshotFlow = analyticsStates(todayFlow, dashboardRangeFlow, analyticsRetry) { range, day ->
        observeDashboardSnapshot(range, day.date, day.zoneId)
    }.stateIn(viewModelScope, whileVisible, DashboardState.Loading)

    private fun observeDashboardSnapshot(
        range: DigitalSelfDisciplineReviewPolicy.Range,
        today: LocalDate,
        zoneId: ZoneId,
    ) = dashboardStates(range) {
        val bounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(range, today, zoneId)
        val previousBounds = DigitalSelfDisciplineReviewPolicy.rangeBounds(
            range = range,
            today = today.minusDays(range.days),
            zoneId = zoneId,
        )
        val activityBundleFlow = combine(
            DbSet.actionLogDao.queryByCtimeRange(bounds.startAt, bounds.endAt).optional(),
            DbSet.appInstallLogDao.countByTimestampRange(bounds.startAt, bounds.endAt).optional(),
            appInfoMapFlow.optional(),
        ) { actionLogs, installCount, appInfoMap ->
            Triple(actionLogs, installCount, appInfoMap)
        }
        combine(
            reviewRepository.observeReviewSource(bounds.startAt, bounds.endAt),
            reviewRepository.observeReviewSource(previousBounds.startAt, previousBounds.endAt),
            DbSet.usageGuardRecordDao.queryByRequestedAtRange(bounds.startAt, bounds.endAt).optional(),
            activityBundleFlow,
            combine(languageTags, analyticsTargetNames()) { _, names -> names },
        ) { current, previous, records, (actionLogs, installCount, appInfoMap), names ->
            HomeDashboardPolicy.summarize(
                range = range,
                today = today,
                zoneId = zoneId,
                currentUsageRows = current.usageRows,
                currentInterceptEvents = current.interceptEvents.map(names::attempt),
                previousUsageRows = previous.usageRows,
                previousInterceptEvents = previous.interceptEvents,
                currentUsageRecords = records,
                nowEpochMs = System.currentTimeMillis(),
                currentActionLogs = actionLogs,
                installEventCount = installCount,
                appNameResolver = { id -> appInfoMap?.get(id)?.name },
            )
        }.flowOn(Dispatchers.Default)
    }

    val showToastInputDlgFlow = MutableStateFlow(false)
    val showNotifTextInputDlgFlow = MutableStateFlow(false)
    val showToastSettingsDlgFlow = MutableStateFlow(false)
    val showA11yBlockDlgFlow = MutableStateFlow(false)
    val showBackupDlgFlow = MutableStateFlow(false)
    val showExportBackupDlgFlow = MutableStateFlow(false)
}
