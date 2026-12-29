package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateCentroidSize
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.DigitalLifeVisualizationRepository
import io.github.wskeei.swipegap.ui.attentionRiverReview
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.localDayState
import io.github.wskeei.swipegap.ui.share.BaseViewModel
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.AttentionRiverPolicy
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverKind
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverSegment
import io.github.wskeei.swipegap.util.AttentionRiverPolicy.RiverViewport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@Serializable
data class AttentionRiverRoute(
    val initialDateIso: String? = null,
) : NavKey

sealed interface AttentionRiverUiState {
    data object Loading : AttentionRiverUiState
    data object Error : AttentionRiverUiState
    data class Ready(val bundle: DigitalLifeVisualizationRepository.AttentionRiverBundle) : AttentionRiverUiState
}

class AttentionRiverVm(initialDate: LocalDate?) : BaseViewModel() {
    private val todayFlow = localDayState(viewModelScope)
    val selectedDateFlow = MutableStateFlow(initialDate)
    private val retryFlow = MutableStateFlow(0)
    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)

    val stateFlow = combine(todayFlow, selectedDateFlow, retryFlow) { day, picked, _ ->
        day to (picked ?: day.date)
    }.flatMapLatest { (day, date) ->
        flow<AttentionRiverUiState> {
            emit(AttentionRiverUiState.Loading)
            DigitalLifeVisualizationRepository.observeAttentionRiver(
                selectedDate = date,
                today = day.date,
                zoneId = day.zoneId,
            ).collect { emit(AttentionRiverUiState.Ready(it)) }
        }.catch { emit(AttentionRiverUiState.Error) }
    }.stateIn(viewModelScope, whileVisible, AttentionRiverUiState.Loading)

    fun selectDate(date: LocalDate) {
        selectedDateFlow.value = date
    }

    fun stepDay(delta: Long, today: LocalDate) {
        val current = selectedDateFlow.value ?: today
        val target = current.plusDays(delta)
        selectedDateFlow.value = if (target.isAfter(today)) today else target
    }

    fun retry() {
        retryFlow.value++
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AttentionRiverPage(route: AttentionRiverRoute = AttentionRiverRoute()) {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val riverDateHeaderFmt = remember(locale) {
        DateTimeFormatter.ofPattern("yyyy-MM-dd · EEE", locale)
    }
    val mainVm = LocalMainViewModel.current
    val view = LocalView.current
    val initialDate = remember(route.initialDateIso) {
        route.initialDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }
    val vm = viewModel<AttentionRiverVm>(key = "river_${route.initialDateIso ?: "today"}") {
        AttentionRiverVm(initialDate)
    }
    val state by vm.stateFlow.collectAsState()
    val today = remember { LocalDate.now() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val scrollState = rememberScrollState()
    val isDark = LocalLiquidGlassPalette.current.isDark

    var displayModeIndex by rememberSaveable { mutableIntStateOf(0) } // 0 = River, 1 = Accessible List
    var viewport by remember { mutableStateOf(RiverViewport()) }
    var selectedSegment by remember { mutableStateOf<RiverSegment?>(null) }

    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = mainVm::popPage,
                    )
                },
                title = { Text(resources.getString(R.string.viz2_river_title)) },
            )
        },
    ) { contentPadding ->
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
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                LiquidGlassLargeTitle(
                    title = resources.getString(R.string.viz2_river_title),
                    collapseFraction = { (scrollState.value / 120f).coerceIn(0f, 1f) },
                )

                val readyBundle = (state as? AttentionRiverUiState.Ready)?.bundle
                val activeDate = readyBundle?.date ?: initialDate ?: today

                // Cross-day date stepper
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PerfIconButton(
                            imageVector = PerfIcon.KeyboardArrowLeft,
                            contentDescription = resources.getString(R.string.viz2_river_prev_day),
                            onClick = {
                                LiquidGlassHaptics.segmentTick(view)
                                selectedSegment = null
                                vm.stepDay(-1L, today)
                            },
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = activeDate.format(riverDateHeaderFmt),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                            if (activeDate != today) {
                                TextButton(
                                    onClick = {
                                        selectedSegment = null
                                        vm.selectDate(today)
                                    },
                                ) {
                                    Text(resources.getString(R.string.viz2_river_today))
                                }
                            }
                        }
                        PerfIconButton(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            contentDescription = resources.getString(R.string.viz2_river_next_day),
                            enabled = activeDate.isBefore(today),
                            onClick = {
                                LiquidGlassHaptics.segmentTick(view)
                                selectedSegment = null
                                vm.stepDay(1L, today)
                            },
                        )
                    }
                }

                // 14-day cross-day mini strip
                if (readyBundle != null && readyBundle.recentDays.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        readyBundle.recentDays.forEach { day ->
                            val isSel = day.date == activeDate
                            Column(
                                modifier = Modifier
                                    .width(46.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.24f else 0.14f)
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                    )
                                    .border(
                                        width = if (isSel) 1.dp else 0.dp,
                                        color = if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else Color.Transparent,
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .semantics { selected = isSel }
                                    .clickable(role = Role.RadioButton) {
                                        LiquidGlassHaptics.segmentTick(view)
                                        selectedSegment = null
                                        vm.selectDate(day.date)
                                    }
                                    .padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = "${day.date.monthValue}/${day.date.dayOfMonth}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (day.focusMs > 0L) {
                                        Box(Modifier.size(5.dp).clip(CircleShape).background(riverKindColor(RiverKind.DEEP_FOCUS, isDark)))
                                    }
                                    if (day.entertainmentMs > 0L || day.socialMs > 0L || day.managedUsageMs > 0L) {
                                        Box(Modifier.size(5.dp).clip(CircleShape).background(riverKindColor(RiverKind.ENTERTAINMENT, isDark)))
                                    }
                                    if (!day.hasReliableRecords) {
                                        Box(Modifier.size(4.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outlineVariant))
                                    }
                                }
                            }
                        }
                    }
                }

                // Stream vs Accessible List switcher
                LiquidGlassSegmentedControl(
                    items = listOf(0, 1),
                    selectedIndex = displayModeIndex,
                    labelProvider = { idx ->
                        if (idx == 0) resources.getString(R.string.viz2_river_mode_stream)
                        else resources.getString(R.string.viz2_river_mode_list)
                    },
                    onSelect = { idx, _ -> displayModeIndex = idx },
                )

                when (val s = state) {
                    AttentionRiverUiState.Loading -> {
                        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    AttentionRiverUiState.Error -> {
                        AnalyticsSectionCard(
                            title = resources.getString(R.string.viz2_river_title),
                            subtitle = resources.getString(R.string.analytics_insights_load_error),
                        ) {
                            LiquidGlassTonalButton(onClick = vm::retry) {
                                Text(resources.getString(R.string.analytics_retry_insights))
                            }
                        }
                    }

                    is AttentionRiverUiState.Ready -> {
                        val river = s.bundle.river

                        // Top legend + coverage meta
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = resources.getString(
                                        R.string.viz2_river_covered_meta,
                                        formatCompactDuration(river.coveredMs),
                                        formatCompactDuration(river.unrecordedMs),
                                    ),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    listOf(
                                        RiverKind.SLEEP,
                                        RiverKind.DEEP_FOCUS,
                                        RiverKind.FOCUS,
                                        RiverKind.USAGE_REQUEST,
                                        RiverKind.ENTERTAINMENT,
                                        RiverKind.SOCIAL,
                                        RiverKind.VOLUNTARY_WIN,
                                    ).forEach { kind ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(riverKindColor(kind, isDark)),
                                            )
                                            Text(
                                                text = riverKindLabel(kind),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (river.isEmpty) {
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.viz2_river_title),
                                subtitle = resources.getString(R.string.viz2_river_empty_day),
                            ) {
                                Text(
                                    text = resources.getString(R.string.viz2_river_blank_note),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else if (displayModeIndex == 0) {
                            // Zoom preset controls
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                listOf(1f, 2f, 4f).forEach { z ->
                                    LiquidGlassChip(
                                        label = "${z.toInt()}×",
                                        selected = kotlin.math.abs(viewport.zoom - z) < 0.25f,
                                        onClick = {
                                            viewport = if (z == 1f) RiverViewport()
                                            else RiverViewport(zoom = z, offsetFraction = viewport.offsetFraction)
                                        },
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                if (viewport.zoom > 1.05f) {
                                    TextButton(onClick = { viewport = RiverViewport() }) {
                                        Text(resources.getString(R.string.viz2_river_reset_zoom))
                                    }
                                }
                            }

                            // Flagship Continuous 24h Vertical Attention River Canvas (Pinch + Drag + Tap Drill-down)
                            val semanticDesc = resources.getString(
                                R.string.viz2_river_semantics,
                                river.date.toString(),
                                river.segments.size,
                                formatCompactDuration(river.totalFocusMs),
                                river.totalRequestCount,
                                formatCompactDuration(river.unrecordedMs),
                            )
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = LiquidGlassShapes.Card,
                                colors = surfaceCardColors,
                                border = liquidGlassContentBorder(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = resources.getString(R.string.viz2_river_zoom_hint),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    AttentionRiverCanvas(
                                        snapshot = river,
                                        viewport = viewport,
                                        selectedSegmentId = selectedSegment?.id,
                                        isDark = isDark,
                                        semanticDescription = semanticDesc,
                                        onViewportChange = { viewport = it },
                                        onSegmentTap = { seg ->
                                            if (seg != null) LiquidGlassHaptics.segmentTick(view)
                                            selectedSegment = seg
                                        },
                                    )
                                    Text(
                                        text = resources.getString(R.string.viz2_river_blank_note),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            // Event Drill-Down Detail Card
                            selectedSegment?.let { seg ->
                                val reviewRoute = remember(activeDate, today, seg) {
                                    attentionRiverReview(activeDate, today, seg)
                                }
                                RiverSegmentDetailCard(
                                    segment = seg,
                                    zoneId = river.zoneId,
                                    isDark = isDark,
                                    onOpenReview = reviewRoute?.let { route ->
                                        { mainVm.navigatePage(route) }
                                    },
                                )
                            }
                        } else {
                            // Accessible Chronological List Mode (100% TalkBack equivalent)
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.viz2_river_mode_list),
                                subtitle = resources.getString(R.string.viz2_river_blank_note),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    river.segments.forEach { seg ->
                                        val isSegSelected = selectedSegment?.id == seg.id
                                        val startClock = AttentionRiverPolicy.formatClockLabel(seg.startAt, river.zoneId)
                                        val endClock = AttentionRiverPolicy.formatClockLabel(seg.endAt, river.zoneId)
                                        val accent = riverKindColor(seg.kind, isDark)
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .border(
                                                    width = if (isSegSelected) 1.dp else 0.dp,
                                                    color = if (isSegSelected) accent.copy(alpha = 0.65f) else Color.Transparent,
                                                    shape = RoundedCornerShape(12.dp),
                                                )
                                                .semantics { selected = isSegSelected }
                                                .clickable(role = Role.Button) {
                                                    LiquidGlassHaptics.segmentTick(view)
                                                    selectedSegment = if (isSegSelected) null else seg
                                                },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSegSelected) {
                                                MaterialTheme.colorScheme.surfaceContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerLow
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                Box(
                                                    Modifier
                                                        .width(4.dp)
                                                        .height(34.dp)
                                                        .clip(CircleShape)
                                                        .background(accent),
                                                )
                                                val kindText = riverKindLabel(seg.kind)
                                                val displayTitle = if (seg.label.isBlank() || seg.label == kindText) {
                                                    kindText
                                                } else {
                                                    "$kindText · ${seg.label}"
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = displayTitle,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                    Text(
                                                        text = if (seg.durationMs > 0L) {
                                                            resources.getString(
                                                                R.string.viz2_river_drill_span,
                                                                startClock,
                                                                endClock,
                                                                formatCompactDuration(seg.durationMs),
                                                            )
                                                        } else {
                                                            startClock
                                                        },
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                        if (isSegSelected) {
                                            val reviewRoute = remember(activeDate, today, seg) {
                                                attentionRiverReview(activeDate, today, seg)
                                            }
                                            RiverSegmentDetailCard(
                                                segment = seg,
                                                zoneId = river.zoneId,
                                                isDark = isDark,
                                                onOpenReview = reviewRoute?.let { route ->
                                                    { mainVm.navigatePage(route) }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(contentPadding.calculateBottomPadding() + 28.dp))
            }
        }
    }
}

@Composable
private fun AttentionRiverCanvas(
    snapshot: AttentionRiverPolicy.AttentionRiverSnapshot,
    viewport: RiverViewport,
    selectedSegmentId: String?,
    isDark: Boolean,
    semanticDescription: String,
    onViewportChange: (RiverViewport) -> Unit,
    onSegmentTap: (RiverSegment?) -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    val axisColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val labelTextColor = MaterialTheme.colorScheme.onSurface
    val axisStyle = remember(axisColor) {
        TextStyle(color = axisColor, fontSize = 11.sp, fontFeatureSettings = "tnum")
    }
    val segLabelStyle = remember(labelTextColor) {
        TextStyle(color = labelTextColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }

    val resources = LocalResources.current
    val kindLabels = RiverKind.entries.associateWith { riverKindLabel(it) }
    val scope = rememberCoroutineScope()
    val nestedScrollDispatcher = remember { NestedScrollDispatcher() }
    val nestedScrollConnection = remember { object : NestedScrollConnection {} }
    val segmentIndex = snapshot.segments.indexOfFirst { it.id == selectedSegmentId }
    val currentViewport by rememberUpdatedState(viewport)
    val changeViewport by rememberUpdatedState(onViewportChange)
    val selectSegment by rememberUpdatedState(onSegmentTap)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(460.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .nestedScroll(nestedScrollConnection, nestedScrollDispatcher)
            .semantics {
                contentDescription = semanticDescription
                customActions = buildList {
                    snapshot.segments.getOrNull(if (segmentIndex < 0) snapshot.segments.lastIndex else segmentIndex - 1)?.let { segment ->
                        add(CustomAccessibilityAction(resources.getString(R.string.film_detail_prev)) { selectSegment(segment); true })
                    }
                    snapshot.segments.getOrNull(if (segmentIndex < 0) 0 else segmentIndex + 1)?.let { segment ->
                        add(CustomAccessibilityAction(resources.getString(R.string.film_detail_next)) { selectSegment(segment); true })
                    }
                }
            }
            .pointerInput(snapshot) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var activeViewport = currentViewport
                    var lockedToPinch = false
                    var lockedToRiverPan = false
                    var multiTouchSeen = false
                    var movedBeyondSlop = false
                    var accumulatedPan = Offset.Zero
                    var accumulatedZoom = 1f
                    var lastUnconsumedY = 0f
                    val velocityTracker = VelocityTracker()
                    val padPx = 16.dp.toPx()

                    fun applyRiverPan(deltaY: Float) {
                        val h = size.height.coerceAtLeast(1).toFloat()
                        val plotH = (h - 2f * padPx).coerceAtLeast(1f)
                        val preConsumed = nestedScrollDispatcher.dispatchPreScroll(
                            available = Offset(0f, deltaY),
                            source = NestedScrollSource.UserInput,
                        )
                        val remainingY = deltaY - preConsumed.y
                        val result = AttentionRiverPolicy.panViewportByPixels(
                            current = activeViewport,
                            panDeltaPx = remainingY,
                            plotHeightPx = plotH,
                        )
                        if (result.viewport != activeViewport) {
                            activeViewport = result.viewport
                            changeViewport(activeViewport)
                        }
                        lastUnconsumedY = result.unconsumedPx
                        if (abs(result.consumedPx) > 0.01f || abs(result.unconsumedPx) > 0.01f) {
                            nestedScrollDispatcher.dispatchPostScroll(
                                consumed = Offset(0f, result.consumedPx),
                                available = Offset(0f, result.unconsumedPx),
                                source = NestedScrollSource.UserInput,
                            )
                        }
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.isEmpty()) {
                            val upPos = event.changes.firstOrNull { it.id == down.id }?.position ?: down.position
                            if (
                                !multiTouchSeen &&
                                !movedBeyondSlop &&
                                !lockedToRiverPan &&
                                !lockedToPinch &&
                                event.changes.none { it.isConsumed } &&
                                (upPos - down.position).getDistance() <= touchSlop
                            ) {
                                val h = size.height.coerceAtLeast(1).toFloat()
                                val viewFrac = AttentionRiverPolicy.plotFraction(down.position.y, h, padPx)
                                val worldFrac = activeViewport.startFraction + viewFrac * activeViewport.visibleSpan
                                val hit = AttentionRiverPolicy.hitTestSegment(
                                    snapshot = snapshot,
                                    worldFraction = worldFrac,
                                    toleranceFraction = 0.022f / activeViewport.zoom.coerceAtLeast(1f),
                                )
                                selectSegment(hit)
                            } else if (lockedToRiverPan && abs(lastUnconsumedY) > 0.01f) {
                                val velocity = velocityTracker.calculateVelocity()
                                scope.launch {
                                    nestedScrollDispatcher.dispatchPostFling(
                                        consumed = Velocity.Zero,
                                        available = Velocity(0f, velocity.y),
                                    )
                                }
                            }
                            break
                        }

                        if (pressed.size >= 2) {
                            multiTouchSeen = true
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)
                            if (!lockedToPinch) {
                                accumulatedZoom *= zoomChange
                                accumulatedPan += panChange
                                val centroidSize = event.calculateCentroidSize(useCurrent = false)
                                val zoomMotion = abs(1f - accumulatedZoom) * centroidSize
                                if (zoomMotion > touchSlop || accumulatedPan.getDistance() > touchSlop) {
                                    lockedToPinch = true
                                }
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                            if (lockedToPinch && (zoomChange != 1f || panChange.y != 0f)) {
                                val h = size.height.coerceAtLeast(1).toFloat()
                                val focalFrac = AttentionRiverPolicy.plotFraction(centroid.y, h, padPx)
                                val panFrac = panChange.y / (h - 2f * padPx).coerceAtLeast(1f)
                                val next = AttentionRiverPolicy.transformViewport(
                                    current = activeViewport,
                                    zoomFactor = zoomChange,
                                    panDeltaFraction = panFrac,
                                    focalFraction = focalFrac,
                                )
                                if (next != activeViewport) {
                                    activeViewport = next
                                    changeViewport(activeViewport)
                                }
                            }
                            continue
                        }

                        val change = pressed.first()
                        if (lockedToPinch) {
                            val delta = change.positionChange()
                            if (change.positionChanged()) change.consume()
                            if (delta.y != 0f && activeViewport.zoom > AttentionRiverPolicy.MIN_ZOOM + AttentionRiverPolicy.ZOOM_ACTIVE_EPSILON) {
                                applyRiverPan(delta.y)
                            }
                            continue
                        }

                        if (change.isConsumed && !lockedToRiverPan) {
                            break
                        }

                        val delta = change.positionChange()
                        if (delta == Offset.Zero) continue

                        if (!lockedToRiverPan) {
                            accumulatedPan += delta
                            if (accumulatedPan.getDistance() >= touchSlop) {
                                movedBeyondSlop = true
                                if (
                                    AttentionRiverPolicy.shouldClaimSingleFingerDrag(
                                        viewport = activeViewport,
                                        totalDx = accumulatedPan.x,
                                        totalDy = accumulatedPan.y,
                                    )
                                ) {
                                    lockedToRiverPan = true
                                    velocityTracker.addPointerInputChange(change)
                                    change.consume()
                                    applyRiverPan(delta.y)
                                } else {
                                    // Yield immediately to outer page verticalScroll without consuming.
                                    break
                                }
                            }
                        } else {
                            velocityTracker.addPointerInputChange(change)
                            change.consume()
                            applyRiverPan(delta.y)
                        }
                    }
                }
            },
    ) {
        val padTop = 16.dp.toPx()
        val padBottom = 16.dp.toPx()
        val plotH = (size.height - padTop - padBottom).coerceAtLeast(1f)
        val axisX = 52.dp.toPx()
        val riverX = axisX + 20.dp.toPx()
        val riverW = 22.dp.toPx()

        fun worldToY(worldFrac: Float): Float {
            val rel = (worldFrac - viewport.startFraction) / viewport.visibleSpan
            return padTop + rel * plotH
        }

        // Subtle vertical spine guide (stays faint on blank unrecorded stretches)
        drawLine(
            color = gridColor.copy(alpha = 0.45f),
            start = Offset(riverX + riverW / 2f, padTop),
            end = Offset(riverX + riverW / 2f, size.height - padBottom),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f)),
        )

        // Adaptive hour gridlines based on zoom level
        val stepHours = when {
            viewport.zoom >= 4f -> 1
            viewport.zoom >= 2f -> 2
            else -> 3
        }
        for (tick in AttentionRiverPolicy.clockTicks(snapshot.dayStartAt, snapshot.dayEndAt, snapshot.zoneId, stepHours)) {
            val worldFrac = tick.fraction
            if (worldFrac < viewport.startFraction - 0.02f || worldFrac > viewport.endFraction + 0.02f) continue
            val y = worldToY(worldFrac)
            if (y < padTop - 4f || y > size.height - padBottom + 4f) continue
            drawLine(
                color = gridColor,
                start = Offset(axisX + 4.dp.toPx(), y),
                end = Offset(size.width - 10.dp.toPx(), y),
                strokeWidth = 1f,
            )
            val txt = tick.label
            val layout = textMeasurer.measure(txt, style = axisStyle)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(8.dp.toPx(), (y - layout.size.height / 2f).coerceIn(2f, size.height - layout.size.height - 2f)),
            )
        }

        // Draw river ribbons and instant markers
        var lastLabelY = -100f
        snapshot.segments.forEach { seg ->
            if (seg.endFraction < viewport.startFraction || seg.startFraction > viewport.endFraction) return@forEach
            val color = riverKindColor(seg.kind, isDark)
            val isSelected = seg.id == selectedSegmentId
            val y1 = worldToY(seg.startFraction).coerceIn(padTop, size.height - padBottom)
            val y2 = worldToY(seg.endFraction).coerceIn(padTop, size.height - padBottom)
            val segH = (y2 - y1).coerceAtLeast(if (seg.durationMs > 0L) 6.dp.toPx() else 0f)

            if (seg.durationMs > 0L) {
                val bandWidth = when (seg.kind) {
                    RiverKind.DEEP_FOCUS -> riverW * 1.25f
                    RiverKind.FOCUS -> riverW * 1.05f
                    RiverKind.SLEEP, RiverKind.PRE_SLEEP -> riverW * 0.72f
                    RiverKind.ENTERTAINMENT, RiverKind.SOCIAL -> riverW * 0.92f
                    else -> riverW * 0.85f
                }
                val left = riverX + (riverW - bandWidth) / 2f
                val brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.68f)),
                    startY = y1,
                    endY = y1 + segH,
                )
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(left, y1),
                    size = Size(bandWidth, segH),
                    cornerRadius = CornerRadius(bandWidth * 0.38f, bandWidth * 0.38f),
                )
                if (isSelected) {
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.9f),
                        topLeft = Offset(left - 2.dp.toPx(), y1 - 2.dp.toPx()),
                        size = Size(bandWidth + 4.dp.toPx(), segH + 4.dp.toPx()),
                        cornerRadius = CornerRadius(bandWidth * 0.45f, bandWidth * 0.45f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()),
                    )
                }
            } else {
                // Instant milestone / request / wake / restraint pulse dot
                val cx = riverX + riverW + 10.dp.toPx()
                val r = if (isSelected) 6.dp.toPx() else 4.2.dp.toPx()
                drawCircle(color = color.copy(alpha = 0.25f), radius = r * 1.9f, center = Offset(cx, y1))
                drawCircle(color = color, radius = r, center = Offset(cx, y1))
            }

            // Smart non-overlapping inline callout label to the right of the river
            val midY = if (seg.durationMs > 0L) y1 + segH / 2f else y1
            if (midY - lastLabelY >= 24.dp.toPx() || isSelected) {
                val clock = AttentionRiverPolicy.formatClockLabel(seg.startAt, snapshot.zoneId)
                val durSuffix = if (seg.durationMs >= 60_000L) " · ${formatCompactDuration(seg.durationMs)}" else ""
                val segName = seg.label.ifBlank { kindLabels[seg.kind].orEmpty() }
                val text = "$clock  $segName$durSuffix"
                val maxW = (size.width - (riverX + riverW + 24.dp.toPx()) - 10.dp.toPx()).toInt().coerceAtLeast(40)
                val measured = textMeasurer.measure(
                    text = text,
                    style = segLabelStyle.copy(
                        color = if (isSelected) color else labelTextColor.copy(alpha = 0.88f),
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    constraints = androidx.compose.ui.unit.Constraints(maxWidth = maxW),
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(
                        riverX + riverW + 24.dp.toPx(),
                        (midY - measured.size.height / 2f).coerceIn(padTop, size.height - padBottom - measured.size.height),
                    ),
                )
                lastLabelY = midY
            }
        }
    }
}

