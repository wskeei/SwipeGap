package io.github.wskeei.swipegap.ui.home

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import android.graphics.Picture
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.DigitalGardenRenderer
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.rememberPositiveDurationLabels
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.DigitalGardenEngine
import io.github.wskeei.swipegap.util.DigitalGardenEngine.LightAtmosphere
import io.github.wskeei.swipegap.util.saveFileToDownloads
import io.github.wskeei.swipegap.util.shareFile
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data object DigitalGardenRoute : NavKey

private data class GardenOutput(
    val events: List<PositiveReinforcementEvent>,
    val period: YearMonth,
    val mode: GardenViewMode,
    val month: DigitalGardenEngine.MonthGardenScene?,
    val annual: DigitalGardenEngine.AnnualGardenScroll?,
)

private enum class GardenViewMode {
    MONTH,
    YEAR,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DigitalGardenPage() {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val activity = LocalActivity.current as? MainActivity
    val scope = rememberCoroutineScope()
    val durationLabels = rememberPositiveDurationLabels()

    val records by remember { DbSet.positiveReinforcementDao.queryAllFlow() }.collectAsState(initial = null)
    val events = records.orEmpty()
    val todayMonth = YearMonth.now()

    var viewModeIndex by rememberSaveable { mutableIntStateOf(0) }
    val viewMode = if (viewModeIndex == 0) GardenViewMode.MONTH else GardenViewMode.YEAR

    var selectedYear by rememberSaveable { mutableIntStateOf(todayMonth.year) }
    var selectedMonthValue by rememberSaveable { mutableIntStateOf(todayMonth.monthValue) }
    val selectedYearMonth = remember(selectedYear, selectedMonthValue) {
        YearMonth.of(selectedYear, selectedMonthValue)
    }
    var selectedDay by rememberSaveable(selectedYear, selectedMonthValue) { mutableStateOf<Int?>(null) }
    var exporting by remember { mutableStateOf(false) }

    val zoneId = ZoneId.systemDefault()
    val enabled by storeFlow.collectAsState()
    val computed by produceState<GardenOutput?>(null, events, selectedYearMonth, viewMode, zoneId) {
        value = withContext(Dispatchers.Default) {
            val monthly = if (viewMode == GardenViewMode.MONTH) {
                DigitalGardenEngine.buildMonthScene(events, selectedYearMonth, zoneId)
            } else null
            val annual = if (viewMode == GardenViewMode.YEAR) {
                DigitalGardenEngine.buildAnnualScroll(events, selectedYearMonth.year, zoneId)
            } else null
            GardenOutput(events, selectedYearMonth, viewMode, monthly, annual)
        }
    }
    val output = computed?.takeIf {
        it.events === events && it.period == selectedYearMonth && it.mode == viewMode
    }
    val ready = records != null && output != null && enabled.enableDigitalGarden
    val monthScene = output?.month ?: remember(selectedYearMonth) {
        DigitalGardenEngine.buildMonthScene(emptyList(), selectedYearMonth, zoneId)
    }
    val annualScroll = output?.annual ?: remember(selectedYear) {
        DigitalGardenEngine.buildAnnualScroll(emptyList(), selectedYear, zoneId)
    }

    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, scrollState) = useScrollBehaviorState(scrollKey)

    val monthFormatter = remember {
        DateTimeFormatter.ofPattern("yyyy · MM", Locale.getDefault())
    }
    val periodLabel = if (viewMode == GardenViewMode.MONTH) {
        selectedYearMonth.format(monthFormatter)
    } else {
        selectedYear.toString()
    }

