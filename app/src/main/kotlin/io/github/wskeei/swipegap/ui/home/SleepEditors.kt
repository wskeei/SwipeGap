package io.github.wskeei.swipegap.ui.home

import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.SleepEstimateSource
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassDestructiveButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import java.time.Instant
import java.time.LocalTime

@Composable
internal fun SleepTrackingAndGoalCard(
    state: SleepEstimateUiState,
    data: SleepScreenData,
    palette: SleepVisualPalette,
    onToggleTracking: (Boolean) -> Unit,
    onToggleMorning: (Boolean) -> Unit,
    onOpenGoal: () -> Unit,
) {
    val homeResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val isDark = io.github.wskeei.swipegap.ui.share.LocalDarkTheme.current
    val view = LocalView.current

    LiquidGlassGroupedCard {
        // Row 1: Sleep Goal (elevated first, compact tabular value pill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = !state.saving, role = Role.Button) {
                    LiquidGlassHaptics.softTap(view)
                    onOpenGoal()
                }
                .padding(horizontal = 15.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (data.goal.enabled) {
                            palette.goal.copy(alpha = if (isDark) 0.22f else 0.13f)
                        } else {
                            cs.surfaceContainerHighest.copy(alpha = 0.8f)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Schedule,
                    modifier = Modifier.size(18.dp),
                    tint = if (data.goal.enabled) palette.goal else cs.onSurfaceVariant,
                    contentDescription = null,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = homeResources.getString(R.string.sleep_goal_row_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (data.goal.enabled) {
                        data.summary.goalTargetSummaryText
                    } else {
                        homeResources.getString(R.string.sleep_goal_row_off)
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = if (data.goal.enabled) palette.goal else cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                modifier = Modifier.size(18.dp),
                tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                contentDescription = null,
            )
        }

        LiquidGlassInsetDivider(startIndent = 63.dp)

        // Row 2: Automatic Sleep Estimate switch
        val canToggle = !state.saving && !state.loading && (data.supportsAutomatic || data.trackingEnabled)
        val subtitle = when {
            !data.supportsAutomatic -> homeResources.getString(
                R.string.i18n_home_automatic_estimates_require_a_secure_screen_lock,
            )
            data.trackingEnabled -> homeResources.getString(R.string.sleep_tracking_active_subtitle)
            else -> homeResources.getString(R.string.sleep_tracking_off_subtitle)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = canToggle, role = Role.Switch) {
                    onToggleTracking(!data.trackingEnabled)
                }
                .padding(horizontal = 15.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (data.trackingEnabled) {
                            palette.bedtime.copy(alpha = if (isDark) 0.22f else 0.13f)
                        } else {
                            cs.surfaceContainerHighest.copy(alpha = 0.8f)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.AutoMode,
                    modifier = Modifier.size(18.dp),
                    tint = if (data.trackingEnabled) palette.bedtime else cs.onSurfaceVariant,
                    contentDescription = null,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = homeResources.getString(R.string.i18n_home_automatic_estimate),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            androidx.compose.material3.Switch(
                checked = data.trackingEnabled,
                onCheckedChange = onToggleTracking,
                enabled = canToggle,
            )
        }

        LiquidGlassInsetDivider(startIndent = 63.dp)

        // Row 3: Morning Wake Check-In (warm dawn bridge inside Night Sanctuary card)
        val canToggleMorning = !state.saving && !state.loading
        val morningEnabled = data.bundle.morningEnabled
        val dawnAccent = if (isDark) Color(0xFFF2AA3C) else Color(0xFFC8620B)
        var preview by remember { mutableStateOf(false) }
        if (preview) MorningWakePreview { preview = false }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = canToggleMorning, role = Role.Switch) {
                    LiquidGlassHaptics.toggle(view, !morningEnabled)
                    onToggleMorning(!morningEnabled)
                }
                .padding(horizontal = 15.dp, vertical = 12.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (morningEnabled) {
                            dawnAccent.copy(alpha = if (isDark) 0.22f else 0.13f)
                        } else {
                            cs.surfaceContainerHighest.copy(alpha = 0.8f)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.LightMode,
                    modifier = Modifier.size(18.dp),
                    tint = if (morningEnabled) dawnAccent else cs.onSurfaceVariant,
                    contentDescription = null,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = homeResources.getString(R.string.morning_check_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = homeResources.getString(R.string.morning_check_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    onClick = {
                        LiquidGlassHaptics.softTap(view)
                        preview = true
                    },
                    shape = CircleShape,
                    color = dawnAccent.copy(alpha = if (isDark) 0.16f else 0.10f),
                    border = androidx.compose.foundation.BorderStroke(
                        width = 0.65.dp,
                        color = dawnAccent.copy(alpha = if (isDark) 0.34f else 0.24f),
                    ),
                    modifier = Modifier.padding(top = 3.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.LightMode,
                            modifier = Modifier.size(12.dp),
                            tint = dawnAccent,
                            contentDescription = null,
                        )
                        Text(
                            text = homeResources.getString(R.string.morning_preview),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = dawnAccent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        PerfIcon(
                            imageVector = PerfIcon.KeyboardArrowRight,
                            modifier = Modifier.size(13.dp),
                            tint = dawnAccent.copy(alpha = 0.85f),
                            contentDescription = null,
                        )
                    }
                }
            }
            androidx.compose.material3.Switch(
                checked = morningEnabled,
                onCheckedChange = { next ->
                    LiquidGlassHaptics.toggle(view, next)
                    onToggleMorning(next)
                },
                enabled = canToggleMorning,
            )
        }
        if (state.trackingError) {
            Text(
                text = homeResources.getString(R.string.i18n_home_could_not_update_automatic_recording_try_again),
                style = MaterialTheme.typography.bodySmall,
                color = cs.error,
                modifier = Modifier.padding(start = 63.dp, end = 16.dp, bottom = 12.dp),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SleepRecordRow(
    row: SleepDayPresentation,
    palette: SleepVisualPalette,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val homeResources = LocalResources.current
    val source = row.day.source
    val badgeText = when (source) {
        SleepEstimateSource.AUTOMATIC -> homeResources.getString(R.string.sleep_record_badge_auto)
        SleepEstimateSource.MANUAL -> homeResources.getString(R.string.sleep_record_badge_manual)
        SleepEstimateSource.MISSING -> homeResources.getString(R.string.sleep_record_badge_missing)
    }
    val badgeBg = when (source) {
        SleepEstimateSource.AUTOMATIC -> palette.bedtimeContainer
        SleepEstimateSource.MANUAL -> palette.manualContainer
        SleepEstimateSource.MISSING -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val badgeFg = when (source) {
        SleepEstimateSource.AUTOMATIC -> palette.bedtime
        SleepEstimateSource.MANUAL -> palette.manual
        SleepEstimateSource.MISSING -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${row.dateLabel} · ${row.weekdayLabel}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(shape = CircleShape, color = badgeBg) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                    )
                }
                if (source == SleepEstimateSource.AUTOMATIC && row.day.nightWakeCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Text(
                            text = homeResources.getString(
                                R.string.sleep_record_night_wakes,
                                row.day.nightWakeCount,
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
                if (row.meetsGoal == true) {
                    PerfIcon(
                        imageVector = PerfIcon.Check,
                        modifier = Modifier.size(14.dp),
                        tint = palette.goal,
                        contentDescription = null,
                    )
                }
            }

            if (row.minutes != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.DarkMode,
                        modifier = Modifier.size(13.dp),
                        tint = palette.bedtime,
                        contentDescription = null,
                    )
                    Text(
                        text = row.bedtimeClockLabel ?: "--:--",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(palette.bedtime.copy(alpha = 0.7f), palette.wake.copy(alpha = 0.7f)),
                                ),
                            ),
                    )
                    PerfIcon(
                        imageVector = PerfIcon.LightMode,
                        modifier = Modifier.size(13.dp),
                        tint = palette.wake,
                        contentDescription = null,
                    )
                    Text(
                        text = row.wakeClockLabel ?: "--:--",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Text(
                    text = homeResources.getString(R.string.sleep_record_tap_to_add),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Column(horizontalAlignment = Alignment.End) {
            if (row.minutes != null) {
                Text(
                    text = sleepCompactDurationLabel(row.minutes),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        PerfIcon(
            imageVector = PerfIcon.KeyboardArrowRight,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            contentDescription = null,
        )
    }
}

@Composable
internal fun SleepCorrectionBottomSheet(
    draft: SleepCorrectionDraft,
    saving: Boolean,
    editError: String?,
    palette: SleepVisualPalette,
    onChange: ((SleepCorrectionDraft) -> SleepCorrectionDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onRestoreAutomatic: () -> Unit,
    onDelete: () -> Unit,
) {
    val homeResources = LocalResources.current
    val context = LocalContext.current
    val view = LocalView.current
    var confirmDelete by remember(draft.wakeDate) { mutableStateOf(false) }

    fun pickTime(initial: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
            initial.hour,
            initial.minute,
            true,
        ).show()
    }

    LiquidGlassModalBottomSheet(onDismissRequest = { if (!saving) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Sheet title & live duration preview pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "${sleepDayLabel(draft.wakeDate)} · ${sleepWeekdayLabel(draft.wakeDate)}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = draft.previewMinutes?.let {
                            homeResources.getString(
                                R.string.sleep_editor_preview_duration,
                                sleepDurationLabel(it),
                            )
                        } ?: homeResources.getString(R.string.sleep_editor_select_both_hint),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = if (draft.previewMinutes != null) palette.bedtime else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )
                }
                TextButton(onClick = onDismiss, enabled = !saving) {
                    Text(homeResources.getString(R.string.i18n_home_cancel))
                }
            }

            // Bedtime date selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = homeResources.getString(R.string.i18n_home_bedtime_date),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val dates = remember(draft.wakeDate) { listOf(draft.wakeDate.minusDays(1), draft.wakeDate) }
                LiquidGlassSegmentedControl(
                    items = dates,
                    selectedIndex = dates.indexOf(draft.bedtimeDate).coerceAtLeast(0),
                    labelProvider = { d ->
                        val tag = if (d == draft.wakeDate) {
                            homeResources.getString(R.string.sleep_editor_same_day)
                        } else {
                            homeResources.getString(R.string.sleep_editor_prev_day)
                        }
                        "$tag (${sleepDayLabel(d)})"
                    },
                    onSelect = { _, day -> if (!saving) onChange { it.copy(bedtimeDate = day) } },
                )
            }

            // Adaptive Apple-style tactile Bedtime & Wake time cards with ±15m steppers
            val pickerFontScale = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val bedtimePicker: @Composable (Modifier) -> Unit = { mod ->
                    SleepTimePickerTile(
                        icon = PerfIcon.DarkMode,
                        accent = palette.bedtime,
                        accentContainer = palette.bedtimeContainer,
                        title = homeResources.getString(R.string.i18n_home_bedtime),
                        timeText = draft.bedtime?.let(::sleepTimeLabel) ?: "--:--",
                        enabled = !saving,
                        onPickTime = {
                            pickTime(draft.bedtime ?: LocalTime.of(23, 0)) { newTime ->
                                onChange { it.copy(bedtime = newTime) }
                            }
                        },
                        onStepMinus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftBedtime(-15) }
                        },
                        onStepPlus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftBedtime(15) }
                        },
                        modifier = mod,
                    )
                }
                val wakePicker: @Composable (Modifier) -> Unit = { mod ->
                    SleepTimePickerTile(
                        icon = PerfIcon.LightMode,
                        accent = palette.wake,
                        accentContainer = palette.wakeContainer,
                        title = homeResources.getString(R.string.i18n_home_wake_time),
                        timeText = draft.wakeTime?.let(::sleepTimeLabel) ?: "--:--",
                        enabled = !saving,
                        onPickTime = {
                            val now = Instant.now().atZone(draft.zone)
                            val morning = LocalTime.of(7, 30)
                            val suggestion = if (draft.wakeDate == now.toLocalDate()) {
                                minOf(morning, now.toLocalTime())
                            } else {
                                morning
                            }
                            pickTime(draft.wakeTime ?: suggestion) { newTime ->
                                onChange { it.copy(wakeTime = newTime) }
                            }
                        },
                        onStepMinus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftWakeTime(-15) }
                        },
                        onStepPlus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftWakeTime(15) }
                        },
                        modifier = mod,
                    )
                }
                if (maxWidth < 300.dp || pickerFontScale >= 1.3f) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        bedtimePicker(Modifier.fillMaxWidth())
                        wakePicker(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        bedtimePicker(Modifier.weight(1f))
                        wakePicker(Modifier.weight(1f))
                    }
                }
            }

            if (editError != null) {
                Text(
                    text = editError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            LiquidGlassButton(
                onClick = onSave,
                enabled = !saving && draft.hasBothTimes,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(homeResources.getString(R.string.i18n_home_save_times))
            }

            if (draft.hasAutomaticBackup) {
                LiquidGlassTonalButton(
                    onClick = onRestoreAutomatic,
                    enabled = !saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(homeResources.getString(R.string.sleep_editor_restore_auto))
                }
            }

            if (draft.hasExistingRecord) {
                if (confirmDelete) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = homeResources.getString(R.string.sleep_editor_delete_confirm_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LiquidGlassTonalButton(
                                    onClick = { confirmDelete = false },
                                    enabled = !saving,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(homeResources.getString(R.string.i18n_home_cancel))
                                }
                                LiquidGlassDestructiveButton(
                                    onClick = onDelete,
                                    enabled = !saving,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(homeResources.getString(R.string.sleep_editor_delete_confirm_btn))
                                }
                            }
                        }
                    }
                } else {
                    TextButton(
                        onClick = { confirmDelete = true },
                        enabled = !saving,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        Text(
                            text = homeResources.getString(R.string.sleep_editor_delete_record),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SleepGoalBottomSheet(
    draft: SleepGoalDraft,
    saving: Boolean,
    error: String?,
    palette: SleepVisualPalette,
    onChange: ((SleepGoalDraft) -> SleepGoalDraft) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val homeResources = LocalResources.current
    val context = LocalContext.current
    val view = LocalView.current

    fun pickTime(initial: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(
            context,
            { _, hour, minute -> onPicked(LocalTime.of(hour, minute)) },
            initial.hour,
            initial.minute,
            true,
        ).show()
    }

    LiquidGlassModalBottomSheet(onDismissRequest = { if (!saving) onDismiss() }) {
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
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = homeResources.getString(R.string.sleep_goal_sheet_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = homeResources.getString(
                            R.string.sleep_goal_target_duration,
                            sleepDurationLabel(draft.durationMinutes.toLong()),
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = palette.goal,
                        fontWeight = FontWeight.Medium,
                    )
                }
                TextButton(onClick = onDismiss, enabled = !saving) {
                    Text(homeResources.getString(R.string.i18n_home_cancel))
                }
            }

            LiquidGlassGroupedCard {
                TextSwitch(
                    title = homeResources.getString(R.string.sleep_goal_enable_switch),
                    checked = draft.enabled,
                    onCheckedChange = { checked -> onChange { it.copy(enabled = checked) } },
                    enabled = !saving,
                    onClick = if (!saving) ({ onChange { it.copy(enabled = !it.enabled) } }) else null,
                )
            }

            val goalPickerFontScale = LocalDensity.current.fontScale
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val goalBedtimePicker: @Composable (Modifier) -> Unit = { mod ->
                    SleepTimePickerTile(
                        icon = PerfIcon.DarkMode,
                        accent = palette.bedtime,
                        accentContainer = palette.bedtimeContainer,
                        title = homeResources.getString(R.string.sleep_goal_target_bedtime),
                        timeText = sleepTimeLabel(draft.targetBedtime),
                        enabled = !saving,
                        onPickTime = {
                            pickTime(draft.targetBedtime) { newTime ->
                                onChange { it.copy(targetBedtime = newTime) }
                            }
                        },
                        onStepMinus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftBedtime(-15) }
                        },
                        onStepPlus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftBedtime(15) }
                        },
                        modifier = mod,
                    )
                }
                val goalWakePicker: @Composable (Modifier) -> Unit = { mod ->
                    SleepTimePickerTile(
                        icon = PerfIcon.LightMode,
                        accent = palette.wake,
                        accentContainer = palette.wakeContainer,
                        title = homeResources.getString(R.string.sleep_goal_target_wake),
                        timeText = sleepTimeLabel(draft.targetWake),
                        enabled = !saving,
                        onPickTime = {
                            pickTime(draft.targetWake) { newTime ->
                                onChange { it.copy(targetWake = newTime) }
                            }
                        },
                        onStepMinus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftWake(-15) }
                        },
                        onStepPlus = {
                            LiquidGlassHaptics.segmentTick(view)
                            onChange { it.shiftWake(15) }
                        },
                        modifier = mod,
                    )
                }
                if (maxWidth < 300.dp || goalPickerFontScale >= 1.3f) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        goalBedtimePicker(Modifier.fillMaxWidth())
                        goalWakePicker(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        goalBedtimePicker(Modifier.weight(1f))
                        goalWakePicker(Modifier.weight(1f))
                    }
                }
            }

            Text(
                text = homeResources.getString(R.string.sleep_goal_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (error != null) {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            LiquidGlassButton(
                onClick = onSave,
                enabled = !saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(homeResources.getString(R.string.sleep_goal_save))
            }
        }
    }
}

@Composable
internal fun SleepTimePickerTile(
    icon: ImageVector,
    accent: Color,
    accentContainer: Color,
    title: String,
    timeText: String,
    enabled: Boolean,
    onPickTime: () -> Unit,
    onStepMinus: () -> Unit,
    onStepPlus: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val homeResources = LocalResources.current
    Surface(
        modifier = modifier.alpha(if (enabled) 1f else 0.45f),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = enabled, role = Role.Button, onClick = onPickTime)
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(accentContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        PerfIcon(
                            imageVector = icon,
                            modifier = Modifier.size(12.dp),
                            tint = accent,
                            contentDescription = null,
                        )
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TimeStepperPill(
                    label = homeResources.getString(R.string.sleep_editor_minus_15m),
                    enabled = enabled,
                    onClick = onStepMinus,
                    modifier = Modifier.weight(1f),
                )
                TimeStepperPill(
                    label = homeResources.getString(R.string.sleep_editor_plus_15m),
                    enabled = enabled,
                    onClick = onStepPlus,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun TimeStepperPill(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = CircleShape,
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
