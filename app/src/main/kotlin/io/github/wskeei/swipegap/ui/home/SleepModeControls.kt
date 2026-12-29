package io.github.wskeei.swipegap.ui.home

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import io.github.wskeei.swipegap.store.storeFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.SleepModeConfig
import io.github.wskeei.swipegap.data.SleepModePolicy
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.util.LockRemainingFormatter
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SleepModeControlCard(
    config: SleepModeConfig,
    nowEpochMs: Long,
    palette: SleepVisualPalette,
    onStartClick: () -> Unit,
    onAllowCalls: (Boolean) -> Unit,
) {
    val homeResources = LocalResources.current
    val isActive = SleepModePolicy.isSessionActiveAt(config, nowEpochMs)
    val isLocked = SleepModePolicy.isLockedAt(config, nowEpochMs)
    val reminderTime = LocalTime.of(config.reminderMinuteOfDay / 60, config.reminderMinuteOfDay % 60)
    val autoExitTime = LocalTime.of(config.autoExitMinuteOfDay / 60, config.autoExitMinuteOfDay % 60)
    val activeEndLabel = if (isActive) {
        Instant.ofEpochMilli(config.activeEndEpochMs)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("HH:mm"))
    } else {
        sleepTimeLabel(autoExitTime)
    }
    val lockRemainingLabel = if (isLocked) {
        formatSleepLockRemaining(config.lockEndTime - nowEpochMs)
    } else {
        null
    }

    val statusText = when {
        isActive -> homeResources.getString(R.string.sleep_mode_status_active, activeEndLabel)
        isLocked && lockRemainingLabel != null -> homeResources.getString(R.string.sleep_mode_status_locked, lockRemainingLabel)
        config.reminderEnabled -> homeResources.getString(R.string.sleep_mode_status_reminder_on, sleepTimeLabel(reminderTime))
        else -> homeResources.getString(R.string.sleep_mode_status_idle)
    }
    val statusBg = when {
        isActive -> palette.bedtimeContainer
        isLocked -> palette.manualContainer
        config.reminderEnabled -> palette.goalContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val statusFg = when {
        isActive -> palette.bedtime
        isLocked -> palette.manual
        config.reminderEnabled -> palette.goal
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(palette.bedtimeContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.DarkMode,
                            modifier = Modifier.size(17.dp),
                            tint = palette.bedtime,
                            contentDescription = null,
                        )
                    }
                    Text(
                        text = homeResources.getString(R.string.sleep_mode_card_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Surface(shape = CircleShape, color = statusBg) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = statusFg,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
            }

            if (SleepModePolicy.shouldShowCompletionEncouragement(config, nowEpochMs) &&
                storeFlow.collectAsState().value.enablePositiveReinforcement
            ) {
                Text(
                    text = homeResources.getString(R.string.sleep_mode_encouragement_done, config.sessionCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.bedtime,
                )
            }

            val editable = SleepModePolicy.canModifySchedule(config, nowEpochMs)
            TextSwitch(
                title = homeResources.getString(R.string.sleep_mode_config_allow_calls_switch),
                subtitle = homeResources.getString(R.string.sleep_mode_config_allow_calls_subtitle),
                checked = config.allowPhoneCalls,
                enabled = editable,
                paddingDisabled = true,
                onCheckedChange = onAllowCalls,
                onClick = if (editable) ({ onAllowCalls(!config.allowPhoneCalls) }) else null,
            )

            LiquidGlassButton(
                onClick = onStartClick,
                enabled = !isActive,
                modifier = Modifier.fillMaxWidth(),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.DarkMode,
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isActive) {
                        homeResources.getString(R.string.sleep_mode_active_btn, activeEndLabel)
                    } else {
                        homeResources.getString(R.string.sleep_mode_start_btn)
                    },
                )
            }
        }
    }
}

