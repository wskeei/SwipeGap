package io.github.wskeei.swipegap.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.home.SleepEstimateRoute
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.ui.style.scaffoldPadding
import io.github.wskeei.swipegap.ui.style.surfaceCardColors
import java.time.Instant
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Serializable
data object FocusModeRoute : NavKey

@Composable
fun FocusModePage() {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<FocusModeVm>()
    val allRules by vm.allRulesFlow.collectAsState()
    val quickStartRules = remember(allRules) { allRules.filter { it.isQuickStart } }
    val scheduledRules = remember(allRules) { allRules.filterNot { it.isQuickStart } }
    val effectiveFocus by vm.effectiveFocusFlow.collectAsState()
    val activeSession = effectiveFocus.session
    val isActive by vm.isActiveFlow.collectAsState()
    val currentWhitelist by vm.currentWhitelistFlow.collectAsState()
    val nowEpochMs = rememberPeriodicEpochMillis(30_000L)

    var showQuickStartSheet by remember { mutableStateOf(false) }
    var showRuleEditorSheet by remember { mutableStateOf(false) }
    var showWhitelistPicker by remember { mutableStateOf(false) }
    var showLockSheet by remember { mutableStateOf(false) }
    var lockTargetRule by remember { mutableStateOf<FocusRule?>(null) }
    var whitelistPickerMode by remember { mutableStateOf("rule") } // "rule" or "manual"

    val scope = rememberCoroutineScope()

    LiquidGlassScaffold(
        topBar = {
            PerfTopAppBar(
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                title = { Text(text = pageResources.getString(R.string.i18n_pages_focus_mode)) },
                actions = {
                    IconButton(onClick = {
                        vm.resetRuleForm()
                        showRuleEditorSheet = true
                    }) {
                        Icon(PerfIcon.Add, contentDescription = pageResources.getString(R.string.i18n_pages_add_rule))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.scaffoldPadding(padding)) {
            // 当前状态卡片
            item(key = "status") {
                val scheduledLocked = effectiveFocus.rule?.let { it.isLocked && it.lockEndTime > nowEpochMs } == true
                ActiveSessionCard(
                    session = activeSession,
                    scheduledLocked = scheduledLocked,
                    isActive = isActive,
                    nowEpochMs = nowEpochMs,
                    currentWhitelist = currentWhitelist,
                    onStop = { vm.stopManualSession() },
                    onRemoveWhitelist = { vm.removeFromSessionWhitelist(it) }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // 快速启动按钮（专注模式 / 睡眠模式）
            if (!isActive) {
                item(key = "quick_start") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .itemPadding(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { showQuickStartSheet = true },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_start_focusing_now),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = { mainVm.navigatePage(SleepEstimateRoute) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = PerfIcon.DarkMode,
                                contentDescription = null,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = pageResources.getString(R.string.focus_enter_sleep_mode),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 快速启动模板
            item(key = "quick_rules_header") {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_quick_start_templates),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.itemPadding()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (quickStartRules.isEmpty()) {
                item(key = "no_quick_rules") {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_no_quick_start_templates_tap_in),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.itemPadding()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            } else {
                items(quickStartRules, key = { "rule_${it.id}" }) { rule ->
                    FocusRuleCard(
                        rule = rule,
                        nowEpochMs = nowEpochMs,
                        onToggleEnabled = { vm.toggleRuleEnabled(rule) },
                        onEdit = {
                            vm.loadRuleForEdit(rule)
                            showRuleEditorSheet = true
                        },
                        onDelete = { vm.deleteRule(rule) },
                        onLock = {
                            lockTargetRule = rule
                            showLockSheet = true
                        },
                        onStart = { vm.startQuickRule(rule) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
                item(key = "quick_rules_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 定时规则
            item(key = "scheduled_rules_header") {
                Text(
                    text = pageResources.getString(R.string.i18n_pages_scheduled_rules),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.itemPadding()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (scheduledRules.isEmpty()) {
                item(key = "no_scheduled_rules") {
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_no_scheduled_rules_tap_in_the),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.itemPadding()
                    )
                }
            } else {
                items(scheduledRules, key = { "rule_${it.id}" }) { rule ->
                    FocusRuleCard(
                        rule = rule,
                        nowEpochMs = nowEpochMs,
                        onToggleEnabled = { vm.toggleRuleEnabled(rule) },
                        onEdit = {
                            vm.loadRuleForEdit(rule)
                            showRuleEditorSheet = true
                        },
                        onDelete = { vm.deleteRule(rule) },
                        onLock = {
                            lockTargetRule = rule
                            showLockSheet = true
                        },
                        onStart = { vm.startQuickRule(rule) }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }

    // 快速启动 Sheet
    if (showQuickStartSheet) {
        QuickStartSheet(
            vm = vm,
            onDismiss = { showQuickStartSheet = false },
            onShowWhitelistPicker = {
                whitelistPickerMode = "manual"
                showWhitelistPicker = true
            },
            onStart = {
                vm.startManualSession()
                showQuickStartSheet = false
            }
        )
    }

    // 规则编辑 Sheet
    if (showRuleEditorSheet || vm.showRuleEditor) {
        RuleEditorSheet(
            vm = vm,
            onDismiss = {
                showRuleEditorSheet = false
                vm.resetRuleForm()
            },
            onShowWhitelistPicker = {
                whitelistPickerMode = "rule"
                showWhitelistPicker = true
            },
            onSave = {
                vm.saveRule()
                showRuleEditorSheet = false
            }
        )
    }

    // 白名单选择器
    if (showWhitelistPicker) {
        WhitelistPickerDialog(
            currentWhitelist = if (whitelistPickerMode == "rule") vm.ruleWhitelistApps else vm.manualWhitelistApps,
            onDismiss = { showWhitelistPicker = false },
            onConfirm = { selected ->
                if (whitelistPickerMode == "rule") {
                    vm.ruleWhitelistApps = selected
                } else {
                    vm.manualWhitelistApps = selected
                }
                showWhitelistPicker = false
            }
        )
    }

    // 锁定 Sheet
    if (showLockSheet && lockTargetRule != null) {
        LockRuleSheet(
            vm = vm,
            rule = lockTargetRule!!,
            onDismiss = {
                showLockSheet = false
                lockTargetRule = null
            },
            onLock = {
                vm.lockRule(lockTargetRule!!)
                showLockSheet = false
                lockTargetRule = null
            }
        )
    }
}

@Composable
private fun ActiveSessionCard(
    session: FocusSession?,
    scheduledLocked: Boolean,
    isActive: Boolean,
    nowEpochMs: Long,
    currentWhitelist: List<String>,
    onStop: () -> Unit,
    onRemoveWhitelist: (String) -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val sessionLocked = session?.let { it.isLocked && it.lockEndTime > nowEpochMs } == true
    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .itemPadding()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    PerfIcon.Mindful,
                    contentDescription = null,
                    tint = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isActive) pageResources.getString(R.string.i18n_pages_focus_session_in_progress) else pageResources.getString(R.string.i18n_pages_no_active_focus_session),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (isActive && session?.isValidAt(nowEpochMs) == true) {
                        val remainingMinutes = ((session.endTime - nowEpochMs).coerceAtLeast(0L)) / 60_000L
                        Text(
                            text = if (remainingMinutes >= 60) {
                                pageResources.getString(R.string.i18n_pages_h_min_remaining, (remainingMinutes / 60).toString(), (remainingMinutes % 60).toString())
                            } else {
                                pageResources.getString(R.string.i18n_pages_min_remaining, remainingMinutes.toString())
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        if (sessionLocked) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_locked_491a7f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
                if (isActive && session?.isManual == true && !sessionLocked) {
                    OutlinedButton(onClick = onStop) {
                        Text(pageResources.getString(R.string.i18n_pages_end))
                    }
                }
            }

            if (isActive && currentWhitelist.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))
                val canRemove = session?.isManual == true && !sessionLocked
                Text(
                    text = pageResources.getString(
                        when {
                            canRemove -> R.string.i18n_pages_allowed_apps_tap_to_remove
                            scheduledLocked || sessionLocked -> R.string.focus_whitelist_locked
                            else -> R.string.focus_whitelist_read_only
                        },
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                currentWhitelist.forEach { packageName ->
                    WhitelistAppRow(
                        packageName = packageName,
                        canRemove = canRemove,
                        onRemove = { onRemoveWhitelist(packageName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun WhitelistAppRow(
    packageName: String,
    canRemove: Boolean,
    onRemove: () -> Unit
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    val appName = remember(packageName) {
        try {
            val appInfo = app.packageManager.getApplicationInfo(packageName, 0)
            app.packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            packageName
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        AppIcon(appId = packageName)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = appName,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (canRemove) {
            IconButton(onClick = onRemove) {
                Icon(PerfIcon.Close, contentDescription = pageResources.getString(R.string.i18n_pages_remove))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusRuleCard(
    rule: FocusRule,
    nowEpochMs: Long,
    onToggleEnabled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onLock: () -> Unit,
    onStart: () -> Unit  // 快速启动
) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val ruleLocked = rule.isLocked && rule.lockEndTime > nowEpochMs
    val ruleActive = remember(rule, nowEpochMs) {
        !rule.isQuickStart && rule.isActiveAt(
            Instant.ofEpochMilli(nowEpochMs).atZone(ZoneId.systemDefault()).toLocalDateTime(),
        )
    }

    ElevatedCard(
        colors = surfaceCardColors,
        modifier = Modifier
            .fillMaxWidth()
            .itemPadding()
            .clickable(enabled = !ruleLocked, onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = rule.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (rule.isQuickStart) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_quick_start),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (ruleLocked) {
                            Icon(
                                PerfIcon.Lock,
                                contentDescription = pageResources.getString(R.string.i18n_pages_locked),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        if (ruleActive) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_in_progress),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))

                    // 根据规则类型显示不同信息
                    if (rule.isQuickStart) {
                        Text(
                            text = pageResources.getString(R.string.i18n_pages_duration, rule.formatDuration()),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        if (rule.isLocked) {
                            Text(
                                text = pageResources.getString(R.string.i18n_pages_lock_after_starting),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.7f)
                            )
                        }
                    } else {
                        Text(
                            text = "${rule.startTime} - ${rule.endTime}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                        Text(
                            text = rule.formatDaysOfWeek(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }

                if (rule.isQuickStart) {
                    // 快速启动：显示开始按钮
                    Button(onClick = onStart) {
                        Text(pageResources.getString(R.string.i18n_pages_start))
                    }
                } else {
                    // 定时规则：显示开关
                    Switch(
                        checked = rule.enabled,
                        enabled = !ruleLocked,
                        onCheckedChange = { onToggleEnabled() }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!rule.isQuickStart) {
                    TextButton(onClick = onLock) {
                        Icon(PerfIcon.Lock, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (ruleLocked) pageResources.getString(R.string.i18n_pages_extend_lock) else pageResources.getString(R.string.i18n_pages_lock))
                    }
                }
                if (!ruleLocked) {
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
            text = { Text(pageResources.getString(R.string.i18n_pages_delete_the_rule, rule.name)) },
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
