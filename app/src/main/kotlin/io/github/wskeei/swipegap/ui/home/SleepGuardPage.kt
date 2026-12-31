package io.github.wskeei.swipegap.ui.home

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.SleepModeEngine
import io.github.wskeei.swipegap.data.SleepEstimateRepository
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.ui.AdvancedPageRoute
import io.github.wskeei.swipegap.ui.BlockerLockSheet
import io.github.wskeei.swipegap.ui.BlockerLockState
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable
data object SleepGuardRoute : NavKey

@Composable
fun SleepGuardPage() {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val context = LocalContext.current
    val appContext = context.applicationContext
    val vm = viewModel { SleepEstimateVm(SleepEstimateRepository(appContext)) }
    val state by vm.state.collectAsState()
    val sleepModeConfig by SleepModeEngine.configFlow.collectAsState()
    val shield by vm.nativeShield.collectAsState()
    val completedAt by SleepModeEngine.completion.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = rememberSleepPalette()
    var showSleepModeConfig by rememberSaveable { mutableStateOf(false) }
    var showSleepModeLock by rememberSaveable { mutableStateOf(false) }
    var showSleepModeStartConfirm by rememberSaveable { mutableStateOf(false) }
    var showOverlayPermissionDialog by rememberSaveable { mutableStateOf(false) }
    var hasOverlayPermission by remember { mutableStateOf(Settings.canDrawOverlays(appContext)) }
    val lockState = remember { BlockerLockState() }
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    fun openOverlayPermissionSettings() {
        runCatching {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${appContext.packageName}"),
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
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

    LaunchedEffect(lifecycleOwner, completedAt) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            SleepModeEngine.checkAndFinishIfExpired()
            hasOverlayPermission = Settings.canDrawOverlays(appContext)
            nowEpochMs = System.currentTimeMillis()
            while (true) {
                delay(30_000L)
                hasOverlayPermission = Settings.canDrawOverlays(appContext)
                nowEpochMs = System.currentTimeMillis()
            }
        }
    }

    fun goBack() {
        if (state.goalDraft != null) vm.closeGoalEditor() else mainVm.popPage()
    }

    BackHandler(enabled = state.goalDraft != null || state.saving) { if (!state.saving) goBack() }

    if (showSleepModeConfig) {
        SleepModeConfigBottomSheet(
            config = sleepModeConfig,
            nowEpochMs = nowEpochMs,
            palette = palette,
            onDismiss = { showSleepModeConfig = false },
            onSave = { reminderEnabled, reminderMin, autoExitMin ->
                val updated = SleepModeEngine.updateSchedule(
                    reminderEnabled = reminderEnabled,
                    reminderMinuteOfDay = reminderMin,
                    autoExitMinuteOfDay = autoExitMin,
                    allowPhoneCalls = sleepModeConfig.allowPhoneCalls,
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
                openOverlayPermissionSettings()
            },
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

    SleepPageScaffold(
        title = homeResources.getString(R.string.sleep_guard_title),
        state = state,
        vm = vm,
        goBack = ::goBack,
        actions = {
            PerfIconButton(
                imageVector = PerfIcon.Analytics,
                contentDescription = homeResources.getString(R.string.sleep_review_title),
                enabled = !state.saving,
                onClick = { mainVm.openSleepPage(SleepEstimateRoute) },
            )
        },
        header = {
            item("sleep-mode-card") {
                SleepModeControlCard(
                    config = sleepModeConfig,
                    nowEpochMs = nowEpochMs,
                    palette = palette,
                    shield = shield,
                    hasOverlayPermission = hasOverlayPermission,
                    onGrantOverlayPermission = ::openOverlayPermissionSettings,
                    onStartClick = {
                        if (Settings.canDrawOverlays(appContext)) {
                            showSleepModeStartConfirm = true
                        } else {
                            showOverlayPermissionDialog = true
                        }
                    },
                    onAllowCalls = { allowed ->
                        if (!vm.setAllowCalls(allowed)) {
                            toast(homeResources.getString(R.string.sleep_mode_toast_locked))
                        }
                    },
                )
            }
            item("sleep-native-shield") {
                SleepShieldControls(
                    state = shield,
                    editable = SleepModePolicy.canModifySchedule(sleepModeConfig, nowEpochMs),
                    onZen = { vm.setNativeZen(it) },
                    onFreeze = { vm.setShizukuFreeze(it) },
                    onGrantZen = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
                        }.onFailure { toast(homeResources.getString(R.string.sleep_shield_zen_error)) }
                    },
                    onGrantShizuku = { mainVm.navigatePage(AdvancedPageRoute) },
                    onRecover = vm::recoverFrozenApps,
                )
            }
            item("sleep-schedule") {
                SleepScheduleCard(
                    config = sleepModeConfig,
                    nowEpochMs = nowEpochMs,
                    palette = palette,
                    onConfigClick = { showSleepModeConfig = true },
                    onLockClick = { showSleepModeLock = true },
                )
            }
        },
    ) { data ->
        item("nap-guard") {
            NapGuardCard(state, data, vm, SleepModePolicy.isSessionActiveAt(sleepModeConfig, nowEpochMs)) {
                showOverlayPermissionDialog = true
            }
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
                onToggleMorning = vm::setMorning,
                onOpenGoal = vm::openGoalEditor,
            )
        }
    }
}
