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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.formatWeekdays
import io.github.wskeei.swipegap.ui.component.AppPickerDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassSegmentedControl
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.OverlayInsetPanel
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.home.AppBlockerAnalyticsPresentation

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun GroupEditorSheet(
    vm: AppBlockerVm,
    isLocked: Boolean = false,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val pageResources = LocalResources.current
    var showAppPicker by remember { mutableStateOf(false) }
    val pickerConfig = remember(vm.groupApps, vm.groupEditorMode) {
        AppBlockerVm.buildGroupPickerConfig(
            currentApps = vm.groupApps,
            mode = vm.groupEditorMode,
        )
    }
    val isAppendMode = vm.groupEditorMode == AppBlockerVm.GroupEditorMode.AppendApps
    val isExistingGroup = vm.editingGroup != null
    val savedApps = remember(vm.editingGroup) { vm.editingGroup?.getAppList().orEmpty().toSet() }
    val canOpenAppPicker = isLocked || !isExistingGroup || isAppendMode
    val scrollState = rememberScrollState()
    val blockTopEdgeUpwardSwipe = remember(scrollState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (
                    source == NestedScrollSource.UserInput &&
                    AppBlockerEditorPolicy.shouldConsumeTopEdgeUpwardSwipe(
                        firstVisibleItemIndex = 0,
                        firstVisibleItemScrollOffset = scrollState.value,
                        availableY = available.y,
                    )
                ) {
                    return Offset(x = 0f, y = available.y)
                }
                return Offset.Zero
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(blockTopEdgeUpwardSwipe)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Text(
                text = when {
                    vm.editingGroup == null -> pageResources.getString(R.string.i18n_pages_add_app_group)
                    isLocked -> pageResources.getString(R.string.i18n_pages_view_app_group_locked)
                    isAppendMode -> pageResources.getString(R.string.i18n_pages_add_app)
                    else -> pageResources.getString(R.string.i18n_pages_edit_app_group)
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            Spacer(modifier = Modifier.height(18.dp))

            LiquidGlassTextField(
                value = vm.groupName,
                onValueChange = { vm.groupName = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_app_group_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_entertainment)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLocked && !isAppendMode,
            )

            if (isExistingGroup) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = pageResources.getString(
                        if (isLocked) R.string.app_blocker_locked_add_only
                        else R.string.i18n_pages_existing_apps_cannot_be_removed_individually,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_apps_511acd, vm.groupApps.size.toString()),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                if (canOpenAppPicker) {
                    TextButton(onClick = { showAppPicker = true }) {
                        Text(
                            if (isAppendMode || isLocked) pageResources.getString(R.string.i18n_pages_add_app)
                            else pageResources.getString(R.string.i18n_pages_select),
                        )
                    }
                }
            }

            if (vm.groupApps.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    vm.groupApps.forEach { packageName ->
                        val appName = remember(packageName) { resolveAppLabelFallback(packageName) }
                        val saved = packageName in savedApps
                        LiquidGlassChip(
                            label = appName,
                            // A muted chip is still a member of the saved group.
                            modifier = Modifier.semantics { selected = true },
                            selected = !isLocked || !saved,
                            onClick = { vm.removeAppFromGroup(packageName) },
                            enabled = !saved,
                            leadingIcon = if (isLocked) {
                                {
                                    PerfIcon(
                                        imageVector = if (saved) PerfIcon.Lock else PerfIcon.Close,
                                        modifier = Modifier.size(15.dp),
                                        contentDescription = pageResources.getString(
                                            if (saved) R.string.i18n_pages_locked else R.string.i18n_pages_remove,
                                        ),
                                    )
                                }
                            } else null,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            LiquidGlassButton(
                onClick = onSave,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(pageResources.getString(R.string.i18n_pages_save))
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            currentApps = if (isLocked) vm.groupApps else pickerConfig.initialSelection,
            excludedApps = if (isLocked) emptySet() else pickerConfig.excludedApps,
            lockedApps = if (isLocked) savedApps else emptySet(),
            titleText = if (isAppendMode) pageResources.getString(R.string.i18n_pages_add_app) else pageResources.getString(R.string.i18n_pages_choose_apps),
            emptyText = if (isAppendMode) pageResources.getString(R.string.i18n_pages_no_more_apps_to_add) else pageResources.getString(R.string.i18n_pages_no_matching_apps),
            onDismiss = { showAppPicker = false },
            onConfirm = { selected ->
                if (isLocked) vm.groupApps = selected else vm.applyPickedApps(selected)
                showAppPicker = false
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun RuleEditorSheet(
    vm: AppBlockerVm,
    allGroups: List<AppGroup>,
    isLocked: Boolean = false,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
) {
    val pageResources = LocalResources.current
    var showAppPicker by remember { mutableStateOf(false) }
    var showTemplateDialog by remember { mutableStateOf(false) }
    var customMinutesText by remember(vm.editingRule?.id, vm.showRuleEditor) {
        mutableStateOf(vm.ruleAllowedDurationMinutes.toString())
    }
    val parsedMinutes = customMinutesText.toIntOrNull()
    val durationValid = parsedMinutes != null && parsedMinutes in 1..1440

    val listState = rememberLazyListState()
    val blockTopEdgeUpwardSwipe = remember(listState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (
                    source == NestedScrollSource.UserInput &&
                    AppBlockerEditorPolicy.shouldConsumeTopEdgeUpwardSwipe(
                        firstVisibleItemIndex = listState.firstVisibleItemIndex,
                        firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
                        availableY = available.y,
                    )
                ) {
                    return Offset(x = 0f, y = available.y)
                }
                return Offset.Zero
            }
        }
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .nestedScroll(blockTopEdgeUpwardSwipe)
                .padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            item {
                Text(
                    text = if (vm.editingRule != null) {
                        if (isLocked) pageResources.getString(R.string.i18n_pages_view_rule_locked)
                        else pageResources.getString(R.string.i18n_pages_edit_rule)
                    } else pageResources.getString(R.string.i18n_pages_add_rule),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.height(18.dp))

                // 1. Target type
                Text(
                    text = pageResources.getString(R.string.i18n_pages_block_target),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                val targetTypes = listOf(
                    BlockTimeRule.TARGET_TYPE_APP to pageResources.getString(R.string.i18n_pages_individual_apps),
                    BlockTimeRule.TARGET_TYPE_GROUP to pageResources.getString(R.string.i18n_pages_app_group),
                )
                LiquidGlassSegmentedControl(
                    items = targetTypes,
                    selectedIndex = targetTypes.indexOfFirst { it.first == vm.ruleTargetType }.coerceAtLeast(0),
                    labelProvider = { it.second },
                    onSelect = { _, (type, _) ->
                        if (!isLocked && vm.ruleTargetType != type) {
                            vm.ruleTargetType = type
                            vm.ruleTargetId = ""
                        }
                    },
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (vm.ruleTargetType == BlockTimeRule.TARGET_TYPE_APP) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (vm.ruleTargetId.isBlank()) {
                                pageResources.getString(R.string.i18n_pages_no_app_selected)
                            } else {
                                resolveAppLabelFallback(vm.ruleTargetId)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { showAppPicker = true },
                            enabled = !isLocked,
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_choose_app))
                        }
                    }
                } else {
                    if (allGroups.isEmpty()) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_no_app_groups_yet_create_one),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_choose_app_group),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            allGroups.forEach { group ->
                                LiquidGlassChip(
                                    label = group.name,
                                    selected = vm.ruleTargetId == group.id.toString(),
                                    onClick = { vm.ruleTargetId = group.id.toString() },
                                    enabled = !isLocked,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 2. Schedule mode (Blocked window vs Allowed window)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_rule_mode),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = { showTemplateDialog = true },
                        enabled = !isLocked,
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_choose_template))
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val modes = listOf(
                    false to pageResources.getString(R.string.i18n_pages_blocked_time_window),
                    true to pageResources.getString(R.string.i18n_pages_allowed_time_window_78bb3a),
                )
                LiquidGlassSegmentedControl(
                    items = modes,
                    selectedIndex = if (vm.ruleIsAllowMode) 1 else 0,
                    labelProvider = { it.second },
                    onSelect = { _, (allow, _) ->
                        if (!isLocked) vm.ruleIsAllowMode = allow
                    },
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = pageResources.getString(
                        if (vm.ruleIsAllowMode) R.string.i18n_pages_allow_use_only_during_this_window
                        else R.string.app_blocker_mode_block_desc,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(14.dp))

                // 3. Start / End Time
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LiquidGlassTextField(
                        value = vm.ruleStartTime,
                        onValueChange = { vm.ruleStartTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_start_time)) },
                        placeholder = { Text("22:00") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !isLocked,
                    )
                    LiquidGlassTextField(
                        value = vm.ruleEndTime,
                        onValueChange = { vm.ruleEndTime = it },
                        label = { Text(pageResources.getString(R.string.i18n_pages_end_time)) },
                        placeholder = { Text("08:00") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        enabled = !isLocked,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 4. Days of week
                Text(
                    text = pageResources.getString(R.string.i18n_pages_active_days),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val dayNames = listOf(
                        pageResources.getString(R.string.i18n_pages_mon),
                        pageResources.getString(R.string.i18n_pages_tue),
                        pageResources.getString(R.string.i18n_pages_wed),
                        pageResources.getString(R.string.i18n_pages_thu),
                        pageResources.getString(R.string.i18n_pages_fri),
                        pageResources.getString(R.string.i18n_pages_sat),
                        pageResources.getString(R.string.i18n_pages_sun),
                    )
                    (1..7).forEach { day ->
                        LiquidGlassChip(
                            label = pageResources.getString(R.string.i18n_pages_label, dayNames[day - 1]),
                            selected = vm.ruleDaysOfWeek.contains(day),
                            onClick = {
                                vm.ruleDaysOfWeek = if (vm.ruleDaysOfWeek.contains(day)) {
                                    vm.ruleDaysOfWeek - day
                                } else {
                                    (vm.ruleDaysOfWeek + day).sorted()
                                }
                            },
                            enabled = !isLocked,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // 5. Required allowed usage duration (for BOTH allow mode and block mode)
                Text(
                    text = pageResources.getString(R.string.app_blocker_allowed_duration_title),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = pageResources.getString(R.string.app_blocker_allowed_duration_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (vm.editingRuleHadNoDurationLimit) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = pageResources.getString(R.string.app_blocker_allowed_duration_legacy_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))

                val presets = listOf(
                    15 to pageResources.getString(R.string.app_blocker_duration_preset_min, 15),
                    30 to pageResources.getString(R.string.app_blocker_duration_preset_min, 30),
                    45 to pageResources.getString(R.string.app_blocker_duration_preset_min, 45),
                    60 to pageResources.getString(R.string.app_blocker_duration_preset_hour, 1),
                    90 to pageResources.getString(R.string.app_blocker_duration_preset_hour_half),
                    120 to pageResources.getString(R.string.app_blocker_duration_preset_hour, 2),
                    180 to pageResources.getString(R.string.app_blocker_duration_preset_hour, 3),
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { (minutes, label) ->
                        LiquidGlassChip(
                            label = label,
                            selected = vm.ruleAllowedDurationMinutes == minutes && customMinutesText == minutes.toString(),
                            onClick = {
                                vm.ruleAllowedDurationMinutes = minutes
                                customMinutesText = minutes.toString()
                            },
                            enabled = !isLocked,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                LiquidGlassTextField(
                    value = customMinutesText,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit).take(4)
                        customMinutesText = digits
                        vm.ruleAllowedDurationMinutes = digits.toIntOrNull() ?: 0
                    },
                    label = { Text(pageResources.getString(R.string.app_blocker_allowed_duration_custom_label)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    enabled = !isLocked,
                    isError = !durationValid,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (!durationValid) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = pageResources.getString(R.string.app_blocker_allowed_duration_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                // Live natural-language rule preview
                if (durationValid) {
                    val validMinutes = parsedMinutes
                    Spacer(modifier = Modifier.height(12.dp))
                    OverlayInsetPanel(padding = 12.dp) {
                        val rangeLabel = "${vm.ruleStartTime}–${vm.ruleEndTime}"
                        val daysLabel = formatWeekdays(vm.ruleDaysOfWeek)
                        val durationLabel = AppBlockerAnalyticsPresentation.formatMinutes(pageResources, validMinutes)
                        Text(
                            text = if (vm.ruleIsAllowMode) {
                                pageResources.getString(
                                    R.string.app_blocker_rule_preview_allow,
                                    rangeLabel,
                                    daysLabel,
                                    durationLabel,
                                    vm.ruleEndTime,
                                )
                            } else {
                                pageResources.getString(
                                    R.string.app_blocker_rule_preview_block,
                                    rangeLabel,
                                    daysLabel,
                                    durationLabel,
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 6. Intercept message
                LiquidGlassTextField(
                    value = vm.ruleInterceptMessage,
                    onValueChange = { vm.ruleInterceptMessage = it },
                    label = { Text(pageResources.getString(R.string.i18n_pages_blocking_message)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_does_this_really_matter)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isLocked,
                )

                Spacer(modifier = Modifier.height(22.dp))

                if (!isLocked) {
                    LiquidGlassButton(
                        onClick = onSave,
                        enabled = durationValid,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_save))
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ),
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_ok))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            currentApps = if (vm.ruleTargetId.isBlank()) emptyList() else listOf(vm.ruleTargetId),
            onDismiss = { showAppPicker = false },
            onConfirm = { selected ->
                vm.ruleTargetId = selected.firstOrNull() ?: ""
                showAppPicker = false
            },
            singleSelect = true,
        )
    }

    if (showTemplateDialog) {
        TemplatePickerDialog(
            onDismiss = { showTemplateDialog = false },
            onSelect = { template ->
                vm.applyTemplate(template)
                showTemplateDialog = false
            },
        )
    }
}
