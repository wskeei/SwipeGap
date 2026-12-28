package io.github.wskeei.swipegap.ui.home

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Picture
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.GardenEvent
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.service.DigitalGardenWallpaperService
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.DigitalGardenRenderer
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation
import io.github.wskeei.swipegap.ui.component.ScrollSafeDiscreteSlider
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.rememberPositiveDurationLabels
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.DigitalGardenEngine
import io.github.wskeei.swipegap.util.DigitalGardenEngine.ForestTier
import io.github.wskeei.swipegap.util.DigitalGardenEngine.LightAtmosphere
import io.github.wskeei.swipegap.util.DigitalGardenEngine.PlantSpecies
import io.github.wskeei.swipegap.util.DigitalGardenEngine.SeasonTone
import io.github.wskeei.swipegap.util.saveFileToDownloads
import io.github.wskeei.swipegap.util.shareFile
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data object DigitalGardenRoute : NavKey

@Serializable
data class DigitalGardenPlaybackRoute(val year: Int) : NavKey

internal enum class GardenViewMode {
    MONTH,
    YEAR,
    PLAYBACK,
}

internal fun resolveGardenExportFileName(
    exportMode: GardenViewMode,
    hdWallpaper: Boolean,
    exportYear: Int,
    sceneYearMonth: YearMonth,
): String = when {
    hdWallpaper -> "swipegap_garden_wallpaper_${sceneYearMonth.year}_${"%02d".format(sceneYearMonth.monthValue)}.png"
    exportMode == GardenViewMode.YEAR -> "swipegap_garden_${exportYear}_annual.png"
    exportMode == GardenViewMode.PLAYBACK -> "swipegap_garden_${sceneYearMonth.year}_${"%02d".format(sceneYearMonth.monthValue)}_playback.png"
    else -> "swipegap_garden_${sceneYearMonth.year}_${"%02d".format(sceneYearMonth.monthValue)}.png"
}

private enum class GardenLightPreset {
    ACTIVITY_AUTO,
    LIVE_CLOCK,
    DAWN,
    DAY,
    DUSK,
    NIGHT,
}

