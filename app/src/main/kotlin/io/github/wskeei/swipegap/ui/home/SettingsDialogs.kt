package io.github.wskeei.swipegap.ui.home

import androidx.compose.ui.platform.LocalResources
import android.view.KeyEvent
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.permission.ignoreBatteryOptimizationsState
import io.github.wskeei.swipegap.permission.requiredPermission
import io.github.wskeei.swipegap.service.StatusService
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.FullscreenDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassBottomActionBar
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassButtonHaptic
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementFullScreenStage
import io.github.wskeei.swipegap.ui.component.PositiveReinforcementPresentation
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.ui.style.PositiveHaptics
import io.github.wskeei.swipegap.ui.style.SwipeGapHapticPolicy
import io.github.wskeei.swipegap.ui.style.SwipeGapHaptics
import io.github.wskeei.swipegap.ui.style.iconTextSize
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.openAppDetailsSettings
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast

@Composable
internal fun BlockA11yDialog(onDismissRequest: () -> Unit) = FullscreenDialog(onDismissRequest) {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val statusRunning by StatusService.isRunning.collectAsState()
    val shizukuContext by shizukuContextFlow.collectAsState()
    val ignoreBatteryOptimizations by ignoreBatteryOptimizationsState.stateFlow.collectAsState()
    val context = LocalActivity.current as MainActivity
    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.Close,
                        onClickLabel = homeResources.getString(R.string.i18n_home_close_dialog),
                        onClick = onDismissRequest,
                    )
                },
                title = {
                    Text(text = homeResources.getString(R.string.i18n_home_pause_for_selected_apps))
                },
            )
        },
        bottomBar = {
            LiquidGlassBottomActionBar {
                Spacer(modifier = Modifier.weight(1f))
                LiquidGlassButton(
                    enabled = shizukuContext.ok && statusRunning && ignoreBatteryOptimizations,
                    onClick = mainVm.viewModelScope.launchAsFn {
                        onDismissRequest()
                        delay(200)
                        storeFlow.update { it.copy(enableBlockA11yAppList = true) }
                    },
                ) {
                    Text(text = homeResources.getString(R.string.i18n_home_continue))
                }
            }
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(contentPadding)
                .padding(horizontal = itemHorizontalPadding)
        ) {
            CompositionLocalProvider(LocalTextStyle provides MaterialTheme.typography.bodyMedium) {
                Text(text = homeResources.getString(R.string.i18n_home_pause_the_service_in_allowlisted_apps_to))
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = homeResources.getString(R.string.i18n_home_before_you_enable_this), style = MaterialTheme.typography.titleMedium)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RequiredTextItem(text = homeResources.getString(R.string.i18n_home_switching_the_service_may_briefly_interrupt_touch))
                    RequiredTextItem(text = homeResources.getString(R.string.i18n_home_other_accessibility_apps_may_prevent_this_optimization))
                    RequiredTextItem(text = homeResources.getString(R.string.i18n_home_swipegap_must_keep_running_in_the_background))
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = homeResources.getString(R.string.i18n_home_requirements), style = MaterialTheme.typography.titleMedium)
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RequiredTextItem(
                        text = homeResources.getString(R.string.i18n_home_shizuku_permission),
                        enabled = !shizukuContext.ok,
                        imageVector = if (shizukuContext.ok) PerfIcon.Check else PerfIcon.ArrowForward,
                        onClick = mainVm.viewModelScope.launchAsFn(Dispatchers.IO) {
                            mainVm.guardShizukuContext()
                        },
                    )
                    RequiredTextItem(
                        text = homeResources.getString(R.string.i18n_home_enable_the_persistent_notification),
                        enabled = !statusRunning,
                        imageVector = if (statusRunning) PerfIcon.Check else PerfIcon.ArrowForward,
                        onClick = mainVm.viewModelScope.launchAsFn {
                            StatusService.requestStart(context)
                        },
                    )
                    RequiredTextItem(
                        text = homeResources.getString(R.string.i18n_home_set_battery_usage_to_unrestricted),
                        enabled = !ignoreBatteryOptimizations,
                        imageVector = if (ignoreBatteryOptimizations) PerfIcon.Check else PerfIcon.ArrowForward,
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_battery_optimization_settings),
                        onClick = mainVm.viewModelScope.launchAsFn {
                            requiredPermission(context, ignoreBatteryOptimizationsState)
                        },
                    )
                    RequiredTextItem(
                        text = homeResources.getString(R.string.i18n_home_optional_allow_automatic_startup),
                        enabled = true,
                        imageVector = PerfIcon.OpenInNew,
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_app_info),
                        onClick = {
                            openAppDetailsSettings()
                        },
                    )
                    RequiredTextItem(
                        text = homeResources.getString(R.string.i18n_home_optional_pin_the_app_in_recents),
                        enabled = true,
                        imageVector = PerfIcon.OpenInNew,
                        onClickLabel = homeResources.getString(R.string.i18n_home_open_app_info),
                        onClick = {
                            val m = shizukuContextFlow.value.inputManager
                            if (m != null) {
                                m.key(KeyEvent.KEYCODE_APP_SWITCH)
                            } else {
                                toast(homeResources.getString(R.string.i18n_home_grant_shizuku_permission_first))
                            }
                        },
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(text = homeResources.getString(R.string.i18n_home_the_service_may_occasionally_fail_to_work))
            }
            Spacer(modifier = Modifier.height(EmptyHeight))
        }
    }
}

