package io.github.wskeei.swipegap.ui.home

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.sdpRuntimeFeatureCoordinator
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.permission.foregroundServiceSpecialUseState
import io.github.wskeei.swipegap.permission.notificationState
import io.github.wskeei.swipegap.permission.requiredPermission
import io.github.wskeei.swipegap.service.StatusService
import io.github.wskeei.swipegap.service.TrackService
import io.github.wskeei.swipegap.service.fixRestartAutomatorService
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.A11YScopeAppListRoute
import io.github.wskeei.swipegap.ui.AboutRoute
import io.github.wskeei.swipegap.ui.AdvancedPageRoute
import io.github.wskeei.swipegap.ui.AuthA11yRoute
import io.github.wskeei.swipegap.ui.BlockA11yAppListRoute
import io.github.wskeei.swipegap.ui.component.CustomOutlinedTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassLargeTitle
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.OfflineDocument
import io.github.wskeei.swipegap.ui.component.OfflineReader
import io.github.wskeei.swipegap.ui.component.PerfCustomIconButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.RotatingLoadingIcon
import io.github.wskeei.swipegap.ui.component.SettingItem
import io.github.wskeei.swipegap.ui.component.SettingsIconBadge
import io.github.wskeei.swipegap.ui.component.SettingsSectionHeaderRow
import io.github.wskeei.swipegap.ui.component.SettingsStatusPill
import io.github.wskeei.swipegap.ui.component.SettingsTone
import io.github.wskeei.swipegap.ui.component.TextListDialog
import io.github.wskeei.swipegap.ui.component.TextMenu
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.updateDialogOptions
import io.github.wskeei.swipegap.ui.component.useScrollBehaviorState
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.ui.style.itemPadding
import io.github.wskeei.swipegap.util.AndroidTarget
import io.github.wskeei.swipegap.util.BackupUtils
import io.github.wskeei.swipegap.util.DarkThemeOption
import io.github.wskeei.swipegap.util.RELEASES_PAGE_URL
import io.github.wskeei.swipegap.util.findOption
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.saveFileToDownloads
import io.github.wskeei.swipegap.util.shareFile
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.tryStartActivity
import io.github.wskeei.swipegap.widget.DigitalGardenWidget
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun useSettingsPage(): ScaffoldExt {
    val homeResources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val context = LocalActivity.current as MainActivity
    val store by storeFlow.collectAsState()
    val vm = viewModel<HomeVm>()
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    if (showPrivacy) OfflineReader(OfflineDocument.Privacy) { showPrivacy = false }

    var showToastInputDlg by vm.showToastInputDlgFlow.asMutableState()
    var showPositivePreviewDlg by rememberSaveable { mutableStateOf(false) }

    if (showPositivePreviewDlg) {
        PositiveReinforcementPreviewDialog(
            onDismiss = { showPositivePreviewDlg = false },
        )
    }

    if (showToastInputDlg) {
        var value by remember {
            mutableStateOf(store.actionToast)
        }
        val maxCharLen = 64
        LiquidGlassAlertDialog(
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = homeResources.getString(R.string.i18n_home_rule_notifications))
                    PerfIconButton(
                        imageVector = PerfIcon.HelpOutline,
                        contentDescription = homeResources.getString(R.string.i18n_home_template_variables),
                        onClickLabel = homeResources.getString(R.string.i18n_home_show_template_variables),
                        onClick = throttle {
                            showToastInputDlg = false
                            val confirmAction = {
                                mainVm.dialogFlow.value = null
                                showToastInputDlg = true
                            }
                            mainVm.dialogFlow.updateDialogOptions(
                                title = homeResources.getString(R.string.i18n_home_template_variables),
                                text = homeResources.getString(R.string.i18n_home_use_variables_in_the_notification_text_n),
                                confirmAction = confirmAction,
                                onDismissRequest = confirmAction,
                            )
                        },
                    )
                }
            },
            text = {
                LiquidGlassTextField(
                    value = value,
                    placeholder = {
                        Text(text = homeResources.getString(R.string.i18n_home_enter_notification_text))
                    },
                    onValueChange = {
                        value = it.take(maxCharLen)
                    },
                    supportingText = {
                        Text(
                            text = "${value.length} / $maxCharLen",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End,
                        )
                    },
                    singleLine = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .autoFocus(),
                )
            },
            onDismissRequest = { showToastInputDlg = false },
            confirmButton = {
                TextButton(enabled = value.isNotEmpty(), onClick = {
                    if (value != storeFlow.value.actionToast) {
                        storeFlow.update { it.copy(actionToast = value) }
                        toast(homeResources.getString(R.string.i18n_home_updated))
                    }
                    showToastInputDlg = false
                }) {
                    Text(text = homeResources.getString(R.string.i18n_home_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showToastInputDlg = false }) {
                    Text(text = homeResources.getString(R.string.i18n_home_cancel))
                }
            },
        )
    }

    var showNotifTextInputDlg by vm.showNotifTextInputDlgFlow.asMutableState()
    if (showNotifTextInputDlg) {
        var titleValue by remember { mutableStateOf(store.customNotifTitle) }
        var textValue by remember { mutableStateOf(store.customNotifText) }
        LiquidGlassAlertDialog(
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = homeResources.getString(R.string.i18n_home_notification_text))
                    PerfIconButton(
                        imageVector = PerfIcon.HelpOutline,
                        contentDescription = homeResources.getString(R.string.i18n_home_template_variables),
                        onClickLabel = homeResources.getString(R.string.i18n_home_show_template_variables),
                        onClick = throttle {
                            showNotifTextInputDlg = false
                            val confirmAction = {
                                mainVm.dialogFlow.value = null
                                showNotifTextInputDlg = true
                            }
                            mainVm.dialogFlow.updateDialogOptions(
                                title = homeResources.getString(R.string.i18n_home_template_variables),
                                text = homeResources.getString(R.string.i18n_home_use_variables_in_the_notification_text_n_alt),
                                confirmAction = confirmAction,
                                onDismissRequest = confirmAction,
                            )
                        },
                    )
                }
            },
            text = {
                val titleMaxLen = 32
                val textMaxLen = 64
                Column(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CustomOutlinedTextField(
                        label = { Text(homeResources.getString(R.string.i18n_home_title)) },
                        value = titleValue,
                        placeholder = { Text(text = homeResources.getString(R.string.i18n_home_enter_text_template_variables_are_supported)) },
                        onValueChange = {
                            titleValue = (if (it.length > titleMaxLen) it.take(titleMaxLen) else it)
                                .filter { c -> c !in "\n\r" }
                        },
                        supportingText = {
                            Text(
                                text = "${titleValue.length} / $titleMaxLen",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End,
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(12.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    CustomOutlinedTextField(
                        label = { Text(homeResources.getString(R.string.i18n_home_subtitle)) },
                        value = textValue,
                        placeholder = { Text(text = homeResources.getString(R.string.i18n_home_enter_text_template_variables_are_supported)) },
                        onValueChange = {
                            textValue = if (it.length > textMaxLen) it.take(textMaxLen) else it
                        },
                        supportingText = {
                            Text(
                                text = "${textValue.length} / $textMaxLen",
                                modifier = Modifier.fillMaxWidth(),
                                textAlign = TextAlign.End,
                            )
                        },
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .autoFocus(),
                        contentPadding = PaddingValues(12.dp),
                    )
                }
            },
            onDismissRequest = {
                showNotifTextInputDlg = false
            },
            confirmButton = {
                TextButton(onClick = {
                    context.justHideSoftInput()
                    if (store.customNotifTitle != titleValue || store.customNotifText != textValue) {
                        storeFlow.update {
                            it.copy(
                                customNotifTitle = titleValue,
                                customNotifText = textValue,
                            )
                        }
                        toast(homeResources.getString(R.string.i18n_home_updated))
                    }
                    showNotifTextInputDlg = false
                }) {
                    Text(text = homeResources.getString(R.string.i18n_home_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNotifTextInputDlg = false }) {
                    Text(text = homeResources.getString(R.string.i18n_home_cancel))
                }
            },
        )
    }

    var showA11yBlockDlg by vm.showA11yBlockDlgFlow.asMutableState()
    if (showA11yBlockDlg) {
        BlockA11yDialog(onDismissRequest = { showA11yBlockDlg = false })
    }
    if (vm.showBackupDlgFlow.collectAsState().value) {
        TextListDialog(
            onDismiss = { vm.showBackupDlgFlow.value = false },
            textList = listOf(
                homeResources.getString(R.string.i18n_home_import_backup) to vm.viewModelScope.launchAsFn(Dispatchers.IO) {
                    val uri = context.pickFile("application/zip")
                    if (uri != null) {
                        BackupUtils.importBackUpData(uri, mainVm)
                    }
                },
                homeResources.getString(R.string.i18n_home_export_backup) to {
                    vm.showExportBackupDlgFlow.value = true
                },
            ),
        )
    }
    if (vm.showExportBackupDlgFlow.collectAsState().value) {
        TextListDialog(
            onDismiss = { vm.showExportBackupDlgFlow.value = false },
            textList = listOf(
                homeResources.getString(R.string.i18n_home_share_with_another_app) to vm.viewModelScope.launchAsFn(Dispatchers.IO) {
                    val file = BackupUtils.exportBackUpData()
                    context.shareFile(file, homeResources.getString(R.string.i18n_home_share_backup_file))
                },
                homeResources.getString(R.string.i18n_home_save_to_downloads) to vm.viewModelScope.launchAsFn(Dispatchers.IO) {
                    val file = BackupUtils.exportBackUpData()
                    context.saveFileToDownloads(file)
                },
            ),
        )
    }

    val reduced = LocalLiquidGlassAccessibility.current.reduceMotion
    val expand = expandVertically(LiquidGlassMotion.gentleSpring(reduced)) +
        fadeIn(LiquidGlassMotion.colorTween(reduced))
    val collapse = shrinkVertically(LiquidGlassMotion.gentleSpring(reduced)) +
        fadeOut(LiquidGlassMotion.colorTween(reduced, 120))
    val scrollKey = rememberSaveable { mutableIntStateOf(0) }
    val (scrollBehavior, scrollState) = useScrollBehaviorState(scrollKey)
    LaunchedEffect(null) {
        mainVm.resetPageScrollEvent.collect {
            if (it == BottomNavItem.Settings) {
                scrollKey.intValue++
            }
        }
    }
    val largeTitleCollapse by rememberHomeTitleCollapse { scrollState.value.toFloat() }
    val checkUpdating by mainVm.updateStatus.checkUpdatingFlow.collectAsState()

    return ScaffoldExt(
        navItem = BottomNavItem.Settings,
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                isScrolled = { scrollState.value > 0 },
                inlineTitleAlpha = { largeTitleCollapse },
                title = {
                    Text(text = BottomNavItem.Settings.label)
                },
            )
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(top = contentPadding.calculateTopPadding() + 4.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(modifier = Modifier.liquidGlassContentWidth()) {
                LiquidGlassLargeTitle(
                    title = BottomNavItem.Settings.label,
                    collapseFraction = { largeTitleCollapse },
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                )

                // Section 1: Apps (first visible row, smoke-tested contract)
                SettingsSectionHeaderRow(title = homeResources.getString(R.string.pause_settings_apps))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    SettingItem(
                        title = APP_LIST_TITLE,
                        subtitle = homeResources.getString(R.string.i18n_home_view_app_rules_and_manage_the_allowlist),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.GridApps, tone = SettingsTone.Blue)
                        },
                        onClick = { mainVm.navigatePage(AppListRoute) },
                    )
                }

                // Section 2: Permissions and runtime
                val scope = rememberCoroutineScope()
                val shizukuContext by shizukuContextFlow.collectAsState()
                val pauseForSelectedAppsEnabled = store.enableBlockA11yAppList && shizukuContext.ok
                val lazyOn = remember(scope) {
                    combine(storeFlow, shizukuContextFlow) { s, ctx ->
                        s.enableBlockA11yAppList && ctx.ok
                    }
                        .distinctUntilChanged()
                        .debounce(300)
                        .stateIn(
                            scope,
                            SharingStarted.Eagerly,
                            storeFlow.value.enableBlockA11yAppList && shizukuContextFlow.value.ok,
                        )
                }.collectAsState()
                SettingsSectionHeaderRow(title = homeResources.getString(R.string.settings_runtime))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    val runtime by sdpRuntimeFeatureCoordinator.statusFlow.collectAsState()
                    val mode by mainVm.automatorModeFlow.collectAsState()
                    val overlay by canDrawOverlaysState.stateFlow.collectAsState()
                    val notifications by notificationState.stateFlow.collectAsState()
                    val status = when {
                        runtime.switching -> R.string.home_details_mode_status_switching
                        runtime.connected -> R.string.home_details_mode_status_connected
                        else -> R.string.home_details_mode_status_disconnected
                    }
                    val runtimeTone = when {
                        runtime.connected -> SettingsTone.Green
                        runtime.switching -> SettingsTone.Blue
                        else -> SettingsTone.Orange
                    }
                    val notificationsRequired = store.enableStatusService || store.accessibilityGuardEnabled
                    val notificationTone = when {
                        notifications -> SettingsTone.Green
                        notificationsRequired -> SettingsTone.Orange
                        else -> SettingsTone.Neutral
                    }
                    fun permission(granted: Boolean) =
                        homeResources.getString(if (granted) R.string.settings_on else R.string.settings_off)
                    val runtimeTitle = homeResources.getString(status, (runtime.mode ?: mode).label)
                    val permissionsSummary = homeResources.getString(
                        R.string.settings_permissions,
                        permission(overlay),
                        permission(notifications),
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { stateDescription = permissionsSummary }
                            .clickable(
                                onClick = throttle { mainVm.navigatePage(AuthA11yRoute) },
                                onClickLabel = homeResources.getString(R.string.i18n_pages_open, runtimeTitle),
                            )
                            .itemPadding(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SettingsIconBadge(
                                imageVector = PerfIcon.VerifiedUser,
                                tone = runtimeTone,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = runtimeTitle,
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            SettingsStatusPill(
                                text = homeResources.getString(R.string.settings_required_tag),
                                tone = runtimeTone,
                                showDot = true,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            PerfIcon(
                                imageVector = PerfIcon.KeyboardArrowRight,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                contentDescription = null,
                            )
                        }
                        FlowRow(
                            modifier = Modifier.padding(start = 48.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SettingsStatusPill(
                                text = homeResources.getString(R.string.settings_overlay_status, permission(overlay)),
                                tone = if (overlay) SettingsTone.Green else SettingsTone.Neutral,
                                showDot = true,
                            )
                            SettingsStatusPill(
                                text = homeResources.getString(
                                    R.string.settings_notifications_status,
                                    permission(notifications),
                                ),
                                tone = notificationTone,
                                showDot = true,
                            )
                        }
                        if (!overlay || (!notifications && !notificationsRequired)) {
                            Text(
                                text = homeResources.getString(R.string.settings_permission_hint_optional),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 48.dp),
                            )
                        }
                    }

                    if (store.useAutomation) {
                        LiquidGlassInsetDivider(startIndent = 56.dp)
                        SettingItem(
                            title = homeResources.getString(R.string.settings_scope),
                            leadingContent = {
                                SettingsIconBadge(imageVector = PerfIcon.CenterFocusWeak, tone = SettingsTone.Indigo)
                            },
                            onClick = { mainVm.navigatePage(A11YScopeAppListRoute) },
                        )
                    }
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = homeResources.getString(R.string.i18n_home_pause_for_selected_apps),
                        subtitle = homeResources.getString(R.string.i18n_home_pause_the_service_in_allowlisted_apps),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Block, tone = SettingsTone.Orange)
                        },
                        checked = pauseForSelectedAppsEnabled,
                        onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                            if (it) {
                                showA11yBlockDlg = true
                            } else {
                                storeFlow.value = store.copy(enableBlockA11yAppList = false)
                                fixRestartAutomatorService()
                            }
                        },
                    )
                    AnimatedVisibility(enter = expand, exit = collapse, visible = lazyOn.value) {
                        Column {
                            LiquidGlassInsetDivider(startIndent = 56.dp)
                            SettingItem(
                                title = homeResources.getString(R.string.settings_pause),
                                leadingContent = {
                                    SettingsIconBadge(imageVector = PerfIcon.Apps, tone = SettingsTone.Orange)
                                },
                                onClickLabel = homeResources.getString(R.string.i18n_home_open_the_accessibility_allowlist),
                                onClick = { mainVm.navigatePage(BlockA11yAppListRoute) },
                            )
                        }
                    }
                }

                // Section 3: Appearance and feedback
                SettingsSectionHeaderRow(title = homeResources.getString(R.string.settings_appearance))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    val locale = homeResources.configuration.locales[0]
                    SettingItem(
                        title = homeResources.getString(R.string.settings_language),
                        subtitle = locale.getDisplayName(locale),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Title, tone = SettingsTone.Blue)
                        },
                        onClick = {
                            val opened = Build.VERSION.SDK_INT >= 33 && context.tryStartActivity(
                                Intent(
                                    Settings.ACTION_APP_LOCALE_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                            )
                            if (!opened) {
                                toast(
                                    homeResources.getString(
                                        R.string.settings_language_unavailable,
                                        locale.getDisplayName(locale),
                                    )
                                )
                            }
                        },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextMenu(
                        title = homeResources.getString(R.string.i18n_home_dark_mode),
                        option = DarkThemeOption.objects.findOption(store.enableDarkTheme),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.DarkMode, tone = SettingsTone.Indigo)
                        },
                        onOptionChange = {
                            storeFlow.update { s -> s.copy(enableDarkTheme = it.value) }
                        },
                    )

                    if (AndroidTarget.S) {
                        LiquidGlassInsetDivider(startIndent = 56.dp)
                        TextSwitch(
                            title = homeResources.getString(R.string.i18n_home_dynamic_colors),
                            subtitle = homeResources.getString(R.string.i18n_home_use_the_system_accent_color_in_liquid),
                            leadingContent = {
                                SettingsIconBadge(imageVector = PerfIcon.AutoMode, tone = SettingsTone.Teal)
                            },
                            checked = store.enableDynamicColor,
                            onCheckedChange = {
                                storeFlow.update { s -> s.copy(enableDynamicColor = it) }
                            },
                        )
                    }

                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = homeResources.getString(R.string.i18n_home_reduce_transparency),
                        subtitle = homeResources.getString(R.string.i18n_home_use_high_contrast_opaque_surfaces_for_liquid),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Layers, tone = SettingsTone.Neutral)
                        },
                        checked = store.reduceTransparency,
                        onCheckedChange = {
                            storeFlow.update { s -> s.copy(reduceTransparency = it) }
                        },
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    TextSwitch(
                        title = homeResources.getString(R.string.positive_settings_enable_title),
                        subtitle = homeResources.getString(R.string.positive_settings_enable_subtitle),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Mindful, tone = SettingsTone.Green)
                        },
                        checked = store.enablePositiveReinforcement,
                        onCheckedChange = { enabled ->
                            storeFlow.update { s -> s.copy(enablePositiveReinforcement = enabled) }
                        },
                    )
                    AnimatedVisibility(enter = expand, exit = collapse, visible = store.enablePositiveReinforcement) {
                        Column {
                            LiquidGlassInsetDivider(startIndent = 56.dp)
                            TextSwitch(
                                title = homeResources.getString(R.string.positive_settings_haptics_title),
                                subtitle = homeResources.getString(R.string.positive_settings_haptics_subtitle),
                                leadingContent = {
                                    SettingsIconBadge(imageVector = PerfIcon.AutoMode, tone = SettingsTone.Teal)
                                },
                                checked = store.enablePositiveHaptics,
                                onCheckedChange = { enabled ->
                                    storeFlow.update { s -> s.copy(enablePositiveHaptics = enabled) }
                                },
                            )
                        }
                    }
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = homeResources.getString(R.string.digital_garden_settings_title),
                        subtitle = homeResources.getString(R.string.digital_garden_settings_subtitle),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Eco, tone = SettingsTone.Green)
                        },
                        checked = store.enableDigitalGarden,
                        onCheckedChange = { enabled ->
                            storeFlow.update { s -> s.copy(enableDigitalGarden = enabled) }
                            DigitalGardenWidget.refreshAll(context)
                        },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = homeResources.getString(R.string.positive_settings_preview_title),
                        subtitle = homeResources.getString(R.string.positive_settings_preview_subtitle),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Image, tone = SettingsTone.Blue)
                        },
                        onClick = { showPositivePreviewDlg = true },
                    )
                }

                // Section 4: Notifications and updates
                SettingsSectionHeaderRow(title = homeResources.getString(R.string.settings_notifications))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    val showToastSettingsDlg by vm.showToastSettingsDlgFlow.asMutableState()
                    TextSwitch(
                        title = homeResources.getString(R.string.i18n_home_rule_notifications),
                        subtitle = store.actionToast,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Notifications, tone = SettingsTone.Blue)
                        },
                        checked = store.toastWhenClick,
                        onClickLabel = homeResources.getString(R.string.i18n_home_edit_rule_notifications),
                        onClick = { showToastInputDlg = true },
                        suffixIcon = {
                            PerfCustomIconButton(
                                size = 32.dp,
                                iconSize = 20.dp,
                                onClickLabel = homeResources.getString(R.string.i18n_home_open_notification_options),
                                onClick = { vm.showToastSettingsDlgFlow.update { !it } },
                                id = R.drawable.ic_page_info,
                                contentDescription = homeResources.getString(R.string.i18n_home_notification_options),
                                tint = if (showToastSettingsDlg) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                            )
                        },
                        onCheckedChange = {
                            storeFlow.value = store.copy(toastWhenClick = it)
                        },
                    )

                    AnimatedVisibility(enter = expand, exit = collapse, visible = showToastSettingsDlg) {
                        Column {
                            LiquidGlassInsetDivider(startIndent = 56.dp)
                            TextSwitch(
                                title = homeResources.getString(R.string.i18n_home_notification_style),
                                subtitle = homeResources.getString(R.string.i18n_home_use_system_style),
                                suffix = homeResources.getString(R.string.i18n_home_view_limitations),
                                leadingContent = {
                                    SettingsIconBadge(imageVector = PerfIcon.Info, tone = SettingsTone.Neutral)
                                },
                                onSuffixClick = {
                                    mainVm.dialogFlow.updateDialogOptions(
                                        title = homeResources.getString(R.string.i18n_home_system_limitations),
                                        text = homeResources.getString(R.string.i18n_home_android_limits_how_often_system_toasts_appear),
                                    )
                                },
                                checked = store.useSystemToast,
                                onCheckedChange = {
                                    storeFlow.value = store.copy(useSystemToast = it)
                                },
                            )
                            LiquidGlassInsetDivider(startIndent = 56.dp)
                            TextSwitch(
                                title = homeResources.getString(R.string.i18n_home_show_touch_trails),
                                subtitle = homeResources.getString(R.string.i18n_home_show_where_an_action_occurred),
                                leadingContent = {
                                    SettingsIconBadge(imageVector = PerfIcon.CenterFocusWeak, tone = SettingsTone.Teal)
                                },
                                checked = TrackService.isRunning.collectAsState().value,
                                onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                                    if (it) {
                                        mainVm.dialogFlow.waitResult(
                                            title = homeResources.getString(R.string.i18n_home_before_you_enable_this),
                                            text = homeResources.getString(R.string.i18n_home_shows_a_temporary_overlay_marking_each_tap),
                                            confirmText = homeResources.getString(R.string.i18n_home_continue),
                                        )
                                        requiredPermission(context, foregroundServiceSpecialUseState)
                                        requiredPermission(context, notificationState)
                                        requiredPermission(context, canDrawOverlaysState)
                                        TrackService.start()
                                    } else {
                                        TrackService.stop()
                                    }
                                },
                            )
                        }
                    }

                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    val statusRunning by StatusService.isRunning.collectAsState()
                    var statusStarting by remember { mutableStateOf(false) }
                    var statusStartFailed by rememberSaveable { mutableStateOf(false) }
                    LaunchedEffect(statusRunning) {
                        if (statusRunning) {
                            statusStartFailed = false
                        }
                    }
                    val statusChecked = statusRunning && store.enableStatusService
                    val onStatusCheckedChange = vm.viewModelScope.launchAsFn<Boolean> { enabled ->
                        if (statusStarting) return@launchAsFn
                        if (enabled) {
                            statusStartFailed = false
                            statusStarting = true
                            try {
                                val started = StatusService.requestStart(context)
                                if (!started) {
                                    statusStartFailed = true
                                    toast(homeResources.getString(R.string.home_details_persistent_notification_start_failed))
                                }
                            } catch (e: CancellationException) {
                                if (!StatusService.isRunning.value) {
                                    statusStartFailed = true
                                }
                                throw e
                            } catch (e: Throwable) {
                                statusStartFailed = true
                                throw e
                            } finally {
                                statusStarting = false
                            }
                        } else if (storeFlow.value.accessibilityGuardEnabled) {
                            toast(homeResources.getString(R.string.i18n_home_turn_off_accessibility_protection_first))
                        } else {
                            statusStartFailed = false
                            StatusService.stop()
                            storeFlow.update { it.copy(enableStatusService = false) }
                        }
                    }
                    val statusSubtitle = when {
                        statusStarting -> homeResources.getString(R.string.home_details_persistent_notification_starting)
                        statusStartFailed -> homeResources.getString(R.string.home_details_persistent_notification_start_failed)
                        store.accessibilityGuardEnabled && statusRunning -> {
                            homeResources.getString(R.string.home_details_persistent_notification_guard_active)
                        }
                        store.enableStatusService && !statusRunning -> {
                            homeResources.getString(R.string.home_details_persistent_notification_not_running)
                        }
                        else -> homeResources.getString(R.string.i18n_home_show_service_status_and_statistics)
                    }
                    val statusBadgeTone = when {
                        statusStartFailed || (store.enableStatusService && !statusRunning) -> SettingsTone.Orange
                        statusChecked -> SettingsTone.Green
                        else -> SettingsTone.Neutral
                    }
                    val onStatusRowClick = throttle { onStatusCheckedChange(!statusChecked) }
                    TextSwitch(
                        title = homeResources.getString(R.string.i18n_home_persistent_notification),
                        subtitle = statusSubtitle,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.VerifiedUser, tone = statusBadgeTone)
                        },
                        checked = statusChecked,
                        enabled = !statusStarting,
                        onClick = if (statusStarting) null else onStatusRowClick,
                        onCheckedChange = onStatusCheckedChange,
                    )

                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    val subsStatus by vm.subsStatusFlow.collectAsState()
                    TextSwitch(
                        title = homeResources.getString(R.string.i18n_home_notification_text),
                        subtitle = if (store.useCustomNotifText) {
                            store.customNotifTitle + " / " + store.customNotifText
                        } else {
                            subsStatus
                        },
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.TextFields, tone = SettingsTone.Indigo)
                        },
                        checked = store.useCustomNotifText,
                        onClickLabel = homeResources.getString(R.string.i18n_home_edit_notification_text),
                        onClick = { showNotifTextInputDlg = true },
                        onCheckedChange = {
                            storeFlow.value = store.copy(useCustomNotifText = it)
                        },
                    )

                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = homeResources.getString(R.string.i18n_home_hide_from_recents),
                        subtitle = homeResources.getString(R.string.i18n_home_hide_the_task_card_in_recents),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Layers, tone = SettingsTone.Neutral)
                        },
                        checked = store.excludeFromRecents,
                        onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                            if (it) {
                                mainVm.dialogFlow.waitResult(
                                    title = homeResources.getString(R.string.i18n_home_hide_from_recents),
                                    text = homeResources.getString(R.string.i18n_home_hiding_the_card_can_prevent_some_devices),
                                    confirmText = homeResources.getString(R.string.i18n_home_continue),
                                )
                            }
                            storeFlow.value = store.copy(excludeFromRecents = !store.excludeFromRecents)
                        },
                    )

                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = homeResources.getString(R.string.i18n_pages_check_for_updates),
                        subtitle = homeResources.getString(R.string.stable_check_hint),
                        imageVector = null,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Autorenew, tone = SettingsTone.Blue)
                        },
                        trailingContent = {
                            RotatingLoadingIcon(loading = checkUpdating)
                        },
                        onClick = { mainVm.updateStatus.checkUpdate(true) },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = homeResources.getString(R.string.i18n_pages_swipegap_releases),
                        imageVector = PerfIcon.OpenInNew,
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Download, tone = SettingsTone.Teal)
                        },
                        onClick = { mainVm.openUrl(RELEASES_PAGE_URL) },
                    )
                }

                // Section 5: Data and privacy
                SettingsSectionHeaderRow(title = homeResources.getString(R.string.settings_data))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    SettingItem(
                        title = homeResources.getString(R.string.i18n_home_backup_and_restore),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Save, tone = SettingsTone.Blue)
                        },
                        onClick = {
                            vm.viewModelScope.launchTry {
                                mainVm.dialogFlow.waitResult(
                                    title = homeResources.getString(R.string.i18n_home_backup_and_restore),
                                    text = homeResources.getString(R.string.backup_scope),
                                    dismissRequest = true,
                                )
                                vm.showBackupDlgFlow.value = true
                            }
                        },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = homeResources.getString(R.string.i18n_pages_privacy_policy),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.VerifiedUser, tone = SettingsTone.Green)
                        },
                        onClick = { showPrivacy = true },
                    )
                }

                // Section 6: Advanced and diagnostics
                SettingsSectionHeaderRow(title = homeResources.getString(R.string.settings_advanced))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    SettingItem(
                        title = homeResources.getString(R.string.i18n_home_advanced_settings),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Settings, tone = SettingsTone.Indigo)
                        },
                        onClick = { mainVm.navigatePage(AdvancedPageRoute) },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = homeResources.getString(R.string.i18n_pages_export_logs),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Share, tone = SettingsTone.Teal)
                        },
                        onClick = { mainVm.showShareLogDlgFlow.value = true },
                    )
                }

                // Section 7: About and open source
                SettingsSectionHeaderRow(title = homeResources.getString(R.string.settings_about))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    SettingItem(
                        title = homeResources.getString(R.string.i18n_home_about),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Info, tone = SettingsTone.Teal)
                        },
                        trailingContent = {
                            SettingsStatusPill(
                                text = META.versionName,
                                tone = SettingsTone.Neutral,
                                tabularNumbers = true,
                            )
                        },
                        onClick = { mainVm.navigatePage(AboutRoute) },
                    )
                }

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + 24.dp))
            }
        }
    }
}
