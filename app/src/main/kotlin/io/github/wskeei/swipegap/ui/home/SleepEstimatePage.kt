package io.github.wskeei.swipegap.ui.home

import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.data.SleepEstimateRange
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.data.SleepModeConfig
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.ui.BlockerLockSheet
import io.github.wskeei.swipegap.ui.BlockerLockState
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassDestructiveButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassPullToRefreshBox
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.LockRemainingFormatter
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.ceil
import kotlin.math.max

@Serializable
data object SleepEstimateRoute : NavKey

private data class SleepVisualPalette(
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

@Composable
private fun SleepGroupTitle(
    title: String,
    trailing: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!trailing.isNullOrBlank()) {
            Text(
                text = trailing,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SleepHeroOverviewCard(
    summary: SleepSummaryPresentation,
    palette: SleepVisualPalette,
    onOpenGoal: () -> Unit,
    onQuickAdd: () -> Unit,
) {
    val homeResources = LocalResources.current
    val fontScale = LocalDensity.current.fontScale
    val raw = summary.summary

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (summary.avgDurationText == null) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(palette.bedtimeContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.DarkMode,
                                modifier = Modifier.size(18.dp),
                                tint = palette.bedtime,
                                contentDescription = null,
                            )
                        }
                        Text(
                            text = homeResources.getString(R.string.i18n_home_no_complete_records),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Text(
                        text = homeResources.getString(R.string.sleep_chart_empty_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LiquidGlassTonalButton(onClick = onQuickAdd) {
                        PerfIcon(
                            imageVector = PerfIcon.Add,
                            modifier = Modifier.size(18.dp),
                            contentDescription = null,
                        )
                        Text(homeResources.getString(R.string.sleep_empty_cta_add_last_night))
                    }
                }
            } else {
                // Top headline: Average duration + period delta pill
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = homeResources.getString(R.string.sleep_hero_avg_inactive),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        summary.deltaText?.let { deltaText ->
                            val pillColor = when (summary.deltaPositive) {
                                true -> palette.goalContainer
                                false -> palette.manualContainer
                                null -> MaterialTheme.colorScheme.surfaceContainerHighest
                            }
                            val textColor = when (summary.deltaPositive) {
                                true -> palette.goal
                                false -> palette.manual
                                null -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(shape = CircleShape, color = pillColor) {
                                Text(
                                    text = deltaText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.SemiBold,
                                    color = textColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = summary.avgDurationText,
                        style = MaterialTheme.typography.headlineLarge.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = homeResources.getString(
                                R.string.sleep_hero_recorded_coverage,
                                raw.completeCount,
                                raw.totalDays,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (summary.minDurationText != null && summary.maxDurationText != null && raw.completeCount >= 2) {
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = homeResources.getString(
                                    R.string.sleep_hero_range_span,
                                    summary.minDurationText,
                                    summary.maxDurationText,
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        summary.nightWakeAvgText?.let { wakeAvg ->
                            Text(
                                text = "·",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = wakeAvg,
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // 3-tile Apple Health metrics row: Avg Bedtime, Avg Wake, Goal/Streak
                val bedtimeTile: @Composable (Modifier) -> Unit = { m ->
                    SleepHeroMetricTile(
                        icon = PerfIcon.DarkMode,
                        accent = palette.bedtime,
                        label = homeResources.getString(R.string.sleep_metric_avg_bedtime),
                        value = summary.avgBedtimeText ?: "—",
                        subtitle = summary.bedtimeSpreadText
                            ?: if (raw.completeCount >= 2) homeResources.getString(R.string.sleep_metric_consistent) else null,
                        onClick = null,
                        modifier = m,
                    )
                }
                val wakeTile: @Composable (Modifier) -> Unit = { m ->
                    SleepHeroMetricTile(
                        icon = PerfIcon.LightMode,
                        accent = palette.wake,
                        label = homeResources.getString(R.string.sleep_metric_avg_wake),
                        value = summary.avgWakeText ?: "—",
                        subtitle = summary.wakeSpreadText
                            ?: if (raw.completeCount >= 2) homeResources.getString(R.string.sleep_metric_consistent) else null,
                        onClick = null,
                        modifier = m,
                    )
                }
                val goalTile: @Composable (Modifier) -> Unit = { m ->
                    val goalEnabled = summary.goal.enabled && summary.goal.isValid()
                    SleepHeroMetricTile(
                        icon = PerfIcon.Schedule,
                        accent = if (goalEnabled) palette.goal else MaterialTheme.colorScheme.primary,
                        label = homeResources.getString(R.string.sleep_metric_goal),
                        value = summary.goalMetText ?: homeResources.getString(R.string.sleep_metric_goal_setup),
                        subtitle = if (goalEnabled) {
                            summary.goalStreakText ?: sleepCompactDurationLabel(summary.goal.targetDurationMinutes.toLong())
                        } else {
                            homeResources.getString(R.string.sleep_metric_goal_setup_hint)
                        },
                        onClick = onOpenGoal,
                        modifier = m,
                    )
                }

                val sleepTextMeasurer = rememberTextMeasurer()
                val sleepDensity = LocalDensity.current
                val sleepMetricValStyle = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                )
                val bedtimeVal = summary.avgBedtimeText ?: "—"
                val wakeVal = summary.avgWakeText ?: "—"
                val goalVal = summary.goalMetText ?: homeResources.getString(R.string.sleep_metric_goal_setup)
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val availPx = with(sleepDensity) { maxWidth.toPx() }
                    val gapPx = with(sleepDensity) { 8.dp.toPx() }
                    val padPx = with(sleepDensity) { 22.dp.toPx() }
                    val threeColInnerPx = ((availPx - gapPx * 2f) / 3f - padPx).coerceAtLeast(0f)
                    val maxValPx = listOf(bedtimeVal, wakeVal, goalVal).maxOf {
                        sleepTextMeasurer.measure(it, style = sleepMetricValStyle, maxLines = 1).size.width.toFloat()
                    }
                    if (fontScale >= 1.3f || maxValPx > threeColInnerPx) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                bedtimeTile(Modifier.weight(1f).fillMaxHeight())
                                wakeTile(Modifier.weight(1f).fillMaxHeight())
                            }
                            goalTile(Modifier.fillMaxWidth())
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            bedtimeTile(Modifier.weight(1f).fillMaxHeight())
                            wakeTile(Modifier.weight(1f).fillMaxHeight())
                            goalTile(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                }

                // Weekday vs Weekend comparison bar (when both exist)
                if (summary.weekdayAvgText != null && summary.weekendAvgText != null) {
                    WeekdayWeekendStrip(
                        weekdayMinutes = raw.weekdayAvgDurationMinutes ?: 0L,
                        weekendMinutes = raw.weekendAvgDurationMinutes ?: 0L,
                        weekdayText = summary.weekdayAvgText,
                        weekendText = summary.weekendAvgText,
                        diffText = summary.weekendDiffText,
                        palette = palette,
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepHeroMetricTile(
    icon: ImageVector,
    accent: Color,
    label: String,
    value: String,
    subtitle: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                PerfIcon(
                    imageVector = icon,
                    modifier = Modifier.size(13.dp),
                    tint = accent,
                    contentDescription = null,
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun WeekdayWeekendStrip(
    weekdayMinutes: Long,
    weekendMinutes: Long,
    weekdayText: String,
    weekendText: String,
    diffText: String?,
    palette: SleepVisualPalette,
) {
    val homeResources = LocalResources.current
    val maxBar = max(max(weekdayMinutes, weekendMinutes), 60L).toFloat()
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = homeResources.getString(R.string.sleep_weekday_vs_weekend),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!diffText.isNullOrBlank()) {
                    Text(
                        text = diffText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = palette.wake,
                    )
                }
            }
            ComparisonBarRow(
                label = homeResources.getString(R.string.sleep_weekday_label),
                valueText = weekdayText,
                fraction = (weekdayMinutes / maxBar).coerceIn(0.08f, 1f),
                barColor = palette.weekday,
            )
            ComparisonBarRow(
                label = homeResources.getString(R.string.sleep_weekend_label),
                valueText = weekendText,
                fraction = (weekendMinutes / maxBar).coerceIn(0.08f, 1f),
                barColor = palette.weekend,
            )
        }
    }
}

@Composable
private fun ComparisonBarRow(
    label: String,
    valueText: String,
    fraction: Float,
    barColor: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.widthIn(min = 48.dp),
            maxLines = 1,
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(7.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(barColor),
            )
        }
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 56.dp),
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SleepInteractiveChartCard(
    chart: SleepChartPresentation,
    mode: SleepChartMode,
    palette: SleepVisualPalette,
    onModeChange: (SleepChartMode) -> Unit,
    onEditRow: (SleepDayPresentation) -> Unit,
) {
    val homeResources = LocalResources.current
    val scopeKey = "${chart.range.name}_${chart.bars.firstOrNull()?.row?.day?.wakeDate}_${chart.bars.lastOrNull()?.row?.day?.wakeDate}"
    var selectedIndex by rememberSaveable(scopeKey) { mutableIntStateOf(-1) }

    val defaultIndex = remember(chart.bars) {
        chart.bars.indexOfLast { it.hasRecord }.takeIf { it >= 0 } ?: chart.bars.lastIndex
    }
    val effectiveIndex = if (selectedIndex in chart.bars.indices) selectedIndex else defaultIndex
    val selectedBar = chart.bars.getOrNull(effectiveIndex)

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val modes = SleepChartMode.entries
            val chartHeaderFontScale = LocalDensity.current.fontScale
            val chartTitle = if (mode == SleepChartMode.SCHEDULE) {
                homeResources.getString(R.string.sleep_chart_schedule_title)
            } else {
                homeResources.getString(R.string.sleep_chart_duration_title)
            }
            val modeSelector: @Composable (Modifier) -> Unit = { mod ->
                Box(modifier = mod) {
                    LiquidGlassSegmentedControl(
                        items = modes,
                        selectedIndex = modes.indexOf(mode).coerceAtLeast(0),
                        labelProvider = { m ->
                            when (m) {
                                SleepChartMode.SCHEDULE -> homeResources.getString(R.string.sleep_chart_mode_schedule)
                                SleepChartMode.DURATION -> homeResources.getString(R.string.sleep_chart_mode_duration)
                            }
                        },
                        onSelect = { _, m -> onModeChange(m) },
                    )
                }
            }
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth < 340.dp || chartHeaderFontScale >= 1.25f) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = chartTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        modeSelector(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = chartTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        modeSelector(Modifier.width(172.dp))
                    }
                }
            }

            if (!chart.hasAnyRecord) {
                Text(
                    text = homeResources.getString(R.string.sleep_chart_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics {
                        contentDescription = if (mode == SleepChartMode.SCHEDULE) {
                            chart.scheduleSemanticSummary
                        } else {
                            chart.durationSemanticSummary
                        }
                    },
                )
            } else {
                // Apple-style floating inspector strip for the selected day
                if (selectedBar != null) {
                    SleepChartInspectorStrip(
                        bar = selectedBar,
                        palette = palette,
                        onEdit = { onEditRow(selectedBar.row) },
                    )
                }

                AnimatedContent(
                    targetState = mode,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "sleep_chart_mode",
                ) { activeMode ->
                    if (activeMode == SleepChartMode.SCHEDULE) {
                        SleepScheduleRangeCanvas(
                            chart = chart,
                            selectedIndex = effectiveIndex,
                            palette = palette,
                            onSelectIndex = { selectedIndex = it },
                        )
                    } else {
                        SleepDurationBarCanvas(
                            chart = chart,
                            selectedIndex = effectiveIndex,
                            palette = palette,
                            onSelectIndex = { selectedIndex = it },
                        )
                    }
                }

                // Legend row
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ChartLegendDot(
                        color = palette.bedtime,
                        label = homeResources.getString(R.string.sleep_chart_legend_auto),
                    )
                    ChartLegendDot(
                        color = palette.manual,
                        label = homeResources.getString(R.string.sleep_chart_legend_manual),
                    )
                    if (chart.targetDurationMinutes != null) {
                        ChartLegendDash(
                            color = palette.goal,
                            label = homeResources.getString(R.string.sleep_chart_legend_goal),
                        )
                    }
                    if (mode == SleepChartMode.DURATION && chart.avgDurationMinutes != null) {
                        ChartLegendDash(
                            color = palette.wake,
                            label = homeResources.getString(R.string.sleep_chart_legend_avg),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepChartInspectorStrip(
    bar: SleepScheduleBar,
    palette: SleepVisualPalette,
    onEdit: () -> Unit,
) {
    val homeResources = LocalResources.current
    val row = bar.row
    val isManual = row.day.source == SleepEstimateSource.MANUAL

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                if (row.minutes == null) {
                    Text(
                        text = homeResources.getString(
                            R.string.sleep_inspector_missing,
                            "${row.dateLabel} · ${row.weekdayLabel}",
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (isManual) palette.manual else palette.bedtime),
                        )
                        Text(
                            text = "${row.dateLabel} · ${row.weekdayLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = sleepCompactDurationLabel(row.minutes),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Text(
                        text = homeResources.getString(
                            R.string.sleep_inspector_time_range,
                            row.bedtimeClockLabel ?: "--:--",
                            row.wakeClockLabel ?: "--:--",
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onEdit),
            ) {
                Text(
                    text = if (row.minutes == null) {
                        homeResources.getString(R.string.sleep_inspector_add)
                    } else {
                        homeResources.getString(R.string.sleep_inspector_edit)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SleepScheduleRangeCanvas(
    chart: SleepChartPresentation,
    selectedIndex: Int,
    palette: SleepVisualPalette,
    onSelectIndex: (Int) -> Unit,
) {
    val view = LocalView.current
    val textMeasurer = rememberTextMeasurer()
    val outline = MaterialTheme.colorScheme.outlineVariant
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerHighest
    val axisLabelStyle = TextStyle(
        color = onSurfaceVariant,
        fontSize = 10.sp,
        fontFeatureSettings = "tnum",
    )
    val selectedAxisStyle = TextStyle(
        color = onSurface,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )

    val bars = chart.bars
    val count = bars.size.coerceAtLeast(1)
    val density = LocalDensity.current
    val dynamicLeftPadPx = remember(chart.scheduleTickMinutes, axisLabelStyle, density) {
        val maxYWidth = chart.scheduleTickMinutes.maxOfOrNull {
            textMeasurer.measure(sleepMinuteOfDayLabel(it), axisLabelStyle).size.width.toFloat()
        } ?: 0f
        maxOf(with(density) { 42.dp.toPx() }, maxYWidth + with(density) { 8.dp.toPx() })
    }
    val dynamicBottomPadPx = remember(axisLabelStyle, density) {
        val labelH = textMeasurer.measure("12/31", axisLabelStyle).size.height.toFloat()
        maxOf(with(density) { 24.dp.toPx() }, labelH + with(density) { 10.dp.toPx() })
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(212.dp)
            .semantics { contentDescription = chart.scheduleSemanticSummary }
            .pointerInput(bars, dynamicLeftPadPx) {
                val leftPad = dynamicLeftPadPx
                val rightPad = 8.dp.toPx()
                fun resolveIdx(x: Float): Int {
                    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val slotW = plotW / count
                    return ((x - leftPad) / slotW).toInt().coerceIn(0, bars.lastIndex)
                }
                detectTapGestures { offset ->
                    if (bars.isNotEmpty()) {
                        val idx = resolveIdx(offset.x)
                        if (idx != selectedIndex) {
                            LiquidGlassHaptics.segmentTick(view)
                            onSelectIndex(idx)
                        }
                    }
                }
            }
            .pointerInput(bars, dynamicLeftPadPx) {
                val leftPad = dynamicLeftPadPx
                val rightPad = 8.dp.toPx()
                fun resolveIdx(x: Float): Int {
                    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val slotW = plotW / count
                    return ((x - leftPad) / slotW).toInt().coerceIn(0, bars.lastIndex)
                }
                detectDragGestures { change, _ ->
                    if (bars.isNotEmpty()) {
                        change.consume()
                        val idx = resolveIdx(change.position.x)
                        if (idx != selectedIndex) {
                            LiquidGlassHaptics.segmentTick(view)
                            onSelectIndex(idx)
                        }
                    }
                }
            },
    ) {
        val leftPad = dynamicLeftPadPx
        val rightPad = 8.dp.toPx()
        val topPad = 10.dp.toPx()
        val bottomPad = dynamicBottomPadPx
        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val minMin = chart.scheduleMinMinute.toFloat()
        val maxMin = chart.scheduleMaxMinute.toFloat()
        val span = (maxMin - minMin).coerceAtLeast(60f)

        fun yFor(offsetMin: Float): Float =
            topPad + ((offsetMin - minMin) / span).coerceIn(0f, 1f) * plotH

        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

        // Goal band & reference lines (Apple Health style)
        if (chart.targetBedtimeOffset != null && chart.targetWakeOffset != null) {
            val goalTop = yFor(chart.targetBedtimeOffset)
            val goalBottom = yFor(chart.targetWakeOffset)
            drawRect(
                color = palette.goalBand,
                topLeft = Offset(leftPad, goalTop),
                size = Size(plotW, (goalBottom - goalTop).coerceAtLeast(1f)),
            )
            drawLine(
                color = palette.goal.copy(alpha = 0.65f),
                start = Offset(leftPad, goalTop),
                end = Offset(size.width - rightPad, goalTop),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = dash,
            )
            drawLine(
                color = palette.goal.copy(alpha = 0.65f),
                start = Offset(leftPad, goalBottom),
                end = Offset(size.width - rightPad, goalBottom),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = dash,
            )
        }

        // Horizontal Y-axis clock gridlines & labels
        chart.scheduleTickMinutes.forEach { tickMin ->
            val y = yFor(tickMin.toFloat())
            val isMidnight = Math.floorMod(tickMin, 1440) == 0
            drawLine(
                color = outline.copy(alpha = if (isMidnight) 0.72f else 0.40f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = if (isMidnight) 1.1.dp.toPx() else 0.8.dp.toPx(),
                pathEffect = if (isMidnight) null else dash,
            )
            val measured = textMeasurer.measure(sleepMinuteOfDayLabel(tickMin), axisLabelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                    y = (y - measured.size.height / 2f).coerceIn(0f, size.height - bottomPad),
                ),
            )
        }

        val slotW = plotW / count
        val barWidth = when {
            count <= 7 -> (slotW * 0.42f).coerceIn(10.dp.toPx(), 20.dp.toPx())
            count <= 14 -> (slotW * 0.52f).coerceIn(6.dp.toPx(), 13.dp.toPx())
            count <= 30 -> (slotW * 0.62f).coerceIn(3.5.dp.toPx(), 8.dp.toPx())
            else -> (slotW * 0.72f).coerceIn(2.dp.toPx(), 4.dp.toPx())
        }
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        // Selected column subtle highlight
        if (selectedIndex in bars.indices) {
            val cx = leftPad + slotW * (selectedIndex + 0.5f)
            drawRoundRect(
                color = surfaceLow.copy(alpha = 0.55f),
                topLeft = Offset(cx - slotW * 0.42f, topPad),
                size = Size(slotW * 0.84f, plotH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
        }

        // Draw floating sleep schedule capsules
        bars.forEachIndexed { index, bar ->
            val cx = leftPad + slotW * (index + 0.5f)
            val isSelected = index == selectedIndex
            val bed = bar.bedtimeOffsetMinutes
            val wake = bar.wakeOffsetMinutes
            if (bed != null && wake != null) {
                val topY = yFor(bed)
                val bottomY = yFor(wake)
                val barH = (bottomY - topY).coerceAtLeast(barWidth)
                val isManual = bar.row.day.source == SleepEstimateSource.MANUAL
                val brush = if (isManual) {
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.manual.copy(alpha = if (isSelected) 1f else 0.85f),
                            palette.bedtime.copy(alpha = if (isSelected) 0.95f else 0.75f),
                        ),
                        startY = topY,
                        endY = topY + barH,
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.bedtime.copy(alpha = if (isSelected) 1f else 0.85f),
                            palette.wake.copy(alpha = if (isSelected) 1f else 0.85f),
                        ),
                        startY = topY,
                        endY = topY + barH,
                    )
                }
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(cx - barWidth / 2f, topY),
                    size = Size(barWidth, barH),
                    cornerRadius = radius,
                )
                if (isSelected) {
                    drawRoundRect(
                        color = onSurface.copy(alpha = 0.35f),
                        topLeft = Offset(cx - barWidth / 2f - 1.dp.toPx(), topY - 1.dp.toPx()),
                        size = Size(barWidth + 2.dp.toPx(), barH + 2.dp.toPx()),
                        cornerRadius = CornerRadius(barWidth / 2f + 1.dp.toPx(), barWidth / 2f + 1.dp.toPx()),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
            } else if (count <= 14) {
                // Subtle empty slot dot for missing days in 7D/14D view
                drawCircle(
                    color = outline.copy(alpha = 0.45f),
                    radius = 2.dp.toPx(),
                    center = Offset(cx, topPad + plotH / 2f),
                )
            }
        }

        // X-axis date/weekday labels with smart non-overlapping stride + collision check
        val maxLabels = if (count <= 7) 7 else 5
        val stride = if (count <= maxLabels) 1 else ceil((count - 1).toFloat() / (maxLabels - 1)).toInt()
        val minGapPx = 6.dp.toPx()
        var lastLabelRight = Float.NEGATIVE_INFINITY
        bars.forEachIndexed { index, bar ->
            val showLabel = index == 0 || index == bars.lastIndex || (index % stride == 0 && bars.lastIndex - index >= stride / 2)
            if (showLabel) {
                val style = if (index == selectedIndex) selectedAxisStyle else axisLabelStyle
                val measured = textMeasurer.measure(bar.shortAxisLabel, style)
                val cx = leftPad + slotW * (index + 0.5f)
                val x = (cx - measured.size.width / 2f).coerceIn(leftPad, (size.width - rightPad - measured.size.width).coerceAtLeast(leftPad))
                if (x >= lastLabelRight + minGapPx || lastLabelRight == Float.NEGATIVE_INFINITY) {
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(x, size.height - bottomPad + 6.dp.toPx()),
                    )
                    lastLabelRight = x + measured.size.width
                }
            }
        }
    }
}

@Composable
private fun SleepDurationBarCanvas(
    chart: SleepChartPresentation,
    selectedIndex: Int,
    palette: SleepVisualPalette,
    onSelectIndex: (Int) -> Unit,
) {
    val view = LocalView.current
    val textMeasurer = rememberTextMeasurer()
    val outline = MaterialTheme.colorScheme.outlineVariant
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerHighest
    val axisLabelStyle = TextStyle(
        color = onSurfaceVariant,
        fontSize = 10.sp,
        fontFeatureSettings = "tnum",
    )
    val selectedAxisStyle = TextStyle(
        color = onSurface,
        fontSize = 10.sp,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum",
    )

    val bars = chart.bars
    val count = bars.size.coerceAtLeast(1)
    val density = LocalDensity.current
    val dynamicLeftPadPx = remember(chart.durationTickHours, axisLabelStyle, density) {
        val maxYWidth = chart.durationTickHours.maxOfOrNull {
            textMeasurer.measure("${it}h", axisLabelStyle).size.width.toFloat()
        } ?: 0f
        maxOf(with(density) { 34.dp.toPx() }, maxYWidth + with(density) { 8.dp.toPx() })
    }
    val dynamicBottomPadPx = remember(axisLabelStyle, density) {
        val labelH = textMeasurer.measure("12/31", axisLabelStyle).size.height.toFloat()
        maxOf(with(density) { 24.dp.toPx() }, labelH + with(density) { 10.dp.toPx() })
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(212.dp)
            .semantics { contentDescription = chart.durationSemanticSummary }
            .pointerInput(bars, dynamicLeftPadPx) {
                val leftPad = dynamicLeftPadPx
                val rightPad = 8.dp.toPx()
                fun resolveIdx(x: Float): Int {
                    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val slotW = plotW / count
                    return ((x - leftPad) / slotW).toInt().coerceIn(0, bars.lastIndex)
                }
                detectTapGestures { offset ->
                    if (bars.isNotEmpty()) {
                        val idx = resolveIdx(offset.x)
                        if (idx != selectedIndex) {
                            LiquidGlassHaptics.segmentTick(view)
                            onSelectIndex(idx)
                        }
                    }
                }
            }
            .pointerInput(bars, dynamicLeftPadPx) {
                val leftPad = dynamicLeftPadPx
                val rightPad = 8.dp.toPx()
                fun resolveIdx(x: Float): Int {
                    val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val slotW = plotW / count
                    return ((x - leftPad) / slotW).toInt().coerceIn(0, bars.lastIndex)
                }
                detectDragGestures { change, _ ->
                    if (bars.isNotEmpty()) {
                        change.consume()
                        val idx = resolveIdx(change.position.x)
                        if (idx != selectedIndex) {
                            LiquidGlassHaptics.segmentTick(view)
                            onSelectIndex(idx)
                        }
                    }
                }
            },
    ) {
        val leftPad = dynamicLeftPadPx
        val rightPad = 8.dp.toPx()
        val topPad = 10.dp.toPx()
        val bottomPad = dynamicBottomPadPx
        val plotW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
        val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
        val maxMin = chart.durationMaxMinutes.toFloat().coerceAtLeast(60f)

        fun yForMinutes(minutes: Float): Float =
            topPad + (1f - (minutes / maxMin).coerceIn(0f, 1f)) * plotH

        val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))

        // Horizontal Y-axis hour ticks
        chart.durationTickHours.forEach { hr ->
            val y = yForMinutes(hr * 60f)
            drawLine(
                color = outline.copy(alpha = if (hr == 0) 0.72f else 0.40f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = if (hr == 0) 1.1.dp.toPx() else 0.8.dp.toPx(),
                pathEffect = if (hr == 0) null else dash,
            )
            val measured = textMeasurer.measure("${hr}h", axisLabelStyle)
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    x = (leftPad - measured.size.width - 6.dp.toPx()).coerceAtLeast(0f),
                    y = (y - measured.size.height / 2f).coerceIn(0f, size.height - bottomPad),
                ),
            )
        }

        val slotW = plotW / count
        val barWidth = when {
            count <= 7 -> (slotW * 0.44f).coerceIn(10.dp.toPx(), 22.dp.toPx())
            count <= 14 -> (slotW * 0.54f).coerceIn(6.dp.toPx(), 14.dp.toPx())
            count <= 30 -> (slotW * 0.64f).coerceIn(3.5.dp.toPx(), 8.dp.toPx())
            else -> (slotW * 0.74f).coerceIn(2.dp.toPx(), 4.dp.toPx())
        }
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)

        if (selectedIndex in bars.indices) {
            val cx = leftPad + slotW * (selectedIndex + 0.5f)
            drawRoundRect(
                color = surfaceLow.copy(alpha = 0.55f),
                topLeft = Offset(cx - slotW * 0.42f, topPad),
                size = Size(slotW * 0.84f, plotH),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
        }

        // Bars
        val baselineY = yForMinutes(0f)
        bars.forEachIndexed { index, bar ->
            val minutes = bar.row.minutes ?: return@forEachIndexed
            val cx = leftPad + slotW * (index + 0.5f)
            val isSelected = index == selectedIndex
            val topY = yForMinutes(minutes.toFloat())
            val barH = (baselineY - topY).coerceAtLeast(3.dp.toPx())
            val baseColor = when {
                bar.row.day.source == SleepEstimateSource.MANUAL -> palette.manual
                bar.row.meetsGoal == true -> palette.goal
                else -> palette.bedtime
            }
            drawRoundRect(
                color = baseColor.copy(alpha = if (isSelected) 1f else 0.78f),
                topLeft = Offset(cx - barWidth / 2f, topY),
                size = Size(barWidth, barH),
                cornerRadius = radius,
            )
        }

        // Average duration reference line
        chart.avgDurationMinutes?.let { avg ->
            val y = yForMinutes(avg.toFloat())
            drawLine(
                color = palette.wake.copy(alpha = 0.85f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.4.dp.toPx(),
                pathEffect = dash,
            )
        }

        // Goal duration reference line
        chart.targetDurationMinutes?.let { target ->
            val y = yForMinutes(target.toFloat())
            drawLine(
                color = palette.goal.copy(alpha = 0.85f),
                start = Offset(leftPad, y),
                end = Offset(size.width - rightPad, y),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = dash,
            )
        }

        // X-axis labels with collision check
        val maxLabels = if (count <= 7) 7 else 5
        val stride = if (count <= maxLabels) 1 else ceil((count - 1).toFloat() / (maxLabels - 1)).toInt()
        val minGapPx = 6.dp.toPx()
        var lastLabelRight = Float.NEGATIVE_INFINITY
        bars.forEachIndexed { index, bar ->
            val showLabel = index == 0 || index == bars.lastIndex || (index % stride == 0 && bars.lastIndex - index >= stride / 2)
            if (showLabel) {
                val style = if (index == selectedIndex) selectedAxisStyle else axisLabelStyle
                val measured = textMeasurer.measure(bar.shortAxisLabel, style)
                val cx = leftPad + slotW * (index + 0.5f)
                val x = (cx - measured.size.width / 2f).coerceIn(leftPad, (size.width - rightPad - measured.size.width).coerceAtLeast(leftPad))
                if (x >= lastLabelRight + minGapPx || lastLabelRight == Float.NEGATIVE_INFINITY) {
                    drawText(
                        textLayoutResult = measured,
                        topLeft = Offset(x, size.height - bottomPad + 6.dp.toPx()),
                    )
                    lastLabelRight = x + measured.size.width
                }
            }
        }
    }
}

@Composable
private fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ChartLegendDash(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .width(12.dp)
                .height(2.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SleepTrackingAndGoalCard(
    state: SleepEstimateUiState,
    data: SleepScreenData,
    palette: SleepVisualPalette,
    onToggleTracking: (Boolean) -> Unit,
    onOpenGoal: () -> Unit,
) {
    val homeResources = LocalResources.current
    LiquidGlassGroupedCard {
        val canToggle = !state.saving && !state.loading && (data.supportsAutomatic || data.trackingEnabled)
        val subtitle = when {
            !data.supportsAutomatic -> homeResources.getString(
                R.string.i18n_home_automatic_estimates_require_a_secure_screen_lock,
            )
            data.trackingEnabled -> homeResources.getString(R.string.sleep_tracking_active_subtitle)
            else -> homeResources.getString(R.string.sleep_tracking_off_subtitle)
        }
        TextSwitch(
            title = homeResources.getString(R.string.i18n_home_automatic_estimate),
            subtitle = subtitle,
            checked = data.trackingEnabled,
            onCheckedChange = onToggleTracking,
            enabled = canToggle,
            onClick = if (canToggle) ({ onToggleTracking(!data.trackingEnabled) }) else null,
        )
        if (state.trackingError) {
            Text(
                text = homeResources.getString(R.string.i18n_home_could_not_update_automatic_recording_try_again),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
            )
        }

        LiquidGlassInsetDivider()

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !state.saving, role = Role.Button, onClick = onOpenGoal)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (data.goal.enabled) palette.goalContainer else MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Schedule,
                    modifier = Modifier.size(18.dp),
                    tint = if (data.goal.enabled) palette.goal else MaterialTheme.colorScheme.onSurfaceVariant,
                    contentDescription = null,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = homeResources.getString(R.string.sleep_goal_row_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (data.goal.enabled) {
                        data.summary.goalTargetSummaryText
                    } else {
                        homeResources.getString(R.string.sleep_goal_row_off)
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                contentDescription = null,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SleepRecordRow(
    row: SleepDayPresentation,
    palette: SleepVisualPalette,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val homeResources = LocalResources.current
    val source = row.day.source
    val badgeText = when (source) {
        SleepEstimateSource.AUTOMATIC -> homeResources.getString(R.string.sleep_record_badge_auto)
        SleepEstimateSource.MANUAL -> homeResources.getString(R.string.sleep_record_badge_manual)
        SleepEstimateSource.MISSING -> homeResources.getString(R.string.sleep_record_badge_missing)
    }
    val badgeBg = when (source) {
        SleepEstimateSource.AUTOMATIC -> palette.bedtimeContainer
        SleepEstimateSource.MANUAL -> palette.manualContainer
        SleepEstimateSource.MISSING -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val badgeFg = when (source) {
        SleepEstimateSource.AUTOMATIC -> palette.bedtime
        SleepEstimateSource.MANUAL -> palette.manual
        SleepEstimateSource.MISSING -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${row.dateLabel} · ${row.weekdayLabel}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(shape = CircleShape, color = badgeBg) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                if (source == SleepEstimateSource.AUTOMATIC && row.day.nightWakeCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = homeResources.getString(
                                R.string.sleep_record_night_wakes,
                                row.day.nightWakeCount,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                if (row.meetsGoal == true) {
                    PerfIcon(
                        imageVector = PerfIcon.Check,
                        modifier = Modifier.size(14.dp),
                        tint = palette.goal,
                        contentDescription = null,
                    )
                }
            }

            if (row.minutes != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.DarkMode,
                        modifier = Modifier.size(13.dp),
                        tint = palette.bedtime,
                        contentDescription = null,
                    )
                    Text(
                        text = row.bedtimeClockLabel ?: "--:--",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(palette.bedtime.copy(alpha = 0.7f), palette.wake.copy(alpha = 0.7f)),
                                ),
                            ),
                    )
                    PerfIcon(
                        imageVector = PerfIcon.LightMode,
                        modifier = Modifier.size(13.dp),
                        tint = palette.wake,
                        contentDescription = null,
                    )
                    Text(
                        text = row.wakeClockLabel ?: "--:--",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = homeResources.getString(R.string.sleep_record_tap_to_add),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            if (row.minutes != null) {
                Text(
                    text = sleepCompactDurationLabel(row.minutes),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            contentDescription = null,
        )
    }
}

@Composable
private fun SleepCorrectionBottomSheet(
    draft: SleepCorrectionDraft,
    saving: Boolean,
    editError: String?,
    palette: SleepVisualPalette,
    onChange: ((SleepCorrectionDraft) -> SleepCorrectionDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onRestoreAutomatic: () -> Unit,
    onDelete: () -> Unit,
) {
    val homeResources = LocalResources.current
    val context = LocalContext.current
    val view = LocalView.current
    var confirmDelete by remember(draft.wakeDate) { mutableStateOf(false) }

    fun pickTime(initial: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
            initial.hour,
            initial.minute,
            true,
        ).show()
    }

    LiquidGlassModalBottomSheet(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Sheet title & live duration preview pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "${sleepDayLabel(draft.wakeDate)} · ${sleepWeekdayLabel(draft.wakeDate)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = draft.previewMinutes?.let {
                            homeResources.getString(
                                R.string.sleep_editor_preview_duration,
                                sleepDurationLabel(it),
                            )
                        } ?: homeResources.getString(R.string.sleep_editor_select_both_hint),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = if (draft.previewMinutes != null) palette.bedtime else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )
                }
                TextButton(onClick = onDismiss, enabled = !saving) {
                    Text(homeResources.getString(R.string.i18n_home_cancel))
                }
            }

            // Bedtime date selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = homeResources.getString(R.string.i18n_home_bedtime_date),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val dates = remember(draft.wakeDate) { listOf(draft.wakeDate.minusDays(1), draft.wakeDate) }
                LiquidGlassSegmentedControl(
                    items = dates,
                    selectedIndex = dates.indexOf(draft.bedtimeDate).coerceAtLeast(0),
                    labelProvider = { d ->
                        val tag = if (d == draft.wakeDate) {
                            homeResources.getString(R.string.sleep_editor_same_day)
                        } else {
                            homeResources.getString(R.string.sleep_editor_prev_day)
                        }
                        "$tag (${sleepDayLabel(d)})"
                    },
                    onSelect = { _, day -> if (!saving) onChange { it.copy(bedtimeDate = day) } },
                )
            }

            // Adaptive Apple-style tactile Bedtime & Wake time cards with ±15m steppers
            val pickerFontScale = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val bedtimePicker: @Composable (Modifier) -> Unit = { mod ->
                    SleepTimePickerTile(
                        icon = PerfIcon.DarkMode,
                        accent = palette.bedtime,
                        accentContainer = palette.bedtimeContainer,
                        title = homeResources.getString(R.string.i18n_home_bedtime),
                        timeText = draft.bedtime?.let(::sleepTimeLabel) ?: "--:--",
                        enabled = !saving,
                        onPickTime = {
                            pickTime(draft.bedtime ?: LocalTime.of(23, 0)) { newTime ->
                                onChange { it.copy(bedtime = newTime) }
                            }
                        },
                        onStepMinus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftBedtime(-15) }
                        },
                        onStepPlus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftBedtime(15) }
                        },
                        modifier = mod,
                    )
                }
                val wakePicker: @Composable (Modifier) -> Unit = { mod ->
                    SleepTimePickerTile(
                        icon = PerfIcon.LightMode,
                        accent = palette.wake,
                        accentContainer = palette.wakeContainer,
                        title = homeResources.getString(R.string.i18n_home_wake_time),
                        timeText = draft.wakeTime?.let(::sleepTimeLabel) ?: "--:--",
                        enabled = !saving,
                        onPickTime = {
                            val now = Instant.now().atZone(draft.zone)
                            val morning = LocalTime.of(7, 30)
                            val suggestion = if (draft.wakeDate == now.toLocalDate()) {
                                minOf(morning, now.toLocalTime())
                            } else {
                                morning
                            }
                            pickTime(draft.wakeTime ?: suggestion) { newTime ->
                                onChange { it.copy(wakeTime = newTime) }
                            }
                        },
                        onStepMinus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftWakeTime(-15) }
                        },
                        onStepPlus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftWakeTime(15) }
                        },
                        modifier = mod,
                    )
                }
                if (maxWidth < 300.dp || pickerFontScale >= 1.3f) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        bedtimePicker(Modifier.fillMaxWidth())
                        wakePicker(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        bedtimePicker(Modifier.weight(1f))
                        wakePicker(Modifier.weight(1f))
                    }
                }
            }

            if (editError != null) {
                Text(
                    text = editError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            LiquidGlassButton(
                onClick = onSave,
                enabled = !saving && draft.hasBothTimes,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(homeResources.getString(R.string.i18n_home_save_times))
            }

            if (draft.hasAutomaticBackup) {
                LiquidGlassTonalButton(
                    onClick = onRestoreAutomatic,
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(homeResources.getString(R.string.sleep_editor_restore_auto))
                }
            }

            if (draft.hasExistingRecord) {
                if (confirmDelete) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = homeResources.getString(R.string.sleep_editor_delete_confirm_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LiquidGlassTonalButton(
                                    onClick = { confirmDelete = false },
                                    enabled = !saving,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(homeResources.getString(R.string.i18n_home_cancel))
                                }
                                LiquidGlassDestructiveButton(
                                    onClick = onDelete,
                                    enabled = !saving,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(homeResources.getString(R.string.sleep_editor_delete_confirm_btn))
                                }
                            }
                        }
                    }
                } else {
                    TextButton(
                        onClick = { confirmDelete = true },
                        enabled = !saving,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            text = homeResources.getString(R.string.sleep_editor_delete_record),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SleepGoalBottomSheet(
    draft: SleepGoalDraft,
    saving: Boolean,
    error: String?,
    palette: SleepVisualPalette,
    onChange: ((SleepGoalDraft) -> SleepGoalDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val homeResources = LocalResources.current
    val context = LocalContext.current
    val view = LocalView.current

    fun pickTime(initial: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
            initial.hour,
            initial.minute,
            true,
        ).show()
    }

    LiquidGlassModalBottomSheet(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = homeResources.getString(R.string.sleep_goal_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = homeResources.getString(
                            R.string.sleep_goal_target_duration,
                            sleepDurationLabel(draft.durationMinutes.toLong()),
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.goal,
                        fontWeight = FontWeight.Medium,
                    )
                }
                TextButton(onClick = onDismiss, enabled = !saving) {
                    Text(homeResources.getString(R.string.i18n_home_cancel))
                }
            }

            LiquidGlassGroupedCard {
                TextSwitch(
                    title = homeResources.getString(R.string.sleep_goal_enable_switch),
                    checked = draft.enabled,
                    onCheckedChange = { checked -> onChange { it.copy(enabled = checked) } },
                    enabled = !saving,
                    onClick = if (!saving) ({ onChange { it.copy(enabled = !it.enabled) } }) else null,
                )
            }

            val goalPickerFontScale = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val goalBedtimePicker: @Composable (Modifier) -> Unit = { mod ->
                    SleepTimePickerTile(
                        icon = PerfIcon.DarkMode,
                        accent = palette.bedtime,
                        accentContainer = palette.bedtimeContainer,
                        title = homeResources.getString(R.string.sleep_goal_target_bedtime),
                        timeText = sleepTimeLabel(draft.targetBedtime),
                        enabled = !saving,
                        onPickTime = {
                            pickTime(draft.targetBedtime) { newTime ->
                                onChange { it.copy(targetBedtime = newTime) }
                            }
                        },
                        onStepMinus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftBedtime(-15) }
                        },
                        onStepPlus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftBedtime(15) }
                        },
                        modifier = mod,
                    )
                }
                val goalWakePicker: @Composable (Modifier) -> Unit = { mod ->
                    SleepTimePickerTile(
                        icon = PerfIcon.LightMode,
                        accent = palette.wake,
                        accentContainer = palette.wakeContainer,
                        title = homeResources.getString(R.string.sleep_goal_target_wake),
                        timeText = sleepTimeLabel(draft.targetWake),
                        enabled = !saving,
                        onPickTime = {
                            pickTime(draft.targetWake) { newTime ->
                                onChange { it.copy(targetWake = newTime) }
                            }
                        },
                        onStepMinus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftWake(-15) }
                        },
                        onStepPlus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftWake(15) }
                        },
                        modifier = mod,
                    )
                }
                if (maxWidth < 300.dp || goalPickerFontScale >= 1.3f) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        goalBedtimePicker(Modifier.fillMaxWidth())
                        goalWakePicker(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        goalBedtimePicker(Modifier.weight(1f))
                        goalWakePicker(Modifier.weight(1f))
                    }
                }
            }

            Text(
                text = homeResources.getString(R.string.sleep_goal_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (error != null) {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            LiquidGlassButton(
                onClick = onSave,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(homeResources.getString(R.string.sleep_goal_save))
            }
        }
    }
}

@Composable
private fun SleepTimePickerTile(
    icon: ImageVector,
    accent: Color,
    accentContainer: Color,
    title: String,
    timeText: String,
    enabled: Boolean,
    onPickTime: () -> Unit,
    onStepMinus: () -> Unit,
    onStepPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeResources = LocalResources.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = enabled, role = Role.Button, onClick = onPickTime)
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(accentContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = icon,
                            modifier = Modifier.size(12.dp),
                            tint = accent,
                            contentDescription = null,
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TimeStepperPill(
                    label = homeResources.getString(R.string.sleep_editor_minus_15m),
                    enabled = enabled,
                    onClick = onStepMinus,
                    modifier = Modifier.weight(1f),
                )
                TimeStepperPill(
                    label = homeResources.getString(R.string.sleep_editor_plus_15m),
                    enabled = enabled,
                    onClick = onStepPlus,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TimeStepperPill(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = CircleShape,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun SleepModeControlCard(
    config: SleepModeConfig,
    nowEpochMs: Long,
    palette: SleepVisualPalette,
    onStartClick: () -> Unit,
    onConfigClick: () -> Unit,
    onLockClick: () -> Unit,
) {
    val homeResources = LocalResources.current
    val isActive = SleepModePolicy.isSessionActiveAt(config, nowEpochMs)
    val isLocked = SleepModePolicy.isLockedAt(config, nowEpochMs)
    val reminderTime = LocalTime.of(config.reminderMinuteOfDay / 60, config.reminderMinuteOfDay % 60)
    val autoExitTime = LocalTime.of(config.autoExitMinuteOfDay / 60, config.autoExitMinuteOfDay % 60)
    val activeEndLabel = if (isActive) {
        Instant.ofEpochMilli(config.activeEndEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    } else {
        sleepTimeLabel(autoExitTime)
    }
    val lockRemainingLabel = if (isLocked) {
        formatSleepLockRemaining(config.lockEndTime - nowEpochMs)
    } else {
        null
    }

    val statusText = when {
        isActive -> homeResources.getString(R.string.sleep_mode_status_active, activeEndLabel)
        isLocked && lockRemainingLabel != null -> homeResources.getString(R.string.sleep_mode_status_locked, lockRemainingLabel)
        config.reminderEnabled -> homeResources.getString(R.string.sleep_mode_status_reminder_on, sleepTimeLabel(reminderTime))
        else -> homeResources.getString(R.string.sleep_mode_status_idle)
    }
    val statusBg = when {
        isActive -> palette.bedtimeContainer
        isLocked -> palette.manualContainer
        config.reminderEnabled -> palette.goalContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val statusFg = when {
        isActive -> palette.bedtime
        isLocked -> palette.manual
        config.reminderEnabled -> palette.goal
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(palette.bedtimeContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.DarkMode,
                            modifier = Modifier.size(17.dp),
                            tint = palette.bedtime,
                            contentDescription = null,
                        )
                    }
                    Text(
                        text = homeResources.getString(R.string.sleep_mode_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Surface(shape = CircleShape, color = statusBg) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SleepHeroMetricTile(
                    icon = PerfIcon.Notifications,
                    accent = palette.bedtime,
                    label = homeResources.getString(R.string.sleep_mode_tile_reminder),
                    value = if (config.reminderEnabled) {
                        sleepTimeLabel(reminderTime)
                    } else {
                        homeResources.getString(R.string.sleep_mode_tile_reminder_off)
                    },
                    subtitle = if (isLocked) {
                        homeResources.getString(R.string.sleep_mode_tile_locked_hint)
                    } else {
                        homeResources.getString(R.string.sleep_mode_tile_reminder_hint)
                    },
                    onClick = if (isActive) null else onConfigClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                SleepHeroMetricTile(
                    icon = PerfIcon.LightMode,
                    accent = palette.wake,
                    label = homeResources.getString(R.string.sleep_mode_tile_auto_exit),
                    value = sleepTimeLabel(autoExitTime),
                    subtitle = if (isLocked) {
                        homeResources.getString(R.string.sleep_mode_tile_locked_hint)
                    } else {
                        homeResources.getString(R.string.sleep_mode_tile_auto_exit_hint)
                    },
                    onClick = if (isActive) null else onConfigClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }

            LiquidGlassButton(
                onClick = onStartClick,
                enabled = !isActive,
                modifier = Modifier.fillMaxWidth(),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.DarkMode,
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isActive) {
                        homeResources.getString(R.string.sleep_mode_active_btn, activeEndLabel)
                    } else {
                        homeResources.getString(R.string.sleep_mode_start_btn)
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassTonalButton(
                    onClick = onConfigClick,
                    enabled = !isActive,
                    modifier = Modifier.weight(1f),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Schedule,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(homeResources.getString(R.string.sleep_mode_config_btn))
                }
                LiquidGlassTonalButton(
                    onClick = onLockClick,
                    modifier = Modifier.weight(1f),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isLocked) {
                            homeResources.getString(R.string.sleep_mode_extend_lock_btn)
                        } else {
                            homeResources.getString(R.string.sleep_mode_lock_btn)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SleepModeConfigBottomSheet(
    config: SleepModeConfig,
    nowEpochMs: Long,
    palette: SleepVisualPalette,
    onDismiss: () -> Unit,
    onSave: (reminderEnabled: Boolean, reminderMinuteOfDay: Int, autoExitMinuteOfDay: Int, allowPhoneCalls: Boolean) -> Unit,
) {
    val homeResources = LocalResources.current
    val context = LocalContext.current
    val view = LocalView.current
    val isLocked = SleepModePolicy.isLockedAt(config, nowEpochMs)

    var reminderEnabled by remember(config) { mutableStateOf(config.reminderEnabled) }
    var reminderTime by remember(config) {
        mutableStateOf(LocalTime.of(config.reminderMinuteOfDay / 60, config.reminderMinuteOfDay % 60))
    }
    var autoExitTime by remember(config) {
        mutableStateOf(LocalTime.of(config.autoExitMinuteOfDay / 60, config.autoExitMinuteOfDay % 60))
    }
    var allowPhoneCalls by remember(config) { mutableStateOf(config.allowPhoneCalls) }

    fun pickTime(initial: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
            initial.hour,
            initial.minute,
            true,
        ).show()
    }

    LiquidGlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = homeResources.getString(R.string.sleep_mode_config_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = homeResources.getString(R.string.sleep_mode_config_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(homeResources.getString(R.string.i18n_home_cancel))
                }
            }

            if (isLocked) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.manualContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            modifier = Modifier.size(16.dp),
                            tint = palette.manual,
                            contentDescription = null,
                        )
                        Text(
                            text = homeResources.getString(
                                R.string.sleep_mode_config_locked_banner,
                                formatSleepLockRemaining(config.lockEndTime - nowEpochMs),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.manual,
                        )
                    }
                }
            }

            LiquidGlassGroupedCard {
                TextSwitch(
                    title = homeResources.getString(R.string.sleep_mode_config_reminder_switch),
                    checked = reminderEnabled,
                    onCheckedChange = { reminderEnabled = it },
                    enabled = !isLocked,
                    onClick = if (!isLocked) ({ reminderEnabled = !reminderEnabled }) else null,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SleepTimePickerTile(
                    icon = PerfIcon.Notifications,
                    accent = palette.bedtime,
                    accentContainer = palette.bedtimeContainer,
                    title = homeResources.getString(R.string.sleep_mode_config_reminder_time),
                    timeText = sleepTimeLabel(reminderTime),
                    enabled = !isLocked,
                    onPickTime = { pickTime(reminderTime) { reminderTime = it } },
                    onStepMinus = {
                        LiquidGlassHaptics.segmentTick(view)
                        reminderTime = reminderTime.minusMinutes(15)
                    },
                    onStepPlus = {
                        LiquidGlassHaptics.segmentTick(view)
                        reminderTime = reminderTime.plusMinutes(15)
                    },
                    modifier = Modifier.weight(1f),
                )
                SleepTimePickerTile(
                    icon = PerfIcon.LightMode,
                    accent = palette.wake,
                    accentContainer = palette.wakeContainer,
                    title = homeResources.getString(R.string.sleep_mode_config_auto_exit_time),
                    timeText = sleepTimeLabel(autoExitTime),
                    enabled = !isLocked,
                    onPickTime = { pickTime(autoExitTime) { autoExitTime = it } },
                    onStepMinus = {
                        LiquidGlassHaptics.segmentTick(view)
                        autoExitTime = autoExitTime.minusMinutes(15)
                    },
                    onStepPlus = {
                        LiquidGlassHaptics.segmentTick(view)
                        autoExitTime = autoExitTime.plusMinutes(15)
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            LiquidGlassGroupedCard {
                TextSwitch(
                    title = homeResources.getString(R.string.sleep_mode_config_allow_calls_switch),
                    subtitle = homeResources.getString(R.string.sleep_mode_config_allow_calls_subtitle),
                    checked = allowPhoneCalls,
                    onCheckedChange = { allowPhoneCalls = it },
                    enabled = !isLocked,
                    onClick = if (!isLocked) ({ allowPhoneCalls = !allowPhoneCalls }) else null,
                )
            }

            LiquidGlassButton(
                onClick = {
                    onSave(
                        reminderEnabled,
                        reminderTime.hour * 60 + reminderTime.minute,
                        autoExitTime.hour * 60 + autoExitTime.minute,
                        allowPhoneCalls,
                    )
                },
                enabled = !isLocked,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(homeResources.getString(R.string.sleep_mode_config_save))
            }
        }
    }
}

@Composable
private fun SleepModeStartConfirmDialog(
    config: SleepModeConfig,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val homeResources = LocalResources.current
    val now = ZonedDateTime.now()
    val endEpochMs = rememberSaveable(config.autoExitMinuteOfDay) {
        SleepModePolicy.computeAutoExitEpochMs(now, config.autoExitMinuteOfDay)
    }
    val endLabel = Instant.ofEpochMilli(endEpochMs)
        .atZone(now.zone)
        .format(DateTimeFormatter.ofPattern("HH:mm"))
    val durationMinutes = ((endEpochMs - now.toInstant().toEpochMilli()) / 60_000L).coerceAtLeast(1L)
    val durationText = sleepDurationLabel(durationMinutes)
    val bodyText = if (config.allowPhoneCalls) {
        homeResources.getString(R.string.sleep_mode_start_confirm_body_calls, endLabel, durationText)
    } else {
        homeResources.getString(R.string.sleep_mode_start_confirm_body_full, endLabel, durationText)
    }

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(homeResources.getString(R.string.sleep_mode_start_confirm_title)) },
        text = { Text(text = bodyText, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = { onConfirm(endEpochMs) }) {
                Text(homeResources.getString(R.string.sleep_mode_start_confirm_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_cancel))
            }
        },
    )
}

@Composable
private fun SleepOverlayPermissionDialog(
    onDismiss: () -> Unit,
    onGrant: () -> Unit,
) {
    val homeResources = LocalResources.current
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(homeResources.getString(R.string.sleep_mode_overlay_permission_title)) },
        text = {
            Text(
                text = homeResources.getString(R.string.sleep_mode_overlay_permission_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onGrant) {
                Text(homeResources.getString(R.string.sleep_mode_overlay_permission_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_cancel))
            }
        },
    )
}

@Composable
private fun formatSleepLockRemaining(remainingMs: Long): String =
    LockRemainingFormatter.formatRemaining(remainingMs)

@Composable
private fun SleepMethodologyDialog(onDismiss: () -> Unit) {
    val homeResources = LocalResources.current
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(homeResources.getString(R.string.sleep_methodology_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = homeResources.getString(R.string.sleep_methodology_p1),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = homeResources.getString(R.string.sleep_methodology_p2),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = homeResources.getString(R.string.sleep_methodology_p3),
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
