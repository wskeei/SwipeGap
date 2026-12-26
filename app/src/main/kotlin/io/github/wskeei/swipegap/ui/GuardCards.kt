package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.GuardAbsoluteDeadline
import io.github.wskeei.swipegap.util.AccessibilityGuardControlPolicy
import io.github.wskeei.swipegap.util.AutoReenablePolicy
import io.github.wskeei.swipegap.util.UsageGuardLockPolicy
import io.github.wskeei.swipegap.util.format
import java.time.Instant
import java.time.ZoneOffset
import java.time.ZoneId

internal fun formatAccessibilityGuardLockDeadline(lockEndTime: Long): String =
    Instant.ofEpochMilli(lockEndTime)
        .atZone(ZoneId.systemDefault())
        .format(accessibilityGuardLockDateTimeFormatter)

@Composable
private fun formatAccessibilityGuardLockActiveText(lockEndTime: Long, nowMs: Long): String {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val formattedEnd = formatAccessibilityGuardLockDeadline(lockEndTime)
    val remaining = formatRemainingTime((lockEndTime - nowMs).coerceAtLeast(0L))
    return pageResources.getString(R.string.i18n_pages_usage_lock_active_until, formattedEnd, remaining)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun AccessibilityGuardLockSheet(
    currentEndTime: Long,
    nowMs: Long,
    submitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val alreadyLocked = AccessibilityGuardControlPolicy.isSelfLocked(currentEndTime, nowMs)
    var selectedPreset by remember(currentEndTime) {
        mutableStateOf(
            if (alreadyLocked) UsageGuardLockPolicy.LockPreset.ONE_WEEK
            else UsageGuardLockPolicy.LockPreset.TODAY_END,
        )
    }
    var exact by remember(currentEndTime) { mutableStateOf(false) }
    val zone = ZoneId.systemDefault()
    var dateText by remember { mutableStateOf("") }
    var timeText by remember { mutableStateOf("") }
    var choiceOffset by remember(dateText, timeText, zone) { mutableStateOf<ZoneOffset?>(null) }
    val exactResult = remember(dateText, timeText, zone, choiceOffset, nowMs, currentEndTime) {
        GuardAbsoluteDeadline.resolve(dateText, timeText, zone, choiceOffset, nowMs, currentEndTime)
    }
    var customDaysText by remember(currentEndTime) { mutableStateOf("") }
    var customHoursText by remember(currentEndTime) { mutableStateOf("") }

    val customDays = customDaysText.toIntOrNull() ?: 0
    val customHours = customHoursText.toIntOrNull() ?: 0
    val previewEndTime = if (exact) exactResult.deadline else AccessibilityGuardControlPolicy.computeLockEndTime(
        preset = selectedPreset,
        currentLockEndTime = currentEndTime,
        nowEpochMs = nowMs,
        customDays = customDays,
        customHours = customHours,
    )

    val title = if (alreadyLocked) {
        pageResources.getString(R.string.i18n_pages_accessibility_guard_lock_sheet_extend_title)
    } else {
        pageResources.getString(R.string.i18n_pages_accessibility_guard_lock_sheet_title)
    }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (alreadyLocked) {
                    Text(
                        text = formatAccessibilityGuardLockActiveText(currentEndTime, nowMs),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = overlaySemanticWarningColor(),
                    )
                }
                Text(
                    text = pageResources.getString(R.string.i18n_pages_accessibility_guard_lock_sheet_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_choose_duration),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val presets = listOf(
                        UsageGuardLockPolicy.LockPreset.TODAY_END to pageResources.getString(R.string.i18n_pages_usage_lock_preset_today),
                        UsageGuardLockPolicy.LockPreset.ONE_WEEK to pageResources.getString(R.string.i18n_pages_usage_lock_preset_week),
                        UsageGuardLockPolicy.LockPreset.ONE_MONTH to pageResources.getString(R.string.i18n_pages_usage_lock_preset_month),
                        UsageGuardLockPolicy.LockPreset.CUSTOM to pageResources.getString(R.string.i18n_pages_custom),
                    )
                    presets.forEach { (preset, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = !exact && selectedPreset == preset,
                            onClick = { exact = false; selectedPreset = preset },
                        )
                    }
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.guard_lock_exact),
                        selected = exact,
                        onClick = { exact = true },
                    )
                }
            }

            if (exact) {
                val context = LocalContext.current
                val localNow = Instant.ofEpochMilli(nowMs).atZone(zone)
                val pickerDate = runCatching { java.time.LocalDate.parse(dateText) }.getOrNull() ?: localNow.toLocalDate()
                val pickerTime = runCatching { java.time.LocalTime.parse(timeText) }.getOrNull() ?: localNow.toLocalTime()
                Text(pageResources.getString(R.string.guard_lock_exact_zone, zone.id))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        android.app.DatePickerDialog(context, { _, year, month, day ->
                            dateText = java.time.LocalDate.of(year, month + 1, day).toString()
                        }, pickerDate.year.coerceIn(1900, 2100), pickerDate.monthValue - 1, pickerDate.dayOfMonth).show()
                    }) { Text(pageResources.getString(R.string.guard_lock_pick_date)) }
                    TextButton(onClick = {
                        android.app.TimePickerDialog(context, { _, hour, minute ->
                            timeText = "%02d:%02d".format(java.util.Locale.ROOT, hour, minute)
                        }, pickerTime.hour, pickerTime.minute, true).show()
                    }) { Text(pageResources.getString(R.string.guard_lock_pick_time)) }
                }
                LiquidGlassTextField(
                    value = dateText, onValueChange = { dateText = it },
                    label = { Text(pageResources.getString(R.string.guard_lock_date)) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                )
                LiquidGlassTextField(
                    value = timeText, onValueChange = { timeText = it },
                    label = { Text(pageResources.getString(R.string.guard_lock_time)) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                )
                if (exactResult.choices.size > 1) {
                    Text(pageResources.getString(R.string.guard_lock_ambiguous_time))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        exactResult.choices.forEach { choice ->
                            LiquidGlassChip(label = "UTC${choice.offset.id}", selected = choiceOffset == choice.offset,
                                onClick = { choiceOffset = choice.offset })
                        }
                    }
                }
                if (dateText.isNotBlank() && timeText.isNotBlank()) {
                    val error = when (exactResult.problem) {
                        GuardAbsoluteDeadline.Problem.INVALID -> R.string.guard_lock_invalid_time
                        GuardAbsoluteDeadline.Problem.GAP -> R.string.guard_lock_gap
                        GuardAbsoluteDeadline.Problem.NOT_FUTURE -> R.string.guard_lock_past
                        GuardAbsoluteDeadline.Problem.NOT_LATER -> R.string.guard_lock_not_later
                        GuardAbsoluteDeadline.Problem.AMBIGUOUS, null -> null
                    }
                    if (error != null) Text(pageResources.getString(error), color = MaterialTheme.colorScheme.error)
                }
            }

            if (!exact && selectedPreset == UsageGuardLockPolicy.LockPreset.CUSTOM) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    LiquidGlassTextField(
                        value = customDaysText,
                        onValueChange = { value ->
                            if (value.all(Char::isDigit) && value.length <= 3) customDaysText = value
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_days)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                    LiquidGlassTextField(
                        value = customHoursText,
                        onValueChange = { value ->
                            if (value.all(Char::isDigit) && value.length <= 3) customHoursText = value
                        },
                        label = { Text(pageResources.getString(R.string.i18n_pages_hours)) },
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                    )
                }
            }

            previewEndTime?.let { deadline ->
                val formatted = formatAccessibilityGuardLockDeadline(deadline)
                OverlayInsetPanel(padding = 12.dp) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_usage_lock_preview, formatted),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.Medium,
                            fontFeatureSettings = "tnum",
                        ),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            LiquidGlassButton(
                enabled = !submitting && previewEndTime != null,
                onClick = { previewEndTime?.let(onConfirm) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    if (alreadyLocked) {
                        pageResources.getString(R.string.i18n_pages_usage_lock_extend_action)
                    } else {
                        pageResources.getString(R.string.i18n_pages_confirm_lock)
                    },
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun AccessibilityGuardCard(
    enabled: Boolean,
    armed: Boolean,
    lockEndTime: Long = 0L,
    nowMs: Long = System.currentTimeMillis(),
    onCheckedChange: (Boolean) -> Unit,
    onLockClick: () -> Unit = {},
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val isLocked = AccessibilityGuardControlPolicy.isSelfLocked(lockEndTime, nowMs)
    val cs = MaterialTheme.colorScheme
    val accentBorder = if (isLocked) overlaySemanticWarningColor().copy(alpha = 0.55f) else null

    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.VerifiedUser,
                    tint = if (enabled) {
                        cs.primary
                    } else {
                        cs.onSurfaceVariant
                    },
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_accessibility_guard),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = when {
                            enabled -> pageResources.getString(R.string.i18n_pages_starts_a_countdown_when_accessibility_is)
                            armed -> pageResources.getString(R.string.i18n_pages_temporarily_off_automatic_re_enabling_will)
                            else -> pageResources.getString(R.string.i18n_pages_alerts_immediately_when_accessibility_is_off)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) {
                            cs.primary
                        } else {
                            cs.onSurfaceVariant
                        },
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onCheckedChange,
                )
            }

            OverlayInsetPanel(
                padding = 12.dp,
                accentBorderColor = accentBorder,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PerfIcon(
                        imageVector = if (isLocked) PerfIcon.Lock else PerfIcon.History,
                        contentDescription = null,
                        tint = if (isLocked) overlaySemanticWarningColor() else cs.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_accessibility_guard_lock_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = if (isLocked) {
                                formatAccessibilityGuardLockActiveText(lockEndTime, nowMs)
                            } else {
                                pageResources.getString(R.string.i18n_pages_accessibility_guard_lock_unlocked_hint)
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = if (isLocked) overlaySemanticWarningColor() else cs.onSurfaceVariant,
                        )
                    }
                    LiquidGlassTonalButton(
                        onClick = onLockClick,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    ) {
                        Text(
                            if (isLocked) {
                                pageResources.getString(R.string.i18n_pages_usage_lock_extend_action)
                            } else {
                                pageResources.getString(R.string.i18n_pages_accessibility_guard_lock_action)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AutoReenableGuardCard(
    intervalMinutes: Int,
    changedAt: Long,
    nextEnforceAt: Long,
    dailyDisableLimit: Int,
    dailyDisableUsed: Int,
    dailyDisableDayStartAt: Long,
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val autoReenableUiState = FocusLockVm.evaluateAutoReenableUiState(
        intervalMinutes = intervalMinutes,
        lastChangedAt = changedAt,
        scheduledNextEnforceAt = nextEnforceAt,
        dailyDisableLimit = dailyDisableLimit,
        dailyDisableUsed = dailyDisableUsed,
        dailyDisableDayStartAt = dailyDisableDayStartAt,
        now = System.currentTimeMillis()
    )
    val nextEditableText = if (autoReenableUiState.canEditInterval) pageResources.getString(R.string.i18n_pages_available_now) else autoReenableUiState.nextEditableAt.format("MM-dd HH:mm")
    val nextEnforceText = autoReenableUiState.nextEnforceAt.format("MM-dd HH:mm:ss")
    val nextDailyResetText = autoReenableUiState.nextDailyResetAt.format("MM-dd HH:mm")

    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = pageResources.getString(R.string.i18n_pages_automatic_re_enabling),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_always_on_restores_rules_usage_requests),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_check_interval, AutoReenablePolicy.intervalLabel(intervalMinutes)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_next_change, nextEditableText),
                style = MaterialTheme.typography.bodySmall,
                color = if (!autoReenableUiState.canEditInterval) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_next_automatic_check, nextEnforceText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_turn_offs_today_remaining, autoReenableUiState.dailyDisableUsed.toString(), autoReenableUiState.dailyDisableLimit.toString(), autoReenableUiState.dailyDisableRemaining.toString()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = pageResources.getString(R.string.i18n_pages_next_limit_reset, nextDailyResetText),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun UrlBlockerCard(
    enabled: Boolean,
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = PerfIcon.Block,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_url_blocking),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (enabled) pageResources.getString(R.string.i18n_pages_enabled) else pageResources.getString(R.string.i18n_pages_off),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun FocusModeCard(
    isActive: Boolean,
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = PerfIcon.Mindful,
                tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_focus_mode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (isActive) pageResources.getString(R.string.i18n_pages_in_progress) else pageResources.getString(R.string.i18n_pages_not_started),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AppBlockerCard(
    enabledRuleCount: Int,
    enabledGroupCount: Int,
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = PerfIcon.Block,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_app_blocking),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (enabledRuleCount == 0) {
                        pageResources.getString(R.string.i18n_pages_not_active_yet_add_a_time)
                    } else {
                        pageResources.getString(R.string.i18n_pages_app_groups_enabled_rules, enabledGroupCount.toString(), enabledRuleCount.toString())
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun UsageGuardCard(
    enabled: Boolean,
    scopeMode: Int,
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = PerfIcon.Mindful,
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_usage_requests),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = if (enabled) {
                        val scopeText = if (scopeMode == 0) pageResources.getString(R.string.i18n_pages_selected_apps_only) else pageResources.getString(R.string.i18n_pages_all_apps)
                        pageResources.getString(R.string.i18n_pages_give_a_reason_and_request_time, scopeText)
                    } else {
                        pageResources.getString(R.string.i18n_pages_off)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AppInstallMonitorCard(
    onClick: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clickable { onClick() },
    ) {
        Row(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PerfIcon(
                imageVector = PerfIcon.Download,
                tint = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_app_install_monitoring),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_track_install_history_for_distracting_apps),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PerfIcon(
                imageVector = PerfIcon.KeyboardArrowRight,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