private data class GardenOutput(
    val events: List<PositiveReinforcementEvent>,
    val period: YearMonth,
    val mode: GardenViewMode,
    val lightPreset: GardenLightPreset,
    val upToDay: Int?,
    val month: DigitalGardenEngine.MonthGardenScene?,
    val annual: DigitalGardenEngine.AnnualGardenScroll?,
    val playbackFrames: List<DigitalGardenEngine.GrowthPlaybackFrame>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DigitalGardenPage(
    initialModeIndex: Int = 0,
    initialYear: Int? = null,
) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val activity = LocalActivity.current as? MainActivity
    val scope = rememberCoroutineScope()
    val durationLabels = rememberPositiveDurationLabels()
    val reduceMotion = LocalLiquidGlassAccessibility.current.reduceMotion

    val records by remember { DbSet.positiveReinforcementDao.queryAllFlow() }.collectAsState(initial = null)
    val events = records.orEmpty()
    val todayMonth = YearMonth.now()
    val zoneId = ZoneId.systemDefault()

    var viewModeIndex by rememberSaveable(initialModeIndex) { mutableIntStateOf(initialModeIndex.coerceIn(0, 2)) }
    val viewMode = GardenViewMode.entries[viewModeIndex]

    var selectedYear by rememberSaveable(initialYear) { mutableIntStateOf(initialYear ?: todayMonth.year) }
    var selectedMonthValue by rememberSaveable { mutableIntStateOf(todayMonth.monthValue) }
    val selectedYearMonth = remember(selectedYear, selectedMonthValue) {
        YearMonth.of(selectedYear, selectedMonthValue)
    }
    var selectedDay by rememberSaveable(selectedYear, selectedMonthValue) { mutableStateOf<Int?>(null) }
    var timeTravelAsOfDay by rememberSaveable(selectedYear, selectedMonthValue) { mutableStateOf(false) }
    var lightPresetOrdinal by rememberSaveable { mutableIntStateOf(GardenLightPreset.LIVE_CLOCK.ordinal) }
    val lightPreset = GardenLightPreset.entries[lightPresetOrdinal]

    // Annual Growth Playback state
    var playbackMonthIndex by rememberSaveable(selectedYear) { mutableIntStateOf(0) }
    var playbackPlaying by rememberSaveable(selectedYear) { mutableStateOf(initialModeIndex == 2 && !reduceMotion) }
    var playbackFast by rememberSaveable { mutableStateOf(false) }

    var exporting by remember { mutableStateOf(false) }

    LaunchedEffect(viewMode, playbackPlaying, playbackFast, reduceMotion) {
        if (viewMode != GardenViewMode.PLAYBACK || !playbackPlaying) return@LaunchedEffect
        val stepMs = if (reduceMotion) 1400L else if (playbackFast) 650L else 1150L
        while (playbackPlaying && viewMode == GardenViewMode.PLAYBACK) {
            delay(stepMs)
            if (playbackMonthIndex < 11) {
                playbackMonthIndex++
            } else {
                playbackPlaying = false
            }
        }
    }

    val atmosphereOverride = remember(lightPreset) {
        when (lightPreset) {
            GardenLightPreset.ACTIVITY_AUTO -> null
            GardenLightPreset.LIVE_CLOCK -> DigitalGardenEngine.resolveHourAtmosphere(ZonedDateTime.now(zoneId).hour)
            GardenLightPreset.DAWN -> LightAtmosphere.DAWN_MIST
            GardenLightPreset.DAY -> LightAtmosphere.DAY_CANOPY
            GardenLightPreset.DUSK -> LightAtmosphere.DUSK_AMBER
            GardenLightPreset.NIGHT -> LightAtmosphere.NIGHT_INDIGO
        }
    }
    val effectiveUpToDay = if (timeTravelAsOfDay && selectedDay != null) selectedDay else null

    val enabled by storeFlow.collectAsState()
    val computed by produceState<GardenOutput?>(
        null, events, selectedYearMonth, viewMode, lightPreset, effectiveUpToDay, zoneId,
    ) {
        value = withContext(Dispatchers.Default) {
            val monthStart = selectedYearMonth.atDay(1)
            val priorFocusMs = events
                .filter { it.eventType == GardenEvent.TYPE_FOCUS_SESSION_COMPLETED }
                .sumOf { ev ->
                    val d = runCatching { LocalDate.parse(ev.localDate) }.getOrNull()
                    if (d != null && d.isBefore(monthStart)) ev.usedDurationMs.coerceAtLeast(0L) else 0L
                }
            val monthly = if (viewMode == GardenViewMode.MONTH) {
                DigitalGardenEngine.buildMonthScene(
                    events = events,
                    yearMonth = selectedYearMonth,
                    zoneId = zoneId,
                    cumulativeFocusBeforeMonthMs = priorFocusMs,
                    atmosphereOverride = atmosphereOverride,
                    upToDayOfMonth = effectiveUpToDay,
                )
            } else null
            val annual = if (viewMode == GardenViewMode.YEAR) {
                DigitalGardenEngine.buildAnnualScroll(events, selectedYearMonth.year, zoneId)
            } else null
            val frames = if (viewMode == GardenViewMode.PLAYBACK) {
                DigitalGardenEngine.buildGrowthPlaybackFrames(events, selectedYearMonth.year, zoneId)
            } else emptyList()
            GardenOutput(events, selectedYearMonth, viewMode, lightPreset, effectiveUpToDay, monthly, annual, frames)
        }
    }
    val output = computed?.takeIf {
        it.events === events && it.period == selectedYearMonth && it.mode == viewMode &&
            it.lightPreset == lightPreset && it.upToDay == effectiveUpToDay
    }
    val ready = records != null && output != null && enabled.enableDigitalGarden
    val monthScene = output?.month ?: remember(selectedYearMonth) {
        DigitalGardenEngine.buildMonthScene(emptyList(), selectedYearMonth, zoneId)
    }
    val annualScroll = output?.annual ?: remember(selectedYear) {
        DigitalGardenEngine.buildAnnualScroll(emptyList(), selectedYear, zoneId)
    }
    val playbackFrames = output?.playbackFrames.orEmpty()
    val activePlaybackFrame = playbackFrames.getOrNull(
        playbackMonthIndex.coerceIn(0, (playbackFrames.size - 1).coerceAtLeast(0)),
    )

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

    fun exportArtwork(shareAfter: Boolean, hdWallpaper: Boolean = false, applyWallpaper: Boolean = false) {
        val host = activity ?: return
        if (exporting || !ready || !storeFlow.value.enableDigitalGarden) return
        val exportMode = viewMode
        val exportYear = selectedYear
        val sceneForWallpaper = when (exportMode) {
            GardenViewMode.MONTH -> monthScene
            GardenViewMode.PLAYBACK -> activePlaybackFrame?.scene ?: monthScene
            GardenViewMode.YEAR -> annualScroll.months.lastOrNull { !it.isEmpty }
                ?: annualScroll.months.lastOrNull()
                ?: monthScene
        }
        val exportPeriodLabel = if (exportMode == GardenViewMode.PLAYBACK) {
            sceneForWallpaper.yearMonth.format(monthFormatter)
        } else {
            periodLabel
        }
        exporting = true
        scope.launch {
            runCatching {
                if (applyWallpaper) {
                    withContext(Dispatchers.Default) {
                        val bmp = DigitalGardenRenderer.renderHdWallpaperBitmap(sceneForWallpaper)
                        try {
                            if (!storeFlow.value.enableDigitalGarden) return@withContext
                            WallpaperManager.getInstance(host).setBitmap(bmp)
                        } finally {
                            bmp.recycle()
                        }
                    }
                    if (storeFlow.value.enableDigitalGarden) toast(resources.getString(R.string.digital_garden_wallpaper_applied_toast))
                    return@runCatching
                }
                val file = withContext(Dispatchers.Default) {
                    val bitmap = when {
                        hdWallpaper -> DigitalGardenRenderer.renderHdWallpaperBitmap(sceneForWallpaper)
                        exportMode == GardenViewMode.YEAR -> {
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
                                widthPx = 1440,
                                panelHeightPx = 300,
                            )
                        }
                        else -> {
                            val savedText = PositiveReinforcementPresentation.formatDuration(
                                sceneForWallpaper.totalSavedMs,
                                durationLabels,
                            )
                            val meta = "${sceneForWallpaper.totalFocusCount} ${resources.getString(R.string.digital_garden_metric_stems)} · " +
                                "${sceneForWallpaper.totalBloomCount} ${resources.getString(R.string.digital_garden_metric_blooms)} · " +
                                "${resources.getString(R.string.digital_garden_metric_saved)} $savedText"
                            DigitalGardenRenderer.renderMonthBitmap(
                                scene = sceneForWallpaper,
                                footerTitle = "${resources.getString(R.string.digital_garden_title)} · $exportPeriodLabel",
                                footerMeta = meta,
                            )
                        }
                    }
                    try {
                        val name = resolveGardenExportFileName(
                            exportMode = exportMode,
                            hdWallpaper = hdWallpaper,
                            exportYear = exportYear,
                            sceneYearMonth = sceneForWallpaper.yearMonth,
                        )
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
                val msg = if (applyWallpaper) {
                    resources.getString(R.string.digital_garden_wallpaper_failed_toast)
                } else {
                    resources.getString(R.string.digital_garden_export_failed_toast)
                }
                toast(msg)
            }
            exporting = false
        }
    }

    fun openLiveWallpaperPicker() {
        val host = activity ?: return
        val specific = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
            putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                ComponentName(host, DigitalGardenWallpaperService::class.java),
            )
        }
        val fallback = Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER)
        runCatching {
            host.startActivity(specific)
        }.onFailure {
            runCatching { host.startActivity(fallback) }.onFailure {
                toast(resources.getString(R.string.digital_garden_live_wallpaper_unavailable))
            }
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
                // Mode switch: Monthly Landscape | Annual Scroll | Growth Replay
                LiquidGlassSegmentedControl(
                    items = GardenViewMode.entries,
                    selectedIndex = viewModeIndex,
                    labelProvider = { mode ->
                        when (mode) {
                            GardenViewMode.MONTH -> resources.getString(R.string.digital_garden_mode_month)
                            GardenViewMode.YEAR -> resources.getString(R.string.digital_garden_mode_year)
                            GardenViewMode.PLAYBACK -> resources.getString(R.string.digital_garden_mode_playback)
                        }
                    },
                    onSelect = { idx, _ ->
                        viewModeIndex = idx
                        if (idx == 2) playbackPlaying = !reduceMotion
                    },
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
                        when (viewMode) {
                            GardenViewMode.MONTH -> {
                                val atmLabel = atmosphereLabel(monthScene.atmosphere)
                                val seasonLbl = seasonLabel(monthScene.season)
                                val tierLbl = forestTierLabel(monthScene.forestTier)
                                Text(
                                    text = "$seasonLbl · $atmLabel · $tierLbl",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            GardenViewMode.YEAR -> {
                                val tierLbl = forestTierLabel(annualScroll.forestTier)
                                Text(
                                    text = "$tierLbl · ${resources.getString(R.string.digital_garden_metric_active_days, annualScroll.activeDayCount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }

                            GardenViewMode.PLAYBACK -> {
                                activePlaybackFrame?.let { frame ->
                                    val tierLbl = forestTierLabel(frame.cumulativeForestTier)
                                    Text(
                                        text = "$tierLbl · ${resources.getString(R.string.digital_garden_metric_active_days, frame.cumulativeActiveDays)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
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
                } else when (viewMode) {
                    GardenViewMode.MONTH -> {
                        // Day/Night Atmosphere Switcher
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            GardenLightPreset.entries.forEach { preset ->
                                LiquidGlassChip(
                                    label = lightPresetLabel(preset),
                                    selected = lightPreset == preset,
                                    onClick = { lightPresetOrdinal = preset.ordinal },
                                )
                            }
                        }

                        // Interactive Monthly Botanical Canvas
                        val canvasSemantic = "${periodLabel}, ${forestTierLabel(monthScene.forestTier)}, " +
                            "${monthScene.totalFocusCount} ${resources.getString(R.string.digital_garden_metric_stems)}, " +
                            "${monthScene.totalBloomCount} ${resources.getString(R.string.digital_garden_metric_blooms)}"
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
                                    .semantics { contentDescription = canvasSemantic }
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

                        // Plant Species Legend (Focus Type -> Plant Species)
                        if (monthScene.speciesCounts.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                monthScene.speciesCounts.entries
                                    .sortedByDescending { it.value }
                                    .forEach { (species, count) ->
                                        GardenChip(
                                            text = "${speciesLabel(species)} ×$count",
                                            tint = speciesColor(species),
                                        )
                                    }
                            }
                        }

                        if (monthScene.isEmpty && !timeTravelAsOfDay) {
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
                            // Past-day time-travel scrubber + day inspection
                            val maxDays = selectedYearMonth.lengthOfMonth()
                            val activeDay = selectedDay
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        PerfIconButton(
                                            imageVector = PerfIcon.KeyboardArrowLeft,
                                            contentDescription = resources.getString(R.string.digital_garden_prev_day),
                                            enabled = (activeDay ?: 1) > 1,
                                            onClick = { selectedDay = ((activeDay ?: 1) - 1).coerceAtLeast(1) },
                                        )
                                        Text(
                                            text = if (activeDay != null) {
                                                selectedYearMonth.atDay(activeDay).toString()
                                            } else {
                                                resources.getString(R.string.digital_garden_time_travel_reset)
                                            },
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFeatureSettings = "tnum",
                                            ),
                                        )
                                        PerfIconButton(
                                            imageVector = PerfIcon.KeyboardArrowRight,
                                            contentDescription = resources.getString(R.string.digital_garden_next_day),
                                            enabled = (activeDay ?: 0) < maxDays,
                                            onClick = { selectedDay = ((activeDay ?: 0) + 1).coerceAtMost(maxDays) },
                                        )
                                    }

                                    ScrollSafeDiscreteSlider(
                                        value = activeDay ?: maxDays,
                                        valueRange = 1..maxDays,
                                        onValueChange = { v -> selectedDay = v.coerceIn(1, maxDays) },
                                    )

                                    if (activeDay != null) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = resources.getString(R.string.digital_garden_time_travel_toggle, activeDay),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Switch(
                                                checked = timeTravelAsOfDay,
                                                onCheckedChange = { timeTravelAsOfDay = it },
                                            )
                                        }
                                        val summary = monthScene.daySummaries[activeDay]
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
                                    } else {
                                        Text(
                                            text = resources.getString(R.string.digital_garden_day_tap_hint),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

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
                    }

                    GardenViewMode.YEAR -> {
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
                                            .height(86.dp),
                                    ) {
                                        GardenArtwork(mScene)
                                        Text(
                                            text = "%02d · %s".format(
                                                mScene.yearMonth.monthValue,
                                                seasonLabel(mScene.season),
                                            ),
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

                    GardenViewMode.PLAYBACK -> {
                        val frame = activePlaybackFrame
                        if (frame != null) {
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
                                        .clip(LiquidGlassShapes.Card),
                                ) {
                                    GardenArtwork(frame.scene)
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(12.dp),
                                        shape = CircleShape,
                                        color = Color(0xAA0B1016),
                                    ) {
                                        Text(
                                            text = resources.getString(
                                                R.string.digital_garden_playback_month_label,
                                                frame.monthValue,
                                                seasonLabel(frame.season),
                                            ) + " · " + forestTierLabel(frame.cumulativeForestTier),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = Color(0xFFEFF8F4),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }
                            }

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = resources.getString(
                                            R.string.digital_garden_playback_summary,
                                            frame.cumulativeFocusCount,
                                            frame.cumulativeBlooms,
                                            PositiveReinforcementPresentation.formatDuration(
                                                frame.cumulativeFocusMs,
                                                durationLabels,
                                            ),
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    ScrollSafeDiscreteSlider(
                                        value = playbackMonthIndex,
                                        valueRange = 0..11,
                                        onValueChange = {
                                            playbackPlaying = false
                                            playbackMonthIndex = it.coerceIn(0, 11)
                                        },
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        LiquidGlassButton(
                                            modifier = Modifier.weight(1f),
                                            onClick = {
                                                if (!playbackPlaying && playbackMonthIndex >= 11) {
                                                    playbackMonthIndex = 0
                                                }
                                                playbackPlaying = !playbackPlaying
                                            },
                                        ) {
                                            Text(
                                                text = resources.getString(
                                                    if (playbackPlaying) R.string.digital_garden_playback_pause
                                                    else R.string.digital_garden_playback_play,
                                                ),
                                            )
                                        }
                                        LiquidGlassTonalButton(
                                            onClick = {
                                                playbackMonthIndex = 0
                                                playbackPlaying = true
                                            },
                                        ) {
                                            Text(resources.getString(R.string.digital_garden_playback_restart))
                                        }
                                        LiquidGlassTonalButton(
                                            onClick = { playbackFast = !playbackFast },
                                        ) {
                                            Text(if (playbackFast) "2×" else "1×")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // HD Wallpaper, Live Wallpaper & Poster Export Section
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = resources.getString(R.string.digital_garden_wallpaper_section_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassButton(
                                modifier = Modifier.weight(1f),
                                enabled = !exporting && ready,
                                onClick = { exportArtwork(shareAfter = false, hdWallpaper = true) },
                            ) {
                                Text(text = resources.getString(R.string.digital_garden_export_hd_wallpaper), maxLines = 1)
                            }
                            LiquidGlassTonalButton(
                                modifier = Modifier.weight(1f),
                                enabled = !exporting && ready,
                                onClick = { exportArtwork(shareAfter = false, applyWallpaper = true) },
                            ) {
                                Text(text = resources.getString(R.string.digital_garden_apply_wallpaper), maxLines = 1)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassTonalButton(
                                modifier = Modifier.weight(1f),
                                enabled = ready,
                                onClick = { openLiveWallpaperPicker() },
                            ) {
                                Text(text = resources.getString(R.string.digital_garden_live_wallpaper), maxLines = 1)
                            }
                            LiquidGlassTonalButton(
                                modifier = Modifier.weight(1f),
                                enabled = !exporting && ready,
                                onClick = { exportArtwork(shareAfter = true) },
                            ) {
                                Text(text = resources.getString(R.string.digital_garden_export_share), maxLines = 1)
                            }
                        }
                        LiquidGlassTonalButton(
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !exporting && ready,
                            onClick = { exportArtwork(shareAfter = false) },
                        ) {
                            Text(text = resources.getString(R.string.digital_garden_export_save))
                        }
                    }
                }

                // Anti-guilt philosophy footer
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
internal fun GardenArtwork(
    scene: DigitalGardenEngine.MonthGardenScene,
    selectedDay: Int? = null,
    showDayAxisMarkers: Boolean = false,
) {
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

@Composable
private fun lightPresetLabel(preset: GardenLightPreset): String {
    val resources = LocalResources.current
    return when (preset) {
        GardenLightPreset.ACTIVITY_AUTO -> resources.getString(R.string.digital_garden_light_auto)
        GardenLightPreset.LIVE_CLOCK -> resources.getString(R.string.digital_garden_light_live)
        GardenLightPreset.DAWN -> resources.getString(R.string.digital_garden_atmosphere_dawn)
        GardenLightPreset.DAY -> resources.getString(R.string.digital_garden_atmosphere_day)
        GardenLightPreset.DUSK -> resources.getString(R.string.digital_garden_atmosphere_dusk)
        GardenLightPreset.NIGHT -> resources.getString(R.string.digital_garden_atmosphere_night)
    }
}

@Composable
internal fun seasonLabel(season: SeasonTone): String {
    val resources = LocalResources.current
    return when (season) {
        SeasonTone.SPRING -> resources.getString(R.string.digital_garden_season_spring)
        SeasonTone.SUMMER -> resources.getString(R.string.digital_garden_season_summer)
        SeasonTone.AUTUMN -> resources.getString(R.string.digital_garden_season_autumn)
        SeasonTone.WINTER -> resources.getString(R.string.digital_garden_season_winter)
    }
}

internal fun forestTierLabel(resources: android.content.res.Resources, tier: ForestTier): String = when (tier) {
    ForestTier.SEEDLING -> resources.getString(R.string.digital_garden_forest_seedling)
    ForestTier.MEADOW -> resources.getString(R.string.digital_garden_forest_meadow)
    ForestTier.GROVE -> resources.getString(R.string.digital_garden_forest_grove)
    ForestTier.WOODLAND -> resources.getString(R.string.digital_garden_forest_woodland)
    ForestTier.ANCIENT_FOREST -> resources.getString(R.string.digital_garden_forest_ancient)
}

@Composable
internal fun forestTierLabel(tier: ForestTier): String =
    forestTierLabel(LocalResources.current, tier)

@Composable
internal fun speciesLabel(species: PlantSpecies): String {
    val resources = LocalResources.current
    return when (species) {
        PlantSpecies.EVERGREEN_STEM -> resources.getString(R.string.digital_garden_species_evergreen)
        PlantSpecies.CEDAR_PINE -> resources.getString(R.string.digital_garden_species_cedar)
        PlantSpecies.BAMBOO_CULM -> resources.getString(R.string.digital_garden_species_bamboo)
        PlantSpecies.GINKGO_FERN -> resources.getString(R.string.digital_garden_species_ginkgo)
        PlantSpecies.LOTUS_ORCHID -> resources.getString(R.string.digital_garden_species_lotus)
    }
}

internal fun speciesColor(species: PlantSpecies): Color = when (species) {
    PlantSpecies.EVERGREEN_STEM -> Color(0xFF50E4BC)
    PlantSpecies.CEDAR_PINE -> Color(0xFF34D399)
    PlantSpecies.BAMBOO_CULM -> Color(0xFF68E8B8)
    PlantSpecies.GINKGO_FERN -> Color(0xFFFFC966)
    PlantSpecies.LOTUS_ORCHID -> Color(0xFFB8A4FF)
}
