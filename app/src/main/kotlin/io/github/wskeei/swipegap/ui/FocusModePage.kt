package io.github.wskeei.swipegap.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.structuralEqualityPolicy
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.EffectiveFocus
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.formatScheduleTimeRange
import io.github.wskeei.swipegap.data.parseTimeOrNull
import io.github.wskeei.swipegap.permission.canQueryPkgState
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassActionCluster
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassDestructiveButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassLayoutPolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.QueryPkgAuthCard
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.home.SleepGuardRoute
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.LockRemainingFormatter
import io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness
import io.github.wskeei.swipegap.util.appInfoMapFlow
import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Serializable
data object FocusModeRoute : NavKey

@Immutable
internal data class FocusSanctuaryPalette(
    val isDark: Boolean,
    val teal: Color,
    val emerald: Color,
    val cyan: Color,
    val ink: Color,
    val emeraldInk: Color,
    val indigoInk: Color,
    val amber: Color,
    val amberInk: Color,
    val coral: Color,
    val coralInk: Color,
    val primaryButton: Color,
    val heroActiveTop: Color,
    val heroActiveMid: Color,
    val heroIdleTop: Color,
    val heroIdleMid: Color,
)

@Composable
internal fun rememberFocusSanctuaryPalette(): FocusSanctuaryPalette {
    val isDark = LocalDarkTheme.current
    return remember(isDark) {
        if (isDark) {
            FocusSanctuaryPalette(
                isDark = true,
                teal = Color(0xFF2DD4BF),
                emerald = Color(0xFF34D399),
                cyan = Color(0xFF38BDF8),
                ink = Color(0xFF5EEAD4),
                emeraldInk = Color(0xFF6EE7B7),
                indigoInk = Color(0xFFA5B4FC),
                amber = Color(0xFFF59E0B),
                amberInk = Color(0xFFFCD34D),
                coral = Color(0xFFFB7185),
                coralInk = Color(0xFFFCA5A5),
                primaryButton = Color(0xFF0D9488),
                heroActiveTop = Color(0xFF0D3036),
                heroActiveMid = Color(0xFF10202C),
                heroIdleTop = Color(0xFF10242A),
                heroIdleMid = Color(0xFF111924),
            )
        } else {
            FocusSanctuaryPalette(
                isDark = false,
                teal = Color(0xFF0D9488),
                emerald = Color(0xFF059669),
                cyan = Color(0xFF0284C7),
                ink = Color(0xFF0F766E),
                emeraldInk = Color(0xFF047857),
                indigoInk = Color(0xFF4338CA),
                amber = Color(0xFFD97706),
                amberInk = Color(0xFFB45309),
                coral = Color(0xFFE11D48),
                coralInk = Color(0xFFBE123C),
                primaryButton = Color(0xFF0F766E),
                heroActiveTop = Color(0xFFD7F7F2),
                heroActiveMid = Color(0xFFECFDFA),
                heroIdleTop = Color(0xFFE4F6F4),
                heroIdleMid = Color(0xFFF3FAFA),
            )
        }
    }
}

