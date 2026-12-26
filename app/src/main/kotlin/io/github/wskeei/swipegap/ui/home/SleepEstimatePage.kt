package io.github.wskeei.swipegap.ui.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.data.SleepEstimateRange
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.ui.BlockerLockSheet
import io.github.wskeei.swipegap.ui.BlockerLockState
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassPullToRefreshBox
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable
data object SleepEstimateRoute : NavKey

internal data class SleepVisualPalette(
    val bedtime: Color,
    val bedtimeContainer: Color,
    val wake: Color,
    val wakeContainer: Color,
    val manual: Color,
    val manualContainer: Color,
    val goal: Color,
    val goalContainer: Color,
    val goalBand: Color,
    val weekday: Color,
    val weekend: Color,
)

@Composable
private fun rememberSleepPalette(): SleepVisualPalette {
    val isDark = LocalLiquidGlassPalette.current.isDark
    return remember(isDark) {
        if (isDark) {
            SleepVisualPalette(
                bedtime = LiquidGlassColors.DarkIndigo,
                bedtimeContainer = LiquidGlassColors.DarkIndigoContainer,
                wake = LiquidGlassColors.DarkTeal,
                wakeContainer = Color(0xFF10313A),
                manual = LiquidGlassColors.DarkOrange,
                manualContainer = Color(0xFF3A280A),
                goal = LiquidGlassColors.DarkGreen,
                goalContainer = LiquidGlassColors.DarkGreenContainer,
                goalBand = LiquidGlassColors.DarkIndigo.copy(alpha = 0.10f),
                weekday = LiquidGlassColors.DarkIndigo,
                weekend = LiquidGlassColors.DarkTeal,
            )
        } else {
            SleepVisualPalette(
                bedtime = LiquidGlassColors.LightIndigo,
                bedtimeContainer = LiquidGlassColors.LightIndigoContainer,
                wake = LiquidGlassColors.LightTeal,
                wakeContainer = Color(0xFFE4F6FA),
                manual = LiquidGlassColors.LightOrange,
                manualContainer = Color(0xFFFFF2DF),
                goal = LiquidGlassColors.LightGreen,
                goalContainer = LiquidGlassColors.LightGreenContainer,
                goalBand = LiquidGlassColors.LightIndigo.copy(alpha = 0.07f),
                weekday = LiquidGlassColors.LightIndigo,
                weekend = LiquidGlassColors.LightTeal,
            )
        }
    }
}