    fun exportArtwork(shareAfter: Boolean) {
        val host = activity ?: return
        if (exporting || !ready || !storeFlow.value.enableDigitalGarden) return
        val exportMode = viewMode
        val exportYear = selectedYear
        val exportMonth = selectedMonthValue
        exporting = true
        scope.launch {
            runCatching {
                val file = withContext(Dispatchers.Default) {
                    val bitmap = if (exportMode == GardenViewMode.MONTH) {
                        val savedText = PositiveReinforcementPresentation.formatDuration(
                            monthScene.totalSavedMs,
                            durationLabels,
                        )
                        val meta = "${monthScene.totalFocusCount} ${resources.getString(R.string.digital_garden_metric_stems)} · " +
                            "${monthScene.totalBloomCount} ${resources.getString(R.string.digital_garden_metric_blooms)} · " +
                            "${resources.getString(R.string.digital_garden_metric_saved)} $savedText"
                        DigitalGardenRenderer.renderMonthBitmap(
                            scene = monthScene,
                            footerTitle = "${resources.getString(R.string.digital_garden_title)} · $periodLabel",
                            footerMeta = meta,
                        )
                    } else {
                        val savedText = PositiveReinforcementPresentation.formatDuration(
                            annualScroll.totalSavedMs,
                            durationLabels,
                        )
                        val meta = "${annualScroll.totalMoments} · ${resources.getString(R.string.digital_garden_metric_saved)} $savedText"
                        DigitalGardenRenderer.renderAnnualScrollBitmap(
                            scroll = annualScroll,
                            headerTitle = "${resources.getString(R.string.digital_garden_title)} · ${annualScroll.year}",
                            headerMeta = meta,
                            monthLabelProvider = { m -> "%04d · %02d".format(annualScroll.year, m) },
                        )
                    }
                    try {
                        val name = if (exportMode == GardenViewMode.MONTH) {
                            "swipegap_garden_${exportYear}_${"%02d".format(exportMonth)}.png"
                        } else {
                            "swipegap_garden_${exportYear}_annual.png"
                        }
                        DigitalGardenRenderer.exportBitmapToCachePng(host, bitmap, name)
                    } finally {
                        bitmap.recycle()
                    }
                }
                if (!storeFlow.value.enableDigitalGarden) return@runCatching
                if (shareAfter) {
                    host.shareFile(
                        file,
                        resources.getString(R.string.digital_garden_export_share_title),
                        "image/png",
                    )
                } else {
                    host.saveFileToDownloads(file)
                }
            }.onFailure {
                toast(resources.getString(R.string.digital_garden_export_failed_toast))
            }
            exporting = false
        }
    }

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
                title = {
                    Text(text = resources.getString(R.string.digital_garden_title))
                },
            )
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    top = contentPadding.calculateTopPadding() + 8.dp,
                    start = itemHorizontalPadding,
                    end = itemHorizontalPadding,
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.liquidGlassContentWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // Mode switch: Monthly Artwork vs Annual Scroll
                LiquidGlassSegmentedControl(
                    items = listOf(GardenViewMode.MONTH, GardenViewMode.YEAR),
                    selectedIndex = viewModeIndex,
                    labelProvider = { mode ->
                        if (mode == GardenViewMode.MONTH) {
                            resources.getString(R.string.digital_garden_mode_month)
                        } else {
                            resources.getString(R.string.digital_garden_mode_year)
                        }
                    },
                    onSelect = { idx, _ -> viewModeIndex = idx },
                )

                // Period navigator bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    PerfIconButton(
                        imageVector = PerfIcon.KeyboardArrowLeft,
                        contentDescription = resources.getString(R.string.digital_garden_prev_period),
                        onClick = {
                            if (viewMode == GardenViewMode.MONTH) {
                                val prev = selectedYearMonth.minusMonths(1)
                                selectedYear = prev.year
                                selectedMonthValue = prev.monthValue
                            } else {
                                selectedYear -= 1
                            }
                        },
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = periodLabel,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                        if (viewMode == GardenViewMode.MONTH) {
                            val atmLabel = atmosphereLabel(monthScene.atmosphere)
                            Text(
                                text = "$atmLabel · ${resources.getString(R.string.digital_garden_metric_active_days, monthScene.activeDayCount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                text = resources.getString(R.string.digital_garden_metric_active_days, annualScroll.activeDayCount),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    val canGoNext = if (viewMode == GardenViewMode.MONTH) {
                        selectedYearMonth.isBefore(todayMonth)
                    } else {
                        selectedYear < todayMonth.year
                    }
                    PerfIconButton(
                        imageVector = PerfIcon.KeyboardArrowRight,
                        contentDescription = resources.getString(R.string.digital_garden_next_period),
                        enabled = canGoNext,
                        onClick = {
                            if (viewMode == GardenViewMode.MONTH) {
                                val next = selectedYearMonth.plusMonths(1)
                                selectedYear = next.year
                                selectedMonthValue = next.monthValue
                            } else {
                                selectedYear += 1
                            }
                        },
                    )
                }

                if (!ready) {
                    Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                        if (enabled.enableDigitalGarden) CircularProgressIndicator()
                        else Text(resources.getString(R.string.digital_garden_disabled))
                    }
                } else if (viewMode == GardenViewMode.MONTH) {
                    // Interactive Monthly Obsidian Botanical Canvas
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = LiquidGlassShapes.Card,
                        colors = surfaceCardColors,
                        border = liquidGlassContentBorder(),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.86f)
                                .clip(LiquidGlassShapes.Card)
                                .pointerInput(monthScene) {
                                    detectTapGestures { offset ->
                                        if (size.width > 0) {
                                            val xFrac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                            val tappedDay = DigitalGardenEngine.resolveDayAtX(monthScene, xFrac)
                                            selectedDay = if (selectedDay == tappedDay) null else tappedDay
                                        }
                                    }
                                },
                        ) {
                            GardenArtwork(monthScene, selectedDay, true)
                        }
                    }

                    if (monthScene.isEmpty) {
                        Text(
                            text = resources.getString(R.string.digital_garden_empty_month),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    } else {
                        // Privacy-safe Day Inspection Card
                        val activeDay = selectedDay
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PerfIconButton(
                                imageVector = PerfIcon.KeyboardArrowLeft,
                                contentDescription = resources.getString(R.string.digital_garden_prev_day),
                                enabled = (selectedDay ?: 1) > 1,
                                onClick = { selectedDay = ((selectedDay ?: 1) - 1).coerceAtLeast(1) },
                            )
                            Text(resources.getString(R.string.digital_garden_selected_day, selectedDay ?: 1))
                            PerfIconButton(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                contentDescription = resources.getString(R.string.digital_garden_next_day),
                                enabled = (selectedDay ?: 0) < selectedYearMonth.lengthOfMonth(),
                                onClick = { selectedDay = ((selectedDay ?: 0) + 1).coerceAtMost(selectedYearMonth.lengthOfMonth()) },
                            )
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            if (activeDay == null) {
                                Text(
                                    text = resources.getString(R.string.digital_garden_day_tap_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                )
                            } else {
                                val summary = monthScene.daySummaries[activeDay]
                                val dateTitle = selectedYearMonth.atDay(activeDay).toString()
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = resources.getString(R.string.digital_garden_day_title, dateTitle),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                        )
                                        if (summary != null) {
                                            Text(
                                                text = atmosphereLabel(summary.dominantAtmosphere),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                    if (summary == null) {
                                        Text(
                                            text = resources.getString(R.string.digital_garden_day_empty),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    } else {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (summary.focusCount > 0) {
                                                GardenChip(
                                                    text = resources.getString(
                                                        R.string.digital_garden_day_focus_chip,
                                                        PositiveReinforcementPresentation.formatDuration(
                                                            summary.focusDurationMs,
                                                            durationLabels,
                                                        ),
                                                    ),
                                                    tint = Color(0xFF50E4BC),
                                                )
                                            }
                                            if (summary.earlyExitCount > 0) {
                                                GardenChip(
                                                    text = resources.getString(
                                                        R.string.digital_garden_day_bloom_chip,
                                                        summary.earlyExitCount,
                                                        PositiveReinforcementPresentation.formatDuration(
                                                            summary.savedDurationMs,
                                                            durationLabels,
                                                        ),
                                                    ),
                                                    tint = Color(0xFFFF9671),
                                                )
                                            }
                                            if (summary.resistedCount > 0) {
                                                GardenChip(
                                                    text = resources.getString(
                                                        R.string.digital_garden_day_resisted_chip,
                                                        summary.resistedCount,
                                                    ),
                                                    tint = Color(0xFFFFC966),
                                                )
                                            }
                                            if (summary.sleepCount > 0) {
                                                GardenChip(
                                                    text = resources.getString(R.string.digital_garden_day_sleep_chip),
                                                    tint = Color(0xFF818CF8),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Monthly Botanical Summary
                        GardenMetricRow(
                            stems = monthScene.totalFocusCount,
                            blooms = monthScene.totalBloomCount,
                            resisted = monthScene.totalResistedCount,
                            savedText = PositiveReinforcementPresentation.formatDuration(
                                monthScene.totalSavedMs,
                                durationLabels,
                            ),
                        )
                    }
                } else {
                    // Annual 12-Month Botanical Scroll Preview
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = LiquidGlassShapes.Card,
                        colors = surfaceCardColors,
                        border = liquidGlassContentBorder(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            annualScroll.months.forEach { mScene ->
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(84.dp),
                                ) {
                                    GardenArtwork(mScene)
                                    Text(
                                        text = "%02d".format(mScene.yearMonth.monthValue),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = Color(0xCCF2F7F5),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }

                    if (annualScroll.isEmpty) {
                        Text(
                            text = resources.getString(R.string.digital_garden_empty_year),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp),
                        )
                    } else {
                        GardenMetricRow(
                            stems = annualScroll.months.sumOf { it.totalFocusCount },
                            blooms = annualScroll.totalBlooms,
                            resisted = annualScroll.totalResistedCount,
                            savedText = PositiveReinforcementPresentation.formatDuration(
                                annualScroll.totalSavedMs,
                                durationLabels,
                            ),
                        )
                    }
                }

                // Export Actions (Monthly PNG or Annual Scroll PNG)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LiquidGlassButton(
                        modifier = Modifier.weight(1f),
                        enabled = !exporting && ready,
                        onClick = { exportArtwork(shareAfter = true) },
                    ) {
                        Text(text = resources.getString(R.string.digital_garden_export_share))
                    }
                    LiquidGlassTonalButton(
                        modifier = Modifier.weight(1f),
                        enabled = !exporting && ready,
                        onClick = { exportArtwork(shareAfter = false) },
                    ) {
                        Text(text = resources.getString(R.string.digital_garden_export_save))
                    }
                }

                // Anti-addiction philosophy note
                Text(
                    text = resources.getString(R.string.digital_garden_philosophy_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
            }
        }
    }
}

@Composable
private fun GardenArtwork(
    scene: DigitalGardenEngine.MonthGardenScene,
    selectedDay: Int? = null,
    showDayAxisMarkers: Boolean = false,
) {
    // Record the fixed picture once per scene/size instead of recreating gradients, paths
    // and paints on every scroll frame. Selection changes invalidate this cached recording.
    Box(Modifier.fillMaxSize().drawWithCache {
        val picture = Picture()
        if (size.width >= 2f && size.height >= 2f) {
            val nativeCanvas = picture.beginRecording(size.width.toInt(), size.height.toInt())
            try {
                DigitalGardenRenderer.drawMonthScene(
                    canvas = nativeCanvas,
                    width = size.width,
                    height = size.height,
                    scene = scene,
                    selectedDay = selectedDay,
                    showDayAxisMarkers = showDayAxisMarkers,
                )
            } finally {
                picture.endRecording()
            }
        }
        onDrawBehind {
            if (size.width >= 2f && size.height >= 2f) {
                drawIntoCanvas { canvas -> canvas.nativeCanvas.drawPicture(picture) }
            }
        }
    })
}

@Composable
private fun GardenMetricRow(
    stems: Int,
    blooms: Int,
    resisted: Int,
    savedText: String,
) {
    val resources = LocalResources.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            GardenMetricCell(
                label = resources.getString(R.string.digital_garden_metric_stems),
                value = stems.toString(),
                accent = Color(0xFF50E4BC),
                modifier = Modifier.weight(1f),
            )
            GardenMetricCell(
                label = resources.getString(R.string.digital_garden_metric_blooms),
                value = blooms.toString(),
                accent = Color(0xFFFF9671),
                modifier = Modifier.weight(1f),
            )
            GardenMetricCell(
                label = resources.getString(R.string.digital_garden_metric_dew),
                value = resisted.toString(),
                accent = Color(0xFFFFC966),
                modifier = Modifier.weight(1f),
            )
            GardenMetricCell(
                label = resources.getString(R.string.digital_garden_metric_saved),
                value = savedText,
                accent = Color(0xFF818CF8),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GardenMetricCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum",
            ),
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun GardenChip(
    text: String,
    tint: Color,
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Medium,
                fontFeatureSettings = "tnum",
            ),
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun atmosphereLabel(atmosphere: LightAtmosphere): String {
    val resources = LocalResources.current
    return when (atmosphere) {
        LightAtmosphere.DAWN_MIST -> resources.getString(R.string.digital_garden_atmosphere_dawn)
        LightAtmosphere.DAY_CANOPY -> resources.getString(R.string.digital_garden_atmosphere_day)
        LightAtmosphere.DUSK_AMBER -> resources.getString(R.string.digital_garden_atmosphere_dusk)
        LightAtmosphere.NIGHT_INDIGO -> resources.getString(R.string.digital_garden_atmosphere_night)
    }
}
