package io.github.wskeei.swipegap.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.DigitalLifeVisualizationRepository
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
import io.github.wskeei.swipegap.util.BehaviorFlowPolicy
import io.github.wskeei.swipegap.util.BehaviorFlowPolicy.FlowPerspective
import io.github.wskeei.swipegap.util.BehaviorFlowPolicy.NodeCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

@Serializable
data object BehaviorFlowRoute : NavKey

sealed interface BehaviorFlowUiState {
    data object Loading : BehaviorFlowUiState
    data object Error : BehaviorFlowUiState
    data class Ready(val snapshot: BehaviorFlowPolicy.BehaviorFlowSnapshot) : BehaviorFlowUiState
}

class BehaviorFlowVm : BaseViewModel() {
    private val todayFlow = localDayState(viewModelScope)
    val rangeDaysFlow = MutableStateFlow(30L)
    private val retryFlow = MutableStateFlow(0)
    private val whileVisible = SharingStarted.WhileSubscribed(replayExpirationMillis = 0)

    val stateFlow = combine(todayFlow, rangeDaysFlow, retryFlow) { day, days, _ -> day to days }
        .flatMapLatest { (day, days) ->
            flow<BehaviorFlowUiState> {
                emit(BehaviorFlowUiState.Loading)
                DigitalLifeVisualizationRepository.observeBehaviorFlow(
                    days = days,
                    today = day.date,
                    zoneId = day.zoneId,
                ).collect { emit(BehaviorFlowUiState.Ready(it)) }
            }.catch { emit(BehaviorFlowUiState.Error) }
        }.stateIn(viewModelScope, whileVisible, BehaviorFlowUiState.Loading)

    fun setRangeDays(days: Long) {
        rangeDaysFlow.value = days
    }

    fun retry() {
        retryFlow.value++
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BehaviorFlowPage() {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val view = LocalView.current
    val vm = viewModel<BehaviorFlowVm>()
    val state by vm.stateFlow.collectAsState()
    val rangeDays by vm.rangeDaysFlow.collectAsState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val scrollState = rememberScrollState()
    val isDark = LocalLiquidGlassPalette.current.isDark

    var perspectiveIndex by rememberSaveable { mutableIntStateOf(0) }
    val perspective = FlowPerspective.entries[perspectiveIndex]
    var highlightedNodeId by remember(perspective) { mutableStateOf<String?>(null) }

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
                title = { Text(resources.getString(R.string.viz2_flow_title)) },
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
                    title = resources.getString(R.string.viz2_flow_title),
                    collapseFraction = { (scrollState.value / 120f).coerceIn(0f, 1f) },
                )

                // Time range selector (7D / 30D / 90D)
                val rangeOptions = listOf(7L, 30L, 90L)
                LiquidGlassSegmentedControl(
                    items = rangeOptions,
                    selectedIndex = rangeOptions.indexOf(rangeDays).coerceAtLeast(0),
                    labelProvider = { d ->
                        when (d) {
                            7L -> resources.getString(R.string.viz2_flow_range_7d)
                            30L -> resources.getString(R.string.viz2_flow_range_30d)
                            else -> resources.getString(R.string.viz2_flow_range_90d)
                        }
                    },
                    onSelect = { _, d ->
                        highlightedNodeId = null
                        vm.setRangeDays(d)
                    },
                )

                // 5 Perspective Tabs answering all 4 behavior-flow questions + overview
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FlowPerspective.entries.forEachIndexed { idx, p ->
                        LiquidGlassChip(
                            label = perspectiveLabel(p),
                            selected = perspectiveIndex == idx,
                            onClick = {
                                LiquidGlassHaptics.segmentTick(view)
                                perspectiveIndex = idx
                                highlightedNodeId = null
                            },
                        )
                    }
                }

