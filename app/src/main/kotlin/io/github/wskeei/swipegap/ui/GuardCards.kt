package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassButtonHaptic
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.util.GuardAbsoluteDeadline
import io.github.wskeei.swipegap.util.AccessibilityGuardControlPolicy
import io.github.wskeei.swipegap.util.UsageGuardLockPolicy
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
                hapticStyle = LiquidGlassButtonHaptic.LOCK_ENGAGE,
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
