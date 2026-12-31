package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.a11y.SleepNativeShield
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.MorningWakeCoordinator
import io.github.wskeei.swipegap.data.SleepEstimateDay
import io.github.wskeei.swipegap.data.SleepEstimateRange
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.data.SleepGoalConfig
import io.github.wskeei.swipegap.data.summarizeSleepEstimates
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import io.github.wskeei.swipegap.data.NapRecord
import io.github.wskeei.swipegap.data.NapSettings

internal class SleepEstimateVm(private val repository: SleepEstimateRepository) : ViewModel() {
    val nativeShield = SleepNativeShield.state
    fun setNativeZen(enabled: Boolean) = SleepModeEngine.updateShield(zen = enabled)
    fun setShizukuFreeze(enabled: Boolean) = SleepModeEngine.updateShield(freeze = enabled)
    fun setAllowCalls(enabled: Boolean) = SleepModeEngine.updateShield(calls = enabled)
    fun recoverFrozenApps() {
        // Reconciliation rechecks authorization and the current session lock; this
        // also recovers a prior device's stale native journal without ending sleep mode.
        SleepModeEngine.refreshNativeShield()
    }

    private val mutableState = MutableStateFlow(SleepEstimateUiState())
    val state = mutableState.asStateFlow()
    private var refreshJob: Job? = null

    fun refresh() {
        if (state.value.saving) return
        refreshJob?.cancel()
        mutableState.update { it.copy(loading = true, loadError = false) }
        refreshJob = viewModelScope.launch { load() }
    }

    private suspend fun load() {
        try {
            val loaded = withContext(Dispatchers.IO) {
                val supported = repository.supportsAutomatic
                val tracking = repository.isTrackingEnabled()
                val goal = repository.getGoalConfig()
                val rawDays = repository.loadRecent(days = MAX_LOADED_DAYS)
                LoadedSleepBundle(supported, tracking, goal, rawDays, repository.morningEnabled(), repository.napSettings())
            }
            mutableState.update { current ->
                current.copy(
                    data = buildScreenData(
                        bundle = loaded,
                        range = current.selectedRange,
                    ),
                    loading = false,
                    loadError = false,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mutableState.update { it.copy(loading = false, loadError = true) }
        }
    }

    fun selectRange(range: SleepEstimateRange) {
        if (state.value.selectedRange == range) return
        mutableState.update { current ->
            val bundle = current.data?.bundle
            current.copy(
                selectedRange = range,
                recordsExpanded = false,
                data = bundle?.let { buildScreenData(it, range) } ?: current.data,
            )
        }
    }

    fun selectChartMode(mode: SleepChartMode) {
        if (state.value.chartMode == mode) return
        mutableState.update { it.copy(chartMode = mode) }
    }

    fun expandRecords() {
        mutableState.update { it.copy(recordsExpanded = true) }
    }

    fun edit(row: SleepDayPresentation) {
        if (state.value.saving) return
        mutableState.update {
            it.copy(
                draft = SleepCorrectionDraft.from(row.day),
                editError = null,
            )
        }
    }

    fun editDate(date: LocalDate) {
        if (state.value.saving) return
        val existing = state.value.data?.bundle?.allDaysNewestFirst?.firstOrNull { it.wakeDate == date }
        if (existing != null) {
            mutableState.update {
                it.copy(
                    draft = SleepCorrectionDraft.from(existing),
                    editError = null,
                )
            }
            return
        }
        viewModelScope.launch {
            val loaded = runCatching {
                withContext(Dispatchers.IO) {
                    repository.loadRecent(days = MAX_LOADED_DAYS).firstOrNull { it.wakeDate == date }
                }
            }.getOrNull() ?: SleepEstimateDay(
                wakeDate = date,
                bedtime = null,
                wakeTime = null,
                source = io.github.wskeei.swipegap.data.SleepEstimateSource.MISSING,
                zoneId = java.time.ZoneId.systemDefault(),
            )
            mutableState.update {
                it.copy(
                    draft = SleepCorrectionDraft.from(loaded),
                    editError = null,
                )
            }
        }
    }

    fun editMostRecentMissingOrToday() {
        val rows = state.value.data?.visibleRows ?: return
        val target = rows.firstOrNull() ?: return
        edit(target)
    }

    fun changeDraft(update: (SleepCorrectionDraft) -> SleepCorrectionDraft) {
        if (state.value.saving) return
        mutableState.update { it.copy(draft = it.draft?.let(update), editError = null) }
    }

    fun closeEditor() {
        if (state.value.saving) return
        mutableState.update { it.copy(draft = null, editError = null) }
    }

    fun save() {
        val draft = state.value.draft ?: return
        when (val resolution = draft.resolve(Instant.now())) {
            is SleepCorrectionResolution.Valid -> persist(PersistKind.RECORD) {
                repository.setCorrection(draft.wakeDate, resolution.bedtime, resolution.wakeTime)
            }
            is SleepCorrectionResolution.Invalid -> mutableState.update {
                it.copy(editError = resolution.message)
            }
        }
    }

    fun reset(date: LocalDate) = persist(PersistKind.RECORD) {
        repository.clearCorrection(date)
    }

    fun delete(date: LocalDate) = persist(PersistKind.RECORD) {
        repository.deleteRecord(date)
    }

    fun setNapSettings(settings: NapSettings) = persist(PersistKind.TRACKING) {
        repository.setNapSettings(settings)
    }

    fun editNap(date: LocalDate) {
        if (state.value.saving) return
        viewModelScope.launch {
            try {
                val row = repository.nap(date)
                mutableState.update { it.copy(napDraft = NapDraft(date, row), editError = null) }
            } catch (_: java.io.IOException) {
                mutableState.update { it.copy(loadError = true) }
            }
        }
    }

    fun closeNap() {
        if (!state.value.saving) mutableState.update { it.copy(napDraft = null, editError = null) }
    }

    fun saveManualNap(date: LocalDate, startTime: LocalTime, endTime: LocalTime) = persist(PersistKind.RECORD) {
        repository.saveManualNap(date, startTime, endTime)
    }

    fun deleteNap(date: LocalDate) = persist(PersistKind.RECORD) { repository.deleteNap(date) }

    fun setMorning(enabled: Boolean) = persist(PersistKind.TRACKING) {
        repository.enableMorning(enabled)
        if (!enabled) MorningWakeCoordinator.disable()
    }

    fun setTracking(enabled: Boolean) = persist(PersistKind.TRACKING) {
        repository.setTrackingEnabled(enabled)
    }

    fun openGoalEditor() {
        if (state.value.saving) return
        val goal = state.value.data?.goal ?: SleepGoalConfig()
        mutableState.update {
            it.copy(
                goalDraft = SleepGoalDraft.from(goal),
                goalError = null,
            )
        }
    }

    fun changeGoalDraft(update: (SleepGoalDraft) -> SleepGoalDraft) {
        if (state.value.saving) return
        mutableState.update { it.copy(goalDraft = it.goalDraft?.let(update), goalError = null) }
    }

    fun closeGoalEditor() {
        if (state.value.saving) return
        mutableState.update { it.copy(goalDraft = null, goalError = null) }
    }

    fun saveGoal() {
        val draft = state.value.goalDraft ?: return
        val error = draft.validate()
        if (error != null) {
            mutableState.update { it.copy(goalError = error) }
            return
        }
        persist(PersistKind.GOAL) {
            repository.setGoalConfig(draft.toConfig())
        }
    }

    private fun persist(kind: PersistKind, action: suspend () -> Unit) {
        if (state.value.saving) return
        refreshJob?.cancel()
        mutableState.update {
            it.copy(
                saving = true,
                editError = if (kind == PersistKind.RECORD) null else it.editError,
                goalError = if (kind == PersistKind.GOAL) null else it.goalError,
                trackingError = if (kind == PersistKind.TRACKING) false else it.trackingError,
            )
        }
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                val genericError = io.github.wskeei.swipegap.app.getString(
                    R.string.i18n_home_could_not_update_the_record_try_again,
                )
                mutableState.update {
                    it.copy(
                        saving = false,
                        loading = false,
                        editError = if (kind == PersistKind.RECORD) genericError else it.editError,
                        goalError = if (kind == PersistKind.GOAL) genericError else it.goalError,
                        trackingError = kind == PersistKind.TRACKING,
                    )
                }
                return@launch
            }
            mutableState.update {
                it.copy(
                    napDraft = if (kind == PersistKind.RECORD) null else it.napDraft,
                    draft = if (kind == PersistKind.RECORD) null else it.draft,
                    goalDraft = if (kind == PersistKind.GOAL) null else it.goalDraft,
                    loading = true,
                    loadError = false,
                )
            }
            load()
            mutableState.update { it.copy(saving = false) }
        }
    }