                when (val s = state) {
                    BehaviorFlowUiState.Loading -> {
                        Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }

                    BehaviorFlowUiState.Error -> {
                        AnalyticsSectionCard(
                            title = resources.getString(R.string.viz2_flow_title),
                            subtitle = resources.getString(R.string.analytics_insights_load_error),
                        ) {
                            LiquidGlassTonalButton(onClick = vm::retry) {
                                Text(resources.getString(R.string.analytics_retry_insights))
                            }
                        }
                    }

                    is BehaviorFlowUiState.Ready -> {
                        val diagram = s.snapshot.diagramFor(perspective)
                        if (diagram.isEmpty) {
                            AnalyticsSectionCard(
                                title = perspectiveLabel(perspective),
                                subtitle = resources.getString(R.string.viz2_flow_empty),
                            ) {}
                        } else {
                            // 1. Flagship Sankey Flow Diagram Card
                            val diagramSemantics = resources.getString(
                                R.string.viz2_flow_semantics,
                                diagram.totalTransitions,
                                diagram.links.size,
                            )
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = LiquidGlassShapes.Card,
                                colors = surfaceCardColors,
                                border = liquidGlassContentBorder(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = resources.getString(R.string.viz2_flow_tap_hint),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (highlightedNodeId != null) {
                                            TextButton(onClick = { highlightedNodeId = null }) {
                                                Text(resources.getString(R.string.viz2_flow_clear_filter))
                                            }
                                        }
                                    }

                                    SankeyFlowCanvas(
                                        diagram = diagram,
                                        highlightedNodeId = highlightedNodeId,
                                        isDark = isDark,
                                        semanticDescription = diagramSemantics,
                                        onNodeTap = { nodeId ->
                                            LiquidGlassHaptics.segmentTick(view)
                                            highlightedNodeId = if (highlightedNodeId == nodeId) null else nodeId
                                        },
                                    )
                                }
                            }

                            val visibleLinks = if (highlightedNodeId == null) {
                                diagram.links
                            } else {
                                diagram.links.filter {
                                    it.sourceId == highlightedNodeId || it.targetId == highlightedNodeId
                                }
                            }

                            // 2. Plain-Language Text Alternative Summary (Accessibility)
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.viz2_flow_summary_title),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    visibleLinks.take(5).forEach { link ->
                                        val pct = (link.shareOfTotal * 100f).roundToInt()
                                        val gapTxt = link.medianGapMs?.let { formatCompactDuration(it) } ?: "—"
                                        Text(
                                            text = "• " + resources.getString(
                                                R.string.viz2_flow_summary_line,
                                                link.sourceLabel,
                                                link.targetLabel,
                                                link.count,
                                                pct,
                                                gapTxt,
                                            ),
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }

                            // 3. Structured Accessible Transition Table
                            AnalyticsSectionCard(
                                title = resources.getString(R.string.viz2_flow_table_title),
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = resources.getString(R.string.viz2_flow_col_from),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1.2f),
                                            )
                                            Text(
                                                text = resources.getString(R.string.viz2_flow_col_to),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1.2f),
                                            )
                                            Text(
                                                text = resources.getString(R.string.viz2_flow_col_count),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(0.6f),
                                            )
                                            Text(
                                                text = resources.getString(R.string.viz2_flow_col_share),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.End,
                                                modifier = Modifier.weight(0.6f),
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        visibleLinks.forEachIndexed { idx, link ->
                                            val pct = (link.shareOfTotal * 100f).roundToInt()
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1.2f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                ) {
                                                    Box(
                                                        Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(nodeCategoryColor(link.sourceCategory, isDark)),
                                                    )
                                                    Text(
                                                        text = link.sourceLabel,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Row(
                                                    modifier = Modifier.weight(1.2f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                                ) {
                                                    Box(
                                                        Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(nodeCategoryColor(link.targetCategory, isDark)),
                                                    )
                                                    Text(
                                                        text = link.targetLabel,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Text(
                                                    text = link.count.toString(),
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontFeatureSettings = "tnum",
                                                    ),
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.weight(0.6f),
                                                )
                                                Text(
                                                    text = "$pct%",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.weight(0.6f),
                                                )
                                            }
                                            if (idx < visibleLinks.lastIndex) {
                                                HorizontalDivider(
                                                    modifier = Modifier.padding(horizontal = 12.dp),
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                                )
                                            }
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
private fun SankeyFlowCanvas(
    diagram: BehaviorFlowPolicy.SankeyDiagram,
    highlightedNodeId: String?,
    isDark: Boolean,
    semanticDescription: String,
    onNodeTap: (String?) -> Unit,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelColor = MaterialTheme.colorScheme.onSurface
    val labelStyle = remember(labelColor) {
        TextStyle(color = labelColor, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
    val latestOnNodeTap by rememberUpdatedState(onNodeTap)

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(330.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .semantics { contentDescription = semanticDescription }
            .pointerInput(diagram) {
                detectTapGestures { offset ->
                    val padV = 16.dp.toPx()
                    val plotH = (size.height - padV * 2f).coerceAtLeast(1f)
                    val yFrac = ((offset.y - padV) / plotH).coerceIn(0f, 1f)
                    val isLeft = offset.x < size.width * 0.45f
                    val isRight = offset.x > size.width * 0.55f
                    val pool = when {
                        isLeft -> diagram.sourceNodes
                        isRight -> diagram.targetNodes
                        else -> emptyList()
                    }
                    val hit = pool.firstOrNull { yFrac in it.topFraction..it.bottomFraction }
                    latestOnNodeTap(hit?.id)
                }
            },
    ) {
        val padV = 16.dp.toPx()
        val padH = 10.dp.toPx()
        val plotH = (size.height - padV * 2f).coerceAtLeast(1f)
        val pillarW = 11.dp.toPx()
        val labelZoneW = (size.width * 0.27f).coerceIn(72.dp.toPx(), 118.dp.toPx())
        val leftPillarX = padH + labelZoneW
        val rightPillarX = size.width - padH - labelZoneW - pillarW

        // 1. Draw curved cubic Bézier flow ribbons
        diagram.links.forEach { link ->
            val active = highlightedNodeId == null ||
                link.sourceId == highlightedNodeId ||
                link.targetId == highlightedNodeId
            val alpha = if (active) (if (highlightedNodeId != null) 0.62f else 0.40f) else 0.08f
            val srcColor = nodeCategoryColor(link.sourceCategory, isDark).copy(alpha = alpha)
            val dstColor = nodeCategoryColor(link.targetCategory, isDark).copy(alpha = alpha)

            val x0 = leftPillarX + pillarW
            val x1 = rightPillarX
            val midX = (x0 + x1) * 0.5f
            val syTop = padV + link.sourceTopFraction * plotH
            val syBot = (padV + link.sourceBottomFraction * plotH).coerceAtLeast(syTop + 2.dp.toPx())
            val tyTop = padV + link.targetTopFraction * plotH
            val tyBot = (padV + link.targetBottomFraction * plotH).coerceAtLeast(tyTop + 2.dp.toPx())

            val ribbon = Path().apply {
                moveTo(x0, syTop)
                cubicTo(midX, syTop, midX, tyTop, x1, tyTop)
                lineTo(x1, tyBot)
                cubicTo(midX, tyBot, midX, syBot, x0, syBot)
                close()
            }
            drawPath(
                path = ribbon,
                brush = Brush.horizontalGradient(
                    colors = listOf(srcColor, dstColor),
                    startX = x0,
                    endX = x1,
                ),
            )
        }

        // 2. Draw Left Source Pillars + Labels
        diagram.sourceNodes.forEach { node ->
            val top = padV + node.topFraction * plotH
            val h = ((node.bottomFraction - node.topFraction) * plotH).coerceAtLeast(8.dp.toPx())
            val active = highlightedNodeId == null || highlightedNodeId == node.id ||
                diagram.links.any { it.sourceId == node.id && it.targetId == highlightedNodeId }
            val color = nodeCategoryColor(node.category, isDark).copy(alpha = if (active) 1f else 0.28f)
            drawRoundRect(
                color = color,
                topLeft = Offset(leftPillarX, top),
                size = Size(pillarW, h),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
            val measured = textMeasurer.measure(
                text = "${node.label} (${node.totalWeight})",
                style = labelStyle.copy(color = labelColor.copy(alpha = if (active) 0.92f else 0.36f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = (labelZoneW - 6.dp.toPx()).toInt().coerceAtLeast(24)),
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    leftPillarX - measured.size.width - 6.dp.toPx(),
                    (top + h / 2f - measured.size.height / 2f).coerceIn(4f, size.height - measured.size.height - 4f),
                ),
            )
        }

        // 3. Draw Right Target Pillars + Labels
        diagram.targetNodes.forEach { node ->
            val top = padV + node.topFraction * plotH
            val h = ((node.bottomFraction - node.topFraction) * plotH).coerceAtLeast(8.dp.toPx())
            val active = highlightedNodeId == null || highlightedNodeId == node.id ||
                diagram.links.any { it.targetId == node.id && it.sourceId == highlightedNodeId }
            val color = nodeCategoryColor(node.category, isDark).copy(alpha = if (active) 1f else 0.28f)
            drawRoundRect(
                color = color,
                topLeft = Offset(rightPillarX, top),
                size = Size(pillarW, h),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            )
            val measured = textMeasurer.measure(
                text = "${node.label} (${node.totalWeight})",
                style = labelStyle.copy(color = labelColor.copy(alpha = if (active) 0.92f else 0.36f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = (labelZoneW - 6.dp.toPx()).toInt().coerceAtLeast(24)),
            )
            drawText(
                textLayoutResult = measured,
                topLeft = Offset(
                    rightPillarX + pillarW + 6.dp.toPx(),
                    (top + h / 2f - measured.size.height / 2f).coerceIn(4f, size.height - measured.size.height - 4f),
                ),
            )
        }
    }
}

internal fun nodeCategoryColor(category: NodeCategory, isDark: Boolean): Color = when (category) {
    NodeCategory.FOCUS -> if (isDark) Color(0xFF50E4BC) else Color(0xFF0D9488)
    NodeCategory.ENTERTAINMENT -> if (isDark) LiquidGlassColors.DarkRed else LiquidGlassColors.LightRed
    NodeCategory.SOCIAL -> if (isDark) Color(0xFFC084FC) else Color(0xFF9333EA)
    NodeCategory.MANAGED_APP -> if (isDark) Color(0xFF60A5FA) else Color(0xFF2563EB)
    NodeCategory.USAGE_REQUEST -> if (isDark) Color(0xFFFBBF24) else Color(0xFFD97706)
    NodeCategory.INTERCEPTION -> if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48)
    NodeCategory.VOLUNTARY_EXIT -> if (isDark) Color(0xFF34D399) else Color(0xFF059669)
    NodeCategory.IDLE_GAP -> if (isDark) Color(0xFF94A3B8) else Color(0xFF64748B)
    NodeCategory.SLEEP_OR_BEDTIME -> if (isDark) Color(0xFF818CF8) else Color(0xFF4F46E5)
}

@Composable
private fun perspectiveLabel(perspective: FlowPerspective): String {
    val r = LocalResources.current
    return when (perspective) {
        FlowPerspective.ALL_TRANSITIONS -> r.getString(R.string.viz2_flow_tab_all)
        FlowPerspective.INTO_ENTERTAINMENT -> r.getString(R.string.viz2_flow_tab_entertainment)
        FlowPerspective.APP_SWITCHING -> r.getString(R.string.viz2_flow_tab_switching)
        FlowPerspective.AFTER_USAGE -> r.getString(R.string.viz2_flow_tab_after_usage)
        FlowPerspective.CONSECUTIVE_TRIGGERS -> r.getString(R.string.viz2_flow_tab_consecutive)
    }
}
