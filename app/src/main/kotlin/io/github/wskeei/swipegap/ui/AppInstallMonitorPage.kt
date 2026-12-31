package io.github.wskeei.swipegap.ui

import android.graphics.drawable.Drawable
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.google.accompanist.drawablepainter.rememberDrawablePainter
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.MonitoredApp
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.QueryPkgAuthCard
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.shareFile
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle

@Serializable
data object AppInstallMonitorRoute : NavKey

private const val FILTER_ALL = "ALL"
private const val FILTER_INSTALL = "INSTALL"
private const val FILTER_REINSTALL = "REINSTALL"
private const val FILTER_UNINSTALL = "UNINSTALL"

@Immutable
private data class InstallMonitorPalette(
    val isDark: Boolean,
    val teal: Color,
    val tealInk: Color,
    val indigoInk: Color,
    val emeraldInk: Color,
    val amber: Color,
    val amberInk: Color,
    val coralInk: Color,
    val neutralInk: Color,
    val heroTop: Color,
    val heroMid: Color,
    val heatEmpty: Color,
    val heatSteps: List<Color>,
    val primaryButton: Color,
)

@Composable
private fun rememberInstallMonitorPalette(): InstallMonitorPalette {
    val isDark = LocalDarkTheme.current
    return remember(isDark) {
        if (isDark) {
            InstallMonitorPalette(
                isDark = true,
                teal = Color(0xFF2DD4BF),
                tealInk = Color(0xFF5EEAD4),
                indigoInk = Color(0xFFA5B4FC),
                emeraldInk = Color(0xFF6EE7B7),
                amber = Color(0xFFF59E0B),
                amberInk = Color(0xFFFCD34D),
                coralInk = Color(0xFFFCA5A5),
                neutralInk = Color(0xFFB4B8C2),
                heroTop = Color(0xFF132436),
                heroMid = Color(0xFF121A26),
                heatEmpty = Color(0xFF262A30),
                heatSteps = listOf(
                    Color(0xFF134E4A),
                    Color(0xFF0F766E),
                    Color(0xFF14B8A6),
                    Color(0xFF2DD4BF),
                ),
                primaryButton = Color(0xFF0D9488),
            )
        } else {
            InstallMonitorPalette(
                isDark = false,
                teal = Color(0xFF0D9488),
                tealInk = Color(0xFF0F766E),
                indigoInk = Color(0xFF4338CA),
                emeraldInk = Color(0xFF047857),
                amber = Color(0xFFD97706),
                amberInk = Color(0xFFB45309),
                coralInk = Color(0xFFBE123C),
                neutralInk = Color(0xFF5C606B),
                heroTop = Color(0xFFE3F2FD),
                heroMid = Color(0xFFF2F8FD),
                heatEmpty = Color(0xFFEAEEF3),
                heatSteps = listOf(
                    Color(0xFFCCFBF1),
                    Color(0xFF5EEAD4),
                    Color(0xFF14B8A6),
                    Color(0xFF0F766E),
                ),
                primaryButton = Color(0xFF0F766E),
            )
        }
    }
}

private val monitorDateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