@Composable
private fun RiverSegmentDetailCard(
    segment: RiverSegment,
    zoneId: java.time.ZoneId,
    isDark: Boolean,
    onOpenReview: (() -> Unit)?,
) {
    val resources = LocalResources.current
    val accent = riverKindColor(segment.kind, isDark)
    val startClock = AttentionRiverPolicy.formatClockLabel(segment.startAt, zoneId)
    val endClock = AttentionRiverPolicy.formatClockLabel(segment.endAt, zoneId)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = LiquidGlassShapes.Card,
        colors = surfaceCardColors,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val kindText = riverKindLabel(segment.kind)
            val detailTitle = if (segment.label.isBlank() || segment.label == kindText) {
                kindText
            } else {
                "$kindText · ${segment.label}"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(accent))
                Text(
                    text = detailTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = if (segment.durationMs > 0L) {
                    resources.getString(
                        R.string.viz2_river_drill_span,
                        startClock,
                        endClock,
                        formatCompactDuration(segment.durationMs),
                    )
                } else {
                    startClock
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (segment.endedEarly && segment.savedDurationMs > 0L) {
                Text(
                    text = resources.getString(
                        R.string.viz2_river_drill_saved,
                        formatCompactDuration(segment.savedDurationMs),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF34D399),
                    fontWeight = FontWeight.SemiBold,
                )
            }
            if (onOpenReview != null) {
                LiquidGlassTonalButton(onClick = onOpenReview) {
                    Text(resources.getString(R.string.viz2_river_drill_open_review))
                }
            } else {
                Text(
                    text = resources.getString(R.string.viz2_river_drill_review_range_limit),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal fun riverKindColor(kind: RiverKind, isDark: Boolean): Color = when (kind) {
    RiverKind.SLEEP, RiverKind.PRE_SLEEP -> if (isDark) Color(0xFF8C9EFF) else Color(0xFF4F62B5)
    RiverKind.WAKE_ESTIMATE -> if (isDark) Color(0xFFAAB9FF) else Color(0xFF6376C7)
    RiverKind.DEEP_FOCUS -> if (isDark) Color(0xFF38D4B2) else Color(0xFF0D9488)
    RiverKind.FOCUS -> if (isDark) Color(0xFF4CD98B) else Color(0xFF1F9D55)
    RiverKind.VOLUNTARY_WIN -> if (isDark) Color(0xFF4CD98B) else Color(0xFF1F9D55)
    RiverKind.USAGE_REQUEST,
    RiverKind.ENTERTAINMENT,
    RiverKind.SOCIAL,
    RiverKind.MANAGED_USAGE,
    -> if (isDark) Color(0xFFF0BC62) else Color(0xFFC27A14)
    RiverKind.INTERCEPTION -> if (isDark) Color(0xFFFF7256) else Color(0xFFD94A2B)
}

@Composable
internal fun riverKindLabel(kind: RiverKind): String {
    val r = LocalResources.current
    return when (kind) {
        RiverKind.SLEEP -> r.getString(R.string.viz2_river_kind_sleep)
        RiverKind.WAKE_ESTIMATE -> r.getString(R.string.viz2_river_kind_wake)
        RiverKind.FOCUS -> r.getString(R.string.viz2_river_kind_focus)
        RiverKind.DEEP_FOCUS -> r.getString(R.string.viz2_river_kind_deep_focus)
        RiverKind.USAGE_REQUEST -> r.getString(R.string.viz2_river_kind_request)
        RiverKind.ENTERTAINMENT -> r.getString(R.string.viz2_river_kind_entertainment)
        RiverKind.SOCIAL -> r.getString(R.string.viz2_river_kind_social)
        RiverKind.MANAGED_USAGE -> r.getString(R.string.viz2_river_kind_managed)
        RiverKind.INTERCEPTION -> r.getString(R.string.viz2_river_kind_interception)
        RiverKind.VOLUNTARY_WIN -> r.getString(R.string.viz2_river_kind_voluntary)
        RiverKind.PRE_SLEEP -> r.getString(R.string.viz2_river_kind_pre_sleep)
    }
}
