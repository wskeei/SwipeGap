package io.github.wskeei.swipegap.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.ReviewMetric
import io.github.wskeei.swipegap.ui.ReviewLens
import io.github.wskeei.swipegap.ui.UsageGuardReviewRoute
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy
import io.github.wskeei.swipegap.util.throttle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate

@Composable
fun useAnalyticsPage(): ScaffoldExt {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<HomeVm>()
    val view = LocalView.current
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion

    val languageTags = homeResources.configuration.locales.toLanguageTags()
    LaunchedEffect(languageTags, vm) { vm.onLanguageChanged(languageTags) }

    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, scrollState) = useScrollBehaviorState(scrollKey)
    var showMethodologyDialog by remember { mutableStateOf(false) }

    // Preserve deep links: Today -> Day, SevenDays -> Week (/flow), ThirtyDays -> Month
    val pendingRange by mainVm.pendingAnalyticsRangeFlow.collectAsState()
    LaunchedEffect(pendingRange) {
        val range = pendingRange ?: return@LaunchedEffect
        if (mainVm.pendingAnalyticsRangeFlow.compareAndSet(range, null)) {
            when (range) {
                DigitalSelfDisciplineReviewPolicy.Range.Today -> {
                    vm.openDayAnalytics(LocalDate.now())
                }

                DigitalSelfDisciplineReviewPolicy.Range.SevenDays -> {
                    vm.updateAnalyticsScale(AnalyticsScale.Week)
                }

                DigitalSelfDisciplineReviewPolicy.Range.ThirtyDays -> {
                    vm.updateAnalyticsScale(AnalyticsScale.Month)
                }
            }
            scrollKey.intValue++
        }
    }

    LaunchedEffect(null) {
        mainVm.resetPageScrollEvent.collect {
            if (it == BottomNavItem.Analytics) {
                scrollKey.intValue++
            }
        }
    }

    val largeTitleCollapse by rememberHomeTitleCollapse { scrollState.value.toFloat() }
    val selectedDay by vm.selectedAnalyticsDayFlow.collectAsState()
    val selectedScale by vm.analyticsScaleFlow.collectAsState()

    if (showMethodologyDialog) {
        UnifiedAnalyticsMethodologyDialog(onDismiss = { showMethodologyDialog = false })
    }

    return ScaffoldExt(
        navItem = BottomNavItem.Analytics,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                inlineTitleAlpha = { largeTitleCollapse },
                title = { Text(text = BottomNavItem.Analytics.label) },
                actions = {
                    LiquidGlassActionCluster {
                        PerfIconButton(
                            imageVector = PerfIcon.FormatListBulleted,
                            contentDescription = homeResources.getString(R.string.analytics_records_action),
                            onClick = throttle {
                                LiquidGlassHaptics.softTap(view)
                                mainVm.navigatePage(
                                    UsageGuardReviewRoute(
                                        lens = ReviewLens.All,
                                        anchorDateIso = if (selectedScale == AnalyticsScale.Day) {
                                            (selectedDay ?: LocalDate.now()).toString()
                                        } else null,
                                        range = selectedScale.toReviewRange(),
                                        metric = ReviewMetric.USAGE_GAP,
                                    ),
                                )
                            },
                        )
                        PerfIconButton(
                            imageVector = PerfIcon.HelpOutline,
                            contentDescription = homeResources.getString(R.string.i18n_home_methodology_title),
                            onClick = {
                                LiquidGlassHaptics.softTap(view)
                                showMethodologyDialog = true
                            },
                        )
                    }
                },
            )
        },
    ) { contentPadding ->
        val palette = rememberAnalyticsPalette()
        val today = remember { LocalDate.now() }
        val selectedYear by vm.selectedAnalyticsYearFlow.collectAsState()
        val yearMetric by vm.yearLifeMapMetricFlow.collectAsState()
        val digitalGardenEnabled by remember {
            storeFlow.map { it.enableDigitalGarden }.distinctUntilChanged()
        }.collectAsState(initial = storeFlow.value.enableDigitalGarden)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    top = contentPadding.calculateTopPadding() + 4.dp,
                    start = itemHorizontalPadding,
                    end = itemHorizontalPadding,
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.liquidGlassContentWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LiquidGlassLargeTitle(
                    title = BottomNavItem.Analytics.label,
                    collapseFraction = { largeTitleCollapse },
                )

                // Top Pinned 4-Scale Segmented Control: Day · Week · Month · Year
                val scales = AnalyticsScale.entries
                LiquidGlassSegmentedControl(
                    items = scales,
                    selectedIndex = scales.indexOf(selectedScale).coerceAtLeast(0),
                    labelProvider = { scale ->
                        when (scale) {
                            AnalyticsScale.Day -> homeResources.getString(R.string.analytics_scale_day)
                            AnalyticsScale.Week -> homeResources.getString(R.string.analytics_scale_week)
                            AnalyticsScale.Month -> homeResources.getString(R.string.analytics_scale_month)
                            AnalyticsScale.Year -> homeResources.getString(R.string.analytics_scale_year)
                        }
                    },
                    onSelect = { _, scale ->
                        if (scale != selectedScale) {
                            vm.updateAnalyticsScale(scale)
                        }
                    },
                )

                AnimatedContent(
                    targetState = selectedScale,
                    transitionSpec = {
                        fadeIn(LiquidGlassMotion.colorTween(reduceMotion, 180)) togetherWith
                            fadeOut(LiquidGlassMotion.colorTween(reduceMotion, 130))
                    },
                    label = "analytics_scale_content",
                ) { scale ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        when (scale) {
                            AnalyticsScale.Day -> {
                                val riverState by vm.dayRiverFlow.collectAsState()
                                val insightsState by vm.analyticsInsightsFlow.collectAsState()
                                val ruleCatalog = (insightsState as? AnalyticsInsightsState.Ready)?.bundle?.ruleCatalog
                                AnalyticsDaySection(
                                    riverState = riverState,
                                    ruleCatalog = ruleCatalog,
                                    selectedDate = selectedDay ?: today,
                                    today = today,
                                    palette = palette,
                                    onSelectDate = vm::selectAnalyticsDay,
                                    onRetry = vm::retryAnalytics,
                                )
                            }

                            AnalyticsScale.Week, AnalyticsScale.Month -> {
                                val range = scale.toReviewRange()
                                val insightsState by vm.analyticsInsightsFlow.collectAsState()
                                val behaviorFlow by vm.periodBehaviorFlow.collectAsState()
                                val sleepSummary by vm.periodSleepSummaryFlow.collectAsState()
                                AnalyticsPeriodSection(
                                    range = range,
                                    insightsState = insightsState,
                                    behaviorFlow = behaviorFlow,
                                    sleepSummary = sleepSummary,
                                    palette = palette,
                                    onInspectDay = { date ->
                                        vm.openDayAnalytics(date)
                                        scrollKey.intValue++
                                    },
                                    onRetry = { vm.retryDashboard(range) },
                                )
                            }

                            AnalyticsScale.Year -> {
                                val lifeMapState by vm.yearLifeMapFlow.collectAsState()
                                val gardenEvents by vm.yearGardenEventsFlow.collectAsState()
                                AnalyticsYearSection(
                                    year = selectedYear,
                                    currentYear = today.year,
                                    today = today,
                                    digitalGardenEnabled = digitalGardenEnabled,
                                    matrixMetric = yearMetric,
                                    lifeMapState = lifeMapState,
                                    gardenEvents = gardenEvents,
                                    onSelectYear = vm::selectAnalyticsYear,
                                    onSelectMatrixMetric = vm::selectYearLifeMapMetric,
                                    onOpenDay = { date ->
                                        vm.openDayAnalytics(date)
                                        scrollKey.intValue++
                                    },
                                    onRetry = vm::retryAnalytics,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
            }
        }
    }
}

@Composable
private fun UnifiedAnalyticsMethodologyDialog(onDismiss: () -> Unit) {
    val homeResources = LocalResources.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(homeResources.getString(R.string.i18n_home_methodology_title))
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(HomePhrase.SCOPE.text(), style = MaterialTheme.typography.bodySmall)
                Text(
                    homeResources.getString(R.string.i18n_home_auto_actions_retention),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(HomePhrase.CANCEL_BASE.text(), style = MaterialTheme.typography.bodySmall)
                Text(HomePhrase.GRANT_NOTE.text(), style = MaterialTheme.typography.bodySmall)
                Text(
                    homeResources.getString(R.string.i18n_home_totals_not_compared_note),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    homeResources.getString(R.string.sleep_methodology_p1),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    homeResources.getString(R.string.i18n_home_statistics_stay_on_this_device_this_review),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_methodology_close))
            }
        },
    )
}
