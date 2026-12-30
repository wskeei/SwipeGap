package io.github.wskeei.swipegap.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.service.AccessibilityGuardController
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassColors
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LiquidGlassPolicy
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.liquidGlassContentBorder
import io.github.wskeei.swipegap.util.AccessibilityGuardControlPolicy
import io.github.wskeei.swipegap.util.AutoReenablePolicy
import io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness
import io.github.wskeei.swipegap.util.SelfControlRuntimeStatusPresentation
import io.github.wskeei.swipegap.util.format
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.format.DateTimeFormatter

internal val accessibilityGuardLockDateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Serializable
data object FocusLockRoute : NavKey

/** Dialog/sheet controller for Anti-Bypass & Lock items on the Pause console. */
internal class PauseProtectionController(
    val guardLockNowMs: Long,
    val requestAccessibilityGuardToggle: (Boolean) -> Unit,
    val onLockClick: () -> Unit,
    val openAutoReenableDialog: () -> Unit,
)

@Composable
internal fun rememberPauseProtectionController(): PauseProtectionController {
    val pageResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<FocusLockVm>()
    val activity = LocalActivity.current as MainActivity
    val settings by storeFlow.collectAsState()

    var showAccessibilityGuardDialog by remember { mutableStateOf(false) }
    var showAccessibilityGuardDisableDialog by remember { mutableStateOf(false) }
    var showAccessibilityGuardLockSheet by remember { mutableStateOf(false) }
    var isAccessibilityGuardLockSubmitting by remember { mutableStateOf(false) }
    var showAutoReenableDialog by remember { mutableStateOf(false) }

    var guardLockNowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(settings.accessibilityGuardLockEndTime, showAccessibilityGuardLockSheet) {
        guardLockNowMs = System.currentTimeMillis()
        while (showAccessibilityGuardLockSheet || settings.accessibilityGuardLockEndTime > guardLockNowMs) {
            val remainingMs = settings.accessibilityGuardLockEndTime - guardLockNowMs
            val untilMinute = 60_000L - Math.floorMod(guardLockNowMs, 60_000L)
            delay(if (remainingMs > 0L) minOf(untilMinute, remainingMs) else untilMinute)
            guardLockNowMs = System.currentTimeMillis()
        }
    }
    val scope = rememberCoroutineScope()

    if (showAccessibilityGuardDialog) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showAccessibilityGuardDialog = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_enable_accessibility_guard)) },
            text = {
                Text(
                    pageResources.getString(R.string.i18n_pages_you_can_enable_the_guard_even) +
                        pageResources.getString(R.string.i18n_pages_reminders_appear_at_15_25_30) +
                        pageResources.getString(R.string.i18n_pages_if_access_is_still_off_at) +
                        pageResources.getString(R.string.i18n_pages_turning_the_guard_off_is_subject),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccessibilityGuardDialog = false
                        scope.launch {
                            when (AccessibilityGuardController.enable(activity)) {
                                AccessibilityGuardController.EnableResult.RequiresA11yMode -> {
                                    toast(pageResources.getString(R.string.i18n_pages_switch_to_accessibility_mode_first))
                                    mainVm.navigatePage(AuthA11yRoute)
                                }

                                AccessibilityGuardController.EnableResult.Enabled,
                                AccessibilityGuardController.EnableResult.AlreadyEnabled,
                                AccessibilityGuardController.EnableResult.Superseded -> Unit
                            }
                        }
                    },
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_agree_and_enable))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityGuardDialog = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }

    if (showAccessibilityGuardLockSheet) {
        AccessibilityGuardLockSheet(
            currentEndTime = settings.accessibilityGuardLockEndTime,
            nowMs = guardLockNowMs,
            submitting = isAccessibilityGuardLockSubmitting,
            onDismiss = {
                if (!isAccessibilityGuardLockSubmitting) {
                    showAccessibilityGuardLockSheet = false
                }
            },
            onConfirm = { deadline ->
                if (isAccessibilityGuardLockSubmitting) return@AccessibilityGuardLockSheet
                isAccessibilityGuardLockSubmitting = true
                scope.launch {
                    try {
                        when (
                            AccessibilityGuardController.lock(
                                context = activity,
                                deadline = deadline,
                            )
                        ) {
                            is AccessibilityGuardController.LockResult.Locked -> {
                                guardLockNowMs = System.currentTimeMillis()
                                toast(pageResources.getString(R.string.i18n_pages_accessibility_guard_lock_saved))
                                showAccessibilityGuardLockSheet = false
                            }

                            AccessibilityGuardController.LockResult.RequiresA11yMode -> {
                                toast(pageResources.getString(R.string.i18n_pages_switch_to_accessibility_mode_first))
                                showAccessibilityGuardLockSheet = false
                                mainVm.navigatePage(AuthA11yRoute)
                            }

                            AccessibilityGuardController.LockResult.InvalidDuration -> {
                                toast(pageResources.getString(R.string.i18n_pages_enter_a_valid_lock_duration))
                            }

                            AccessibilityGuardController.LockResult.EnableFailed -> {
                                toast(pageResources.getString(R.string.i18n_pages_accessibility_guard_lock_enable_failed))
                            }
                        }
                    } finally {
                        isAccessibilityGuardLockSubmitting = false
                    }
                }
            },
        )
    }

    if (showAccessibilityGuardDisableDialog) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showAccessibilityGuardDisableDialog = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_turn_off_accessibility_guard)) },
            text = {
                Text(
                    pageResources.getString(R.string.i18n_pages_this_stops_accessibility_reminders_the_countdown) +
                        pageResources.getString(R.string.i18n_pages_if_automatic_re_enabling_protects_the),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showAccessibilityGuardDisableDialog = false
                        scope.launch {
                            when (val result = AccessibilityGuardController.disable()) {
                                is AccessibilityGuardController.DisableResult.BlockedBySelfLock -> {
                                    guardLockNowMs = System.currentTimeMillis()
                                    toast(
                                        pageResources.getString(
                                            R.string.i18n_pages_accessibility_guard_self_locked_cannot_turn_off,
                                            formatAccessibilityGuardLockDeadline(result.lockEndTime),
                                        ),
                                    )
                                }

                                AccessibilityGuardController.DisableResult.BlockedByLock ->
                                    toast(pageResources.getString(R.string.i18n_pages_cannot_turn_off_the_guard_while))

                                is AccessibilityGuardController.DisableResult.BlockedByQuota ->
                                    toast(pageResources.getString(R.string.i18n_pages_daily_turn_off_limit_reached_resets, result.limit.toString()))

                                AccessibilityGuardController.DisableResult.Disabled,
                                AccessibilityGuardController.DisableResult.NoChange -> Unit
                            }
                        }
                    },
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_turn_guard_off))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAccessibilityGuardDisableDialog = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }

    if (showAutoReenableDialog) {
        val autoReenableUiState = FocusLockVm.evaluateAutoReenableUiState(
            intervalMinutes = settings.autoReenableIntervalMinutes,
            lastChangedAt = settings.autoReenableIntervalChangedAt,
            scheduledNextEnforceAt = settings.autoReenableNextEnforceAt,
            dailyDisableLimit = settings.autoReenableDailyDisableLimit,
            dailyDisableUsed = settings.autoReenableDailyDisableUsed,
            dailyDisableDayStartAt = settings.autoReenableDailyDisableDayStartAt,
            now = System.currentTimeMillis(),
        )
        AutoReenableConfigSheet(
            currentIntervalMinutes = settings.autoReenableIntervalMinutes,
            uiState = autoReenableUiState,
            onDismiss = { showAutoReenableDialog = false },
            onSave = { nextIntervalMinutes, nextDailyLimit ->
                if (nextIntervalMinutes != null) {
                    vm.updateAutoReenableInterval(nextIntervalMinutes)
                }
                if (nextDailyLimit != null) {
                    vm.updateAutoReenableDailyDisableLimit(nextDailyLimit)
                }
                showAutoReenableDialog = false
            },
        )
    }

    return PauseProtectionController(
        guardLockNowMs = guardLockNowMs,
        requestAccessibilityGuardToggle = { requestedEnabled ->
            if (requestedEnabled) {
                showAccessibilityGuardDialog = true
            } else {
                val now = System.currentTimeMillis()
                guardLockNowMs = now
                if (AccessibilityGuardControlPolicy.isSelfLocked(
                        settings.accessibilityGuardLockEndTime,
                        now,
                    )
                ) {
                    toast(
                        pageResources.getString(
                            R.string.i18n_pages_accessibility_guard_self_locked_cannot_turn_off,
                            formatAccessibilityGuardLockDeadline(settings.accessibilityGuardLockEndTime),
                        ),
                    )
                } else {
                    showAccessibilityGuardDisableDialog = true
                }
            }
        },
        onLockClick = {
            guardLockNowMs = System.currentTimeMillis()
            showAccessibilityGuardLockSheet = true
        },
        openAutoReenableDialog = {
            showAutoReenableDialog = true
        },
    )
}

