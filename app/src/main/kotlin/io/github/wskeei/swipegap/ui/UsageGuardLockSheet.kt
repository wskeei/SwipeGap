package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassButtonHaptic
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningColor
import io.github.wskeei.swipegap.util.UsageGuardLockPolicy
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun UsageGuardLockSheet(
    target: UsageGuardLockTarget,
    nowMs: Long,
    onDismiss: () -> Unit,
    onConfirm: (preset: UsageGuardLockPolicy.LockPreset, customDays: Int, customHours: Int) -> Unit,
) {
    val pageResources = LocalResources.current
    val currentEndTime = when (target) {
        is UsageGuardLockTarget.Global -> target.currentEndTime
        is UsageGuardLockTarget.App -> target.currentEndTime
    }
    val alreadyLocked = UsageGuardLockPolicy.isLocked(currentEndTime, nowMs)
    var selectedPreset by remember(target) {
        mutableStateOf(
            if (alreadyLocked) UsageGuardLockPolicy.LockPreset.ONE_WEEK
            else UsageGuardLockPolicy.LockPreset.TODAY_END,
        )
    }
    var customDaysText by remember(target) { mutableStateOf("") }
    var customHoursText by remember(target) { mutableStateOf("") }

    val customDays = customDaysText.toIntOrNull() ?: 0
    val customHours = customHoursText.toIntOrNull() ?: 0
    val previewEndTime = UsageGuardLockPolicy.computeLockEndTime(
        preset = selectedPreset,
        currentLockEndTime = currentEndTime,
        nowEpochMs = nowMs,
        customDays = customDays,
        customHours = customHours,
    )

    val title = when (target) {
        is UsageGuardLockTarget.Global -> if (alreadyLocked) {
            pageResources.getString(R.string.i18n_pages_usage_lock_sheet_extend_title)
        } else {
            pageResources.getString(R.string.i18n_pages_usage_lock_sheet_title)
        }
        is UsageGuardLockTarget.App -> pageResources.getString(
            R.string.i18n_pages_usage_lock_sheet_app_title,
            target.appName,
        )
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
                        text = formatLockActiveText(currentEndTime, nowMs),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                        color = overlaySemanticWarningColor(),
                    )
                }
                Text(
                    text = pageResources.getString(R.string.i18n_pages_usage_lock_sheet_desc),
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
                            selected = selectedPreset == preset,
                            onClick = { selectedPreset = preset },
                        )
                    }
                }
            }

            if (selectedPreset == UsageGuardLockPolicy.LockPreset.CUSTOM) {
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
                val formatted = Instant.ofEpochMilli(deadline)
                    .atZone(ZoneId.systemDefault())
                    .format(usageGuardLockDateTimeFormatter)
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
                enabled = previewEndTime != null,
                hapticStyle = LiquidGlassButtonHaptic.LOCK_ENGAGE,
                onClick = { onConfirm(selectedPreset, customDays, customHours) },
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
