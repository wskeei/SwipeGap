package io.github.wskeei.swipegap.ui

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.parseTimeOrNull
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassButtonHaptic
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfCheckbox
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfSwitch
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.util.LockRemainingFormatter
import io.github.wskeei.swipegap.util.appInfoMapFlow
import java.util.Locale

private val FocusDurationPresetsMinutes = listOf(25, 45, 60, 90)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun QuickStartSheet(
    vm: FocusModeVm,
    onDismiss: () -> Unit,
    onShowWhitelistPicker: () -> Unit,
    onStart: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val palette = rememberFocusSanctuaryPalette()
    val apps by appInfoMapFlow.collectAsState()

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_start_focusing_now),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = onDismiss) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            }

            // Duration Card with tactile preset capsules + fine hours/minutes fields
            FocusDurationCard(
                hours = vm.manualHours,
                minutes = vm.manualMinutes,
                totalMinutes = vm.totalDurationMinutes,
                palette = palette,
                onChangeHours = { vm.manualHours = it },
                onChangeMinutes = { vm.manualMinutes = it },
                onSelectPreset = { total ->
                    vm.manualHours = total / 60
                    vm.manualMinutes = total % 60
                },
            )

            // Whitelist Card
            FocusWhitelistSectionCard(
                packages = vm.manualWhitelistApps,
                appNames = apps.mapValues { it.value.name },
                palette = palette,
                onPick = onShowWhitelistPicker,
                onRemove = { vm.removeFromManualWhitelist(it) },
            )

            // Intercept Message
            LiquidGlassTextField(
                value = vm.manualMessage,
                onValueChange = { vm.manualMessage = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_blocking_message)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            // Lock Option Card
            FocusLockToggleCard(
                checked = vm.manualIsLocked,
                palette = palette,
                onCheckedChange = { vm.manualIsLocked = it },
            )

            // Primary Start CTA
            LiquidGlassButton(
                enabled = vm.totalDurationMinutes >= 5,
                onClick = onStart,
                containerColor = palette.primaryButton,
                contentColor = Color.White,
                modifier = Modifier.fillMaxWidth(),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Mindful,
                    modifier = Modifier.size(18.dp),
                    contentDescription = null,
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_start_focus_session),
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun RuleEditorSheet(
    vm: FocusModeVm,
    onDismiss: () -> Unit,
    onShowWhitelistPicker: () -> Unit,
    onSave: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val context = LocalContext.current
    val view = LocalView.current
    val palette = rememberFocusSanctuaryPalette()
    val apps by appInfoMapFlow.collectAsState()

    val ruleTypes = remember {
        listOf(FocusRule.RULE_TYPE_QUICK_START, FocusRule.RULE_TYPE_SCHEDULED)
    }
    val selectedTypeIndex = if (vm.ruleType == FocusRule.RULE_TYPE_QUICK_START) 0 else 1

    val validationErrorRes = focusRuleError(
        name = vm.ruleName,
        type = vm.ruleType,
        duration = vm.ruleTotalDurationMinutes,
        start = vm.ruleStartTime,
        end = vm.ruleEndTime,
        days = vm.ruleDaysOfWeek,
    )

    fun pickClock(current: String, onPicked: (String) -> Unit) {
        val parsed = parseTimeOrNull(current)
        TimePickerDialog(
            context,
            { _, hour, minute ->
                onPicked(String.format(Locale.US, "%02d:%02d", hour, minute))
            },
            parsed?.hour ?: 22,
            parsed?.minute ?: 0,
            true,
        ).show()
    }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = pageResources.getString(
                        if (vm.editingRule != null) R.string.i18n_pages_edit_rule else R.string.i18n_pages_add_rule,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                TextButton(onClick = onDismiss) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            }

            // Rule Type Segmented Control
            LiquidGlassSegmentedControl(
                items = ruleTypes,
                selectedIndex = selectedTypeIndex,
                labelProvider = { type ->
                    pageResources.getString(
                        if (type == FocusRule.RULE_TYPE_QUICK_START) {
                            R.string.i18n_pages_quick_start
                        } else {
                            R.string.i18n_pages_scheduled_rules
                        },
                    )
                },
                onSelect = { _, type -> vm.ruleType = type },
            )

            // Rule Name
            LiquidGlassTextField(
                value = vm.ruleName,
                onValueChange = { vm.ruleName = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_rule_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_evening_review)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            // Conditional configuration card
            if (vm.ruleType == FocusRule.RULE_TYPE_QUICK_START) {
                FocusDurationCard(
                    hours = vm.ruleDurationHours,
                    minutes = vm.ruleDurationMinutes,
                    totalMinutes = vm.ruleTotalDurationMinutes,
                    palette = palette,
                    onChangeHours = { vm.ruleDurationHours = it },
                    onChangeMinutes = { vm.ruleDurationMinutes = it },
                    onSelectPreset = { total ->
                        vm.ruleDurationHours = total / 60
                        vm.ruleDurationMinutes = total % 60
                    },
                )

                FocusLockToggleCard(
                    checked = vm.ruleIsLocked,
                    palette = palette,
                    onCheckedChange = { vm.ruleIsLocked = it },
                )
            } else {
                LiquidGlassGroupedCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            LiquidGlassTextField(
                                value = vm.ruleStartTime,
                                onValueChange = { vm.ruleStartTime = it },
                                label = { Text(pageResources.getString(R.string.i18n_pages_start_time)) },
                                placeholder = { Text("22:00") },
                                trailingIcon = {
                                    IconButton(onClick = { pickClock(vm.ruleStartTime) { vm.ruleStartTime = it } }) {
                                        PerfIcon(
                                            imageVector = PerfIcon.Schedule,
                                            contentDescription = pageResources.getString(R.string.focus_ui_pick_time),
                                            tint = palette.ink,
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                            LiquidGlassTextField(
                                value = vm.ruleEndTime,
                                onValueChange = { vm.ruleEndTime = it },
                                label = { Text(pageResources.getString(R.string.i18n_pages_end_time)) },
                                placeholder = { Text("23:00") },
                                trailingIcon = {
                                    IconButton(onClick = { pickClock(vm.ruleEndTime) { vm.ruleEndTime = it } }) {
                                        PerfIcon(
                                            imageVector = PerfIcon.Schedule,
                                            contentDescription = pageResources.getString(R.string.focus_ui_pick_time),
                                            tint = palette.ink,
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                        }

                        LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)

                        // Active Days Header + Quick Presets
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            itemVerticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_active_days),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = cs.onSurface,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val presets = listOf(
                                    listOf(1, 2, 3, 4, 5, 6, 7) to R.string.focus_ui_days_everyday,
                                    listOf(1, 2, 3, 4, 5) to R.string.focus_ui_days_weekdays,
                                    listOf(6, 7) to R.string.focus_ui_days_weekends,
                                )
                                presets.forEach { (daysPreset, labelRes) ->
                                    val matches = vm.ruleDaysOfWeek.sorted() == daysPreset
                                    Surface(
                                        shape = CircleShape,
                                        color = if (matches) {
                                            palette.ink.copy(alpha = if (palette.isDark) 0.20f else 0.12f)
                                        } else {
                                            cs.surfaceContainerHighest.copy(alpha = 0.65f)
                                        },
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .clickable(role = Role.Button) {
                                                LiquidGlassHaptics.selectionChip(view)
                                                vm.ruleDaysOfWeek = daysPreset
                                            },
                                    ) {
                                        Text(
                                            text = pageResources.getString(labelRes),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (matches) FontWeight.SemiBold else FontWeight.Medium,
                                            ),
                                            color = if (matches) palette.ink else cs.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // 7-day selector FlowRow (never overflows horizontally)
                        val dayNames = listOf(
                            pageResources.getString(R.string.i18n_pages_mon),
                            pageResources.getString(R.string.i18n_pages_tue),
                            pageResources.getString(R.string.i18n_pages_wed),
                            pageResources.getString(R.string.i18n_pages_thu),
                            pageResources.getString(R.string.i18n_pages_fri),
                            pageResources.getString(R.string.i18n_pages_sat),
                            pageResources.getString(R.string.i18n_pages_sun),
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            (1..7).forEach { day ->
                                val isSelected = vm.ruleDaysOfWeek.contains(day)
                                FocusSelectablePill(
                                    label = pageResources.getString(R.string.i18n_pages_label, dayNames[day - 1]),
                                    selected = isSelected,
                                    palette = palette,
                                    onClick = {
                                        vm.ruleDaysOfWeek = if (isSelected) {
                                            vm.ruleDaysOfWeek - day
                                        } else {
                                            (vm.ruleDaysOfWeek + day).sorted()
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Intercept Message
            LiquidGlassTextField(
                value = vm.ruleInterceptMessage,
                onValueChange = { vm.ruleInterceptMessage = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_blocking_message)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            // Whitelist Card
            FocusWhitelistSectionCard(
                packages = vm.ruleWhitelistApps,
                appNames = apps.mapValues { it.value.name },
                palette = palette,
                onPick = onShowWhitelistPicker,
                onRemove = { vm.removeFromRuleWhitelist(it) },
            )

            // Subtle inline validation feedback from focusRuleError(...)
            if (validationErrorRes != null && (vm.ruleName.isNotBlank() || validationErrorRes != R.string.i18n_pages_enter_a_rule_name)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.coralInk.copy(alpha = if (palette.isDark) 0.14f else 0.09f),
                    border = BorderStroke(0.7.dp, palette.coralInk.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.WarningAmber,
                            modifier = Modifier.size(15.dp),
                            tint = palette.coralInk,
                            contentDescription = null,
                        )
                        Text(
                            text = pageResources.getString(validationErrorRes),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.coralInk,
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
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
                LiquidGlassButton(
                    onClick = onSave,
                    containerColor = palette.primaryButton,
                    contentColor = Color.White,
                    modifier = Modifier.weight(1f),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Check,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Text(pageResources.getString(R.string.i18n_pages_save))
                }
            }
        }
    }
}

@Composable
internal fun WhitelistPickerDialog(
    currentWhitelist: List<String>,
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val palette = rememberFocusSanctuaryPalette()
    var selectedApps by remember { mutableStateOf(currentWhitelist.toSet()) }
    val appInfoMap by appInfoMapFlow.collectAsState()
    val vm = viewModel<FocusModeVm>()

    val filteredApps = remember(appInfoMap, vm.showSystemAppsInWhitelist, vm.whitelistSearchQuery) {
        appInfoMap.values
            .filterNot { !vm.showSystemAppsInWhitelist && it.isSystem }
            .filter { appInfo ->
                if (vm.whitelistSearchQuery.isBlank()) {
                    !appInfo.hidden
                } else {
                    !appInfo.hidden && (
                        appInfo.name.contains(vm.whitelistSearchQuery, ignoreCase = true) ||
                            appInfo.id.contains(vm.whitelistSearchQuery, ignoreCase = true)
                        )
                }
            }
            .sortedBy { it.name }
    }

    LiquidGlassAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_choose_allowed_apps),
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = CircleShape,
                    color = palette.ink.copy(alpha = if (palette.isDark) 0.18f else 0.11f),
                ) {
                    Text(
                        text = pageResources.getString(R.string.focus_ui_whitelist_selected_count, selectedApps.size),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassTextField(
                    value = vm.whitelistSearchQuery,
                    onValueChange = { vm.whitelistSearchQuery = it },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_search_apps)) },
                    leadingIcon = { PerfIcon(imageVector = PerfIcon.Search, contentDescription = null) },
                    trailingIcon = {
                        if (vm.whitelistSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { vm.whitelistSearchQuery = "" }) {
                                PerfIcon(
                                    imageVector = PerfIcon.Close,
                                    contentDescription = pageResources.getString(R.string.i18n_pages_clear),
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { vm.showSystemAppsInWhitelist = !vm.showSystemAppsInWhitelist }
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_show_system_apps),
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onSurface,
                    )
                    PerfSwitch(
                        checked = vm.showSystemAppsInWhitelist,
                        onCheckedChange = { vm.showSystemAppsInWhitelist = it },
                    )
                }

                if (filteredApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_no_apps_found),
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(filteredApps, key = { it.id }) { appInfo ->
                            val checked = selectedApps.contains(appInfo.id)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        selectedApps = if (checked) {
                                            selectedApps - appInfo.id
                                        } else {
                                            selectedApps + appInfo.id
                                        }
                                    }
                                    .padding(vertical = 6.dp, horizontal = 4.dp),
                            ) {
                                PerfCheckbox(
                                    checked = checked,
                                    onCheckedChange = { isChecked ->
                                        selectedApps = if (isChecked) {
                                            selectedApps + appInfo.id
                                        } else {
                                            selectedApps - appInfo.id
                                        }
                                    },
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                AppIcon(appId = appInfo.id, modifier = Modifier.size(34.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = appInfo.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = appInfo.id,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedApps.toList()) }) {
                Text(pageResources.getString(R.string.i18n_pages_ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(pageResources.getString(R.string.i18n_pages_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun LockRuleSheet(
    vm: FocusModeVm,
    rule: FocusRule,
    onDismiss: () -> Unit,
    onLock: () -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val palette = rememberFocusSanctuaryPalette()
    val nowMs = System.currentTimeMillis()
    val currentlyLocked = rule.isLocked && rule.lockEndTime > nowMs

    val presets = listOf(
        480 to pageResources.getString(R.string.i18n_pages_8_hours),
        1440 to pageResources.getString(R.string.i18n_pages_1_day),
        4320 to pageResources.getString(R.string.i18n_pages_3_days),
    )

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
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
                Text(
                    text = pageResources.getString(
                        if (currentlyLocked) R.string.i18n_pages_extend_lock else R.string.i18n_pages_lock_rule,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDismiss) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            }

            if (currentlyLocked) {
                val remainingLabel = LockRemainingFormatter.formatRemaining(rule.lockEndTime - nowMs)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.amberInk.copy(alpha = if (palette.isDark) 0.15f else 0.10f),
                    border = BorderStroke(0.75.dp, palette.amberInk.copy(alpha = 0.30f)),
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
                            tint = palette.amberInk,
                            contentDescription = null,
                        )
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_time_remaining, remainingLabel),
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Medium,
                            ),
                            color = palette.amberInk,
                        )
                    }
                }
            } else {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_a_locked_rule_cannot_be_turned),
                    style = MaterialTheme.typography.bodyMedium,
                    color = cs.onSurfaceVariant,
                )
            }

            LiquidGlassGroupedCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_choose_duration),
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurfaceVariant,
                    )

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        presets.forEach { (minutes, label) ->
                            val selected = !vm.lockState.isCustomLockDuration &&
                                vm.lockState.selectedLockDuration == minutes
                            LiquidGlassChip(
                                label = label,
                                selected = selected,
                                onClick = {
                                    vm.lockState.selectedLockDuration = minutes
                                    vm.lockState.isCustomLockDuration = false
                                },
                            )
                        }
                    }

                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { vm.lockState.isCustomLockDuration = !vm.lockState.isCustomLockDuration }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_custom_duration),
                            style = MaterialTheme.typography.titleSmall,
                            color = cs.onSurface,
                        )
                        PerfSwitch(
                            checked = vm.lockState.isCustomLockDuration,
                            onCheckedChange = { vm.lockState.isCustomLockDuration = it },
                        )
                    }

                    if (vm.lockState.isCustomLockDuration) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            LiquidGlassTextField(
                                value = vm.lockState.customLockDaysText,
                                onValueChange = { vm.lockState.customLockDaysText = it },
                                label = { Text(pageResources.getString(R.string.i18n_pages_days)) },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                            )
                            LiquidGlassTextField(
                                value = vm.lockState.customLockHoursText,
                                onValueChange = { vm.lockState.customLockHoursText = it },
                                label = { Text(pageResources.getString(R.string.i18n_pages_hours)) },
                                modifier = Modifier.weight(1f),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                            )
                        }
                    }
                }
            }

            LiquidGlassButton(
                enabled = vm.lockState.durationMillis() > 0L,
                onClick = onLock,
                hapticStyle = LiquidGlassButtonHaptic.LOCK_ENGAGE,
                containerColor = palette.amber,
                contentColor = Color.White,
                modifier = Modifier.fillMaxWidth(),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Lock,
                    modifier = Modifier.size(16.dp),
                    contentDescription = null,
                )
                Text(
                    text = pageResources.getString(
                        if (currentlyLocked) R.string.i18n_pages_extend_lock else R.string.i18n_pages_confirm_lock,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusDurationCard(
    hours: Int,
    minutes: Int,
    totalMinutes: Int,
    palette: FocusSanctuaryPalette,
    onChangeHours: (Int) -> Unit,
    onChangeMinutes: (Int) -> Unit,
    onSelectPreset: (Int) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = pageResources.getString(R.string.i18n_pages_focus_duration),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = cs.onSurface,
            )

            // Tactile preset duration pills
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FocusDurationPresetsMinutes.forEach { preset ->
                    FocusSelectablePill(
                        label = pageResources.getString(R.string.focus_ui_preset_min, preset),
                        selected = totalMinutes == preset,
                        palette = palette,
                        onClick = { onSelectPreset(preset) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiquidGlassTextField(
                    value = hours.toString(),
                    onValueChange = { onChangeHours(it.toIntOrNull()?.coerceIn(0, 48) ?: 0) },
                    label = { Text(pageResources.getString(R.string.i18n_pages_hours)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
                LiquidGlassTextField(
                    value = minutes.toString(),
                    onValueChange = { onChangeMinutes(it.toIntOrNull()?.coerceIn(0, 59) ?: 0) },
                    label = { Text(pageResources.getString(R.string.i18n_pages_minutes)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                )
            }

            if (totalMinutes < 5) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_minimum_duration_5_minutes),
                    color = palette.coralInk,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusWhitelistSectionCard(
    packages: List<String>,
    appNames: Map<String, String>,
    palette: FocusSanctuaryPalette,
    onPick: () -> Unit,
    onRemove: (String) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current

    LiquidGlassGroupedCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_allowed_apps, packages.size.toString()),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Surface(
                    shape = CircleShape,
                    color = palette.ink.copy(alpha = if (palette.isDark) 0.18f else 0.11f),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable(role = Role.Button) {
                            LiquidGlassHaptics.softTap(view)
                            onPick()
                        },
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_select),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.ink,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            if (packages.isEmpty()) {
                Text(
                    text = pageResources.getString(R.string.focus_ui_whitelist_empty_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    packages.forEach { packageName ->
                        val appName = appNames[packageName] ?: packageName
                        Surface(
                            shape = CircleShape,
                            color = cs.surfaceContainerHighest.copy(alpha = if (palette.isDark) 0.56f else 0.78f),
                            border = BorderStroke(
                                width = 0.6.dp,
                                color = cs.outlineVariant.copy(alpha = 0.42f),
                            ),
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    LiquidGlassHaptics.softTap(view)
                                    onRemove(packageName)
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 6.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AppIcon(appId = packageName, modifier = Modifier.size(18.dp))
                                Text(
                                    text = appName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                PerfIcon(
                                    imageVector = PerfIcon.Close,
                                    modifier = Modifier.size(13.dp),
                                    tint = cs.onSurfaceVariant,
                                    contentDescription = pageResources.getString(R.string.i18n_pages_remove),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusLockToggleCard(
    checked: Boolean,
    palette: FocusSanctuaryPalette,
    onCheckedChange: (Boolean) -> Unit,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    LiquidGlassGroupedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Switch) { onCheckedChange(!checked) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (checked) {
                            palette.amberInk.copy(alpha = if (palette.isDark) 0.20f else 0.12f)
                        } else {
                            cs.surfaceContainerHighest.copy(alpha = 0.7f)
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Lock,
                    modifier = Modifier.size(17.dp),
                    tint = if (checked) palette.amberInk else cs.onSurfaceVariant,
                    contentDescription = null,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_lock_cannot_end_early),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = cs.onSurface,
                )
                Text(
                    text = pageResources.getString(R.string.focus_ui_lock_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                )
            }
            PerfSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

@Composable
private fun FocusSelectablePill(
    label: String,
    selected: Boolean,
    palette: FocusSanctuaryPalette,
    onClick: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    val view = LocalView.current
    val bg = if (selected) {
        palette.ink.copy(alpha = if (palette.isDark) 0.22f else 0.13f)
    } else {
        cs.surfaceContainerLow
    }
    val border = if (selected) {
        BorderStroke(1.dp, palette.ink.copy(alpha = if (palette.isDark) 0.62f else 0.45f))
    } else {
        BorderStroke(0.6.dp, cs.outlineVariant.copy(alpha = 0.42f))
    }
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .border(border, CircleShape)
            .semantics { this.selected = selected }
            .clickable(role = Role.Button) {
                LiquidGlassHaptics.selectionChip(view)
                onClick()
            }
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFeatureSettings = "tnum",
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = if (selected) palette.ink else cs.onSurface,
            maxLines = 1,
        )
    }
}