    private fun buildScreenData(
        bundle: LoadedSleepBundle,
        range: SleepEstimateRange,
    ): SleepScreenData {
        val summary = summarizeSleepEstimates(bundle.allDaysNewestFirst, range, bundle.goal)
        val summaryPresentation = SleepSummaryPresentation.from(summary, bundle.goal)
        val chartPresentation = SleepChartPresentation.from(summary, bundle.goal)
        val visibleRows = bundle.allDaysNewestFirst
            .take(range.days)
            .map { SleepDayPresentation.from(it, bundle.goal) }
        return SleepScreenData(
            bundle = bundle,
            supportsAutomatic = bundle.supportsAutomatic,
            trackingEnabled = bundle.trackingEnabled,
            goal = bundle.goal,
            summary = summaryPresentation,
            chart = chartPresentation,
            visibleRows = visibleRows,
        )
    }

    private enum class PersistKind { RECORD, GOAL, TRACKING }

    private companion object {
        const val MAX_LOADED_DAYS = 90
    }
}

internal data class LoadedSleepBundle(
    val supportsAutomatic: Boolean,
    val trackingEnabled: Boolean,
    val goal: SleepGoalConfig,
    val allDaysNewestFirst: List<SleepEstimateDay>,
    val morningEnabled: Boolean = true,
    val napSettings: NapSettings = NapSettings(),
)

internal data class NapDraft(val date: LocalDate, val record: NapRecord?)

internal data class SleepEstimateUiState(
    val napDraft: NapDraft? = null,
    val data: SleepScreenData? = null,
    val selectedRange: SleepEstimateRange = SleepEstimateRange.WEEK,
    val chartMode: SleepChartMode = SleepChartMode.SCHEDULE,
    val recordsExpanded: Boolean = false,
    val loading: Boolean = true,
    val loadError: Boolean = false,
    val saving: Boolean = false,
    val draft: SleepCorrectionDraft? = null,
    val editError: String? = null,
    val goalDraft: SleepGoalDraft? = null,
    val goalError: String? = null,
    val trackingError: Boolean = false,
)

internal data class SleepScreenData(
    val bundle: LoadedSleepBundle,
    val supportsAutomatic: Boolean,
    val trackingEnabled: Boolean,
    val goal: SleepGoalConfig,
    val summary: SleepSummaryPresentation,
    val chart: SleepChartPresentation,
    val visibleRows: List<SleepDayPresentation>,
)