@Composable
internal fun SleepScheduleCard(
    config: SleepModeConfig,
    nowEpochMs: Long,
    palette: SleepVisualPalette,
    onConfigClick: () -> Unit,
    onLockClick: () -> Unit,
) {
    val homeResources = LocalResources.current
    val isActive = SleepModePolicy.isSessionActiveAt(config, nowEpochMs)
    val isLocked = SleepModePolicy.isLockedAt(config, nowEpochMs)
    val reminderTime = LocalTime.of(config.reminderMinuteOfDay / 60, config.reminderMinuteOfDay % 60)
    val autoExitTime = LocalTime.of(config.autoExitMinuteOfDay / 60, config.autoExitMinuteOfDay % 60)
    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = homeResources.getString(R.string.sleep_schedule_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SleepHeroMetricTile(
                    icon = PerfIcon.Notifications,
                    accent = palette.bedtime,
                    label = homeResources.getString(R.string.sleep_mode_tile_reminder),
                    value = if (config.reminderEnabled) {
                        sleepTimeLabel(reminderTime)
                    } else {
                        homeResources.getString(R.string.sleep_mode_tile_reminder_off)
                    },
                    subtitle = if (isLocked) {
                        homeResources.getString(R.string.sleep_mode_tile_locked_hint)
                    } else {
                        homeResources.getString(R.string.sleep_mode_tile_reminder_hint)
                    },
                    onClick = if (isActive) null else onConfigClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                SleepHeroMetricTile(
                    icon = PerfIcon.LightMode,
                    accent = palette.wake,
                    label = homeResources.getString(R.string.sleep_mode_tile_auto_exit),
                    value = sleepTimeLabel(autoExitTime),
                    subtitle = if (isLocked) {
                        homeResources.getString(R.string.sleep_mode_tile_locked_hint)
                    } else {
                        homeResources.getString(R.string.sleep_mode_tile_auto_exit_hint)
                    },
                    onClick = if (isActive) null else onConfigClick,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassTonalButton(
                    onClick = onConfigClick,
                    enabled = !isActive,
                    modifier = Modifier.weight(1f),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Schedule,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(homeResources.getString(R.string.sleep_mode_config_btn))
                }
                LiquidGlassTonalButton(
                    onClick = onLockClick,
                    modifier = Modifier.weight(1f),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Lock,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = if (isLocked) {
                            homeResources.getString(R.string.sleep_mode_extend_lock_btn)
                        } else {
                            homeResources.getString(R.string.sleep_mode_lock_btn)
                        },
                    )
                }
            }
        }
    }
}

@Composable
internal fun SleepModeConfigBottomSheet(
    config: SleepModeConfig,
    nowEpochMs: Long,
    palette: SleepVisualPalette,
    onDismiss: () -> Unit,
    onSave: (reminderEnabled: Boolean, reminderMinuteOfDay: Int, autoExitMinuteOfDay: Int) -> Unit,
) {
    val homeResources = LocalResources.current
    val context = LocalContext.current
    val view = LocalView.current
    val isLocked = SleepModePolicy.isLockedAt(config, nowEpochMs)

    var reminderEnabled by remember(config) { mutableStateOf(config.reminderEnabled) }
    var reminderTime by remember(config) {
        mutableStateOf(LocalTime.of(config.reminderMinuteOfDay / 60, config.reminderMinuteOfDay % 60))
    }
    var autoExitTime by remember(config) {
        mutableStateOf(LocalTime.of(config.autoExitMinuteOfDay / 60, config.autoExitMinuteOfDay % 60))
    }

    fun pickTime(initial: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
            initial.hour,
            initial.minute,
            true,
        ).show()
    }

    LiquidGlassModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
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
                        text = homeResources.getString(R.string.sleep_mode_config_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = homeResources.getString(R.string.sleep_mode_config_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onDismiss) {
                    Text(homeResources.getString(R.string.i18n_home_cancel))
                }
            }

            if (isLocked) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.manualContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.Lock,
                            modifier = Modifier.size(16.dp),
                            tint = palette.manual,
                            contentDescription = null,
                        )
                        Text(
                            text = homeResources.getString(
                                R.string.sleep_mode_config_locked_banner,
                                formatSleepLockRemaining(config.lockEndTime - nowEpochMs),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.manual,
                        )
                    }
                }
            }

            LiquidGlassGroupedCard {
                TextSwitch(
                    title = homeResources.getString(R.string.sleep_mode_config_reminder_switch),
                    checked = reminderEnabled,
                    onCheckedChange = { reminderEnabled = it },
                    enabled = !isLocked,
                    onClick = if (!isLocked) ({ reminderEnabled = !reminderEnabled }) else null,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SleepTimePickerTile(
                    icon = PerfIcon.Notifications,
                    accent = palette.bedtime,
                    accentContainer = palette.bedtimeContainer,
                    title = homeResources.getString(R.string.sleep_mode_config_reminder_time),
                    timeText = sleepTimeLabel(reminderTime),
                    enabled = !isLocked && reminderEnabled,
                    onPickTime = { pickTime(reminderTime) { reminderTime = it } },
                    onStepMinus = {
                        LiquidGlassHaptics.segmentTick(view)
                        reminderTime = reminderTime.minusMinutes(15)
                    },
                    onStepPlus = {
                        LiquidGlassHaptics.segmentTick(view)
                        reminderTime = reminderTime.plusMinutes(15)
                    },
                    modifier = Modifier.weight(1f),
                )
                SleepTimePickerTile(
                    icon = PerfIcon.LightMode,
                    accent = palette.wake,
                    accentContainer = palette.wakeContainer,
                    title = homeResources.getString(R.string.sleep_mode_config_auto_exit_time),
                    timeText = sleepTimeLabel(autoExitTime),
                    enabled = !isLocked,
                    onPickTime = { pickTime(autoExitTime) { autoExitTime = it } },
                    onStepMinus = {
                        LiquidGlassHaptics.segmentTick(view)
                        autoExitTime = autoExitTime.minusMinutes(15)
                    },
                    onStepPlus = {
                        LiquidGlassHaptics.segmentTick(view)
                        autoExitTime = autoExitTime.plusMinutes(15)
                    },
                    modifier = Modifier.weight(1f),
                )
            }

            LiquidGlassButton(
                onClick = {
                    onSave(
                        reminderEnabled,
                        reminderTime.hour * 60 + reminderTime.minute,
                        autoExitTime.hour * 60 + autoExitTime.minute,
                    )
                },
                enabled = !isLocked,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(homeResources.getString(R.string.sleep_mode_config_save))
            }
        }
    }
}