private enum class AutoReenableIntervalPreset(val minutes: Int?) {
    FREQUENT_15S(0),
    STRICT_5M(5),
    BALANCED_15M(15),
    SAVER_60M(60),
    CUSTOM(null),
}

private val AUTO_REENABLE_CUSTOM_QUICK_MINUTES = listOf(10, 30, 120)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AutoReenableConfigSheet(
    currentIntervalMinutes: Int,
    uiState: AutoReenableUiState,
    onDismiss: () -> Unit,
    onSave: (newIntervalMinutes: Int?, newDailyLimit: Int?) -> Unit,
) {
    val resources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    val view = LocalView.current
    val a11y = LocalLiquidGlassAccessibility.current
    val reduceMotion = a11y.reduceMotion

    val initialPreset = remember(currentIntervalMinutes) {
        AutoReenableIntervalPreset.entries.firstOrNull { it.minutes == currentIntervalMinutes }
            ?: AutoReenableIntervalPreset.CUSTOM
    }
    var selectedPreset by remember(currentIntervalMinutes) { mutableStateOf(initialPreset) }
    var customInputText by remember(currentIntervalMinutes) {
        mutableStateOf(
            if (initialPreset == AutoReenableIntervalPreset.CUSTOM && currentIntervalMinutes > 0) {
                currentIntervalMinutes.toString()
            } else {
                "30"
            },
        )
    }
    var selectedDailyLimit by remember(uiState.dailyDisableLimit) {
        mutableIntStateOf(uiState.dailyDisableLimit)
    }

    val resolvedInterval = when (selectedPreset) {
        AutoReenableIntervalPreset.CUSTOM -> customInputText.toIntOrNull()
        else -> selectedPreset.minutes
    }
    val intervalInputValid = when (selectedPreset) {
        AutoReenableIntervalPreset.CUSTOM ->
            resolvedInterval != null && resolvedInterval in 1..AutoReenablePolicy.MAX_INTERVAL_MINUTES
        else -> true
    }
    val intervalChanged = resolvedInterval != null && resolvedInterval != currentIntervalMinutes
    val dailyLimitChanged =
        AutoReenablePolicy.normalizeDailyDisableLimit(selectedDailyLimit) != uiState.dailyDisableLimit
    val canSaveInterval = intervalInputValid && (!intervalChanged || uiState.canEditInterval)
    val canSave = canSaveInterval && (intervalChanged || dailyLimitChanged)

    val displayIntervalMinutes = resolvedInterval?.takeIf { intervalInputValid } ?: currentIntervalMinutes
    val cadenceLabel = AutoReenablePolicy.intervalLabel(displayIntervalMinutes)
    val nextEnforceText = uiState.nextEnforceAt.format("MM-dd HH:mm:ss")
    val nextDailyResetText = uiState.nextDailyResetAt.format("MM-dd HH:mm")
    val nextEditableText = uiState.nextEditableAt.format("MM-dd HH:mm")

    val accentIndigo = if (isDark) LiquidGlassColors.DarkIndigo else LiquidGlassColors.LightIndigo
    val accentIndigoText = if (isDark) Color(0xFFC7D2FE) else accentIndigo
    val accentEmerald = if (isDark) LiquidGlassColors.DarkGreen else LiquidGlassColors.LightGreen
    val accentEmeraldText = if (isDark) LiquidGlassColors.DarkOnGreenContainer else LiquidGlassColors.LightOnGreenContainer
    val accentEmeraldBg = if (isDark) LiquidGlassColors.DarkGreenContainer else LiquidGlassColors.LightGreenContainer
    val accentAmber = if (isDark) LiquidGlassColors.DarkOrange else LiquidGlassColors.LightOrange
    val accentAmberText = if (isDark) Color(0xFFFFD58A) else Color(0xFF8A4B00)
    val accentAmberBg = if (isDark) Color(0xFF33240C) else Color(0xFFFFF4E2)

    val quotaRemainingColor = if (uiState.dailyDisableRemaining <= 0) accentAmberText else accentEmeraldText
    val quotaRemainingBg = if (uiState.dailyDisableRemaining <= 0) accentAmberBg else accentEmeraldBg
    val quotaDotColor = if (uiState.dailyDisableRemaining <= 0) accentAmber else accentEmerald

    LiquidGlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .animateContentSize(animationSpec = LiquidGlassMotion.gentleSpring(reduceMotion))
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top Hero Header: Icon badge + Title + Subtitle + Twin Live Metric Pills
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        accentIndigo.copy(alpha = if (isDark) 0.30f else 0.16f),
                                        accentEmerald.copy(alpha = if (isDark) 0.18f else 0.10f),
                                    ),
                                ),
                            )
                            .border(
                                width = 0.7.dp,
                                color = accentIndigo.copy(alpha = if (isDark) 0.38f else 0.24f),
                                shape = RoundedCornerShape(12.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Autorenew,
                            modifier = Modifier.size(20.dp),
                            tint = accentIndigo,
                            contentDescription = null,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = resources.getString(R.string.i18n_pages_auto_reenable_sheet_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = cs.onSurface,
                            modifier = Modifier.semantics { heading() },
                        )
                        Text(
                            text = resources.getString(R.string.i18n_pages_automatic_re_enabling_is_always_on_99858c),
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Twin micro-glass live status pills (cadence + remaining daily quota)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentIndigo.copy(alpha = if (isDark) 0.20f else 0.10f),
                        border = BorderStroke(0.65.dp, accentIndigo.copy(alpha = if (isDark) 0.34f else 0.22f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accentIndigo),
                            )
                            Text(
                                text = resources.getString(
                                    R.string.i18n_pages_auto_reenable_hero_cadence,
                                    cadenceLabel,
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = if (isDark) accentIndigoText else LiquidGlassColors.LightOnIndigoContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = quotaRemainingBg,
                        border = BorderStroke(0.65.dp, quotaDotColor.copy(alpha = if (isDark) 0.32f else 0.22f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(quotaDotColor),
                            )
                            Text(
                                text = resources.getString(
                                    R.string.i18n_pages_auto_reenable_hero_quota,
                                    uiState.dailyDisableRemaining,
                                    uiState.dailyDisableLimit,
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = quotaRemainingColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Cooldown protection banner when interval is within 72h lock window
                if (!uiState.canEditInterval) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(accentAmberBg)
                            .border(0.65.dp, accentAmber.copy(alpha = 0.32f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            modifier = Modifier.size(15.dp),
                            tint = accentAmber,
                            contentDescription = null,
                        )
                        Text(
                            text = resources.getString(
                                R.string.i18n_pages_on_cooldown_next_change,
                                nextEditableText,
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = accentAmberText,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Section 1: Patrol Interval Capsule Matrix
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text(
                    text = resources.getString(R.string.i18n_pages_auto_reenable_section_interval),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp),
                )

                val presets = listOf(
                    Triple(
                        AutoReenableIntervalPreset.FREQUENT_15S,
                        AutoReenablePolicy.intervalLabel(0),
                        resources.getString(R.string.i18n_pages_auto_reenable_preset_frequent_desc),
                    ),
                    Triple(
                        AutoReenableIntervalPreset.STRICT_5M,
                        AutoReenablePolicy.intervalLabel(5),
                        resources.getString(R.string.i18n_pages_auto_reenable_preset_strict_desc),
                    ),
                    Triple(
                        AutoReenableIntervalPreset.BALANCED_15M,
                        AutoReenablePolicy.intervalLabel(15),
                        resources.getString(R.string.i18n_pages_auto_reenable_preset_balanced_desc),
                    ),
                    Triple(
                        AutoReenableIntervalPreset.SAVER_60M,
                        AutoReenablePolicy.intervalLabel(60),
                        resources.getString(R.string.i18n_pages_auto_reenable_preset_saver_desc),
                    ),
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    presets.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            pair.forEach { (preset, title, desc) ->
                                AutoReenablePresetTile(
                                    title = title,
                                    subtitle = desc,
                                    selected = selectedPreset == preset,
                                    enabled = uiState.canEditInterval,
                                    accent = accentIndigo,
                                    selectedTextColor = accentIndigoText,
                                    isDark = isDark,
                                    reduceMotion = reduceMotion,
                                    onClick = {
                                        if (uiState.canEditInterval) {
                                            LiquidGlassHaptics.selectionChip(view)
                                            selectedPreset = preset
                                        } else {
                                            LiquidGlassHaptics.reject(view)
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // Full-width custom interval tile
                    val customValuePreview = if (selectedPreset == AutoReenableIntervalPreset.CUSTOM && intervalInputValid && resolvedInterval != null) {
                        AutoReenablePolicy.intervalLabel(resolvedInterval)
                    } else {
                        resources.getString(R.string.i18n_pages_custom)
                    }
                    AutoReenablePresetTile(
                        title = customValuePreview,
                        subtitle = resources.getString(R.string.i18n_pages_auto_reenable_preset_custom_desc),
                        selected = selectedPreset == AutoReenableIntervalPreset.CUSTOM,
                        enabled = uiState.canEditInterval,
                        accent = accentIndigo,
                        selectedTextColor = accentIndigoText,
                        isDark = isDark,
                        reduceMotion = reduceMotion,
                        leadingIcon = PerfIcon.Schedule,
                        onClick = {
                            if (uiState.canEditInterval) {
                                LiquidGlassHaptics.selectionChip(view)
                                selectedPreset = AutoReenableIntervalPreset.CUSTOM
                            } else {
                                LiquidGlassHaptics.reject(view)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // Inline custom interval editor (expands smoothly when Custom is chosen)
                AnimatedVisibility(
                    visible = selectedPreset == AutoReenableIntervalPreset.CUSTOM,
                    enter = if (reduceMotion) fadeIn() else expandVertically(
                        animationSpec = LiquidGlassMotion.gentleSpring(false),
                    ) + fadeIn(),
                    exit = if (reduceMotion) fadeOut() else shrinkVertically(
                        animationSpec = LiquidGlassMotion.gentleSpring(false),
                    ) + fadeOut(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(cs.surfaceContainerLow)
                            .border(0.65.dp, cs.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LiquidGlassTextField(
                            value = customInputText,
                            onValueChange = { value ->
                                if (value.all { it.isDigit() } && value.length <= 3) {
                                    customInputText = value
                                }
                            },
                            label = { Text(resources.getString(R.string.i18n_pages_interval_minutes)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            enabled = uiState.canEditInterval,
                            isError = !intervalInputValid,
                        )
                        if (!intervalInputValid) {
                            Text(
                                text = resources.getString(R.string.i18n_pages_enter_a_whole_number_from_1),
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.error,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AUTO_REENABLE_CUSTOM_QUICK_MINUTES.forEach { quickMin ->
                                val isCurrent = customInputText == quickMin.toString()
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isCurrent) {
                                                accentIndigo.copy(alpha = if (isDark) 0.28f else 0.14f)
                                            } else {
                                                cs.surfaceContainerHighest.copy(alpha = 0.7f)
                                            },
                                        )
                                        .clickable(enabled = uiState.canEditInterval, role = Role.Button) {
                                            LiquidGlassHaptics.selectionChip(view)
                                            customInputText = quickMin.toString()
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = AutoReenablePolicy.intervalLabel(quickMin),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFeatureSettings = "tnum",
                                            fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                                        ),
                                        color = if (isCurrent) accentIndigoText else cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Daily Turn-Off Quota & Telemetry Card (LiquidGlassGroupedCard)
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = resources.getString(R.string.i18n_pages_daily_turn_off_limit),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                            Text(
                                text = resources.getString(
                                    R.string.i18n_pages_auto_reenable_quota_used_summary,
                                    uiState.dailyDisableUsed,
                                    uiState.dailyDisableLimit,
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = cs.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = accentIndigo.copy(alpha = if (isDark) 0.22f else 0.12f),
                        ) {
                            Text(
                                text = resources.getString(
                                    R.string.i18n_pages_auto_reenable_quota_per_day,
                                    selectedDailyLimit,
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = accentIndigoText,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }

                    // 1..5 Segmented tactile tnum quota selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(cs.surfaceContainerLow)
                            .border(0.6.dp, cs.outlineVariant.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (limit in AutoReenablePolicy.MIN_DAILY_DISABLE_LIMIT..AutoReenablePolicy.MAX_DAILY_DISABLE_LIMIT) {
                            val isSelected = selectedDailyLimit == limit
                            val interactionSource = remember { MutableInteractionSource() }
                            val pressed by interactionSource.collectIsPressedAsState()
                            val scale by animateFloatAsState(
                                targetValue = LiquidGlassPolicy.pressScaleTarget(
                                    pressed = pressed,
                                    reduceMotion = reduceMotion,
                                ),
                                animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
                                label = "quota_seg_scale_$limit",
                            )
                            val bg by animateColorAsState(
                                targetValue = if (isSelected) accentIndigo else Color.Transparent,
                                animationSpec = LiquidGlassMotion.colorTween(reduceMotion, 160),
                                label = "quota_seg_bg_$limit",
                            )
                            val fg by animateColorAsState(
                                targetValue = if (isSelected) Color.White else cs.onSurface,
                                animationSpec = LiquidGlassMotion.colorTween(reduceMotion, 160),
                                label = "quota_seg_fg_$limit",
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 38.dp)
                                    .graphicsLayer {
                                        scaleX = scale
                                        scaleY = scale
                                    }
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(bg)
                                    .semantics { selected = isSelected }
                                    .clickable(
                                        interactionSource = interactionSource,
                                        indication = null,
                                        role = Role.RadioButton,
                                    ) {
                                        LiquidGlassHaptics.selectionChip(view)
                                        selectedDailyLimit = limit
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = limit.toString(),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFeatureSettings = "tnum",
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    ),
                                    color = fg,
                                )
                            }
                        }
                    }
                }

                LiquidGlassInsetDivider(startIndent = 16.dp)

                // Live patrol & reset telemetry strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = resources.getString(R.string.i18n_pages_auto_reenable_next_check_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                        Text(
                            text = nextEnforceText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = resources.getString(R.string.i18n_pages_auto_reenable_next_reset_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.onSurfaceVariant,
                        )
                        Text(
                            text = nextDailyResetText,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.SemiBold,
                            ),
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Footer Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                LiquidGlassTonalButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(resources.getString(R.string.i18n_pages_cancel))
                }
                LiquidGlassButton(
                    onClick = {
                        onSave(
                            if (intervalChanged) resolvedInterval else null,
                            if (dailyLimitChanged) selectedDailyLimit else null,
                        )
                    },
                    enabled = canSave,
                    modifier = Modifier.weight(1f),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Check,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Text(resources.getString(R.string.i18n_pages_save))
                }
            }
        }
    }
}

@Composable
private fun AutoReenablePresetTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    accent: Color,
    selectedTextColor: Color,
    isDark: Boolean,
    reduceMotion: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = LiquidGlassPolicy.pressScaleTarget(
            pressed = pressed && enabled,
            reduceMotion = reduceMotion,
        ),
        animationSpec = LiquidGlassMotion.snappySpring(reduceMotion),
        label = "auto_reenable_preset_scale",
    )
    val tileShape = RoundedCornerShape(18.dp)
    val bgColor by animateColorAsState(
        targetValue = when {
            selected -> accent.copy(alpha = if (isDark) 0.22f else 0.11f)
            else -> cs.surfaceContainerLow
        },
        animationSpec = LiquidGlassMotion.colorTween(reduceMotion, 160),
        label = "auto_reenable_preset_bg",
    )
    val borderBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(
                accent.copy(alpha = if (isDark) 0.78f else 0.62f),
                accent.copy(alpha = if (isDark) 0.34f else 0.28f),
            ),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                cs.outlineVariant.copy(alpha = if (isDark) 0.42f else 0.55f),
                cs.outlineVariant.copy(alpha = if (isDark) 0.24f else 0.32f),
            ),
        )
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 58.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.56f
            }
            .clip(tileShape)
            .background(bgColor)
            .border(
                border = BorderStroke(if (selected) 1.25.dp else 0.7.dp, borderBrush),
                shape = tileShape,
            )
            .semantics { this.selected = selected }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (leadingIcon != null) {
            PerfIcon(
                imageVector = leadingIcon,
                modifier = Modifier.size(16.dp),
                tint = if (selected) accent else cs.onSurfaceVariant,
                contentDescription = null,
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                ),
                color = if (selected) selectedTextColor else cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Check,
                    modifier = Modifier.size(12.dp),
                    tint = Color.White,
                    contentDescription = null,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SelfControlRuntimeStatusCard(
    modifier: Modifier = Modifier,
) {
    val pageResources = LocalResources.current
    val context = LocalContext.current
    val view = LocalView.current
    val cs = MaterialTheme.colorScheme
    val isDark = LocalDarkTheme.current
    val glassPalette = LocalLiquidGlassPalette.current
    val a11y = LocalLiquidGlassAccessibility.current
    val runtime by sdpRuntimeFeatureCoordinator.statusFlow.collectAsState()
    val overlayPermission by canDrawOverlaysState.stateFlow.collectAsState()
    val readiness = SelfControlRuntimeReadiness.evaluate(
        mode = runtime.mode,
        connected = runtime.connected,
        switching = runtime.switching,
        overlayPermission = overlayPermission,
    )

    val emerald = if (isDark) LiquidGlassColors.DarkGreen else LiquidGlassColors.LightGreen
    val emeraldText = if (isDark) LiquidGlassColors.DarkOnGreenContainer else LiquidGlassColors.LightOnGreenContainer
    val emeraldContainer = if (isDark) LiquidGlassColors.DarkGreenContainer else LiquidGlassColors.LightGreenContainer
    val teal = if (isDark) LiquidGlassColors.DarkTeal else LiquidGlassColors.LightTeal
    val indigo = if (isDark) LiquidGlassColors.DarkIndigo else LiquidGlassColors.LightIndigo
    val indigoText = if (isDark) LiquidGlassColors.DarkOnIndigoContainer else LiquidGlassColors.LightOnIndigoContainer
    val indigoContainer = if (isDark) LiquidGlassColors.DarkIndigoContainer else LiquidGlassColors.LightIndigoContainer
    val amber = if (isDark) LiquidGlassColors.DarkOrange else LiquidGlassColors.LightOrange
    val amberText = if (isDark) Color(0xFFFFD58A) else Color(0xFF9A4B00)
    val amberContainer = if (isDark) Color(0xFF33210D) else Color(0xFFFFF3E0)
    val coral = if (isDark) LiquidGlassColors.DarkRed else LiquidGlassColors.LightRed

    val isSwitching = readiness.issue == SelfControlRuntimeReadiness.Issue.Switching
    val semanticAccent = when {
        readiness.ready -> emerald
        isSwitching -> indigo
        else -> amber
    }
    val statusBadgeBg = when {
        readiness.ready -> emeraldContainer
        isSwitching -> indigoContainer
        else -> amberContainer
    }
    val statusBadgeFg = when {
        readiness.ready -> emeraldText
        isSwitching -> indigoText
        else -> amberText
    }
    val statusBadgeText = when {
        readiness.ready -> pageResources.getString(R.string.i18n_pages_runtime_badge_running)
        isSwitching -> pageResources.getString(R.string.i18n_pages_switching)
        else -> pageResources.getString(R.string.i18n_pages_runtime_badge_needs_action)
    }
    val issueSubtitle = when (readiness.issue) {
        SelfControlRuntimeReadiness.Issue.None -> null
        SelfControlRuntimeReadiness.Issue.Switching ->
            pageResources.getString(R.string.i18n_pages_switching_operating_mode)
        SelfControlRuntimeReadiness.Issue.RuntimeUnavailable ->
            pageResources.getString(R.string.i18n_pages_engine_disconnected)
        SelfControlRuntimeReadiness.Issue.OverlayPermissionMissing ->
            pageResources.getString(R.string.i18n_pages_overlay_permission_missing)
    }

    // Gentle living pulse for the healthy running status dot (static when reduceMotion is on)
    val dotPulse = if (readiness.ready && !a11y.reduceMotion) {
        val transition = rememberInfiniteTransition(label = "runtime_dot_pulse")
        transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "runtime_dot_alpha",
        )
    } else {
        null
    }

    val cardShape = RoundedCornerShape(24.dp)
    val surfaceTopTint = when {
        readiness.ready -> if (isDark) Color(0xFF14241D) else Color(0xFFF1FBF5)
        isSwitching -> if (isDark) Color(0xFF181930) else Color(0xFFF2F3FF)
        else -> if (isDark) Color(0xFF281D13) else Color(0xFFFFF8EE)
    }
    val surfaceBottomBase = if (isDark) LiquidGlassColors.DarkCard else LiquidGlassColors.LightCard
    val cardBorder = if (a11y.reduceTransparency) {
        liquidGlassContentBorder()
    } else {
        BorderStroke(
            width = 0.8.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    semanticAccent.copy(alpha = if (isDark) 0.34f else 0.28f),
                    glassPalette.cardHairlineBorder,
                ),
            ),
        )
    }

    fun openOverlayPermissionSettings() {
        LiquidGlassHaptics.softTap(view)
        runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:${context.packageName}"),
                ),
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(
                if (a11y.reduceTransparency) {
                    Brush.verticalGradient(listOf(glassPalette.opaqueAccessibleFill, glassPalette.opaqueAccessibleFill))
                } else {
                    Brush.verticalGradient(listOf(surfaceTopTint, surfaceBottomBase))
                },
            )
            .border(cardBorder, cardShape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Tier 1: Top Header Row (36dp Icon Badge + Title + Live Status Capsule)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(11.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    semanticAccent.copy(alpha = if (isDark) 0.26f else 0.16f),
                                    (if (readiness.ready) teal else semanticAccent).copy(
                                        alpha = if (isDark) 0.14f else 0.08f,
                                    ),
                                ),
                            ),
                        )
                        .border(
                            width = 0.6.dp,
                            color = semanticAccent.copy(alpha = if (isDark) 0.36f else 0.24f),
                            shape = RoundedCornerShape(11.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    PerfIcon(
                        imageVector = when {
                            readiness.ready -> PerfIcon.VerifiedUser
                            isSwitching -> PerfIcon.Autorenew
                            else -> PerfIcon.WarningAmber
                        },
                        modifier = Modifier.size(18.dp),
                        tint = semanticAccent,
                        contentDescription = null,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_blocking_status),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (issueSubtitle != null) {
                        Text(
                            text = issueSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusBadgeFg,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Compact Status Capsule Pill (emerald breathing dot when ready)
                Surface(
                    shape = CircleShape,
                    color = statusBadgeBg,
                    border = BorderStroke(0.6.dp, semanticAccent.copy(alpha = if (isDark) 0.32f else 0.22f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(
                            modifier = Modifier.size(8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (readiness.ready && !a11y.reduceMotion) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .graphicsLayer { alpha = (1f - (dotPulse?.value ?: 1f)) * 0.55f }
                                        .clip(CircleShape)
                                        .background(semanticAccent),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(5.5.dp)
                                    .graphicsLayer { alpha = if (readiness.ready) 0.72f + 0.28f * (dotPulse?.value ?: 1f) else 1f }
                                    .clip(CircleShape)
                                    .background(semanticAccent),
                            )
                        }
                        Text(
                            text = statusBadgeText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = statusBadgeFg,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Tier 2: Structured Status Chips (adaptive FlowRow, crisp even at large font scales)
            val engineStateLabel = when {
                runtime.switching -> pageResources.getString(R.string.i18n_pages_switching)
                runtime.connected -> pageResources.getString(R.string.i18n_pages_connected)
                else -> pageResources.getString(R.string.i18n_pages_disconnected)
            }
            val engineDotColor = when {
                runtime.switching -> indigo
                runtime.connected -> emerald
                else -> coral
            }
            val chipNeutralBg = if (isDark) {
                Color.White.copy(alpha = 0.06f)
            } else {
                Color(0xFF1C1C1E).copy(alpha = 0.045f)
            }
            val chipNeutralBorder = if (isDark) {
                Color.White.copy(alpha = 0.11f)
            } else {
                Color.Black.copy(alpha = 0.08f)
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Chip 1: Mode & Engine connection
                Surface(
                    shape = CircleShape,
                    color = chipNeutralBg,
                    border = BorderStroke(0.6.dp, chipNeutralBorder),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(engineDotColor),
                        )
                        Text(
                            text = pageResources.getString(
                                R.string.i18n_pages_runtime_chip_engine,
                                readiness.modeLabel,
                                engineStateLabel,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = cs.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Chip 2: Overlay Permission (calm positive emerald when granted; actionable amber when missing)
                val overlayChipBg = if (overlayPermission) {
                    emeraldContainer.copy(alpha = if (isDark) 0.72f else 0.85f)
                } else {
                    amberContainer
                }
                val overlayChipFg = if (overlayPermission) emeraldText else amberText
                val overlayChipBorder = (if (overlayPermission) emerald else amber).copy(
                    alpha = if (isDark) 0.34f else 0.24f,
                )
                Surface(
                    shape = CircleShape,
                    color = overlayChipBg,
                    border = BorderStroke(0.6.dp, overlayChipBorder),
                    modifier = if (!overlayPermission) {
                        Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { openOverlayPermissionSettings() }
                    } else {
                        Modifier
                    },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        PerfIcon(
                            imageVector = if (overlayPermission) PerfIcon.Check else PerfIcon.WarningAmber,
                            modifier = Modifier.size(13.dp),
                            tint = if (overlayPermission) emerald else amber,
                            contentDescription = null,
                        )
                        Text(
                            text = pageResources.getString(
                                if (overlayPermission) {
                                    R.string.i18n_pages_runtime_chip_overlay_granted
                                } else {
                                    R.string.i18n_pages_runtime_chip_overlay_missing
                                },
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = overlayChipFg,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                // Compact one-tap permission action pill only when overlay permission is missing
                if (!overlayPermission) {
                    Surface(
                        shape = CircleShape,
                        color = cs.primary,
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(role = Role.Button) { openOverlayPermissionSettings() },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_grant_permission),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onPrimary,
                                maxLines = 1,
                            )
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                modifier = Modifier.size(14.dp),
                                tint = cs.onPrimary,
                                contentDescription = null,
                            )
                        }
                    }
                }
            }

            // Tier 3: Clean Human-Readable Recent Decision Footer (zero raw internal/obfuscated codes)
            runtime.lastDecision?.let { decision ->
                val featureName = pageResources.getString(
                    SelfControlRuntimeStatusPresentation.featureLabelRes(decision.feature),
                )
                val outcomeName = pageResources.getString(
                    SelfControlRuntimeStatusPresentation.decisionOutcomeLabelRes(decision.decision),
                )
                val compactTime = SelfControlRuntimeStatusPresentation.formatCompactDecisionTime(
                    decisionEpochMs = decision.atEpochMs,
                    nowEpochMs = System.currentTimeMillis(),
                )

                HorizontalDivider(
                    thickness = 0.6.dp,
                    color = cs.outlineVariant.copy(alpha = 0.35f),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.History,
                        modifier = Modifier.size(13.dp),
                        tint = cs.onSurfaceVariant.copy(alpha = 0.78f),
                        contentDescription = null,
                    )
                    Text(
                        text = pageResources.getString(
                            R.string.i18n_pages_runtime_recent_decision,
                            featureName,
                            outcomeName,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = compactTime,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Medium,
                        ),
                        color = cs.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