@Composable
fun SleepEstimatePage() {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val context = LocalContext.current
    val appContext = context.applicationContext
    val vm = viewModel { SleepEstimateVm(SleepEstimateRepository(appContext)) }
    val state by vm.state.collectAsState()
    val sleepModeConfig by SleepModeEngine.configFlow.collectAsState()
    val completedAt by SleepModeEngine.completion.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val languageTags = homeResources.configuration.locales.toLanguageTags()
    val listState = rememberLazyListState()
    val palette = rememberSleepPalette()
    var showMethodologyDialog by rememberSaveable { mutableStateOf(false) }
    var showSleepModeConfig by rememberSaveable { mutableStateOf(false) }
    var showSleepModeLock by rememberSaveable { mutableStateOf(false) }
    var showSleepModeStartConfirm by rememberSaveable { mutableStateOf(false) }
    var showOverlayPermissionDialog by rememberSaveable { mutableStateOf(false) }
    val lockState = remember { BlockerLockState() }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val largeTitleCollapse by rememberHomeTitleCollapse { rangePx ->
        if (listState.firstVisibleItemIndex > 0) {
            rangePx
        } else {
            listState.firstVisibleItemScrollOffset.toFloat()
        }
    }

    val pendingSleepConfirm by mainVm.pendingSleepModeConfirmFlow.collectAsState()
    LaunchedEffect(pendingSleepConfirm) {
        if (pendingSleepConfirm) {
            mainVm.pendingSleepModeConfirmFlow.value = false
            if (!SleepModeEngine.isActiveNow()) {
                if (Settings.canDrawOverlays(appContext)) {
                    showSleepModeStartConfirm = true
                } else {
                    showOverlayPermissionDialog = true
                }
            }
        }
    }

    LaunchedEffect(lifecycleOwner, vm, languageTags, completedAt) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            SleepModeEngine.checkAndFinishIfExpired()
            nowEpochMs = System.currentTimeMillis()
            vm.refresh()
            while (true) {
                delay(30_000L)
                nowEpochMs = System.currentTimeMillis()
            }
        }
    }

    fun goBack() {
        when {
            state.draft != null -> vm.closeEditor()
            state.goalDraft != null -> vm.closeGoalEditor()
            else -> mainVm.popPage()
        }
    }

    BackHandler(
        enabled = state.draft != null || state.goalDraft != null || state.saving,
        onBack = { if (!state.saving) goBack() },
    )

    if (showMethodologyDialog) {
        SleepMethodologyDialog(onDismiss = { showMethodologyDialog = false })
    }

    if (showSleepModeConfig) {
        SleepModeConfigBottomSheet(
            config = sleepModeConfig,
            nowEpochMs = nowEpochMs,
            palette = palette,
            onDismiss = { showSleepModeConfig = false },
            onSave = { reminderEnabled, reminderMin, autoExitMin, allowCalls ->
                val updated = SleepModeEngine.updateSchedule(
                    reminderEnabled = reminderEnabled,
                    reminderMinuteOfDay = reminderMin,
                    autoExitMinuteOfDay = autoExitMin,
                    allowPhoneCalls = allowCalls,
                )
                if (updated) {
                    toast(homeResources.getString(R.string.sleep_mode_toast_schedule_saved))
                    showSleepModeConfig = false
                } else {
                    toast(homeResources.getString(R.string.sleep_mode_toast_locked))
                }
            },
        )
    }

    if (showSleepModeLock) {
        BlockerLockSheet(
            title = homeResources.getString(R.string.sleep_mode_lock_sheet_title),
            description = homeResources.getString(R.string.sleep_mode_lock_sheet_desc),
            currentLockEndTime = sleepModeConfig.lockEndTime.takeIf { it > nowEpochMs },
            state = lockState,
            onDismiss = { showSleepModeLock = false },
            onLock = {
                val duration = lockState.durationMillis()
                if (duration > 0L && SleepModeEngine.lockSchedule(duration)) {
                    nowEpochMs = System.currentTimeMillis()
                    toast(homeResources.getString(R.string.sleep_mode_toast_lock_applied))
                    showSleepModeLock = false
                }
            },
        )
    }

    if (showSleepModeStartConfirm) {
        SleepModeStartConfirmDialog(
            config = sleepModeConfig,
            onDismiss = { showSleepModeStartConfirm = false },
            onConfirm = { confirmedEndMs ->
                showSleepModeStartConfirm = false
                when (SleepModeEngine.startSleepMode(confirmedEndMs)) {
                    SleepModeEngine.StartSleepResult.STARTED,
                    SleepModeEngine.StartSleepResult.ALREADY_ACTIVE -> {
                        nowEpochMs = System.currentTimeMillis()
                    }

                    SleepModeEngine.StartSleepResult.MISSING_OVERLAY_PERMISSION -> {
                        showOverlayPermissionDialog = true
                    }

                    SleepModeEngine.StartSleepResult.DEADLINE_CHANGED -> {
                        toast(homeResources.getString(R.string.sleep_mode_deadline_changed))
                    }

                    SleepModeEngine.StartSleepResult.LAUNCH_FAILED -> {
                        toast(homeResources.getString(R.string.sleep_mode_toast_launch_failed))
                    }
                }
            },
        )
    }

    if (showOverlayPermissionDialog) {
        SleepOverlayPermissionDialog(
            onDismiss = { showOverlayPermissionDialog = false },
            onGrant = {
                showOverlayPermissionDialog = false
                runCatching {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${appContext.packageName}"),
                    ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                    context.startActivity(intent)
                }
            },
        )
    }

    state.draft?.let { draft ->
        SleepCorrectionBottomSheet(
            draft = draft,
            saving = state.saving,
            editError = state.editError,
            palette = palette,
            onChange = vm::changeDraft,
            onDismiss = vm::closeEditor,
            onSave = vm::save,
            onRestoreAutomatic = { vm.reset(draft.wakeDate) },
            onDelete = { vm.delete(draft.wakeDate) },
        )
    }

    state.goalDraft?.let { goalDraft ->
        SleepGoalBottomSheet(
            draft = goalDraft,
            saving = state.saving,
            error = state.goalError,
            palette = palette,
            onChange = vm::changeGoalDraft,
            onDismiss = vm::closeGoalEditor,
            onSave = vm::saveGoal,
        )
    }

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                inlineTitleAlpha = { largeTitleCollapse },
                title = { Text(homeResources.getString(R.string.i18n_home_sleep_estimates)) },
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        contentDescription = homeResources.getString(R.string.i18n_home_back),
                        enabled = !state.saving,
                        onClick = ::goBack,
                    )
                },
                actions = {
                    LiquidGlassActionCluster(modifier = Modifier.padding(end = 6.dp)) {
                        PerfIconButton(
                            imageVector = PerfIcon.Schedule,
                            contentDescription = homeResources.getString(R.string.sleep_goal_row_title),
                            enabled = !state.saving && state.data != null,
                            onClick = vm::openGoalEditor,
                        )
                        PerfIconButton(
                            imageVector = PerfIcon.Info,
                            contentDescription = homeResources.getString(R.string.sleep_methodology_title),
                            onClick = { showMethodologyDialog = true },
                        )
                    }
                },
            )
        },
    ) { padding ->
        LiquidGlassPullToRefreshBox(
            isRefreshing = state.loading && state.data != null,
            onRefresh = vm::refresh,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.liquidGlassContentWidth(),
                    contentPadding = PaddingValues(
                        start = itemHorizontalPadding,
                        end = itemHorizontalPadding,
                        top = padding.calculateTopPadding() + 4.dp,
                        bottom = padding.calculateBottomPadding() + 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item("large-title") {
                        LiquidGlassLargeTitle(
                            title = homeResources.getString(R.string.i18n_home_sleep_estimates),
                            collapseFraction = { largeTitleCollapse },
                        )
                    }

                    item("sleep-mode-card") {
                        SleepModeControlCard(
                            config = sleepModeConfig,
                            nowEpochMs = nowEpochMs,
                            palette = palette,
                            onStartClick = {
                                if (Settings.canDrawOverlays(appContext)) {
                                    showSleepModeStartConfirm = true
                                } else {
                                    showOverlayPermissionDialog = true
                                }
                            },
                            onConfigClick = { showSleepModeConfig = true },
                            onLockClick = { showSleepModeLock = true },
                        )
                    }

                    item("range-selector") {
                        val ranges = SleepEstimateRange.entries
                        AdaptiveSegmentedSelector(
                            items = ranges,
                            selectedIndex = ranges.indexOf(state.selectedRange).coerceAtLeast(0),
                            labelProvider = ::sleepRangeLabel,
                            onSelect = { _, range -> vm.selectRange(range) },
                        )
                    }

                    if (state.loading && state.data == null) {
                        item("initial-loading") {
                            LiquidGlassGroupedCard {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = HomePhrase.LOADING.text(),
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }

                    if (state.loadError) {
                        item("load-error") {
                            LiquidGlassGroupedCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = homeResources.getString(
                                            R.string.i18n_home_could_not_read_the_latest_records_tap,
                                        ),
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.error,
                                    )
                                    TextButton(onClick = vm::refresh) {
                                        Text(homeResources.getString(R.string.i18n_home_refresh))
                                    }
                                }
                            }
                        }
                    }

                    val data = state.data
                    if (data != null) {
                        item("hero") {
                            SleepHeroOverviewCard(
                                summary = data.summary,
                                palette = palette,
                                onOpenGoal = vm::openGoalEditor,
                                onQuickAdd = vm::editMostRecentMissingOrToday,
                            )
                        }

                        item("chart") {
                            SleepInteractiveChartCard(
                                chart = data.chart,
                                mode = state.chartMode,
                                palette = palette,
                                onModeChange = vm::selectChartMode,
                                onEditRow = vm::edit,
                            )
                        }

                        item("tracking-heading") {
                            SleepGroupTitle(
                                title = homeResources.getString(R.string.sleep_tracking_section_title),
                            )
                        }

                        item("tracking-card") {
                            SleepTrackingAndGoalCard(
                                state = state,
                                data = data,
                                palette = palette,
                                onToggleTracking = vm::setTracking,
                                onOpenGoal = vm::openGoalEditor,
                            )
                        }

                        item("records-heading") {
                            SleepGroupTitle(
                                title = homeResources.getString(R.string.sleep_records_section_title),
                                trailing = homeResources.getString(R.string.sleep_records_grouped_caption),
                            )
                        }

                        item("records-list") {
                            val visibleRows = data.visibleRows
                            val maxCollapsed = 14
                            val displayRows = if (state.recordsExpanded || visibleRows.size <= maxCollapsed) {
                                visibleRows
                            } else {
                                visibleRows.take(maxCollapsed)
                            }
                            val hiddenCount = visibleRows.size - displayRows.size

                            LiquidGlassGroupedCard {
                                displayRows.forEachIndexed { index, row ->
                                    if (index > 0) {
                                        LiquidGlassInsetDivider()
                                    }
                                    SleepRecordRow(
                                        row = row,
                                        palette = palette,
                                        enabled = !state.saving,
                                        onClick = { vm.edit(row) },
                                    )
                                }
                                if (hiddenCount > 0) {
                                    LiquidGlassInsetDivider()
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(role = Role.Button, onClick = vm::expandRecords)
                                            .padding(vertical = 13.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = homeResources.getString(
                                                R.string.sleep_records_show_more,
                                                hiddenCount,
                                            ),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }

                        item("footer-note") {
                            Text(
                                text = homeResources.getString(R.string.sleep_footer_disclaimer),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(
                                        role = Role.Button,
                                        onClick = { showMethodologyDialog = true },
                                    )
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