@Composable
@android.annotation.SuppressLint("NonObservableLocale")
fun AppInstallMonitorPage() {
    val pageResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val activity = LocalActivity.current as? MainActivity
    val scope = rememberCoroutineScope()
    val vm: AppInstallMonitorVm = viewModel()
    val palette = rememberInstallMonitorPalette()
    val a11y = LocalLiquidGlassAccessibility.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    val view = LocalView.current

    var exporting by remember { mutableStateOf(false) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var activeFilter by rememberSaveable { mutableStateOf(FILTER_ALL) }

    val model by vm.presentationFlow.collectAsState()
    val monitoredApps by vm.monitoredAppsFlow.collectAsState()
    val heatmapData by vm.heatmapDataFlow.collectAsState()
    val selectedDate by vm.selectedDate.collectAsState()
    val presentApps by vm.presenceFlow.collectAsState()
    val canQuery by vm.queryPermission.collectAsState()
    val appIcons by vm.appIconsFlow.collectAsState()

    val triggerExport: () -> Unit = {
        if (activity != null && !exporting) {
            scope.launch {
                exporting = true
                try {
                    val file = vm.exportToCsv()
                    if (file == null) {
                        toast(pageResources.getString(R.string.i18n_pages_no_data_to_export))
                    } else {
                        activity.shareFile(
                            file,
                            pageResources.getString(R.string.i18n_pages_export_install_history),
                            "text/csv",
                        )
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    toast(pageResources.getString(R.string.i18n_pages_could_not_export_install_history))
                } finally {
                    exporting = false
                }
            }
        }
    }

    val collapseRangePx = with(density) { 44.dp.toPx() }
    val largeTitleCollapse by remember(listState, collapseRangePx, a11y.reduceMotion) {
        derivedStateOf(structuralEqualityPolicy()) {
            val offset = if (listState.firstVisibleItemIndex > 0) {
                collapseRangePx
            } else {
                listState.firstVisibleItemScrollOffset.toFloat()
            }
            LiquidGlassLayoutPolicy.resolveLargeTitleCollapseFraction(
                scrollOffsetPx = offset,
                collapseRangePx = collapseRangePx,
                reduceMotion = a11y.reduceMotion,
            )
        }
    }

    val allDays = model?.days.orEmpty()
    val totalInstallCount = remember(allDays) { allDays.values.sumOf { it.installs } }
    val totalReinstallCount = remember(allDays) { allDays.values.sumOf { it.reinstalls } }
    val totalUninstallCount = remember(allDays) { allDays.values.sumOf { it.uninstalls } }
    val totalEventCount = model?.eventCount ?: 0

    val filteredDays: List<Pair<LocalDate, MonitorDay>> = remember(allDays, activeFilter) {
        if (activeFilter == FILTER_ALL) {
            allDays.entries.map { it.key to it.value }
        } else {
            val kind = when (activeFilter) {
                FILTER_INSTALL -> InstallEventKind.Install
                FILTER_REINSTALL -> InstallEventKind.Reinstall
                else -> InstallEventKind.Uninstall
            }
            allDays.entries.mapNotNull { (day, monitorDay) ->
                val matching = monitorDay.events.filter { it.kind == kind }
                if (matching.isEmpty()) null else day to MonitorDay(matching)
            }
        }
    }

    val targetInfos = remember(model, monitoredApps) {
        model?.targets ?: monitoredApps.map { target ->
            MonitorAppInfo(
                packageName = target.packageName,
                name = target.displayName.ifBlank { target.packageName },
                target = target,
                groups = emptyList(),
                directRuleIds = emptyList(),
                groupRuleIds = emptyList(),
                hasEnabledRule = false,
            )
        }
    }

    val enabledTargetsCount = model?.enabledCount ?: monitoredApps.count { it.enabled }
    val installedTargetsCount = model?.installedCount ?: monitoredApps.count { it.enabled && it.isCurrentlyInstalled }
    val zone = model?.zone ?: ZoneId.systemDefault()
    val todayDate = remember(heatmapData, zone) {
        heatmapData.keys.maxOrNull() ?: LocalDate.now(zone)
    }

    val title = pageResources.getString(R.string.i18n_pages_app_install_monitoring)
    val chevronRotation by animateFloatAsState(
        targetValue = if (vm.isListExpanded) 90f else 0f,
        animationSpec = LiquidGlassMotion.snappySpring(a11y.reduceMotion),
        label = "monitored_list_chevron",
    )

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                inlineTitleAlpha = { largeTitleCollapse },
                title = { Text(title) },
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
            )
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .liquidGlassContentWidth(),
                contentPadding = PaddingValues(
                    start = itemHorizontalPadding,
                    end = itemHorizontalPadding,
                    top = paddingValues.calculateTopPadding() + 4.dp,
                    bottom = paddingValues.calculateBottomPadding() + 28.dp,
                ),
            ) {
                item(key = "large_title") {
                    LiquidGlassLargeTitle(
                        title = title,
                        collapseFraction = { largeTitleCollapse },
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // 1. Monitoring Overview Hero Card
                item(key = "overview_hero") {
                    InstallMonitorHeroCard(
                        enabledTargetsCount = enabledTargetsCount,
                        totalTargetsCount = monitoredApps.size,
                        installedTargetsCount = installedTargetsCount,
                        eventCount = totalEventCount,
                        canQuery = canQuery,
                        exportEnabled = activity != null && !exporting,
                        palette = palette,
                        onAddClick = { showAddDialog = true },
                        onExportClick = triggerExport,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // Permission prompt card when installed apps list permission is missing
                if (!canQuery) {
                    item(key = "query_pkg_auth") {
                        LiquidGlassGroupedCard {
                            QueryPkgAuthCard(modifier = Modifier.padding(16.dp))
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }

                // 2. 90-Day Presence Activity Heatmap
                item(key = "heatmap") {
                    InstallHeatmapCard(
                        data = heatmapData,
                        selectedDate = selectedDate,
                        palette = palette,
                        onDateClick = { date ->
                            LiquidGlassHaptics.selectionChip(view)
                            vm.selectedDate.value = date
                        },
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                }

                // 3. 90-Day Change Event Timeline Header + Filter Pills
                item(key = "timeline_header") {
                    InstallMonitorSectionHeader(
                        title = pageResources.getString(R.string.install_monitor_timeline_title),
                        count = totalEventCount,
                        palette = palette,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                if (totalEventCount > 0) {
                    item(key = "timeline_filters") {
                        InstallEventFilterRow(
                            activeFilter = activeFilter,
                            allCount = totalEventCount,
                            installCount = totalInstallCount,
                            reinstallCount = totalReinstallCount,
                            uninstallCount = totalUninstallCount,
                            palette = palette,
                            onSelect = { activeFilter = it },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }

                // Strict 3-way Empty State vs Date-Grouped Timeline
                if (monitoredApps.isEmpty() && totalEventCount == 0) {
                    item(key = "empty_no_targets") {
                        InstallMonitorEmptyCard(
                            icon = PerfIcon.Apps,
                            accent = palette.indigoInk,
                            title = pageResources.getString(R.string.install_monitor_empty_no_targets_title),
                            body = pageResources.getString(R.string.install_monitor_empty_no_targets_body),
                            actionLabel = pageResources.getString(R.string.i18n_pages_add_monitored_app),
                            onAction = { showAddDialog = true },
                        )
                    }
                } else if (totalEventCount == 0) {
                    item(key = "empty_no_events") {
                        InstallMonitorEmptyCard(
                            icon = PerfIcon.VerifiedUser,
                            accent = palette.emeraldInk,
                            title = pageResources.getString(R.string.install_monitor_empty_no_events_title),
                            body = pageResources.getString(R.string.install_monitor_empty_no_events_body),
                            actionLabel = null,
                            onAction = null,
                        )
                    }
                } else if (filteredDays.isEmpty()) {
                    item(key = "empty_filtered") {
                        InstallMonitorEmptyCard(
                            icon = PerfIcon.History,
                            accent = palette.tealInk,
                            title = pageResources.getString(R.string.install_monitor_empty_filtered_title),
                            body = null,
                            actionLabel = pageResources.getString(R.string.install_monitor_empty_filtered_reset),
                            onAction = { activeFilter = FILTER_ALL },
                        )
                    }
                } else {
                    filteredDays.forEachIndexed { dayIndex, (day, monitorDay) ->
                        item(key = "day_header_$day") {
                            if (dayIndex > 0) {
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                            InstallTimelineDayHeader(
                                day = day,
                                today = todayDate,
                                monitorDay = monitorDay,
                                palette = palette,
                                onTapDay = {
                                    LiquidGlassHaptics.softTap(view)
                                    vm.selectedDate.value = day
                                },
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                        itemsIndexed(
                            items = monitorDay.events,
                            contentType = { _, _ -> "event" },
                            key = { _, event -> "event_${event.id}" },
                        ) { index, event ->
                            InstallTimelineEventRow(
                                event = event,
                                icon = appIcons[event.app.packageName],
                                isFirst = index == 0,
                                isLast = index == monitorDay.events.lastIndex,
                                palette = palette,
                                onOpenBlocker = { mainVm.navigatePage(AppBlockerRoute) },
                            )
                        }
                    }
                }

                // 4. Collapsible Monitored Targets Section
                item(key = "monitored_apps_header") {
                    Spacer(modifier = Modifier.height(18.dp))
                    val cs = MaterialTheme.colorScheme
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(role = Role.Button) {
                                LiquidGlassHaptics.softTap(view)
                                vm.isListExpanded = !vm.isListExpanded
                            }
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_monitored_apps),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { heading() },
                        )
                        Surface(
                            shape = CircleShape,
                            color = palette.tealInk.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
                        ) {
                            Text(
                                text = monitoredApps.size.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = palette.tealInk,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                            )
                        }
                        Text(
                            text = pageResources.getString(
                                if (vm.isListExpanded) {
                                    R.string.install_monitor_collapse_label
                                } else {
                                    R.string.install_monitor_expand_label
                                },
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.onSurfaceVariant,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = chevronRotation },
                            tint = cs.onSurfaceVariant,
                            contentDescription = pageResources.getString(
                                if (vm.isListExpanded) {
                                    R.string.i18n_pages_collapse_monitored
                                } else {
                                    R.string.i18n_pages_expand_monitored
                                },
                            ),
                        )
                    }
                    if (vm.isListExpanded) {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }

                if (vm.isListExpanded) {
                    if (targetInfos.isEmpty()) {
                        item(key = "monitored_empty_inline") {
                            LiquidGlassGroupedCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = pageResources.getString(R.string.install_monitor_empty_no_targets_title),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = { showAddDialog = true }) {
                                        Text(pageResources.getString(R.string.i18n_pages_add))
                                    }
                                }
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = targetInfos,
                            contentType = { _, _ -> "target" },
                            key = { _, info -> "target_${info.packageName}" },
                        ) { index, info ->
                            val target = info.target ?: return@itemsIndexed
                            MonitoredTargetRow(
                                info = info,
                                target = target,
                                icon = appIcons[info.packageName],
                                canQuery = canQuery,
                                isFirst = index == 0,
                                isLast = index == targetInfos.lastIndex,
                                palette = palette,
                                onToggleEnabled = { vm.toggleAppEnabled(target) },
                                onDelete = { vm.deleteMonitoredApp(target) },
                                onOpenBlocker = { mainVm.navigatePage(AppBlockerRoute) },
                            )
                        }
                    }
                }
            }
        }
    }

    // Selected Day Detail Modal Sheet (separates Change Events vs Present On Date)
    selectedDate?.let { date ->
        val dayEvents = model?.days?.get(date)?.events.orEmpty()
        InstallDayDetailBottomSheet(
            date = date,
            today = todayDate,
            zone = zone,
            events = dayEvents,
            presentApps = presentApps,
            appIcons = appIcons,
            canQuery = canQuery,
            palette = palette,
            onOpenBlocker = {
                vm.selectedDate.value = null
                mainVm.navigatePage(AppBlockerRoute)
            },
            onDismiss = { vm.selectedDate.value = null },
        )
    }

    // Add Monitored App Dialog
    if (showAddDialog) {
        AddMonitoredAppDialog(
            palette = palette,
            onDismiss = { showAddDialog = false },
            onAdd = { packageName, displayName ->
                vm.addMonitoredApp(packageName, displayName)
                showAddDialog = false
            },
        )
    }

    // Preserve RESUMED + queryPermission default initialization and reconciliation
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(owner, canQuery) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            vm.initDefaultApps().join()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstallMonitorHeroCard(
    enabledTargetsCount: Int,
    totalTargetsCount: Int,
    installedTargetsCount: Int,
    eventCount: Int,
    canQuery: Boolean,
    exportEnabled: Boolean,
    palette: InstallMonitorPalette,
    onAddClick: () -> Unit,
    onExportClick: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val a11y = LocalLiquidGlassAccessibility.current
    val glassPalette = LocalLiquidGlassPalette.current
    val view = LocalView.current
    val isLargeFont = LocalDensity.current.fontScale >= 1.4f

    val heroShape = RoundedCornerShape(24.dp)
    val heroGradient = if (a11y.reduceTransparency) {
        Brush.verticalGradient(listOf(glassPalette.opaqueAccessibleFill, glassPalette.opaqueAccessibleFill))
    } else {
        Brush.verticalGradient(
            listOf(
                palette.heroTop,
                palette.heroMid,
                surfaceCardColors.containerColor,
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(surfaceCardColors.containerColor)
            .background(heroGradient)
            .border(
                BorderStroke(0.95.dp, palette.teal.copy(alpha = if (palette.isDark) 0.34f else 0.22f)),
                heroShape,
            ),
    ) {
        if (!a11y.reduceTransparency) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.teal.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.85f, size.height * 0.18f),
                        radius = size.width * 0.52f,
                    ),
                    radius = size.width * 0.52f,
                    center = Offset(size.width * 0.85f, size.height * 0.18f),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: Title + compact Add & Export capsules
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(palette.tealInk.copy(alpha = if (palette.isDark) 0.20f else 0.12f))
                        .border(
                            0.6.dp,
                            palette.tealInk.copy(alpha = if (palette.isDark) 0.34f else 0.22f),
                            RoundedCornerShape(11.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.History,
                        modifier = Modifier.size(18.dp),
                        tint = palette.tealInk,
                        contentDescription = null,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = pageResources.getString(R.string.install_monitor_hero_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pageResources.getString(R.string.install_monitor_hero_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceContainerHighest.copy(alpha = if (palette.isDark) 0.56f else 0.78f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(enabled = exportEnabled, role = Role.Button) {
                                LiquidGlassHaptics.softTap(view)
                                onExportClick()
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Share,
                                modifier = Modifier.size(14.dp),
                                tint = if (exportEnabled) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.45f),
                                contentDescription = pageResources.getString(R.string.i18n_pages_export),
                            )
                            Text(
                                text = pageResources.getString(R.string.install_monitor_export_csv_short),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (exportEnabled) cs.onSurface else cs.onSurfaceVariant.copy(alpha = 0.45f),
                                maxLines = 1,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = palette.primaryButton,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                LiquidGlassHaptics.softTap(view)
                                onAddClick()
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Add,
                                modifier = Modifier.size(14.dp),
                                tint = Color.White,
                                contentDescription = pageResources.getString(R.string.i18n_pages_monitor_app),
                            )
                            Text(
                                text = pageResources.getString(R.string.install_monitor_add_short),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // 3-Column Tabular Key Metrics
            val targetSuffix = if (totalTargetsCount > enabledTargetsCount) "/$totalTargetsCount" else ""
            val installedValue = if (canQuery) installedTargetsCount.toString() else "—"
            val installedTint = when {
                !canQuery -> cs.onSurfaceVariant
                installedTargetsCount > 0 -> palette.coralInk
                else -> palette.emeraldInk
            }

            val metric1: @Composable (Modifier) -> Unit = { mod ->
                MonitorHeroMetricTile(
                    value = "$enabledTargetsCount$targetSuffix",
                    label = pageResources.getString(R.string.install_monitor_metric_targets),
                    accent = cs.onSurface,
                    palette = palette,
                    modifier = mod,
                )
            }
            val metric2: @Composable (Modifier) -> Unit = { mod ->
                MonitorHeroMetricTile(
                    value = installedValue,
                    label = if (canQuery) {
                        pageResources.getString(R.string.install_monitor_metric_installed)
                    } else {
                        pageResources.getString(R.string.install_monitor_permission_needed_short)
                    },
                    accent = installedTint,
                    palette = palette,
                    modifier = mod,
                )
            }
            val metric3: @Composable (Modifier) -> Unit = { mod ->
                MonitorHeroMetricTile(
                    value = eventCount.toString(),
                    label = pageResources.getString(R.string.install_monitor_metric_events),
                    accent = palette.tealInk,
                    palette = palette,
                    modifier = mod,
                )
            }

            if (isLargeFont) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    metric1(Modifier.fillMaxWidth())
                    metric2(Modifier.fillMaxWidth())
                    metric3(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    metric1(Modifier.weight(1f))
                    metric2(Modifier.weight(1f))
                    metric3(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MonitorHeroMetricTile(
    value: String,
    label: String,
    accent: Color,
    palette: InstallMonitorPalette,
    modifier: Modifier = Modifier,
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow.copy(alpha = if (palette.isDark) 0.72f else 0.84f),
        border = BorderStroke(0.55.dp, cs.outlineVariant.copy(alpha = if (palette.isDark) 0.35f else 0.45f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 11.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                    letterSpacing = (-0.5).sp,
                ),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InstallHeatmapCard(
    data: Map<LocalDate, Int>,
    selectedDate: LocalDate?,
    palette: InstallMonitorPalette,
    onDateClick: (LocalDate) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val sortedDates = remember(data) { data.keys.sorted() }
    val maxCount = remember(data) { (data.values.maxOrNull() ?: 0).coerceAtLeast(1) }

    // Align dates to true Monday(1)..Sunday(7) columns so weekday labels match every row accurately
    val weekColumns = remember(sortedDates) {
        if (sortedDates.isEmpty()) return@remember emptyList<List<LocalDate?>>()
        val leadingEmpty = sortedDates.first().dayOfWeek.value - 1
        val padded = List<LocalDate?>(leadingEmpty) { null } + sortedDates
        padded.chunked(7).map { col ->
            if (col.size < 7) col + List(7 - col.size) { null } else col
        }
    }

    val locale = pageResources.configuration.locales[0]
    val monthFormatter = remember(locale) {
        if (locale.language == "zh") {
            DateTimeFormatter.ofPattern("M月", locale)
        } else {
            DateTimeFormatter.ofPattern("MMM", locale)
        }
    }

    val months = remember(weekColumns, monthFormatter) {
        weekColumns.mapIndexedNotNull { index, week ->
            val start = week.firstOrNull { it?.dayOfMonth == 1 }
                ?: week.firstOrNull { index == 0 && it != null }
            start?.let { index to it.format(monthFormatter) }
        }
    }
    val weekdayLabels = listOf(
        pageResources.getString(R.string.i18n_pages_mon),
        "",
        pageResources.getString(R.string.i18n_pages_wed),
        "",
        pageResources.getString(R.string.i18n_pages_fri),
        "",
        pageResources.getString(R.string.i18n_pages_sun),
    )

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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_install_history_heatmap),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                    )
                    Text(
                        text = pageResources.getString(R.string.install_monitor_heatmap_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
                if (selectedDate != null) {
                    Surface(
                        shape = CircleShape,
                        color = palette.tealInk.copy(alpha = if (palette.isDark) 0.18f else 0.11f),
                    ) {
                        Text(
                            text = selectedDate.format(remember { DateTimeFormatter.ofPattern("MM/dd") }),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = palette.tealInk,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            if (weekColumns.isNotEmpty()) {
                val axisStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
                val measurer = rememberTextMeasurer()
                val density = LocalDensity.current
                val axisWidth = with(density) {
                    weekdayLabels.maxOf { measurer.measure(it, style = axisStyle).size.width }.toDp() + 6.dp
                }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val columns = weekColumns.size
                    val gridWidth = (maxWidth - axisWidth).coerceAtLeast(0.dp)
                    val cellGap = (gridWidth / columns * 0.15f).coerceAtMost(6.dp)
                    val cellSize = (gridWidth - cellGap * (columns - 1)) / columns
                    Column(verticalArrangement = Arrangement.spacedBy(cellGap)) {
                        // Month names span week boundaries and stay within the last column's edge.
                        Layout(
                            modifier = Modifier.fillMaxWidth().padding(start = axisWidth),
                            content = {
                                months.forEach { (_, label) ->
                                    Text(
                                        text = label,
                                        style = axisStyle,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                    )
                                }
                            },
                        ) { measurables, constraints ->
                            val labels = measurables.map { it.measure(constraints.copy(minWidth = 0)) }
                            val offsets = installMonthOffsets(
                                constraints.maxWidth, columns, cellSize.roundToPx(),
                                months.map { it.first }, labels.map { it.width },
                            )
                            layout(constraints.maxWidth, labels.maxOfOrNull { it.height } ?: 0) {
                                labels.forEachIndexed { index, label -> label.placeRelative(offsets[index], 0) }
                            }
                        }
                        Row(Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.width(axisWidth).padding(end = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(cellGap),
                                horizontalAlignment = Alignment.End,
                            ) {
                                weekdayLabels.forEach { label ->
                                    Box(Modifier.height(cellSize), contentAlignment = Alignment.CenterEnd) {
                                        if (label.isNotEmpty()) {
                                            Text(
                                                text = label,
                                                style = axisStyle,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                weekColumns.forEach { week ->
                                    Column(verticalArrangement = Arrangement.spacedBy(cellGap)) {
                                        week.forEach { date ->
                                            if (date == null) {
                                                Spacer(modifier = Modifier.size(cellSize))
                                            } else {
                                                val count = data[date] ?: 0
                                                val cellColor = resolveHeatmapCellColor(count, maxCount, palette)
                                                val isSelected = date == selectedDate
                                                val cellShape = RoundedCornerShape(5.dp)

                                                Box(
                                                    modifier = Modifier
                                                        .size(cellSize)
                                                        .clip(cellShape)
                                                        .background(cellColor)
                                                        .then(
                                                            if (isSelected) {
                                                                Modifier.border(
                                                                    width = 2.dp,
                                                                    color = if (palette.isDark) Color.White else cs.onSurface,
                                                                    shape = cellShape,
                                                                )
                                                            } else {
                                                                Modifier
                                                            },
                                                        )
                                                        .semantics {
                                                            contentDescription = pageResources.getString(
                                                                R.string.i18n_pages_apps_e86ac6,
                                                                date,
                                                                count.toString(),
                                                            )
                                                            selected = isSelected
                                                        }
                                                        .clickable(role = Role.Button) { onDateClick(date) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Footer: Tap hint + Refined Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = pageResources.getString(R.string.install_monitor_heatmap_tap_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_less),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                    (listOf(palette.heatEmpty) + palette.heatSteps).forEach { color ->
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color),
                        )
                    }
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_more),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun resolveHeatmapCellColor(
    count: Int,
    maxCount: Int,
    palette: InstallMonitorPalette,
): Color {
    if (count <= 0) return palette.heatEmpty
    val intensity = count.toFloat() / maxCount.coerceAtLeast(1)
    return when {
        intensity <= 0.25f -> palette.heatSteps[0]
        intensity <= 0.50f -> palette.heatSteps[1]
        intensity <= 0.75f -> palette.heatSteps[2]
        else -> palette.heatSteps[3]
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun InstallDayDetailBottomSheet(
    date: LocalDate,
    today: LocalDate,
    zone: ZoneId,
    events: List<InstallEventRow>,
    presentApps: List<PresenceInfo>,
    appIcons: Map<String, Drawable>,
    canQuery: Boolean,
    palette: InstallMonitorPalette,
    onOpenBlocker: () -> Unit,
    onDismiss: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Sheet Header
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
                        text = formatReadableDayTitle(date, today, pageResources),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                    )
                    Text(
                        text = pageResources.getString(
                            R.string.install_monitor_day_summary,
                            presentApps.distinctBy { it.packageName }.size,
                            events.size,
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(pageResources.getString(R.string.i18n_pages_close))
                }
            }

            // Section A: Change Events on This Day (Install / Reinstall / Uninstall)
            Text(
                text = pageResources.getString(R.string.install_monitor_day_events_section),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )

            LiquidGlassGroupedCard {
                if (events.isEmpty()) {
                    Text(
                        text = pageResources.getString(R.string.install_monitor_day_events_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    events.forEachIndexed { idx, event ->
                        if (idx > 0) {
                            LiquidGlassInsetDivider(startIndent = 64.dp)
                        }
                        InstallEventRowContent(
                            event = event,
                            icon = appIcons[event.app.packageName],
                            palette = palette,
                            onOpenBlocker = onOpenBlocker,
                        )
                    }
                }
            }

            // Section B: Present on This Date (distinct from events; includes cross-day installs)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = pageResources.getString(R.string.install_monitor_day_presence_section),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = pageResources.getString(R.string.install_monitor_day_presence_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = cs.onSurfaceVariant.copy(alpha = 0.85f),
                )
            }

            LiquidGlassGroupedCard {
                if (presentApps.isEmpty()) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_no_monitored_apps_on_this_date),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    presentApps.forEachIndexed { idx, presence ->
                        if (idx > 0) {
                            LiquidGlassInsetDivider(startIndent = 64.dp)
                        }
                        PresenceItemRow(
                            presence = presence,
                            selectedDay = date,
                            icon = appIcons[presence.packageName],
                            zone = zone,
                            canQuery = canQuery,
                            palette = palette,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PresenceItemRow(
    presence: PresenceInfo,
    selectedDay: LocalDate,
    icon: Drawable?,
    zone: ZoneId,
    canQuery: Boolean,
    palette: InstallMonitorPalette,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val installedTimeText = remember(presence.installTime, zone) {
        Instant.ofEpochMilli(presence.installTime).atZone(zone).format(monitorDateTimeFormatter)
    }
    val daysInstalled = presence.elapsedDaysOn(selectedDay, zone, System.currentTimeMillis()).toString()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MonitorAppBadgeIcon(icon = icon, size = 38.dp, palette = palette)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = presence.appName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (canQuery) {
                    val badgeInk = if (presence.isStillInstalledNow) palette.coralInk else palette.emeraldInk
                    Surface(
                        shape = CircleShape,
                        color = badgeInk.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
                    ) {
                        Text(
                            text = pageResources.getString(
                                if (presence.isStillInstalledNow) {
                                    R.string.install_monitor_status_still_installed
                                } else {
                                    R.string.install_monitor_status_not_installed_now
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = badgeInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                        )
                    }
                }
            }

            Text(
                text = pageResources.getString(
                    R.string.i18n_pages_installed_days_installed,
                    installedTimeText,
                    daysInstalled,
                ),
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurfaceVariant,
            )

            if (presence.uninstallTime != null) {
                val uninstallText = Instant.ofEpochMilli(presence.uninstallTime)
                    .atZone(zone)
                    .format(monitorDateTimeFormatter)
                val durationDays = ((presence.uninstallTime - presence.installTime).coerceAtLeast(0L) / 86_400_000L).toString()
                Text(
                    text = pageResources.getString(
                        R.string.i18n_pages_uninstalled_days_installed,
                        uninstallText,
                        durationDays,
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = palette.neutralInk,
                )
            }
        }
    }
}

@Composable
private fun InstallMonitorSectionHeader(
    title: String,
    count: Int,
    palette: InstallMonitorPalette,
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = cs.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        Surface(
            shape = CircleShape,
            color = palette.tealInk.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                ),
                color = palette.tealInk,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstallEventFilterRow(
    activeFilter: String,
    allCount: Int,
    installCount: Int,
    reinstallCount: Int,
    uninstallCount: Int,
    palette: InstallMonitorPalette,
    onSelect: (String) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current

    val options = listOf(
        Triple(FILTER_ALL, pageResources.getString(R.string.install_monitor_filter_all), allCount to palette.tealInk),
        Triple(FILTER_INSTALL, pageResources.getString(R.string.install_monitor_filter_install), installCount to palette.indigoInk),
        Triple(FILTER_REINSTALL, pageResources.getString(R.string.install_monitor_filter_reinstall), reinstallCount to palette.amberInk),
        Triple(FILTER_UNINSTALL, pageResources.getString(R.string.install_monitor_filter_uninstall), uninstallCount to palette.neutralInk),
    )

    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        options.forEach { (key, label, countAndAccent) ->
            val (count, accent) = countAndAccent
            val isSelected = activeFilter == key
            val bg = if (isSelected) {
                accent.copy(alpha = if (palette.isDark) 0.22f else 0.13f)
            } else {
                surfaceCardColors.containerColor
            }
            val border = if (isSelected) {
                BorderStroke(1.dp, accent.copy(alpha = if (palette.isDark) 0.62f else 0.42f))
            } else {
                liquidGlassContentBorder()
            }

            Surface(
                shape = CircleShape,
                color = bg,
                border = border,
                modifier = Modifier
                    .clip(CircleShape)
                    .semantics { selected = isSelected }
                    .clickable(role = Role.RadioButton) {
                        LiquidGlassHaptics.selectionChip(view)
                        onSelect(key)
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (isSelected) accent else cs.onSurface,
                        maxLines = 1,
                    )
                    Text(
                        text = count.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = if (isSelected) accent else cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstallTimelineDayHeader(
    day: LocalDate,
    today: LocalDate,
    monitorDay: MonitorDay,
    palette: InstallMonitorPalette,
    onTapDay: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onTapDay)
            .padding(horizontal = 4.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = formatReadableDayTitle(day, today, pageResources),
            style = MaterialTheme.typography.labelLarge.copy(
                fontFeatureSettings = "tnum",
                fontWeight = FontWeight.SemiBold,
            ),
            color = cs.onSurface,
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (monitorDay.installs > 0) {
                Text(
                    text = pageResources.getString(R.string.install_monitor_day_badge_install, monitorDay.installs),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                    ),
                    color = palette.indigoInk,
                )
            }
            if (monitorDay.reinstalls > 0) {
                Text(
                    text = pageResources.getString(R.string.install_monitor_day_badge_reinstall, monitorDay.reinstalls),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.amberInk,
                )
            }
            if (monitorDay.uninstalls > 0) {
                Text(
                    text = pageResources.getString(R.string.install_monitor_day_badge_uninstall, monitorDay.uninstalls),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                    ),
                    color = palette.neutralInk,
                )
            }
        }
    }
}

@Composable
private fun InstallTimelineEventRow(
    event: InstallEventRow,
    icon: Drawable?,
    isFirst: Boolean,
    isLast: Boolean,
    palette: InstallMonitorPalette,
    onOpenBlocker: () -> Unit,
) {
    val topRadius = if (isFirst) 20.dp else 0.dp
    val bottomRadius = if (isLast) 20.dp else 0.dp
    val shape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius,
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = surfaceCardColors.containerColor,
        border = if (isFirst && isLast) liquidGlassContentBorder() else null,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            InstallEventRowContent(
                event = event,
                icon = icon,
                palette = palette,
                onOpenBlocker = onOpenBlocker,
            )
            if (!isLast) {
                LiquidGlassInsetDivider(startIndent = 66.dp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstallEventRowContent(
    event: InstallEventRow,
    icon: Drawable?,
    palette: InstallMonitorPalette,
    onOpenBlocker: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current

    val (kindLabelRes, kindAccent, kindIcon) = when (event.kind) {
        InstallEventKind.Install -> Triple(
            R.string.install_monitor_kind_install,
            palette.indigoInk,
            PerfIcon.Download,
        )
        InstallEventKind.Reinstall -> Triple(
            R.string.install_monitor_kind_reinstall,
            palette.amberInk,
            PerfIcon.Autorenew,
        )
        InstallEventKind.Uninstall -> Triple(
            R.string.install_monitor_kind_uninstall,
            palette.neutralInk,
            PerfIcon.Delete,
        )
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        MonitorAppBadgeIcon(icon = icon, size = 40.dp, palette = palette)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // App Name + Right-aligned exact HH:mm:ss tnum timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = event.app.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = event.time,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                    ),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            // Semantic Event Capsule + Associated Blocker Groups & Rule Badges
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                // Event Kind Pill
                Surface(
                    shape = CircleShape,
                    color = kindAccent.copy(alpha = if (palette.isDark) 0.18f else 0.11f),
                    border = BorderStroke(0.6.dp, kindAccent.copy(alpha = if (palette.isDark) 0.34f else 0.22f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PerfIcon(
                            imageVector = kindIcon,
                            modifier = Modifier.size(12.dp),
                            tint = kindAccent,
                            contentDescription = null,
                        )
                        Text(
                            text = pageResources.getString(kindLabelRes),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = kindAccent,
                            maxLines = 1,
                        )
                    }
                }

                // Associated Blocker Groups
                event.app.groups.take(2).forEach { group ->
                    val groupInk = if (group.enabled) palette.indigoInk else cs.onSurfaceVariant
                    Surface(
                        shape = CircleShape,
                        color = groupInk.copy(alpha = if (palette.isDark) 0.15f else 0.09f),
                    ) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = groupInk,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Associated Rule Status Pill (strictly never claims "currently blocking") + Blocker Link
                if (event.app.hasRule) {
                    val ruleInk = if (event.app.hasEnabledRule) palette.tealInk else cs.onSurfaceVariant
                    Surface(
                        shape = CircleShape,
                        color = ruleInk.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                LiquidGlassHaptics.softTap(view)
                                onOpenBlocker()
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = pageResources.getString(
                                    if (event.app.hasEnabledRule) {
                                        R.string.install_monitor_badge_rule_enabled
                                    } else {
                                        R.string.install_monitor_badge_rule_configured
                                    },
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = ruleInk,
                                maxLines = 1,
                            )
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                modifier = Modifier.size(12.dp),
                                tint = ruleInk,
                                contentDescription = pageResources.getString(R.string.install_monitor_open_blocker),
                            )
                        }
                    }
                } else if (event.app.groups.isNotEmpty()) {
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceContainerHighest.copy(alpha = if (palette.isDark) 0.45f else 0.72f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                LiquidGlassHaptics.softTap(view)
                                onOpenBlocker()
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = pageResources.getString(R.string.install_monitor_open_blocker),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                            )
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                modifier = Modifier.size(12.dp),
                                tint = cs.onSurfaceVariant,
                                contentDescription = null,
                            )
                        }
                    }
                }

                // Target paused or removed status
                when {
                    event.app.target == null -> {
                        Surface(
                            shape = CircleShape,
                            color = cs.surfaceContainerHighest.copy(alpha = 0.55f),
                        ) {
                            Text(
                                text = pageResources.getString(R.string.install_monitor_badge_unmonitored),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    !event.app.target.enabled -> {
                        Surface(
                            shape = CircleShape,
                            color = cs.surfaceContainerHighest.copy(alpha = 0.55f),
                        ) {
                            Text(
                                text = pageResources.getString(R.string.install_monitor_badge_paused),
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonitoredTargetRow(
    info: MonitorAppInfo,
    target: MonitoredApp,
    icon: Drawable?,
    canQuery: Boolean,
    isFirst: Boolean,
    isLast: Boolean,
    palette: InstallMonitorPalette,
    onToggleEnabled: () -> Unit,
    onDelete: () -> Unit,
    onOpenBlocker: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current

    val topRadius = if (isFirst) 20.dp else 0.dp
    val bottomRadius = if (isLast) 20.dp else 0.dp
    val shape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius,
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = surfaceCardColors.containerColor,
        border = if (isFirst && isLast) liquidGlassContentBorder() else null,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MonitorAppBadgeIcon(icon = icon, size = 40.dp, palette = palette)

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = info.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (target.enabled) cs.onSurface else cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = target.packageName,
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!target.enabled) {
                            Surface(
                                shape = CircleShape,
                                color = cs.surfaceContainerHighest.copy(alpha = 0.6f),
                            ) {
                                Text(
                                    text = pageResources.getString(R.string.install_monitor_badge_paused),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                                )
                            }
                        } else if (canQuery) {
                            val installed = target.isCurrentlyInstalled
                            val statusInk = if (installed) palette.coralInk else palette.emeraldInk
                            Surface(
                                shape = CircleShape,
                                color = statusInk.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
                            ) {
                                Text(
                                    text = pageResources.getString(
                                        if (installed) {
                                            R.string.install_monitor_badge_installed_now
                                        } else {
                                            R.string.install_monitor_badge_not_installed
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = statusInk,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                                )
                            }
                        }

                        info.groups.take(2).forEach { group ->
                            Surface(
                                shape = CircleShape,
                                color = palette.indigoInk.copy(alpha = if (palette.isDark) 0.15f else 0.09f),
                            ) {
                                Text(
                                    text = group.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.indigoInk,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (info.hasRule) {
                            val ruleInk = if (info.hasEnabledRule) palette.tealInk else cs.onSurfaceVariant
                            Surface(
                                shape = CircleShape,
                                color = ruleInk.copy(alpha = if (palette.isDark) 0.15f else 0.09f),
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        LiquidGlassHaptics.softTap(view)
                                        onOpenBlocker()
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = pageResources.getString(
                                            if (info.hasEnabledRule) {
                                                R.string.install_monitor_badge_rule_enabled
                                            } else {
                                                R.string.install_monitor_badge_rule_configured
                                            },
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ruleInk,
                                        maxLines = 1,
                                    )
                                    PerfIcon(
                                        imageVector = PerfIcon.KeyboardArrowRight,
                                        modifier = Modifier.size(11.dp),
                                        tint = ruleInk,
                                        contentDescription = pageResources.getString(R.string.install_monitor_open_blocker),
                                    )
                                }
                            }
                        }
                    }
                }

                PerfSwitch(
                    checked = target.enabled,
                    onCheckedChange = { onToggleEnabled() },
                )

                IconButton(
                    onClick = {
                        LiquidGlassHaptics.softTap(view)
                        onDelete()
                    },
                    modifier = Modifier.size(34.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Delete,
                        modifier = Modifier.size(18.dp),
                        contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                        tint = cs.onSurfaceVariant,
                    )
                }
            }

            if (!isLast) {
                LiquidGlassInsetDivider(startIndent = 66.dp)
            }
        }
    }
}

@Composable
private fun InstallMonitorEmptyCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    body: String?,
    actionLabel: String?,
    onAction: (() -> Unit)?,
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = if (isDark) 0.18f else 0.11f)),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = icon,
                    modifier = Modifier.size(22.dp),
                    tint = accent,
                    contentDescription = null,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
                textAlign = TextAlign.Center,
            )
            if (body != null) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(2.dp))
                LiquidGlassTonalButton(
                    onClick = onAction,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(text = actionLabel, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MonitorAppBadgeIcon(
    icon: Drawable?,
    size: Dp,
    palette: InstallMonitorPalette,
) {
    val shape = RoundedCornerShape(size * 0.26f)
    if (icon != null) {
        Image(
            painter = rememberDrawablePainter(icon),
            contentDescription = null,
            modifier = Modifier
                .size(size)
                .clip(shape),
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(palette.tealInk.copy(alpha = if (palette.isDark) 0.16f else 0.10f))
                .border(
                    0.6.dp,
                    palette.tealInk.copy(alpha = if (palette.isDark) 0.28f else 0.18f),
                    shape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            PerfIcon(
                imageVector = PerfIcon.Apps,
                modifier = Modifier.size(size * 0.52f),
                tint = palette.tealInk,
                contentDescription = null,
            )
        }
    }
}

@Composable
private fun AddMonitoredAppDialog(
    palette: InstallMonitorPalette,
    onDismiss: () -> Unit,
    onAdd: (packageName: String, displayName: String) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val vm: AppInstallMonitorVm = viewModel()
    val installedApps by vm.installedAppsFlow.collectAsState()
    val appIcons by vm.appIconsFlow.collectAsState()
    val searchKeyword by vm.searchKeyword.collectAsState()
    val showSystemApps by vm.showSystemApps.collectAsState()
    val monitoredApps by vm.monitoredAppsFlow.collectAsState()
    val monitoredPackageSet = remember(monitoredApps) { monitoredApps.map { it.packageName }.toSet() }

    var selectedTab by remember { mutableIntStateOf(0) }
    var inputPackageName by remember { mutableStateOf("") }
    var inputDisplayName by remember { mutableStateOf("") }

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(pageResources.getString(R.string.i18n_pages_add_monitored_app))
                LiquidGlassSegmentedControl(
                    items = listOf(
                        pageResources.getString(R.string.i18n_pages_choose_from_list),
                        pageResources.getString(R.string.i18n_pages_enter_manually),
                    ),
                    selectedIndex = selectedTab,
                    labelProvider = { it },
                    onSelect = { idx, _ -> selectedTab = idx },
                )
            }
        },
        text = {
            if (selectedTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 400.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LiquidGlassTextField(
                        value = searchKeyword,
                        onValueChange = { vm.searchKeyword.value = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text(pageResources.getString(R.string.i18n_pages_search_app_name_or_package)) },
                        leadingIcon = { PerfIcon(imageVector = PerfIcon.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchKeyword.isNotEmpty()) {
                                IconButton(onClick = { vm.searchKeyword.value = "" }) {
                                    PerfIcon(
                                        imageVector = PerfIcon.Close,
                                        contentDescription = pageResources.getString(R.string.i18n_pages_clear),
                                    )
                                }
                            }
                        },
                        singleLine = true,
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { vm.showSystemApps.value = !showSystemApps }
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_show_system_apps),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurface,
                        )
                        PerfSwitch(
                            checked = showSystemApps,
                            onCheckedChange = { vm.showSystemApps.value = it },
                        )
                    }

                    if (installedApps.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_no_apps_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f, fill = false),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            items(installedApps, contentType = { "app" }, key = { it.id }) { app ->
                                val isAdded = monitoredPackageSet.contains(app.id)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = !isAdded) {
                                            onAdd(app.id, app.name)
                                        }
                                        .padding(vertical = 8.dp, horizontal = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    MonitorAppBadgeIcon(icon = appIcons[app.id], size = 38.dp, palette = palette)

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = if (isAdded) cs.onSurfaceVariant else cs.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = app.id,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    if (isAdded) {
                                        Surface(
                                            shape = CircleShape,
                                            color = palette.tealInk.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
                                        ) {
                                            Text(
                                                text = pageResources.getString(R.string.i18n_pages_already_added),
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = palette.tealInk,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = pageResources.getString(R.string.install_monitor_manual_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                    )
                    LiquidGlassTextField(
                        value = inputPackageName,
                        onValueChange = { inputPackageName = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_package_name)) },
                        placeholder = { Text(pageResources.getString(R.string.i18n_pages_package_example)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                    LiquidGlassTextField(
                        value = inputDisplayName,
                        onValueChange = { inputDisplayName = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_display_name)) },
                        placeholder = { Text(pageResources.getString(R.string.i18n_pages_app_name)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
            }
        },
        confirmButton = {
            if (selectedTab == 1) {
                TextButton(
                    onClick = { onAdd(inputPackageName.trim(), inputDisplayName.trim()) },
                    enabled = inputPackageName.isNotBlank() && inputDisplayName.isNotBlank(),
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_add))
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(pageResources.getString(R.string.i18n_pages_close))
                }
            }
        },
        dismissButton = if (selectedTab == 1) {
            {
                TextButton(onClick = onDismiss) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            }
        } else {
            null
        },
    )
}

@Composable
private fun formatReadableDayTitle(
    day: LocalDate,
    today: LocalDate,
    resources: android.content.res.Resources,
): String {
    val locale = LocalLocale.current.platformLocale
    val dateLabel = remember(day, locale) {
        day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
    }
    return when (day) {
        today -> resources.getString(R.string.install_monitor_day_today, dateLabel)
        today.minusDays(1) -> resources.getString(R.string.install_monitor_day_yesterday, dateLabel)
        else -> {
            val weekday = day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
            "$dateLabel · $weekday"
        }
    }
}
