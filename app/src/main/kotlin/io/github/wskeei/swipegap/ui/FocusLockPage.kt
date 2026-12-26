package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import kotlinx.coroutines.launch
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.a11y.AppBlockerEngine
import io.github.wskeei.swipegap.a11y.FocusModeEngine
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.a11y.UrlBlockerEngine
import io.github.wskeei.swipegap.service.AccessibilityGuardController
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.AccessibilityGuardControlPolicy
import io.github.wskeei.swipegap.util.AutoReenablePolicy
import io.github.wskeei.swipegap.util.format
import io.github.wskeei.swipegap.util.toast
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

internal val accessibilityGuardLockDateTimeFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Serializable
data object FocusLockRoute : NavKey

/** Content for the single Pause list. Created only while the tab is visible. */
internal class PauseControls(
    val primary: LazyListScope.() -> Unit,
    val other: LazyListScope.() -> Unit,
)

@Composable
internal fun rememberPauseControls(): PauseControls {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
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
                        when (AccessibilityGuardController.lock(
                            context = activity,
                            deadline = deadline,
                        )) {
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
        var frequent by remember { mutableStateOf(settings.autoReenableIntervalMinutes == 0) }
        var inputText by remember {
            mutableStateOf(settings.autoReenableIntervalMinutes.takeIf { it > 0 }?.toString().orEmpty())
        }
        var dailyLimitText by remember { mutableStateOf(settings.autoReenableDailyDisableLimit.toString()) }
        val autoReenableUiState = FocusLockVm.evaluateAutoReenableUiState(
            intervalMinutes = settings.autoReenableIntervalMinutes,
            lastChangedAt = settings.autoReenableIntervalChangedAt,
            scheduledNextEnforceAt = settings.autoReenableNextEnforceAt,
            dailyDisableLimit = settings.autoReenableDailyDisableLimit,
            dailyDisableUsed = settings.autoReenableDailyDisableUsed,
            dailyDisableDayStartAt = settings.autoReenableDailyDisableDayStartAt,
            now = System.currentTimeMillis()
        )
        val nextEditableText = if (autoReenableUiState.canEditInterval) {
            pageResources.getString(R.string.i18n_pages_available_now)
        } else {
            autoReenableUiState.nextEditableAt.format("MM-dd HH:mm")
        }
        val nextEnforceText = autoReenableUiState.nextEnforceAt.format("MM-dd HH:mm:ss")
        val nextDailyResetText = autoReenableUiState.nextDailyResetAt.format("MM-dd HH:mm")
        val parsed = if (frequent) 0 else inputText.toIntOrNull()
        val intervalInputValid = frequent || (parsed != null && parsed in 1..AutoReenablePolicy.MAX_INTERVAL_MINUTES)
        val parsedDailyLimit = dailyLimitText.toIntOrNull()
        val dailyLimitInputValid =
            parsedDailyLimit != null && parsedDailyLimit in AutoReenablePolicy.MIN_DAILY_DISABLE_LIMIT..AutoReenablePolicy.MAX_DAILY_DISABLE_LIMIT
        val intervalChanged = parsed != null && parsed != settings.autoReenableIntervalMinutes
        val dailyLimitChanged = parsedDailyLimit != null &&
            AutoReenablePolicy.normalizeDailyDisableLimit(parsedDailyLimit) != autoReenableUiState.dailyDisableLimit
        val canSaveInterval = intervalInputValid && (!intervalChanged || autoReenableUiState.canEditInterval)
        val canSave = canSaveInterval && dailyLimitInputValid && (intervalChanged || dailyLimitChanged)

        LiquidGlassAlertDialog(
            onDismissRequest = { showAutoReenableDialog = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_auto_reenable_interval)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pageResources.getString(R.string.i18n_pages_automatic_re_enabling_is_always_on_99858c))
                    Text(pageResources.getString(R.string.i18n_pages_next_automatic_check, nextEnforceText))
                    Text(pageResources.getString(R.string.i18n_pages_used_today, autoReenableUiState.dailyDisableUsed.toString(), autoReenableUiState.dailyDisableLimit.toString()))
                    Text(pageResources.getString(R.string.i18n_pages_remaining_e0e69a, autoReenableUiState.dailyDisableRemaining.toString()))
                    Text(pageResources.getString(R.string.i18n_pages_next_reset, nextDailyResetText))
                    if (!autoReenableUiState.canEditInterval) {
                        Text(pageResources.getString(R.string.i18n_pages_on_cooldown_next_change, nextEditableText))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(pageResources.getString(R.string.i18n_pages_check_every, AutoReenablePolicy.intervalLabel(0)), Modifier.weight(1f))
                        Switch(
                            checked = frequent,
                            onCheckedChange = { frequent = it },
                            enabled = autoReenableUiState.canEditInterval,
                        )
                    }
                    if (!frequent) LiquidGlassTextField(
                        value = inputText,
                        onValueChange = { value ->
                            if (value.all { it.isDigit() }) {
                                inputText = value
                            }
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_interval_minutes)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        enabled = autoReenableUiState.canEditInterval,
                        isError = !intervalInputValid
                    )
                    if (!intervalInputValid) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_enter_a_whole_number_from_1),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    LiquidGlassTextField(
                        value = dailyLimitText,
                        onValueChange = { value ->
                            if (value.all { it.isDigit() }) {
                                dailyLimitText = value
                            }
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_daily_turn_off_limit)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = !dailyLimitInputValid
                    )
                    if (!dailyLimitInputValid) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_enter_a_whole_number_from_1_1d80e4),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = canSave,
                    onClick = {
                        if (intervalChanged) {
                            vm.updateAutoReenableInterval(parsed)
                        }
                        if (dailyLimitChanged) {
                            vm.updateAutoReenableDailyDisableLimit(
                                parsedDailyLimit
                            )
                        }
                        showAutoReenableDialog = false
                    }
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoReenableDialog = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            }
        )
    }

    return PauseControls(
        primary = {
            // 应用拦截卡片
            item(key = "app_blocker") {
                val appBlockerRules by AppBlockerEngine.enabledRulesFlow.collectAsState()
                val appBlockerGroups by AppBlockerEngine.enabledGroupsFlow.collectAsState()
                AppBlockerCard(
                    enabledRuleCount = appBlockerRules.size,
                    enabledGroupCount = appBlockerGroups.size,
                    onClick = { mainVm.navigatePage(AppBlockerRoute) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            item(key = "usage_guard") {
                UsageGuardCard(
                    enabled = settings.usageGuardEnabled,
                    scopeMode = settings.usageGuardScopeMode,
                    onClick = { mainVm.navigatePage(UsageGuardRoute) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        },
        other = {
            item(key = "self_control_runtime_status") {
                SelfControlRuntimeStatusCard()
                Spacer(modifier = Modifier.height(12.dp))
            }
            // 专注模式卡片
            item(key = "focus_mode") {
                val focusModeActive by FocusModeEngine.isActiveFlow.collectAsState()
                FocusModeCard(
                    isActive = focusModeActive,
                    onClick = { mainVm.navigatePage(FocusModeRoute) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // URL 拦截卡片 - 作为内置订阅
            item(key = "url_blocker") {
                val urlBlockerEnabled by UrlBlockerEngine.enabledFlow.collectAsState()
                UrlBlockerCard(
                    enabled = urlBlockerEnabled,
                    onClick = { mainVm.navigatePage(UrlBlockRoute) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            item(key = "accessibility_guard") {
                AccessibilityGuardCard(
                    enabled = settings.accessibilityGuardEnabled,
                    armed = settings.accessibilityGuardAutoReenableArmed,
                    lockEndTime = settings.accessibilityGuardLockEndTime,
                    nowMs = guardLockNowMs,
                    onCheckedChange = { requestedEnabled ->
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
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 软件安装监测卡片
            item(key = "app_install_monitor") {
                AppInstallMonitorCard(
                    onClick = { mainVm.navigatePage(AppInstallMonitorRoute) }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }

            // 防卸载保护卡片
            item(key = "auto_reenable_guard") {
                AutoReenableGuardCard(
                    intervalMinutes = settings.autoReenableIntervalMinutes,
                    changedAt = settings.autoReenableIntervalChangedAt,
                    nextEnforceAt = settings.autoReenableNextEnforceAt,
                    dailyDisableLimit = settings.autoReenableDailyDisableLimit,
                    dailyDisableUsed = settings.autoReenableDailyDisableUsed,
                    dailyDisableDayStartAt = settings.autoReenableDailyDisableDayStartAt,
                    onClick = { showAutoReenableDialog = true }
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        },
    )
}

@Composable
fun SelfControlRuntimeStatusCard() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val context = LocalContext.current
    val runtime by sdpRuntimeFeatureCoordinator.statusFlow.collectAsState()
    val overlayPermission by canDrawOverlaysState.stateFlow.collectAsState()
    val readiness = io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.evaluate(
        mode = runtime.mode,
        connected = runtime.connected,
        switching = runtime.switching,
        overlayPermission = overlayPermission,
    )
    val issueText = when (readiness.issue) {
        io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.Issue.None -> pageResources.getString(R.string.i18n_pages_ready_to_block)
        io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.Issue.Switching -> pageResources.getString(R.string.i18n_pages_switching_operating_mode)
        io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.Issue.RuntimeUnavailable -> pageResources.getString(R.string.i18n_pages_engine_disconnected)
        io.github.wskeei.swipegap.util.SelfControlRuntimeReadiness.Issue.OverlayPermissionMissing -> pageResources.getString(R.string.i18n_pages_overlay_permission_missing)
    }
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = pageResources.getString(R.string.i18n_pages_blocking_status),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = pageResources.getString(R.string.i18n_pages_mode_engine, readiness.modeLabel, when {
                    runtime.switching -> pageResources.getString(R.string.i18n_pages_switching)
                    runtime.connected -> pageResources.getString(R.string.i18n_pages_connected)
                    else -> pageResources.getString(R.string.i18n_pages_disconnected)
                }),
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_overlay, if (overlayPermission) pageResources.getString(R.string.i18n_pages_granted) else pageResources.getString(R.string.i18n_pages_not_authorized), issueText),
                style = MaterialTheme.typography.bodySmall,
                color = if (readiness.ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            runtime.lastDecision?.let { decision ->
                Text(
                    text = pageResources.getString(R.string.i18n_pages_last_decision, decision.feature, decision.decision) +
                        io.github.wskeei.swipegap.util.SelfControlElapsedPolicy.formatAbsolute(decision.atEpochMs),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DecisionRecording()
            if (!overlayPermission) {
                TextButton(
                    onClick = {
                        context.startActivity(
                            android.content.Intent(
                                android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                android.net.Uri.parse("package:${context.packageName}"),
                            )
                        )
                    },
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_grant_permission))
                }
            }
        }
    }
}
