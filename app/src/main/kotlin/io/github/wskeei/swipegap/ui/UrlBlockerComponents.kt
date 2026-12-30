package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.R

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.data.BrowserConfig
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.ui.component.AppPickerDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassChip
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import io.github.wskeei.swipegap.util.appInfoMapFlow

@OptIn(ExperimentalLayoutApi::class)
@Composable
@android.annotation.SuppressLint("NonObservableLocale")
internal fun UrlGroupCard(
    group: UrlRuleGroup,
    rules: List<UrlTimeRule>,
    urlRules: List<UrlBlockRule>,
    onAddOwnTime: (UrlBlockRule) -> Unit,
    access: UrlEditPolicy,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
    onAddTimeRule: () -> Unit,
    onTimeRuleEdit: (UrlTimeRule) -> Unit,
    onTimeRuleDelete: (UrlTimeRule) -> Unit,
    onTimeRuleLock: (UrlTimeRule) -> Unit,
    onAddUrlRule: () -> Unit,
    onEditUrlRule: (UrlBlockRule) -> Unit,
    onDeleteUrlRule: (UrlBlockRule) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .itemPadding()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 组头
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEdit)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = group.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (group.isCurrentlyLocked) {
                            Icon(
                                PerfIcon.Lock,
                                contentDescription = pageResources.getString(R.string.i18n_pages_locked),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    if (group.isCurrentlyLocked) {
                        val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                            .format(java.util.Date(group.lockEndTime))
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                Switch(
                    checked = group.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    enabled = access.canSaveGroup(group)
                )
            }

            // 网址规则列表
            if (urlRules.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = pageResources.getString(R.string.i18n_pages_urls, urlRules.size.toString()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                urlRules.forEach { urlRule ->
                    key(urlRule.id) {
                        UrlInGroupRow(
                            canDelete = access.canSaveRule(urlRule, urlRule.groupId),
                            rule = urlRule,
                            onEdit = { onEditUrlRule(urlRule) },
                            onDelete = { onDeleteUrlRule(urlRule) }
                        )
                        val own = access.timesFor(UrlTimeRule.TARGET_TYPE_RULE, urlRule.id)
                        Text(pageResources.getString(
                            if (own.none { it.enabled }) R.string.url_rules_follow else R.string.url_rules_union
                        ))
                        own.forEach { time ->
                            key(time.id) {
                                TimeRuleRow(
                                    canLock = access.canLock(time),
                                    canDelete = access.canSaveTime(time, time.targetType, time.targetId),
                                    rule = time,
                                    onEdit = { onTimeRuleEdit(time) },
                                    onDelete = { onTimeRuleDelete(time) },
                                    onLock = { onTimeRuleLock(time) },
                                )
                            }
                        }
                        if (access.canSaveTime(null, UrlTimeRule.TARGET_TYPE_RULE, urlRule.id)) {
                            TextButton(onClick = { onAddOwnTime(urlRule) }) {
                                Text(pageResources.getString(R.string.url_rules_own))
                            }
                        }
                    }
                }
            }

            // 时间规则列表
            if (rules.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = pageResources.getString(R.string.url_rules_group_list),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                rules.forEach { rule ->
                    key(rule.id) {
                        TimeRuleRow(
                            canLock = access.canLock(rule),
                            canDelete = access.canSaveTime(rule, rule.targetType, rule.targetId),
                            rule = rule,
                            onEdit = { onTimeRuleEdit(rule) },
                            onDelete = { onTimeRuleDelete(rule) },
                            onLock = { onTimeRuleLock(rule) }
                        )
                    }
                }
            }

            // 操作按钮
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (access.canSaveRule(null, group.id)) {
                    TextButton(onClick = onAddUrlRule) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_url))
                    }
                    
                }
                if (access.canSaveTime(null, UrlTimeRule.TARGET_TYPE_GROUP, group.id)) {
                    TextButton(onClick = onAddTimeRule) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_time))
                    }
                }

                TextButton(onClick = onLock, enabled = access.canLock(group)) {
                    Icon(
                        PerfIcon.Lock, 
                        contentDescription = null,
                        tint = if (group.isCurrentlyLocked) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (group.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock))
                }
                
                if (access.canSaveGroup(group)) {
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        Icon(PerfIcon.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_delete))
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_rule_group)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_rule_group_and_all, group.name)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text(pageResources.getString(R.string.i18n_pages_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
@android.annotation.SuppressLint("NonObservableLocale")
internal fun UrlItemCard(
    rule: UrlBlockRule,
    timeRules: List<UrlTimeRule>,
    access: UrlEditPolicy,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
    onAddTimeRule: () -> Unit,
    onTimeRuleEdit: (UrlTimeRule) -> Unit,
    onTimeRuleDelete: (UrlTimeRule) -> Unit,
    onTimeRuleLock: (UrlTimeRule) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .itemPadding()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 规则头
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onEdit)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = rule.name.ifBlank { rule.pattern },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (rule.isCurrentlyLocked) {
                            Icon(
                                PerfIcon.Lock,
                                contentDescription = pageResources.getString(R.string.i18n_pages_locked),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Text(
                        text = rule.pattern,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (rule.isCurrentlyLocked) {
                        val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                            .format(java.util.Date(rule.lockEndTime))
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Switch(
                    checked = rule.enabled,
                    onCheckedChange = { onToggleEnabled() },
                    enabled = access.canSaveRule(rule, rule.groupId)
                )
            }

            // 时间规则列表
            if (timeRules.none { it.enabled }) Text(pageResources.getString(R.string.url_rules_all_day))
            if (timeRules.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = pageResources.getString(R.string.url_rules_own_list),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                timeRules.forEach { tr ->
                    key(tr.id) {
                        TimeRuleRow(
                            canLock = access.canLock(tr),
                            canDelete = access.canSaveTime(tr, tr.targetType, tr.targetId),
                            rule = tr,
                            onEdit = { onTimeRuleEdit(tr) },
                            onDelete = { onTimeRuleDelete(tr) },
                            onLock = { onTimeRuleLock(tr) }
                        )
                    }
                }
            }

            // 操作按钮
            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (access.canSaveTime(null, UrlTimeRule.TARGET_TYPE_RULE, rule.id)) {
                    TextButton(onClick = onAddTimeRule) {
                        Icon(PerfIcon.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_time_rules_8102e4))
                    }
                }
                
                TextButton(onClick = onLock, enabled = access.canLock(rule)) {
                    Icon(
                        PerfIcon.Lock,
                        contentDescription = null,
                        tint = if (rule.isCurrentlyLocked) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (rule.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock))
                }
                
                if (access.canSaveRule(rule, rule.groupId)) {
                    TextButton(onClick = { showDeleteConfirm = true }) {
                        Icon(PerfIcon.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(pageResources.getString(R.string.i18n_pages_delete))
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_this_rule)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text(pageResources.getString(R.string.i18n_pages_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            }
        )
    }
}

@Composable
fun UrlInGroupRow(
    canDelete: Boolean,
    rule: UrlBlockRule,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = rule.name.ifBlank { rule.pattern },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = rule.pattern,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (canDelete) {
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(
                    PerfIcon.Delete,
                    contentDescription = pageResources.getString(R.string.i18n_pages_delete_from_group),
                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                )
            }
        }

        Text(pageResources.getString(if (rule.enabled) R.string.url_rules_enabled else R.string.url_rules_disabled))
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_remove_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_rule_862920, rule.pattern)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text(pageResources.getString(R.string.i18n_pages_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            }
        )
    }
}

@Composable
@android.annotation.SuppressLint("NonObservableLocale")
fun TimeRuleRow(
    canLock: Boolean,
    canDelete: Boolean,
    rule: UrlTimeRule,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${rule.formatTimeRange()} ${rule.formatDaysOfWeek()}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                text = pageResources.getString(
                    if (rule.isAllowMode) R.string.i18n_pages_allowed_time_window_78bb3a
                    else R.string.i18n_pages_blocked_time_window
                ),
                style = MaterialTheme.typography.bodySmall,
            )
            if (rule.isCurrentlyLocked) {
                val lockEndTime = java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(rule.lockEndTime))
                Text(
                    text = pageResources.getString(R.string.i18n_pages_locked_until, lockEndTime),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        IconButton(onClick = onLock, enabled = canLock) {
            Icon(
                PerfIcon.Lock,
                contentDescription = if (rule.isCurrentlyLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock),
                tint = if (rule.isCurrentlyLocked) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                }
            )
        }

        if (canDelete) {
            IconButton(onClick = { showDeleteConfirm = true }) {
                Icon(
                    PerfIcon.Delete,
                    contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
        
        Text(pageResources.getString(if (rule.enabled) R.string.url_rules_enabled else R.string.url_rules_disabled))
    }

    if (showDeleteConfirm) {
        LiquidGlassAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_delete_time_rule)) },
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_this_time_rule)) },
            confirmButton = {
                TextButton(onClick = {
                    onDelete()
                    showDeleteConfirm = false
                }) {
                    Text(pageResources.getString(R.string.i18n_pages_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun UrlGroupEditorSheet(
    vm: UrlBlockVm,
    sourceError: UrlEditError?,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val isLocked = sourceError != null
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Text(
                text = if (vm.editingGroup != null) {
                    if (sourceError == UrlEditError.LOCKED) pageResources.getString(R.string.i18n_pages_view_rule_group_locked) else pageResources.getString(R.string.i18n_pages_edit_rule_group)
                } else pageResources.getString(R.string.i18n_pages_add_rule_group),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(24.dp))

            LiquidGlassTextField(
                value = vm.groupName,
                onValueChange = {
                    vm.groupName = it
                    vm.clearSaveError()
                },
                label = { Text(pageResources.getString(R.string.i18n_pages_rule_group_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_video_sites)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !isLocked && !vm.saving
            )

            Spacer(modifier = Modifier.height(16.dp))

            LiquidGlassTextField(
                value = vm.groupQuickUrls,
                onValueChange = { vm.groupQuickUrls = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_add_urls_in_bulk_optional)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_one_per_line_for_example_nbilibili)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = false,
                minLines = 3,
                maxLines = 5,
                enabled = !isLocked && !vm.saving
            )

            Spacer(modifier = Modifier.height(24.dp))

            val batch = remember(vm.groupQuickUrls) { UrlBatchDraft(vm.groupQuickUrls) }
            batch.errors.forEach { (line, reason) ->
                Text(
                    pageResources.getString(R.string.url_rules_line, line, pageResources.getString(reason.messageId())),
                    color = MaterialTheme.colorScheme.error,
                )
            }
            EditorFeedback(vm, sourceError)
            if (!isLocked) {
                Button(
                    onClick = onSave,
                    enabled = !vm.saving && batch.errors.isEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_save))
                }
            } else {
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                ) {
                    Text(pageResources.getString(R.string.i18n_pages_ok))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun UrlRuleEditorSheet(
    vm: UrlBlockVm,
    allGroups: List<UrlRuleGroup>,
    access: UrlEditPolicy,
    sourceError: UrlEditError?,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val isLocked = sourceError != null
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            item {
                Text(
                    text = if (vm.editingUrlRule != null) {
                        if (sourceError == UrlEditError.LOCKED) pageResources.getString(R.string.i18n_pages_view_rule_locked) else pageResources.getString(R.string.i18n_pages_edit_rule)
                    } else pageResources.getString(R.string.i18n_pages_add_rule),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(24.dp))

                LiquidGlassTextField(
                    value = vm.urlPattern,
                    onValueChange = { vm.urlPattern = it },
                    label = { Text(pageResources.getString(R.string.i18n_pages_url_pattern)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_bilibili_com)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isLocked && !vm.saving
                )
                Text(
                    text = pageResources.getString(R.string.i18n_pages_omit_http_enter_a_domain_or),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    modifier = Modifier.padding(start = 4.dp, top = 4.dp)
                )

                Spacer(modifier = Modifier.height(16.dp))

                LiquidGlassTextField(
                    value = vm.urlName,
                    onValueChange = { vm.urlName = it },
                    label = { Text(pageResources.getString(R.string.i18n_pages_rule_name_optional)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_bilibili)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    enabled = !isLocked && !vm.saving
                )

                Spacer(modifier = Modifier.height(16.dp))

                // 匹配模式
                Text(pageResources.getString(R.string.i18n_pages_match_method), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_domain),
                        selected = vm.urlMatchType == UrlBlockRule.MATCH_TYPE_DOMAIN,
                        onClick = { vm.urlMatchType = UrlBlockRule.MATCH_TYPE_DOMAIN },
                        enabled = !isLocked && !vm.saving,
                    )
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_prefix),
                        selected = vm.urlMatchType == UrlBlockRule.MATCH_TYPE_PREFIX,
                        onClick = { vm.urlMatchType = UrlBlockRule.MATCH_TYPE_PREFIX },
                        enabled = !isLocked && !vm.saving,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 所属组
                Text(pageResources.getString(R.string.i18n_pages_rule_group_8e9d26), style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.i18n_pages_no_group),
                        selected = vm.urlGroupId == 0L,
                        onClick = {
                            vm.urlGroupId = 0L
                            vm.clearSaveError()
                        },
                        enabled = !vm.saving && access.canSaveRule(vm.editingUrlRule, 0L),
                    )
                    allGroups.forEach { group ->
                        LiquidGlassChip(
                            label = if (access.canSaveRule(null, group.id)) group.name
                            else pageResources.getString(R.string.url_rules_unavailable, group.name),
                            selected = vm.urlGroupId == group.id,
                            onClick = {
                                vm.urlGroupId = group.id
                                vm.clearSaveError()
                            },
                            enabled = !vm.saving && access.canSaveRule(vm.editingUrlRule, group.id),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(16.dp))

                val patternError = urlPatternError(vm.urlPattern, vm.urlMatchType)
                val destinationError = access.ruleError(vm.editingUrlRule, vm.urlGroupId)
                if (!isLocked && destinationError != null) {
                    Text(
                        pageResources.getString(
                            if (destinationError == UrlEditError.STALE) R.string.url_rules_missing_group
                            else destinationError.messageId()
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                val original = vm.editingUrlRule
                if (original == null) {
                    LiquidGlassChip(
                        label = pageResources.getString(R.string.url_rules_own),
                        selected = vm.addOwnSchedule,
                        enabled = !vm.saving,
                        onClick = { vm.addOwnSchedule = !vm.addOwnSchedule },
                    )
                    if (vm.addOwnSchedule) {
                        if (vm.urlGroupId != 0L) Text(pageResources.getString(R.string.url_rules_union))
                        ScheduleFields(vm, isLocked)
                    } else {
                        Text(pageResources.getString(
                            if (vm.urlGroupId == 0L) R.string.url_rules_all_day else R.string.url_rules_follow
                        ))
                    }
                } else if (original.groupId != vm.urlGroupId) {
                    Text(pageResources.getString(R.string.url_rules_move))
                }
                val timeError = if (original == null && vm.addOwnSchedule) vm.scheduleDraft().error() else null
                EditorFeedback(vm, sourceError ?: patternError?.takeIf { vm.urlPattern.isNotEmpty() } ?: timeError)
                Spacer(modifier = Modifier.height(24.dp))

                if (!isLocked) {
                    Button(
                        onClick = onSave,
                        enabled = !vm.saving && timeError == null && patternError == null && destinationError == null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_save))
                    }
                } else {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_ok))
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun TimeRuleEditorSheet(
    vm: UrlBlockVm,
    sourceError: UrlEditError?,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val isLocked = sourceError != null
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showTemplateDialog by remember { mutableStateOf(false) }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            item {
                Text(
                    text = if (vm.editingTimeRule != null) {
                        if (sourceError == UrlEditError.LOCKED) pageResources.getString(R.string.i18n_pages_view_time_rule_locked) else pageResources.getString(R.string.i18n_pages_edit_time_rule)
                    } else pageResources.getString(R.string.i18n_pages_add_time_rule),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(24.dp))

                // 时间模板
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_time_template),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = { showTemplateDialog = true },
                        enabled = !isLocked && !vm.saving
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_choose_template))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                ScheduleFields(vm, isLocked)
                val timeError = vm.scheduleDraft().error()
                EditorFeedback(vm, sourceError ?: timeError)
                Spacer(modifier = Modifier.height(24.dp))

                if (!isLocked) {
                    Button(onClick = onSave, enabled = !vm.saving && timeError == null, modifier = Modifier.fillMaxWidth()) {
                        Text(pageResources.getString(R.string.i18n_pages_save))
                    }
                } else {
                    Button(
                        onClick = onDismiss, 
                        modifier = Modifier.fillMaxWidth(),
                        colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    ) {
                        Text(pageResources.getString(R.string.i18n_pages_ok))
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showTemplateDialog) {
        TemplatePickerDialog(
            onDismiss = { showTemplateDialog = false },
            onSelect = { template ->
                vm.applyTimeTemplate(template)
                showTemplateDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserListSheet(
    locked: Boolean,
    browsers: List<BrowserConfig>,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (BrowserConfig) -> Unit,
    onDelete: (BrowserConfig) -> Unit,
    onToggle: (BrowserConfig) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_browser_compatibility),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onAdd) {
                    Icon(PerfIcon.Add, contentDescription = pageResources.getString(R.string.i18n_pages_add_browser))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            LazyColumn {
                items(browsers, key = { it.packageName }) { browser ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !locked) { onEdit(browser) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = browser.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                if (browser.isBuiltin) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = pageResources.getString(R.string.i18n_pages_built_in),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                            Text(
                                text = browser.packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (!locked && !browser.isBuiltin) {
                            IconButton(onClick = { onDelete(browser) }) {
                                Icon(
                                    PerfIcon.Delete,
                                    contentDescription = pageResources.getString(R.string.i18n_pages_delete),
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                                )
                            }
                        }

                        Switch(
                            checked = browser.enabled,
                            enabled = !locked,
                            onCheckedChange = { onToggle(browser) }
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserEditSheet(
    vm: UrlBlockVm,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val isEditing = vm.editingBrowser != null
    val isBuiltin = vm.editingBrowser?.isBuiltin == true
    var showAppPicker by remember { mutableStateOf(false) }

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Text(
                text = if (isEditing) pageResources.getString(R.string.i18n_pages_edit_browser) else pageResources.getString(R.string.i18n_pages_add_browser),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            LiquidGlassTextField(
                value = vm.browserName,
                onValueChange = { vm.browserName = it },
                label = { Text(pageResources.getString(R.string.i18n_pages_browser_name)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_chrome)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !vm.saving,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidGlassTextField(
                    value = vm.browserPackageName,
                    onValueChange = {
                        if (!isBuiltin) {
                            vm.browserPackageName = it
                            vm.clearSaveError()
                        }
                    },
                    label = { Text(pageResources.getString(R.string.i18n_pages_package_name_a49504)) },
                    placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_com_android_chrome)) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !vm.saving && !isBuiltin
                )
                if (!isBuiltin) {
                    Spacer(modifier = Modifier.width(8.dp))
                    TextButton(enabled = !vm.saving, onClick = { showAppPicker = true }) {
                        Text(pageResources.getString(R.string.i18n_pages_choose_app))
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LiquidGlassTextField(
                value = vm.browserUrlBarId,
                onValueChange = {
                    vm.browserUrlBarId = it
                    vm.clearSaveError()
                },
                label = { Text(pageResources.getString(R.string.i18n_pages_address_bar_node_id)) },
                placeholder = { Text(pageResources.getString(R.string.i18n_pages_for_example_com_android_chrome_id)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                enabled = !vm.saving,
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = pageResources.getString(R.string.i18n_pages_use_the_swipegap_snapshot_tool_to),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )

            Spacer(modifier = Modifier.height(24.dp))

            EditorFeedback(vm)
            Button(
                enabled = !vm.saving,
                onClick = onSave,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isEditing) pageResources.getString(R.string.i18n_pages_save_changes) else pageResources.getString(R.string.i18n_pages_add_browser))
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showAppPicker) {
        val appInfoMap by appInfoMapFlow.collectAsState()
        AppPickerDialog(
            currentApps = emptyList(),
            onDismiss = { showAppPicker = false },
            onConfirm = { selected ->
                val pkg = selected.firstOrNull()
                if (pkg != null) {
                    vm.clearSaveError()
                    vm.browserPackageName = pkg
                    if (vm.browserName.isBlank()) {
                        vm.browserName = appInfoMap[pkg]?.name ?: ""
                    }
                }
                showAppPicker = false
            },
            singleSelect = true
        )
    }
}


internal fun UrlEditError.messageId() = when (this) {
    UrlEditError.LOCKED -> R.string.i18n_pages_this_rule_is_locked_and_cannot
    UrlEditError.DESTINATION_LOCKED -> R.string.url_rules_destination_locked
    UrlEditError.STALE -> R.string.url_rules_stale
    UrlEditError.DUPLICATE_PACKAGE -> R.string.url_rules_duplicate_package
    UrlEditError.INVALID_PATTERN -> R.string.url_rules_invalid_pattern
    UrlEditError.DOMAIN_PATH -> R.string.url_rules_domain_path
    UrlEditError.INVALID_TIME -> R.string.url_rules_invalid_time
    UrlEditError.INVALID_DAYS -> R.string.i18n_pages_choose_at_least_one_active_day
    UrlEditError.MISSING_GROUP_NAME -> R.string.i18n_pages_enter_a_rule_group_name
    UrlEditError.MISSING_BROWSER_FIELDS -> R.string.i18n_pages_complete_the_browser_details
    UrlEditError.SAVE_FAILED -> R.string.url_rules_save_failed
}

@Composable
private fun EditorFeedback(vm: UrlBlockVm, error: UrlEditError? = null) {
    val reason = error ?: vm.saveError ?: return
    val resources = androidx.compose.ui.platform.LocalResources.current
    Text(resources.getString(reason.messageId()), color = MaterialTheme.colorScheme.error)
    if (reason == UrlEditError.STALE) {
        val reload = vm.reloadAction() ?: return
        TextButton(enabled = !vm.saving, onClick = reload) {
            Text(resources.getString(R.string.url_rules_reload))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleFields(vm: UrlBlockVm, isLocked: Boolean) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    // 模式选择
    Text(pageResources.getString(R.string.i18n_pages_rule_mode), style = MaterialTheme.typography.bodyMedium)
    Spacer(modifier = Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        LiquidGlassChip(
            label = pageResources.getString(R.string.i18n_pages_blocked_time_window),
            selected = !vm.timeRuleIsAllowMode,
            onClick = { vm.timeRuleIsAllowMode = false },
            enabled = !isLocked && !vm.saving,
        )
        LiquidGlassChip(
            label = pageResources.getString(R.string.i18n_pages_allowed_time_window_78bb3a),
            selected = vm.timeRuleIsAllowMode,
            onClick = { vm.timeRuleIsAllowMode = true },
            enabled = !isLocked && !vm.saving,
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 时间段
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        LiquidGlassTextField(
            value = vm.timeRuleStartTime,
            onValueChange = { vm.timeRuleStartTime = it },
            label = { Text(pageResources.getString(R.string.i18n_pages_start_time)) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            enabled = !isLocked && !vm.saving
        )
        LiquidGlassTextField(
            value = vm.timeRuleEndTime,
            onValueChange = { vm.timeRuleEndTime = it },
            label = { Text(pageResources.getString(R.string.i18n_pages_end_time)) },
            modifier = Modifier.weight(1f),
            singleLine = true,
            enabled = !isLocked && !vm.saving
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 星期选择
    Text(pageResources.getString(R.string.i18n_pages_active_days), style = MaterialTheme.typography.bodyMedium)
    Spacer(modifier = Modifier.height(8.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        val dayNames = listOf(pageResources.getString(R.string.i18n_pages_mon), pageResources.getString(R.string.i18n_pages_tue), pageResources.getString(R.string.i18n_pages_wed), pageResources.getString(R.string.i18n_pages_thu), pageResources.getString(R.string.i18n_pages_fri), pageResources.getString(R.string.i18n_pages_sat), pageResources.getString(R.string.i18n_pages_sun))
        val currentDays = vm.timeRuleDaysOfWeek
        (1..7).forEach { day ->
            LiquidGlassChip(
                label = pageResources.getString(R.string.i18n_pages_label, dayNames[day - 1]),
                selected = currentDays.contains(day),
                onClick = {
                    val newDays = if (currentDays.contains(day)) {
                        currentDays - day
                    } else {
                        (currentDays + day).sorted()
                    }
                    vm.timeRuleDaysOfWeek = newDays
                },
                enabled = !isLocked && !vm.saving,
            )
        }
    }
}