@Composable
private fun RequiredTextItem(
    text: String,
    imageVector: ImageVector? = null,
    enabled: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
) {
    Row(
        modifier = Modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .run {
                if (onClick != null) {
                    clickable(
                        enabled = enabled,
                        onClick = throttle(onClick),
                        onClickLabel = onClickLabel
                    )
                } else {
                    this
                }
            }
            .padding(horizontal = 4.dp),
    ) {
        val lineHeightDp = LocalDensity.current.run { LocalTextStyle.current.lineHeight.toDp() }
        Spacer(
            modifier = Modifier
                .padding(vertical = (lineHeightDp - 4.dp) / 2)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.tertiary)
                .size(4.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = text)
        if (imageVector != null) {
            PerfIcon(
                imageVector = imageVector,
                modifier = Modifier.iconTextSize(),
            )
        }
    }

}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PositiveReinforcementPreviewDialog(
    onDismiss: () -> Unit,
) {
    val homeResources = LocalResources.current
    val context = LocalContext.current
    var selectedPreset by remember { mutableIntStateOf(0) }
    var replayKey by remember { mutableIntStateOf(1) }

    val snapshot = remember(selectedPreset, homeResources) {
        when (selectedPreset) {
            1 -> PositiveReinforcementPresentation.previewSnapshot(
                eventType = PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
                targetLabel = homeResources.getString(R.string.positive_settings_preview_sample_group),
                milestone = true,
            )

            2 -> PositiveReinforcementPresentation.previewSnapshot(
                eventType = PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED,
                targetLabel = homeResources.getString(R.string.positive_settings_preview_sample_focus),
                milestone = false,
            )

            3 -> PositiveReinforcementPresentation.previewSnapshot(
                eventType = PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED,
                targetLabel = PositiveReinforcementPresentation.SLEEP_MODE_SENTINEL_LABEL,
                milestone = false,
            )

            4 -> PositiveReinforcementPresentation.previewSnapshot(
                eventType = PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED,
                targetLabel = homeResources.getString(R.string.positive_settings_preview_sample_group),
                milestone = false,
            )

            else -> PositiveReinforcementPresentation.previewSnapshot(
                eventType = PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END,
                targetLabel = homeResources.getString(R.string.positive_settings_preview_sample_group),
                milestone = false,
            )
        }
    }

    val hardwareTier = remember(context) { SwipeGapHaptics.detectHardwareTier(context) }
    val hardwareTierLabel = when (hardwareTier) {
        SwipeGapHapticPolicy.HardwareTier.ENVELOPE_HD ->
            homeResources.getString(R.string.positive_settings_haptics_tier_envelope)
        SwipeGapHapticPolicy.HardwareTier.LRA_PRIMITIVE ->
            homeResources.getString(R.string.positive_settings_haptics_tier_lra)
        SwipeGapHapticPolicy.HardwareTier.AMPLITUDE_WAVEFORM ->
            homeResources.getString(R.string.positive_settings_haptics_tier_waveform)
        SwipeGapHapticPolicy.HardwareTier.BASIC_VIBRATOR ->
            homeResources.getString(R.string.positive_settings_haptics_tier_basic)
        SwipeGapHapticPolicy.HardwareTier.UNAVAILABLE ->
            homeResources.getString(R.string.positive_settings_haptics_tier_unavailable)
    }

    LaunchedEffect(selectedPreset, replayKey) {
        PositiveHaptics.play(context, snapshot.hapticTier, forcePlay = true)
    }

    FullscreenDialog(
        onDismissRequest = onDismiss,
    ) {
        val isDark = LocalLiquidGlassPalette.current.isDark ||
            PositiveReinforcementPresentation.isCalmStarlight(snapshot)
        PositiveReinforcementFullScreenStage(
            snapshot = snapshot,
            replayKey = replayKey,
            autoDismissProgress = null,
            isWindowBlurActive = false,
            tapBackdropToDismiss = false,
            showDismissHint = false,
            onDismiss = onDismiss,
            bottomOverlayContent = {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = (if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface)
                        .copy(alpha = 0.88f),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f),
                    ),
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val options = listOf(
                                0 to homeResources.getString(R.string.positive_settings_preview_early_exit),
                                4 to homeResources.getString(R.string.positive_settings_preview_resisted),
                                1 to homeResources.getString(R.string.positive_settings_preview_milestone),
                                2 to homeResources.getString(R.string.positive_settings_preview_focus),
                                3 to homeResources.getString(R.string.positive_settings_preview_sleep),
                            )
                            options.forEach { (idx, label) ->
                                LiquidGlassChip(
                                    selected = selectedPreset == idx,
                                    onClick = {
                                        selectedPreset = idx
                                        replayKey++
                                    },
                                    playHaptic = false,
                                    label = label,
                                )
                            }
                        }

                        Text(
                            text = homeResources.getString(
                                R.string.positive_settings_haptics_tier_caption,
                                hardwareTierLabel,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LiquidGlassButton(
                                onClick = { replayKey++ },
                                hapticStyle = LiquidGlassButtonHaptic.NONE,
                            ) {
                                Text(homeResources.getString(R.string.positive_settings_preview_replay))
                            }
                            TextButton(onClick = onDismiss) {
                                Text(homeResources.getString(R.string.positive_settings_preview_close))
                            }
                        }
                    }
                }
            },
        )
    }
}