@Composable
internal fun SleepModeStartConfirmDialog(
    config: SleepModeConfig,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val homeResources = LocalResources.current
    val now = ZonedDateTime.now()
    val endEpochMs = rememberSaveable(config.autoExitMinuteOfDay) {
        SleepModePolicy.computeAutoExitEpochMs(now, config.autoExitMinuteOfDay)
    }
    val endLabel = Instant.ofEpochMilli(endEpochMs)
        .atZone(now.zone)
        .format(DateTimeFormatter.ofPattern("HH:mm"))
    val durationMinutes = ((endEpochMs - now.toInstant().toEpochMilli()) / 60_000L).coerceAtLeast(1L)
    val durationText = sleepDurationLabel(durationMinutes)
    val bodyText = if (config.allowPhoneCalls) {
        homeResources.getString(R.string.sleep_mode_start_confirm_body_calls, endLabel, durationText)
    } else {
        homeResources.getString(R.string.sleep_mode_start_confirm_body_full, endLabel, durationText)
    }

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(homeResources.getString(R.string.sleep_mode_start_confirm_title)) },
        text = { Text(text = bodyText, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            TextButton(onClick = { onConfirm(endEpochMs) }) {
                Text(homeResources.getString(R.string.sleep_mode_start_confirm_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_cancel))
            }
        },
    )
}

@Composable
internal fun SleepOverlayPermissionDialog(
    onDismiss: () -> Unit,
    onGrant: () -> Unit,
) {
    val homeResources = LocalResources.current
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(homeResources.getString(R.string.sleep_mode_overlay_permission_title)) },
        text = {
            Text(
                text = homeResources.getString(R.string.sleep_mode_overlay_permission_body),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onGrant) {
                Text(homeResources.getString(R.string.sleep_mode_overlay_permission_btn))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_cancel))
            }
        },
    )
}

@Composable
private fun formatSleepLockRemaining(remainingMs: Long): String =
    LockRemainingFormatter.formatRemaining(remainingMs)

@Composable
internal fun SleepMethodologyDialog(onDismiss: () -> Unit) {
    val homeResources = LocalResources.current
    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(homeResources.getString(R.string.sleep_methodology_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = homeResources.getString(R.string.sleep_methodology_p1),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = homeResources.getString(R.string.sleep_methodology_p2),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(
                    text = homeResources.getString(R.string.sleep_methodology_p3),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(homeResources.getString(R.string.i18n_home_methodology_close))
            }
        },
    )
}
