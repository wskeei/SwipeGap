package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassButtonHaptic
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningContainer
import io.github.wskeei.swipegap.util.LockRemainingFormatter
import io.github.wskeei.swipegap.util.UsageGuardPolicy
import io.github.wskeei.swipegap.util.format

// --- Data Models for Sheet Targets ---

data class LockTarget(
    val type: Int,
    val subsId: Long,
    val appId: String?,
    val groupKey: Int?,
    val name: String,
    val currentEndTime: Long = 0
)

data class RuleUsageRequestTarget(
    val subsId: Long,
    val appId: String?,
    val groupKey: Int?,
    val groupName: String,
    val config: RuleUsageRequestConfig?,
    val isLocked: Boolean = false,
    val initialEnabled: Boolean = false,
)

// --- Composable Components ---

@Composable
fun RuleUsageRequestSheet(
    target: RuleUsageRequestTarget,
    onConfirm: (enabled: Boolean, grantMode: Int, dailyMaxRequests: Int?, dailyMaxMinutes: Int?) -> Unit,
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val initialEnabled = target.config?.enabled ?: target.initialEnabled
    var enabled by remember(target) { mutableStateOf(initialEnabled) }
    var grantMode by remember(target) {
        mutableStateOf(target.config?.grantMode ?: UsageGuardPolicy.GRANT_MODE_FOLLOW_DEFAULT)
    }
    var maxRequestsText by remember(target) {
        mutableStateOf(target.config?.dailyMaxRequests?.toString().orEmpty())
    }
    var maxMinutesText by remember(target) {
        mutableStateOf(target.config?.dailyMaxMinutes?.toString().orEmpty())
    }

    val isBatch = target.groupKey == null
    val (warnBg, warnFg) = overlaySemanticWarningContainer()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (isBatch) {
                    pageResources.getString(R.string.i18n_pages_rule_request_sheet_batch_title)
                } else {
                    pageResources.getString(R.string.i18n_pages_rule_request_sheet_title)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = target.groupName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (target.isLocked) {
            OverlayStatusPill(
                text = pageResources.getString(R.string.i18n_pages_rule_request_locked_warning),
                containerColor = warnBg,
                contentColor = warnFg,
                leadingIcon = PerfIcon.Lock,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_rule_request_enable),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_rule_request_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // When locked, cannot turn temporary usage request ON (weakening an exit rule),
            // while turning it OFF (stricter) stays allowed.
            val canToggleSwitch = !target.isLocked || initialEnabled
            PerfSwitch(
                checked = enabled,
                onCheckedChange = { requested ->
                    if (!target.isLocked || !requested) {
                        enabled = requested
                    }
                },
                enabled = canToggleSwitch,
            )
        }

        AnimatedVisibility(
            visible = enabled,
            enter = expandVertically(),
            exit = shrinkVertically(),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_rule_request_grant_mode),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    val modeOptions = listOf(
                        UsageGuardPolicy.GRANT_MODE_FOLLOW_DEFAULT to pageResources.getString(R.string.i18n_pages_rule_request_follow_default),
                        UsageGuardPolicy.GRANT_MODE_STRICT to pageResources.getString(R.string.i18n_pages_strict_mode),
                        UsageGuardPolicy.GRANT_MODE_RESUMABLE to pageResources.getString(R.string.i18n_pages_standard_mode),
                    )
                    val selectedIndex = modeOptions.indexOfFirst { it.first == grantMode }.coerceAtLeast(0)
                    LiquidGlassSegmentedControl(
                        items = modeOptions,
                        selectedIndex = selectedIndex,
                        labelProvider = { it.second },
                        onSelect = { _, (mode, _) -> grantMode = mode },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_usage_quota_default_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_rule_request_quota_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LiquidGlassTextField(
                            value = maxRequestsText,
                            onValueChange = { value ->
                                if (value.all(Char::isDigit) && value.length <= 4) {
                                    maxRequestsText = value
                                }
                            },
                            label = { Text(pageResources.getString(R.string.i18n_pages_usage_quota_max_requests)) },
                            placeholder = { Text(pageResources.getString(R.string.i18n_pages_usage_quota_unlimited)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        LiquidGlassTextField(
                            value = maxMinutesText,
                            onValueChange = { value ->
                                if (value.all(Char::isDigit) && value.length <= 4) {
                                    maxMinutesText = value
                                }
                            },
                            label = { Text(pageResources.getString(R.string.i18n_pages_usage_quota_max_minutes)) },
                            placeholder = { Text(pageResources.getString(R.string.i18n_pages_usage_quota_unlimited)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        LiquidGlassButton(
            onClick = {
                onConfirm(
                    enabled,
                    grantMode,
                    maxRequestsText.toIntOrNull()?.takeIf { it > 0 },
                    maxMinutesText.toIntOrNull()?.takeIf { it > 0 },
                )
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(pageResources.getString(R.string.i18n_pages_save_settings))
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
@android.annotation.SuppressLint("NonObservableLocale")
internal fun LockDurationSheet(
    targetName: String,
    currentEndTime: Long,
    lockState: BlockerLockState,
    onConfirm: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val isLocked = currentEndTime > System.currentTimeMillis()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .navigationBarsPadding()
            .padding(24.dp)
    ) {
        Text(
            text = if (isLocked) pageResources.getString(R.string.i18n_pages_extend_lock_be65ae, targetName) else pageResources.getString(R.string.i18n_pages_lock_0d0bb9, targetName),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        if (isLocked) {
            val date = java.util.Date(currentEndTime)
            val formatter = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
            Text(
                text = pageResources.getString(R.string.i18n_pages_locked_until_37191d, formatter.format(date)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        Text(
            text = if (isLocked) pageResources.getString(R.string.i18n_pages_choose_an_extension_rules_cannot_be) else pageResources.getString(R.string.i18n_pages_rules_cannot_be_turned_off_while),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 24.dp)
        )

        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val options = listOf(
                    480 to pageResources.getString(R.string.i18n_pages_8_hours),
                    1440 to pageResources.getString(R.string.i18n_pages_1_day),
                    4320 to pageResources.getString(R.string.i18n_pages_3_days)
                )
                options.forEach { (duration, label) ->
                    TextButton(
                        onClick = {
                            lockState.selectedLockDuration = duration
                            lockState.isCustomLockDuration = false
                        },
                        modifier = Modifier.weight(1f),
                        border = if (!lockState.isCustomLockDuration && lockState.selectedLockDuration == duration)
                            androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                            else null
                    ) {
                        Text(
                            text = label,
                            color = if (!lockState.isCustomLockDuration && lockState.selectedLockDuration == duration)
                                MaterialTheme.colorScheme.primary
                            else
                                MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                TextButton(
                    onClick = { lockState.isCustomLockDuration = true },
                    border = if (lockState.isCustomLockDuration)
                        androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                    else null,
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_custom),
                        color = if (lockState.isCustomLockDuration)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurface,
                    )
                }
                if (lockState.isCustomLockDuration) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        LiquidGlassTextField(
                            value = lockState.customLockDaysText,
                            onValueChange = { newValue ->
                                if (newValue.all { it.isDigit() }) {
                                    lockState.customLockDaysText = newValue
                                }
                            },
                            label = { Text(pageResources.getString(R.string.i18n_pages_days)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                        LiquidGlassTextField(
                            value = lockState.customLockHoursText,
                            onValueChange = { newValue ->
                                if (newValue.all { it.isDigit() }) {
                                    lockState.customLockHoursText = newValue
                                }
                            },
                            label = { Text(pageResources.getString(R.string.i18n_pages_hours)) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(32.dp))
        LiquidGlassButton(
            onClick = onConfirm,
            hapticStyle = LiquidGlassButtonHaptic.LOCK_ENGAGE,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isLocked) pageResources.getString(R.string.i18n_pages_confirm_extension) else pageResources.getString(R.string.i18n_pages_confirm_lock_3718c6))
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

internal fun formatRemainingTime(millis: Long): String {
    if (millis <= 0L) return pagesText(R.string.i18n_pages_ended)
    return LockRemainingFormatter.formatRemaining(millis)
}
