package io.github.wskeei.swipegap.ui

import androidx.lifecycle.viewModelScope
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.ExecutedActionScope
import io.github.wskeei.swipegap.data.ReviewRuleLookup
import io.github.wskeei.swipegap.data.ReviewWorkbenchRepository
import io.github.wskeei.swipegap.ui.component.DigitalSelfDisciplineReviewPresentation
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineWorkbenchPolicy
import io.github.wskeei.swipegap.util.ReviewBreakdownItem
import io.github.wskeei.swipegap.util.ReviewEvidenceRow
import io.github.wskeei.swipegap.util.ReviewWorkbenchModel
import io.github.wskeei.swipegap.util.ReviewWorkbenchSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

sealed interface DigitalSelfDisciplineReviewUiState {
    data object Loading : DigitalSelfDisciplineReviewUiState
    data class Ready(
        val selection: UsageGuardReviewRoute,
        val model: ReviewWorkbenchModel,
    ) : DigitalSelfDisciplineReviewUiState
    data class Error(val message: String) : DigitalSelfDisciplineReviewUiState
}

class UsageGuardReviewVm(initial: UsageGuardReviewRoute) : BaseViewModel() {
    val selectionFlow = MutableStateFlow(initial)
    private val retryFlow = MutableStateFlow(0)
    private val todayFlow = localDayState(viewModelScope)
    private val languageTagFlow = MutableStateFlow(java.util.Locale.getDefault().toLanguageTag())

    val reviewUiStateFlow = combine(selectionFlow, todayFlow, retryFlow, languageTagFlow) { route, today, _, _ ->
        route to today
    }.flatMapLatest { (route, today) ->
        val bounds = route.bounds(today.date, today.zoneId)
        ReviewWorkbenchRepository.observe(bounds).flatMapLatest { source ->
            flow<DigitalSelfDisciplineReviewUiState> {
                fun ready(data: ReviewWorkbenchSource, lookup: ReviewRuleLookup = DigitalSelfDisciplineWorkbenchPolicy.unmatched) =
                    DigitalSelfDisciplineReviewUiState.Ready(
                        route,
                        DigitalSelfDisciplineWorkbenchPolicy.build(route, data, today.date, today.zoneId, lookup),
                    )
                emit(ready(source))
                ReviewWorkbenchRepository.rules(source, bounds)
                    .map<ReviewRuleLookup, DigitalSelfDisciplineReviewUiState> { ready(source, it) }
                    .catch { emit(ready(source.copy(partialSourceFailed = true))) }
                    .collect { emit(it) }
            }
        }.onStart { emit(DigitalSelfDisciplineReviewUiState.Loading) }.catch {
            emit(DigitalSelfDisciplineReviewUiState.Error(pagesText(R.string.i18n_pages_review_data_temporarily_unavailable)))
        }.flowOn(Dispatchers.Default)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DigitalSelfDisciplineReviewUiState.Loading)

    fun automaticActionScope(route: UsageGuardReviewRoute): ExecutedActionScope {
        val today = todayFlow.value
        val bounds = route.bounds(today.date, today.zoneId)
        val period = route.period(bounds)
        return ExecutedActionScope(period?.startAt ?: bounds.startAt, period?.endAt ?: bounds.endAt)
    }

    fun retry() = retryFlow.update { it + 1 }
    fun onLanguageChanged(tags: String) { languageTagFlow.value = tags }
    fun updateRange(range: ReviewRange) = selectionFlow.update { it.withRange(range) }
    fun updateLens(lens: ReviewLens) = selectionFlow.update { it.withLens(lens) }
    fun updateMetric(metric: ReviewMetric) = selectionFlow.update { it.withMetric(metric) }
    fun updateInterceptFilter(filter: ReviewKind) = selectionFlow.update { it.withKind(filter) }
    fun togglePeriodIndex(index: Int?) = selectionFlow.update { it.copy(periodIndex = index.takeUnless { i -> i == it.periodIndex }) }
    fun clearContextFilter() = selectionFlow.update { it.clearTarget().copy(periodIndex = null, anchorDateIso = null) }
    fun toggleBreakdownItem(item: ReviewBreakdownItem) = selectionFlow.update { it.toggleItem(item) }
    fun filterEvidence(row: ReviewEvidenceRow) = selectionFlow.update { route ->
        if (row.filterTarget == null) route else route.clearTarget().copy(
            target = row.filterTarget, targetKind = row.filterTargetKind,
        )
    }
    fun toggleBreakdownFilter(item: ReviewBreakdownItem) = toggleBreakdownItem(item)

    fun updateReviewType(type: ReviewType) = updateMetric(DigitalSelfDisciplineReviewPresentation.defaultMetric(type))
    fun openCancellations() = updateLens(ReviewLens.Restraint)
    fun clearFilter() = clearContextFilter()
}