private val focusClockFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun FocusModePage() {
    val pageResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<FocusModeVm>()
    val palette = rememberFocusSanctuaryPalette()
    val listState = rememberLazyListState()
    val a11y = LocalLiquidGlassAccessibility.current
    val density = LocalDensity.current
    val isLargeFont = density.fontScale >= 1.3f

    val allRules by vm.allRulesFlow.collectAsState()
    val quickStartRules = remember(allRules) { allRules.filter { it.isQuickStart } }
    val scheduledRules = remember(allRules) { allRules.filterNot { it.isQuickStart } }
    val enabledScheduledCount = remember(scheduledRules) { scheduledRules.count { it.enabled } }
    val effectiveFocus by vm.effectiveFocusFlow.collectAsState()
    val readiness by vm.readinessFlow.collectAsState(initial = null)
    val canQueryPkg by canQueryPkgState.stateFlow.collectAsState()

    // 30-second page clock for list-level states; 1-second ticking stays isolated inside ActiveFocusHeroContent.
    val pageNowMs = key(effectiveFocus) { rememberPeriodicEpochMillis(30_000L) }
    val listStatus = focusPresentation(effectiveFocus, allRules, pageNowMs, ZoneId.systemDefault())
    val isActive = listStatus != null

    var showQuickStartSheet by rememberSaveable { mutableStateOf(false) }
    var showWhitelistPicker by rememberSaveable { mutableStateOf(false) }
    var showLockSheet by remember { mutableStateOf(false) }
    var lockTargetRule by remember { mutableStateOf<FocusRule?>(null) }
    var whitelistPickerMode by rememberSaveable { mutableStateOf("rule") } // "rule" or "manual"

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

    val title = pageResources.getString(R.string.i18n_pages_focus_mode)
    val showRuntimeElevated = readiness != null && readiness?.ready == false

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                inlineTitleAlpha = { largeTitleCollapse },
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                title = { Text(text = title) },
                actions = {
                    LiquidGlassActionCluster(modifier = Modifier.padding(end = 6.dp)) {
                        PerfIconButton(
                            imageVector = PerfIcon.Add,
                            contentDescription = pageResources.getString(R.string.i18n_pages_add_rule),
                            onClick = {
                                vm.resetRuleForm()
                                vm.showRuleEditor = true
                            },
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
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
                item(key = "large_title") {
                    LiquidGlassLargeTitle(
                        title = title,
                        collapseFraction = { largeTitleCollapse },
                    )
                }

                // Focus Sanctuary Hero (Active 1-second timer isolated inside child composable)
                item(key = "sanctuary_hero") {
                    FocusSanctuaryHeroCard(
                        effectiveFocus = effectiveFocus,
                        allRules = allRules,
                        totalRulesCount = allRules.size,
                        enabledScheduledCount = enabledScheduledCount,
                        readiness = readiness,
                        palette = palette,
                        onStartQuickSession = { showQuickStartSheet = true },
                        onOpenSleepGuard = { mainVm.navigatePage(SleepGuardRoute) },
                        onStopSession = { expectedStart -> vm.stopManualSession(expectedStart) },
                        onRemoveSessionWhitelist = { pkg, expectedStart ->
                            vm.removeFromSessionWhitelist(pkg, expectedStart)
                        },
                    )
                }

                // Elevate Runtime Status card immediately when permission/engine needs attention
                if (showRuntimeElevated) {
                    item(key = "runtime_status_elevated") {
                        SelfControlRuntimeStatusCard()
                    }
                }

                // App list permission card when unavailable (for whitelist names & icons)
                if (!canQueryPkg) {
                    item(key = "query_pkg_auth") {
                        LiquidGlassGroupedCard {
                            QueryPkgAuthCard(modifier = Modifier.padding(16.dp))
                        }
                    }
                }

                // Quick-Start Templates section
                item(key = "quick_rules_header") {
                    FocusSectionHeader(
                        title = pageResources.getString(R.string.i18n_pages_quick_start_templates),
                        count = quickStartRules.size,
                        palette = palette,
                    )
                }

                if (quickStartRules.isEmpty()) {
                    item(key = "no_quick_rules") {
                        FocusEmptySectionCard(
                            icon = PerfIcon.RocketLaunch,
                            message = pageResources.getString(R.string.i18n_pages_no_quick_start_templates_tap_in),
                            actionLabel = pageResources.getString(R.string.focus_ui_add_template_action),
                            palette = palette,
                            onAction = {
                                vm.resetRuleForm()
                                vm.ruleType = FocusRule.RULE_TYPE_QUICK_START
                                vm.showRuleEditor = true
                            },
                        )
                    }
                } else if (isLargeFont || quickStartRules.size == 1) {
                    items(quickStartRules, contentType = { "quickStartRules" }, key = { "quick_${it.id}" }) { rule ->
                        FocusQuickTemplateCard(
                            rule = rule,
                            canStart = !isActive && rule.enabled,
                            palette = palette,
                            onEdit = { vm.loadRuleForEdit(rule) },
                            onDelete = { vm.deleteRule(rule) },
                            onStart = { vm.startQuickRule(rule) },
                        )
                    }
                } else {
                    val pairs = quickStartRules.chunked(2)
                    items(pairs, contentType = { "pairs" }, key = { row -> "quick_row_${row.joinToString("_") { it.id.toString() }}" }) { rowRules ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            rowRules.forEach { rule ->
                                FocusQuickTemplateCard(
                                    rule = rule,
                                    canStart = !isActive && rule.enabled,
                                    palette = palette,
                                    onEdit = { vm.loadRuleForEdit(rule) },
                                    onDelete = { vm.deleteRule(rule) },
                                    onStart = { vm.startQuickRule(rule) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                )
                            }
                            if (rowRules.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }

                // Scheduled Rules section
                item(key = "scheduled_rules_header") {
                    FocusSectionHeader(
                        title = pageResources.getString(R.string.i18n_pages_scheduled_rules),
                        count = scheduledRules.size,
                        palette = palette,
                    )
                }

                if (scheduledRules.isEmpty()) {
                    item(key = "no_scheduled_rules") {
                        FocusEmptySectionCard(
                            icon = PerfIcon.Schedule,
                            message = pageResources.getString(R.string.i18n_pages_no_scheduled_rules_tap_in_the),
                            actionLabel = pageResources.getString(R.string.focus_ui_add_schedule_action),
                            palette = palette,
                            onAction = {
                                vm.resetRuleForm()
                                vm.ruleType = FocusRule.RULE_TYPE_SCHEDULED
                                vm.showRuleEditor = true
                            },
                        )
                    }
                } else {
                    items(scheduledRules, contentType = { "scheduledRules" }, key = { "sched_${it.id}" }) { rule ->
                        FocusScheduledRuleCard(
                            rule = rule,
                            nowEpochMs = pageNowMs,
                            isLargeFont = isLargeFont,
                            palette = palette,
                            onToggleEnabled = { vm.toggleRuleEnabled(rule) },
                            onEdit = { vm.loadRuleForEdit(rule) },
                            onDelete = { vm.deleteRule(rule) },
                            onLock = {
                                lockTargetRule = rule
                                showLockSheet = true
                            },
                        )
                    }
                }

                // Runtime status anchored cleanly at footer when healthy so templates stay above the fold
                if (!showRuntimeElevated) {
                    item(key = "runtime_status_header") {
                        FocusSectionHeader(
                            title = pageResources.getString(R.string.focus_ui_section_runtime_status),
                            count = null,
                            palette = palette,
                        )
                    }
                    item(key = "runtime_status_footer") {
                        SelfControlRuntimeStatusCard()
                    }
                }
            }
        }
    }

    if (showQuickStartSheet) {
        QuickStartSheet(
            vm = vm,
            onDismiss = { showQuickStartSheet = false },
            onShowWhitelistPicker = {
                whitelistPickerMode = "manual"
                showWhitelistPicker = true
            },
            onStart = {
                vm.startManualSession()
                showQuickStartSheet = false
            },
        )
    }

    if (vm.showRuleEditor) {
        RuleEditorSheet(
            vm = vm,
            onDismiss = { vm.resetRuleForm() },
            onShowWhitelistPicker = {
                whitelistPickerMode = "rule"
                showWhitelistPicker = true
            },
            onSave = { vm.saveRule() },
        )
    }

    if (showWhitelistPicker) {
        WhitelistPickerDialog(
            currentWhitelist = if (whitelistPickerMode == "rule") vm.ruleWhitelistApps else vm.manualWhitelistApps,
            onDismiss = { showWhitelistPicker = false },
            onConfirm = { selected ->
                if (whitelistPickerMode == "rule") {
                    vm.ruleWhitelistApps = selected
                } else {
                    vm.manualWhitelistApps = selected
                }
                showWhitelistPicker = false
            },
        )
    }

    if (showLockSheet && lockTargetRule != null) {
        LockRuleSheet(
            vm = vm,
            rule = lockTargetRule!!,
            onDismiss = {
                showLockSheet = false
                lockTargetRule = null
            },
            onLock = {
                vm.lockRule(lockTargetRule!!)
                showLockSheet = false
                lockTargetRule = null
            },
        )
    }
}

@Composable
private fun FocusSanctuaryHeroCard(
    effectiveFocus: EffectiveFocus,
    allRules: List<FocusRule>,
    totalRulesCount: Int,
    enabledScheduledCount: Int,
    readiness: SelfControlRuntimeReadiness.Status?,
    palette: FocusSanctuaryPalette,
    onStartQuickSession: () -> Unit,
    onOpenSleepGuard: () -> Unit,
    onStopSession: (Long) -> Unit,
    onRemoveSessionWhitelist: (String, Long) -> Unit,
) {
    if (effectiveFocus.active) {
        ActiveFocusHeroCard(
            effectiveFocus = effectiveFocus,
            allRules = allRules,
            totalRulesCount = totalRulesCount,
            enabledScheduledCount = enabledScheduledCount,
            readiness = readiness,
            palette = palette,
            onStartQuickSession = onStartQuickSession,
            onOpenSleepGuard = onOpenSleepGuard,
            onStopSession = onStopSession,
            onRemoveSessionWhitelist = onRemoveSessionWhitelist,
        )
    } else {
        IdleFocusHeroCard(
            totalRulesCount = totalRulesCount,
            enabledScheduledCount = enabledScheduledCount,
            readiness = readiness,
            palette = palette,
            onStartQuickSession = onStartQuickSession,
            onOpenSleepGuard = onOpenSleepGuard,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveFocusHeroCard(
    effectiveFocus: EffectiveFocus,
    allRules: List<FocusRule>,
    totalRulesCount: Int,
    enabledScheduledCount: Int,
    readiness: SelfControlRuntimeReadiness.Status?,
    palette: FocusSanctuaryPalette,
    onStartQuickSession: () -> Unit,
    onOpenSleepGuard: () -> Unit,
    onStopSession: (Long) -> Unit,
    onRemoveSessionWhitelist: (String, Long) -> Unit,
) {
    // Second-by-second countdown ticks strictly inside this composable scope, never redrawing the outer list.
    val liveNowMs = key(effectiveFocus) { rememberPeriodicEpochMillis(1_000L) }
    val zone = ZoneId.systemDefault()
    val presentation = focusPresentation(effectiveFocus, allRules, liveNowMs, zone)
    if (presentation == null) {
        IdleFocusHeroCard(
            totalRulesCount = totalRulesCount,
            enabledScheduledCount = enabledScheduledCount,
            readiness = readiness,
            palette = palette,
            onStartQuickSession = onStartQuickSession,
            onOpenSleepGuard = onOpenSleepGuard,
        )
        return
    }

    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val a11y = LocalLiquidGlassAccessibility.current
    val glassPalette = LocalLiquidGlassPalette.current
    val view = LocalView.current
    val apps by appInfoMapFlow.collectAsState()
    var whitelistExpanded by rememberSaveable(effectiveFocus.session?.startTime, effectiveFocus.rule?.id) {
        mutableStateOf(false)
    }

    val session = effectiveFocus.session
    val progress = remember(effectiveFocus, liveNowMs, presentation.remainingMs) {
        computeFocusProgress(effectiveFocus, liveNowMs, presentation.remainingMs)
    }
    val endTimeLabel = remember(presentation.endEpochMs, zone) {
        presentation.endEpochMs?.let {
            Instant.ofEpochMilli(it).atZone(zone).format(focusClockFormatter)
        }
    }

    val breathPhase = if (!a11y.reduceMotion) {
        val transition = rememberInfiniteTransition(label = "focus_hero_breath")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "focus_hero_breath_val",
        )
    } else {
        null
    }

    val statusAccent = if (presentation.locked) palette.amberInk else palette.ink
    val heroShape = RoundedCornerShape(24.dp)
    val heroGradient = if (a11y.reduceTransparency) {
        Brush.verticalGradient(listOf(glassPalette.opaqueAccessibleFill, glassPalette.opaqueAccessibleFill))
    } else {
        Brush.verticalGradient(
            listOf(
                palette.heroActiveTop,
                palette.heroActiveMid,
                surfaceCardColors.containerColor,
            ),
        )
    }
    val heroBorder = BorderStroke(
        width = 1.25.dp,
        color = (if (presentation.locked) palette.amber else palette.teal).copy(
            alpha = if (palette.isDark) 0.52f else 0.38f,
        ),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(surfaceCardColors.containerColor)
            .background(heroGradient)
            .border(heroBorder, heroShape)
            .animateContentSize(LiquidGlassMotion.gentleSpring(a11y.reduceMotion)),
    ) {
        if (!a11y.reduceTransparency) {
            Spacer(Modifier.matchParentSize().drawWithCache {
                val center = Offset(size.width * 0.5f, size.height * 0.24f)
                val radius = size.width * 0.64f
                val glow = Brush.radialGradient(
                    0f to palette.teal,
                    0.38f to palette.teal.copy(alpha = 0.42f),
                    0.72f to palette.teal.copy(alpha = 0.10f),
                    1f to Color.Transparent,
                    center = center,
                    radius = radius,
                )
                onDrawBehind {
                    drawCircle(glow, radius, center, alpha = (if (palette.isDark) 0.18f else 0.11f) + (breathPhase?.value ?: 0.5f) * 0.06f)
                }
            })
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar: Active/Locked capsule + Runtime readiness pill
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = statusAccent.copy(alpha = if (palette.isDark) 0.18f else 0.11f),
                    border = BorderStroke(
                        width = 0.65.dp,
                        color = statusAccent.copy(alpha = if (palette.isDark) 0.36f else 0.24f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (presentation.locked) {
                            PerfIcon(
                                imageVector = PerfIcon.Lock,
                                modifier = Modifier.size(12.dp),
                                tint = statusAccent,
                                contentDescription = null,
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .graphicsLayer { alpha = 0.55f + (breathPhase?.value ?: 0.5f) * 0.45f }
                                    .clip(CircleShape)
                                    .background(statusAccent),
                            )
                        }
                        Text(
                            text = pageResources.getString(
                                if (presentation.locked) {
                                    R.string.focus_ui_status_locked_active
                                } else {
                                    R.string.focus_ui_status_active
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = statusAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                readiness?.let { status ->
                    FocusReadinessPill(status = status, palette = palette)
                }
            }

            // Centerpiece: Focus Sanctuary Progress & Breathing Arch
            val ruleLabel = presentation.ruleName?.takeIf { it.isNotBlank() }
                ?: pageResources.getString(
                    if (session?.isManual == true) {
                        R.string.focus_ui_active_manual_label
                    } else {
                        R.string.focus_ui_active_scheduled_label
                    },
                )

            FocusSanctuaryArcHero(
                isActive = true,
                progress = progress,
                breathPhase = breathPhase,
                isLocked = presentation.locked,
                palette = palette,
                eyebrow = ruleLabel,
                primaryReadout = presentation.countdown,
                isNumericReadout = true,
                badgeText = endTimeLabel?.let {
                    pageResources.getString(R.string.focus_ui_ends_at, it)
                } ?: pageResources.getString(R.string.focus_ui_status_active),
            )

            // Collapsible Current Whitelist Strip (never pushes templates off first screen)
            if (presentation.whitelist.isNotEmpty()) {
                val canRemove = presentation.canStop && session != null
                val collapsedLimit = 4
                val visiblePackages = if (whitelistExpanded || presentation.whitelist.size <= collapsedLimit) {
                    presentation.whitelist
                } else {
                    presentation.whitelist.take(collapsedLimit)
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = cs.outlineVariant.copy(alpha = if (palette.isDark) 0.42f else 0.52f),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = pageResources.getString(
                            when {
                                canRemove -> R.string.i18n_pages_allowed_apps_tap_to_remove
                                presentation.locked -> R.string.focus_whitelist_locked
                                else -> R.string.focus_whitelist_read_only
                            },
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (presentation.whitelist.size > collapsedLimit) {
                        Surface(
                            shape = CircleShape,
                            color = palette.ink.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    LiquidGlassHaptics.softTap(view)
                                    whitelistExpanded = !whitelistExpanded
                                },
                        ) {
                            Text(
                                text = if (whitelistExpanded) {
                                    pageResources.getString(R.string.focus_ui_whitelist_collapse)
                                } else {
                                    pageResources.getString(
                                        R.string.focus_ui_whitelist_expand,
                                        presentation.whitelist.size,
                                    )
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = palette.ink,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    visiblePackages.forEach { pkg ->
                        val appName = apps[pkg]?.name ?: pkg
                        Surface(
                            shape = CircleShape,
                            color = cs.surfaceContainerHighest.copy(alpha = if (palette.isDark) 0.56f else 0.78f),
                            border = BorderStroke(
                                width = 0.6.dp,
                                color = cs.outlineVariant.copy(alpha = if (palette.isDark) 0.35f else 0.45f),
                            ),
                            modifier = if (canRemove) {
                                Modifier
                                    .clip(CircleShape)
                                    .clickable(role = Role.Button) {
                                        LiquidGlassHaptics.softTap(view)
                                        onRemoveSessionWhitelist(pkg, session.startTime)
                                    }
                            } else {
                                Modifier
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    start = 6.dp,
                                    end = if (canRemove) 8.dp else 10.dp,
                                    top = 5.dp,
                                    bottom = 5.dp,
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AppIcon(appId = pkg, modifier = Modifier.size(18.dp))
                                Text(
                                    text = appName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (canRemove) {
                                    PerfIcon(
                                        imageVector = PerfIcon.Close,
                                        modifier = Modifier.size(13.dp),
                                        tint = cs.onSurfaceVariant,
                                        contentDescription = pageResources.getString(R.string.i18n_pages_remove),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Primary Stop Button ONLY when canStop == true; locked state shows clear lock notice.
            if (presentation.canStop && session != null) {
                LiquidGlassDestructiveButton(
                    onClick = { onStopSession(session.startTime) },
                    tonal = true,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Close,
                        modifier = Modifier.size(17.dp),
                        contentDescription = null,
                    )
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_end),
                        maxLines = 1,
                    )
                }
            } else if (presentation.locked) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.amberInk.copy(alpha = if (palette.isDark) 0.14f else 0.09f),
                    border = BorderStroke(
                        width = 0.75.dp,
                        color = palette.amberInk.copy(alpha = if (palette.isDark) 0.30f else 0.22f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            modifier = Modifier.size(15.dp),
                            tint = palette.amberInk,
                            contentDescription = null,
                        )
                        Text(
                            text = pageResources.getString(R.string.focus_ui_locked_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.amberInk,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdleFocusHeroCard(
    totalRulesCount: Int,
    enabledScheduledCount: Int,
    readiness: SelfControlRuntimeReadiness.Status?,
    palette: FocusSanctuaryPalette,
    onStartQuickSession: () -> Unit,
    onOpenSleepGuard: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val a11y = LocalLiquidGlassAccessibility.current
    val glassPalette = LocalLiquidGlassPalette.current
    val view = LocalView.current

    val heroShape = RoundedCornerShape(24.dp)
    val heroGradient = if (a11y.reduceTransparency) {
        Brush.verticalGradient(listOf(glassPalette.opaqueAccessibleFill, glassPalette.opaqueAccessibleFill))
    } else {
        Brush.verticalGradient(
            listOf(
                palette.heroIdleTop,
                palette.heroIdleMid,
                surfaceCardColors.containerColor,
            ),
        )
    }
    val heroBorder = BorderStroke(
        width = 0.9.dp,
        color = palette.teal.copy(alpha = if (palette.isDark) 0.30f else 0.22f),
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(heroShape)
            .background(surfaceCardColors.containerColor)
            .background(heroGradient)
            .border(heroBorder, heroShape),
    ) {
        if (!a11y.reduceTransparency) {
            Spacer(Modifier.matchParentSize().drawWithCache {
                val center = Offset(size.width * 0.5f, size.height * 0.22f)
                val radius = size.width * 0.58f
                val glow = Brush.radialGradient(
                    0f to palette.teal,
                    0.38f to palette.teal.copy(alpha = 0.42f),
                    0.72f to palette.teal.copy(alpha = 0.10f),
                    1f to Color.Transparent,
                    center = center,
                    radius = radius,
                )
                onDrawBehind {
                    drawCircle(glow, radius, center, alpha = if (palette.isDark) 0.16f else 0.10f)
                }
            })
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar: Ready capsule + rules count / readiness pill
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.ink.copy(alpha = if (palette.isDark) 0.17f else 0.10f),
                    border = BorderStroke(
                        width = 0.65.dp,
                        color = palette.ink.copy(alpha = if (palette.isDark) 0.34f else 0.22f),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(palette.ink),
                        )
                        Text(
                            text = pageResources.getString(R.string.focus_ui_status_ready),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.ink,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (totalRulesCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = cs.surfaceContainerHighest.copy(alpha = if (palette.isDark) 0.45f else 0.65f),
                        ) {
                            Text(
                                text = pageResources.getString(R.string.focus_ui_rules_count_summary, totalRulesCount),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                    }
                    readiness?.let { status ->
                        FocusReadinessPill(status = status, palette = palette)
                    }
                }
            }

            // Serene Sanctuary Standby Arch
            FocusSanctuaryArcHero(
                isActive = false,
                progress = 0.68f,
                breathPhase = null,
                isLocked = false,
                palette = palette,
                eyebrow = pageResources.getString(R.string.focus_ui_idle_eyebrow),
                primaryReadout = pageResources.getString(R.string.i18n_pages_focus_on_the_present),
                isNumericReadout = false,
                badgeText = if (enabledScheduledCount > 0) {
                    pageResources.getString(R.string.focus_ui_idle_subtitle_scheduled, enabledScheduledCount)
                } else {
                    pageResources.getString(R.string.focus_ui_idle_subtitle_empty)
                },
            )

            // Primary Start Focus CTA
            LiquidGlassButton(
                onClick = onStartQuickSession,
                containerColor = palette.primaryButton,
                contentColor = Color.White,
                modifier = Modifier.fillMaxWidth(),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Mindful,
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = pageResources.getString(R.string.i18n_pages_start_focusing_now),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Graceful Sleep Guard bridge footer (replaces cramped narrow 2-button row)
            HorizontalDivider(
                thickness = 0.5.dp,
                color = cs.outlineVariant.copy(alpha = if (palette.isDark) 0.45f else 0.55f),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(role = Role.Button) {
                        LiquidGlassHaptics.softTap(view)
                        onOpenSleepGuard()
                    }
                    .padding(vertical = 3.dp, horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(palette.indigoInk.copy(alpha = if (palette.isDark) 0.18f else 0.11f)),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.DarkMode,
                        modifier = Modifier.size(16.dp),
                        tint = palette.indigoInk,
                        contentDescription = null,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    Text(
                        text = pageResources.getString(R.string.focus_enter_sleep_mode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = pageResources.getString(R.string.focus_ui_sleep_bridge_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                PerfIcon(
                    imageVector = PerfIcon.KeyboardArrowRight,
                    modifier = Modifier.size(18.dp),
                    tint = palette.indigoInk,
                    contentDescription = null,
                )
            }
        }
    }
}

@Composable
private fun FocusSanctuaryArcHero(
    isActive: Boolean,
    progress: Float,
    breathPhase: State<Float>?,
    isLocked: Boolean,
    palette: FocusSanctuaryPalette,
    eyebrow: String,
    primaryReadout: String,
    isNumericReadout: Boolean,
    badgeText: String,
) {
    val cs = MaterialTheme.colorScheme
    val trackColor = cs.onSurface.copy(alpha = if (palette.isDark) 0.12f else 0.08f)
    val tickColor = cs.onSurfaceVariant.copy(alpha = if (palette.isDark) 0.28f else 0.22f)
    val startAccent = if (isLocked) palette.amber else palette.teal
    val midAccent = if (isLocked) palette.teal else palette.emerald
    val endAccent = palette.cyan

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(148.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Spacer(Modifier.matchParentSize().drawWithCache {
            val strokePx = 10.dp.toPx()
            val maxDiameter = minOf(size.width - 28.dp.toPx(), size.height * 1.62f)
            val radius = (maxDiameter / 2f).coerceAtLeast(62.dp.toPx())
            val center = Offset(size.width / 2f, radius + 16.dp.toPx())
            val arcTopLeft = Offset(center.x - radius, center.y - radius)
            val arcSize = Size(radius * 2f, radius * 2f)

            val totalStartAngle = 175f
            val totalSweepAngle = 190f
            val arcBrush = Brush.horizontalGradient(
                colors = listOf(startAccent, midAccent, endAccent),
                startX = center.x - radius,
                endX = center.x + radius,
            )
            val arcStroke = Stroke(width = strokePx, cap = StrokeCap.Round)
            val glowStroke2 = Stroke(width = strokePx * 2.2f, cap = StrokeCap.Round)
            val glowStroke0 = Stroke(width = strokePx * 2.0f, cap = StrokeCap.Round)
            val beaconHalo = Brush.radialGradient(
                0f to startAccent,
                0.34f to startAccent.copy(alpha = 0.46f),
                0.70f to startAccent.copy(alpha = 0.10f),
                1f to Color.Transparent,
                center = Offset.Zero,
                radius = 32f,
            )
            onDrawBehind {

                // Precision dial ticks around the sanctuary arch
                val tickCount = 12
                for (i in 0..tickCount) {
                    val deg = totalStartAngle + (totalSweepAngle * i / tickCount.toFloat())
                    val rad = Math.toRadians(deg.toDouble())
                    val innerR = radius + strokePx * 0.72f
                    val outerR = innerR + if (i % 3 == 0) 5.dp.toPx() else 2.5.dp.toPx()
                    drawLine(
                        color = tickColor,
                        start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                        end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                        strokeWidth = if (i % 3 == 0) 1.4.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Full sanctuary track
                drawArc(
                    color = trackColor,
                    startAngle = totalStartAngle,
                    sweepAngle = totalSweepAngle,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = arcStroke,
                )

                fun pointOnArc(angleDeg: Float): Offset {
                    val rad = Math.toRadians(angleDeg.toDouble())
                    return Offset(
                        center.x + (radius * cos(rad)).toFloat(),
                        center.y + (radius * sin(rad)).toFloat(),
                    )
                }

                if (isActive) {
                    val activeSweep = (totalSweepAngle * progress.coerceIn(0.04f, 1f))
                    // Breathing halo behind active progress arc
                    drawArc(
                        brush = arcBrush,
                        startAngle = totalStartAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        alpha = (if (palette.isDark) 0.22f else 0.14f) + (breathPhase?.value ?: 0.5f) * 0.10f,
                        style = glowStroke2,
                    )
                    // Active luminous progress arc
                    drawArc(
                        brush = arcBrush,
                        startAngle = totalStartAngle,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = arcStroke,
                    )
                    val tip = pointOnArc(totalStartAngle + activeSweep)
                    val breath = breathPhase?.value ?: 0.5f
                    val haloRadius = 13.dp.toPx() + 3.5.dp.toPx() * breath
                    translate(tip.x, tip.y) {
                        scale(haloRadius / 32f, Offset.Zero) {
                            drawCircle(
                                brush = beaconHalo,
                                radius = 32f,
                                center = Offset.Zero,
                                alpha = (if (palette.isDark) 0.48f else 0.34f) + 0.16f * breath,
                            )
                        }
                    }
                    drawCircle(color = Color.White, radius = 4.2.dp.toPx(), center = tip)
                    drawCircle(color = startAccent, radius = 2.4.dp.toPx(), center = tip)
                } else {
                    // Serene symmetric standby arc centered on the sanctuary arch
                    val standbySweep = totalSweepAngle * 0.68f
                    val standbyStart = totalStartAngle + (totalSweepAngle - standbySweep) / 2f
                    drawArc(
                        brush = arcBrush,
                        startAngle = standbyStart,
                        sweepAngle = standbySweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        alpha = if (palette.isDark) 0.18f else 0.12f,
                        style = glowStroke0,
                    )
                    drawArc(
                        brush = arcBrush,
                        startAngle = standbyStart,
                        sweepAngle = standbySweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        alpha = 0.88f,
                        style = arcStroke,
                    )
                    val startPt = pointOnArc(standbyStart)
                    val endPt = pointOnArc(standbyStart + standbySweep)
                    drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = startPt)
                    drawCircle(color = startAccent, radius = 2.dp.toPx(), center = startPt)
                    drawCircle(color = Color.White, radius = 3.5.dp.toPx(), center = endPt)
                    drawCircle(color = endAccent, radius = 2.dp.toPx(), center = endPt)
                }
            }
        })

        Column(
            modifier = Modifier.padding(bottom = 6.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            // Countdown intentionally has NO liveRegion so TalkBack is never interrupted every second.
            Text(
                text = primaryReadout,
                style = if (isNumericReadout) {
                    MaterialTheme.typography.displaySmall.copy(
                        fontSize = 34.sp,
                        lineHeight = 38.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-0.8).sp,
                    )
                } else {
                    MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp,
                    )
                },
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val badgeInk = if (isLocked) palette.amberInk else palette.ink
            Surface(
                shape = CircleShape,
                color = badgeInk.copy(alpha = if (palette.isDark) 0.17f else 0.10f),
                border = BorderStroke(
                    width = 0.65.dp,
                    color = badgeInk.copy(alpha = if (palette.isDark) 0.32f else 0.22f),
                ),
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = badgeInk,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun FocusReadinessPill(
    status: SelfControlRuntimeReadiness.Status,
    palette: FocusSanctuaryPalette,
) {
    val pageResources = LocalResources.current
    val (accent, icon, labelRes) = when (status.issue) {
        SelfControlRuntimeReadiness.Issue.None -> Triple(
            palette.emeraldInk,
            PerfIcon.Check,
            R.string.focus_ui_runtime_ready_pill,
        )
        SelfControlRuntimeReadiness.Issue.Switching -> Triple(
            palette.indigoInk,
            PerfIcon.Autorenew,
            R.string.focus_ui_runtime_switching_pill,
        )
        SelfControlRuntimeReadiness.Issue.OverlayPermissionMissing -> Triple(
            palette.amberInk,
            PerfIcon.WarningAmber,
            R.string.focus_ui_runtime_overlay_pill,
        )
        SelfControlRuntimeReadiness.Issue.RuntimeUnavailable -> Triple(
            palette.coralInk,
            PerfIcon.WarningAmber,
            R.string.focus_ui_runtime_unavailable_pill,
        )
    }

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
        border = BorderStroke(0.6.dp, accent.copy(alpha = if (palette.isDark) 0.34f else 0.22f)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.5.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            PerfIcon(
                imageVector = icon,
                modifier = Modifier.size(12.dp),
                tint = accent,
                contentDescription = null,
            )
            Text(
                text = pageResources.getString(labelRes),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FocusSectionHeader(
    title: String,
    count: Int?,
    palette: FocusSanctuaryPalette,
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
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (count != null) {
            Surface(
                shape = CircleShape,
                color = palette.ink.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = palette.ink,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                )
            }
        }
    }
}

@Composable
private fun FocusEmptySectionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    message: String,
    actionLabel: String,
    palette: FocusSanctuaryPalette,
    onAction: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.ink.copy(alpha = if (palette.isDark) 0.16f else 0.10f)),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = icon,
                    modifier = Modifier.size(20.dp),
                    tint = palette.ink,
                    contentDescription = null,
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            LiquidGlassTonalButton(
                onClick = onAction,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Add,
                    modifier = Modifier.size(16.dp),
                    contentDescription = null,
                )
                Text(text = actionLabel, maxLines = 1)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusQuickTemplateCard(
    rule: FocusRule,
    canStart: Boolean,
    palette: FocusSanctuaryPalette,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onStart: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val whitelistCount = remember(rule.whitelistApps) { rule.getWhitelistPackages().size }

    val cardShape = RoundedCornerShape(20.dp)
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(role = Role.Button) {
                LiquidGlassHaptics.softTap(view)
                onEdit()
            },
        shape = cardShape,
        color = surfaceCardColors.containerColor,
        border = liquidGlassContentBorder(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (rule.isLocked) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(palette.amberInk.copy(alpha = if (palette.isDark) 0.18f else 0.12f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Lock,
                                modifier = Modifier.size(12.dp),
                                tint = palette.amberInk,
                                contentDescription = pageResources.getString(R.string.i18n_pages_lock_after_starting),
                            )
                        }
                    }
                }

                Text(
                    text = rule.formatDuration(),
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        letterSpacing = (-0.4).sp,
                    ),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (rule.isLocked) {
                        Surface(
                            shape = CircleShape,
                            color = palette.amberInk.copy(alpha = if (palette.isDark) 0.15f else 0.10f),
                        ) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_lock_after_starting),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                color = palette.amberInk,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = cs.surfaceContainerHighest.copy(alpha = if (palette.isDark) 0.50f else 0.72f),
                    ) {
                        Text(
                            text = pageResources.getString(R.string.focus_ui_whitelist_count_short, whitelistCount),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
                            maxLines = 1,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            LiquidGlassHaptics.destructiveWarn(view)
                            showDeleteConfirm = true
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Delete,
                        modifier = Modifier.size(17.dp),
                        tint = cs.onSurfaceVariant,
                        contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                    )
                }

                LiquidGlassButton(
                    onClick = onStart,
                    enabled = canStart,
                    disabledAlpha = 1f,
                    containerColor = when {
                        canStart -> palette.primaryButton
                        palette.isDark -> Color(0xFF383838)
                        else -> Color(0xFFE6E6E6)
                    },
                    contentColor = when {
                        canStart -> Color.White
                        palette.isDark -> Color(0xFFD0D0D0)
                        else -> Color(0xFF555555)
                    },
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_start),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        FocusRuleDeleteDialog(
            ruleName = rule.name,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                onDelete()
                showDeleteConfirm = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusScheduledRuleCard(
    rule: FocusRule,
    nowEpochMs: Long,
    isLargeFont: Boolean,
    palette: FocusSanctuaryPalette,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val ruleLocked = rule.isLocked && rule.lockEndTime > nowEpochMs
    val ruleActive = remember(rule, nowEpochMs) {
        !rule.isQuickStart && rule.isActiveAt(
            Instant.ofEpochMilli(nowEpochMs).atZone(ZoneId.systemDefault()).toLocalDateTime(),
        )
    }
    val activeDays = remember(rule.daysOfWeek) { rule.getDaysOfWeekList().toSet() }
    val whitelistCount = remember(rule.whitelistApps) { rule.getWhitelistPackages().size }
    val lockRemaining = if (ruleLocked) LockRemainingFormatter.formatRemaining(rule.lockEndTime - nowEpochMs) else null

    val cardShape = RoundedCornerShape(20.dp)
    val cardBorder = when {
        ruleActive -> BorderStroke(1.1.dp, palette.teal.copy(alpha = if (palette.isDark) 0.50f else 0.36f))
        ruleLocked -> BorderStroke(0.95.dp, palette.amber.copy(alpha = if (palette.isDark) 0.42f else 0.30f))
        else -> liquidGlassContentBorder()
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .clickable(enabled = !ruleLocked, role = Role.Button) {
                LiquidGlassHaptics.softTap(view)
                onEdit()
            },
        shape = cardShape,
        color = surfaceCardColors.containerColor,
        border = cardBorder,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top Row: Name + Badges + Time Range + PerfSwitch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = cs.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (ruleActive) {
                            Surface(
                                shape = CircleShape,
                                color = palette.ink.copy(alpha = if (palette.isDark) 0.18f else 0.11f),
                            ) {
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_in_progress),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.ink,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                                )
                            }
                        }
                        if (ruleLocked && lockRemaining != null) {
                            Surface(
                                shape = CircleShape,
                                color = palette.amberInk.copy(alpha = if (palette.isDark) 0.17f else 0.11f),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    PerfIcon(
                                        imageVector = PerfIcon.Lock,
                                        modifier = Modifier.size(11.dp),
                                        tint = palette.amberInk,
                                        contentDescription = pageResources.getString(R.string.i18n_pages_locked),
                                    )
                                    Text(
                                        text = pageResources.getString(
                                            R.string.focus_ui_locked_until_short,
                                            lockRemaining,
                                        ),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        color = palette.amberInk,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = formatScheduleTimeRange(rule.startTime, rule.endTime),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = (-0.4).sp,
                        ),
                        color = if (rule.enabled) cs.onSurface else cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                PerfSwitch(
                    checked = rule.enabled,
                    enabled = !ruleLocked,
                    onCheckedChange = { onToggleEnabled() },
                )
            }

            // 7-Day Weekday Pill Strip (adaptive: FlowRow on large fonts, balanced proportional Row on standard)
            FocusWeekdayBadgeStrip(
                activeDays = activeDays,
                summaryDescription = rule.formatDaysOfWeek(),
                enabled = rule.enabled,
                isLargeFont = isLargeFont,
                palette = palette,
            )

            // Footer: Whitelist summary + Lock / Delete actions
            HorizontalDivider(
                thickness = 0.5.dp,
                color = cs.outlineVariant.copy(alpha = if (palette.isDark) 0.42f else 0.52f),
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = cs.surfaceContainerHighest.copy(alpha = if (palette.isDark) 0.46f else 0.70f),
                ) {
                    Text(
                        text = pageResources.getString(R.string.focus_ui_whitelist_count_short, whitelistCount),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val lockTint = if (ruleLocked) palette.amberInk else palette.ink
                    Surface(
                        shape = CircleShape,
                        color = lockTint.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button) {
                                LiquidGlassHaptics.softTap(view)
                                onLock()
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.Lock,
                                modifier = Modifier.size(13.dp),
                                tint = lockTint,
                                contentDescription = null,
                            )
                            Text(
                                text = pageResources.getString(
                                    if (ruleLocked) R.string.i18n_pages_extend_lock else R.string.i18n_pages_lock,
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = lockTint,
                                maxLines = 1,
                            )
                        }
                    }

                    if (!ruleLocked) {
                        Surface(
                            shape = CircleShape,
                            color = cs.surfaceContainerHighest.copy(alpha = if (palette.isDark) 0.55f else 0.75f),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    LiquidGlassHaptics.destructiveWarn(view)
                                    showDeleteConfirm = true
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                PerfIcon(
                                    imageVector = PerfIcon.Delete,
                                    modifier = Modifier.size(13.dp),
                                    tint = palette.coralInk,
                                    contentDescription = null,
                                )
                                Text(
                                    text = pageResources.getString(R.string.i18n_pages_delete),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = palette.coralInk,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        FocusRuleDeleteDialog(
            ruleName = rule.name,
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                onDelete()
                showDeleteConfirm = false
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusWeekdayBadgeStrip(
    activeDays: Set<Int>,
    summaryDescription: String,
    enabled: Boolean,
    isLargeFont: Boolean,
    palette: FocusSanctuaryPalette,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val dayShortLabels = listOf(
        pageResources.getString(R.string.i18n_pages_mon),
        pageResources.getString(R.string.i18n_pages_tue),
        pageResources.getString(R.string.i18n_pages_wed),
        pageResources.getString(R.string.i18n_pages_thu),
        pageResources.getString(R.string.i18n_pages_fri),
        pageResources.getString(R.string.i18n_pages_sat),
        pageResources.getString(R.string.i18n_pages_sun),
    )

    val badgeContent: @Composable (Int, Modifier) -> Unit = { day, mod ->
        val selected = activeDays.contains(day)
        val bg = when {
            selected && enabled -> palette.ink.copy(alpha = if (palette.isDark) 0.20f else 0.12f)
            selected -> cs.surfaceContainerHighest.copy(alpha = 0.72f)
            else -> cs.surfaceContainerLow
        }
        val fg = when {
            selected && enabled -> palette.ink
            selected -> cs.onSurfaceVariant
            else -> cs.onSurfaceVariant.copy(alpha = 0.55f)
        }
        Box(
            modifier = mod
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .border(
                    width = if (selected && enabled) 0.75.dp else 0.5.dp,
                    color = if (selected && enabled) {
                        palette.ink.copy(alpha = if (palette.isDark) 0.36f else 0.24f)
                    } else {
                        cs.outlineVariant.copy(alpha = 0.32f)
                    },
                    shape = RoundedCornerShape(10.dp),
                )
                .padding(horizontal = 6.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = dayShortLabels[day - 1],
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                ),
                color = fg,
                maxLines = 1,
                softWrap = false,
            )
        }
    }

    val semanticsMod = Modifier
        .fillMaxWidth()
        .clearAndSetSemantics {
            contentDescription = summaryDescription
        }

    if (isLargeFont) {
        FlowRow(
            modifier = semanticsMod,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            (1..7).forEach { day ->
                badgeContent(day, Modifier)
            }
        }
    } else {
        Row(
            modifier = semanticsMod,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            (1..7).forEach { day ->
                badgeContent(day, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun FocusRuleDeleteDialog(
    ruleName: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val pageResources = LocalResources.current
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(pageResources.getString(R.string.i18n_pages_delete_rule)) },
        text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_rule, ruleName)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_delete),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(pageResources.getString(R.string.i18n_pages_cancel))
            }
        },
    )
}

private fun computeFocusProgress(
    focus: EffectiveFocus,
    nowEpochMs: Long,
    remainingMs: Long,
): Float {
    focus.session?.let { session ->
        val total = (session.endTime - session.startTime).coerceAtLeast(1L).toFloat()
        val elapsed = (nowEpochMs - session.startTime).coerceAtLeast(0L).toFloat()
        return (elapsed / total).coerceIn(0.04f, 1f)
    }
    val rule = focus.rule ?: return 0.5f
    val start = parseTimeOrNull(rule.startTime) ?: return 0.5f
    val end = parseTimeOrNull(rule.endTime) ?: return 0.5f
    val totalSeconds = when {
        start == end -> 86_400L
        start < end && end == LocalTime.of(23, 59) -> (86_400 - start.toSecondOfDay()).toLong()
        start < end -> (end.toSecondOfDay() - start.toSecondOfDay()).toLong()
        else -> (86_400 - start.toSecondOfDay() + end.toSecondOfDay()).toLong()
    }
    val totalMs = (totalSeconds * 1_000L).coerceAtLeast(60_000L).toFloat()
    return (1f - (remainingMs.toFloat() / totalMs)).coerceIn(0.04f, 1f)
}
