package io.github.wskeei.swipegap.ui

import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import com.dylanc.activityresult.launcher.launchForResult
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.permission.foregroundServiceSpecialUseState
import io.github.wskeei.swipegap.permission.notificationState
import io.github.wskeei.swipegap.permission.requiredPermission
import io.github.wskeei.swipegap.permission.shizukuGrantedState
import io.github.wskeei.swipegap.service.ActivityService
import io.github.wskeei.swipegap.service.ButtonService
import io.github.wskeei.swipegap.service.EventService
import io.github.wskeei.swipegap.service.HttpService
import io.github.wskeei.swipegap.service.ScreenshotService
import io.github.wskeei.swipegap.shizuku.shizukuContextFlow
import io.github.wskeei.swipegap.shizuku.updateBinderMutex
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.component.AuthCard
import io.github.wskeei.swipegap.ui.component.CustomOutlinedTextField
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassDestructiveButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassInsetDivider
import io.github.wskeei.swipegap.ui.component.LiquidGlassScaffold
import io.github.wskeei.swipegap.ui.component.LiquidGlassTextField
import io.github.wskeei.swipegap.ui.component.PerfCustomIconButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.PerfTopAppBar
import io.github.wskeei.swipegap.ui.component.SettingItem
import io.github.wskeei.swipegap.ui.component.SettingsIconBadge
import io.github.wskeei.swipegap.ui.component.SettingsSectionHeaderRow
import io.github.wskeei.swipegap.ui.component.SettingsStatusPill
import io.github.wskeei.swipegap.ui.component.SettingsTone
import io.github.wskeei.swipegap.ui.component.TextSwitch
import io.github.wskeei.swipegap.ui.component.autoFocus
import io.github.wskeei.swipegap.ui.component.liquidGlassContentWidth
import io.github.wskeei.swipegap.ui.component.rememberSettingsToneColors
import io.github.wskeei.swipegap.ui.component.waitResult
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.style.EmptyHeight
import io.github.wskeei.swipegap.ui.style.itemHorizontalPadding
import io.github.wskeei.swipegap.util.AndroidTarget
import io.github.wskeei.swipegap.util.ProjectLinks
import io.github.wskeei.swipegap.util.appInfoMapFlow
import io.github.wskeei.swipegap.util.launchAsFn
import io.github.wskeei.swipegap.util.needsScreenshotSetup
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import li.songe.selector.Selector

@Serializable
data object AdvancedPageRoute : NavKey

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdvancedPage() {
    val pageResources = LocalResources.current
    val context = LocalActivity.current as MainActivity
    val mainVm = LocalMainViewModel.current
    val vm = viewModel<AdvancedVm>()
    val store by storeFlow.collectAsState()

    var showEditPortDlg by vm.showEditPortDlgFlow.asMutableState()
    if (showEditPortDlg) {
        val portRange = remember { 1000 to 65535 }
        val placeholderText = remember {
            pageResources.getString(
                R.string.i18n_pages_enter_a_whole_number_from_to,
                portRange.first.toString(),
                portRange.second.toString(),
            )
        }
        var value by remember { mutableStateOf(store.httpServerPort.toString()) }
        LiquidGlassAlertDialog(
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text(text = pageResources.getString(R.string.i18n_pages_server_port)) },
            text = {
                LiquidGlassTextField(
                    value = value,
                    placeholder = { Text(text = placeholderText) },
                    onValueChange = { value = it.filter { c -> c.isDigit() }.take(5) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .autoFocus(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    supportingText = {
                        Text(
                            text = "${value.length} / 5",
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.End,
                        )
                    },
                )
            },
            onDismissRequest = { showEditPortDlg = false },
            confirmButton = {
                TextButton(
                    enabled = value.isNotEmpty(),
                    onClick = {
                        val newPort = value.toIntOrNull()
                        if (newPort == null || !(portRange.first <= newPort && newPort <= portRange.second)) {
                            toast(placeholderText)
                            return@TextButton
                        }
                        showEditPortDlg = false
                        if (newPort != store.httpServerPort) {
                            storeFlow.value = store.copy(httpServerPort = newPort)
                            toast(pageResources.getString(R.string.i18n_pages_updated))
                        }
                    },
                ) {
                    Text(text = pageResources.getString(R.string.i18n_pages_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditPortDlg = false }) {
                    Text(text = pageResources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }

    var showShizukuState by vm.showShizukuStateFlow.asMutableState()
    if (showShizukuState) {
        val onDismissRequest = { showShizukuState = false }
        LiquidGlassAlertDialog(
            title = { Text(text = pageResources.getString(R.string.i18n_pages_authorization_status)) },
            text = {
                val states = shizukuContextFlow.collectAsState().value.states
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    states.forEach { (name, value) ->
                        val active = value != null
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PerfIcon(
                                imageVector = if (active) PerfIcon.Check else PerfIcon.Close,
                                modifier = Modifier.size(16.dp),
                                tint = if (active) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                                contentDescription = null,
                            )
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                textDecoration = if (active) null else TextDecoration.LineThrough,
                            )
                        }
                    }
                }
            },
            onDismissRequest = onDismissRequest,
            confirmButton = {
                TextButton(onClick = onDismissRequest) {
                    Text(text = pageResources.getString(R.string.i18n_pages_got_it))
                }
            },
        )
    }

    var showCaptureScreenshotDlg by vm.showCaptureScreenshotDlgFlow.asMutableState()
    if (showCaptureScreenshotDlg) {
        var appIdValue by remember { mutableStateOf(store.screenshotTargetAppId) }
        var eventSelectorValue by remember { mutableStateOf(store.screenshotEventSelector) }
        LiquidGlassAlertDialog(
            properties = DialogProperties(dismissOnClickOutside = false),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = pageResources.getString(R.string.i18n_pages_screenshot_snapshot))
                    PerfIconButton(
                        imageVector = PerfIcon.HelpOutline,
                        onClick = throttle {
                            showCaptureScreenshotDlg = false
                            mainVm.openUrl(ProjectLinks.SNAPSHOTS)
                        },
                    )
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CustomOutlinedTextField(
                        label = { Text(pageResources.getString(R.string.i18n_pages_app_id)) },
                        value = appIdValue,
                        placeholder = { Text(text = pageResources.getString(R.string.i18n_pages_enter_the_target_app_id)) },
                        onValueChange = { appIdValue = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CustomOutlinedTextField(
                        label = { Text(pageResources.getString(R.string.i18n_pages_event_selector_a08049)) },
                        value = eventSelectorValue,
                        placeholder = { Text(text = pageResources.getString(R.string.i18n_pages_enter_the_event_selector)) },
                        onValueChange = { eventSelectorValue = it },
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .autoFocus(),
                    )
                }
            },
            onDismissRequest = { showCaptureScreenshotDlg = false },
            confirmButton = {
                TextButton(
                    onClick = throttle {
                        if (appIdValue == store.screenshotTargetAppId && eventSelectorValue == store.screenshotEventSelector) {
                            showCaptureScreenshotDlg = false
                            return@throttle
                        }
                        if (appIdValue.isNotEmpty() && !appInfoMapFlow.value.contains(appIdValue)) {
                            toast(pageResources.getString(R.string.i18n_pages_invalid_app_id))
                            return@throttle
                        }
                        if (eventSelectorValue.isNotEmpty()) {
                            val s = Selector.parseOrNull(eventSelectorValue)
                            if (s == null) {
                                toast(pageResources.getString(R.string.i18n_pages_invalid_event_selector))
                                return@throttle
                            }
                        }
                        storeFlow.update {
                            it.copy(
                                screenshotTargetAppId = appIdValue,
                                screenshotEventSelector = eventSelectorValue,
                            )
                        }
                        toast(pageResources.getString(R.string.i18n_pages_updated))
                        showCaptureScreenshotDlg = false
                    },
                ) {
                    Text(text = pageResources.getString(R.string.i18n_pages_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCaptureScreenshotDlg = false }) {
                    Text(text = pageResources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }

    var showHttpSettingDlg by rememberSaveable { mutableStateOf(false) }
    val shizukuGranted by shizukuGrantedState.stateFlow.collectAsState()
    val binderUpdating by updateBinderMutex.state.collectAsState()
    val server by HttpService.httpServerFlow.collectAsState()
    val httpServerRunning = server != null
    val localNetworkIps by HttpService.localNetworkIpsFlow.collectAsState()

    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    LiquidGlassScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            PerfTopAppBar(
                scrollBehavior = scrollBehavior,
                navigationIcon = {
                    PerfIconButton(
                        imageVector = PerfIcon.ArrowBack,
                        onClick = { mainVm.popPage() },
                    )
                },
                title = { Text(text = pageResources.getString(R.string.i18n_pages_advanced_settings)) },
            )
        },
    ) { contentPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(top = contentPadding.calculateTopPadding() + 4.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.liquidGlassContentWidth(),
            ) {
                // Section 1: Runtime & Shizuku
                SettingsSectionHeaderRow(
                    title = pageResources.getString(R.string.advanced_section_shizuku),
                    trailing = {
                        SettingsStatusPill(
                            text = pageResources.getString(
                                if (shizukuGranted) R.string.advanced_shizuku_status_ok else R.string.advanced_shizuku_status_off
                            ),
                            tone = if (shizukuGranted) SettingsTone.Green else SettingsTone.Blue,
                            leadingIcon = PerfIcon.Api,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = pageResources.getString(R.string.i18n_pages_open_shizuku_status),
                                    onClick = throttle { showShizukuState = true },
                                ),
                        )
                    },
                )
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    AnimatedVisibility(store.enableShizuku && !shizukuGranted) {
                        Column {
                            AuthCard(
                                title = pageResources.getString(R.string.i18n_pages_not_authorized),
                                subtitle = pageResources.getString(R.string.i18n_pages_tap_to_grant_access),
                                onAuthClick = { mainVm.requestShizuku() },
                            )
                            LiquidGlassInsetDivider(startIndent = 56.dp)
                        }
                    }
                    TextSwitch(
                        title = pageResources.getString(R.string.i18n_pages_enable_optimizations),
                        subtitle = pageResources.getString(R.string.i18n_pages_grant_additional_permissions_to_enable_optimizations),
                        suffix = pageResources.getString(R.string.i18n_pages_learn_more),
                        suffixUnderline = true,
                        onSuffixClick = { mainVm.openUrl(ProjectLinks.SHIZUKU) },
                        leadingContent = {
                            SettingsIconBadge(
                                imageVector = PerfIcon.Api,
                                tone = if (shizukuGranted && store.enableShizuku) SettingsTone.Green else SettingsTone.Indigo,
                            )
                        },
                        checked = store.enableShizuku,
                        suffixIcon = {
                            if (binderUpdating) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            }
                        },
                        onCheckedChange = { mainVm.switchEnableShizuku(it) },
                        onClick = null,
                    )
                }

                // Section 2: HTTP local debugging
                SettingsSectionHeaderRow(
                    title = pageResources.getString(R.string.advanced_section_http),
                    trailing = if (httpServerRunning) {
                        {
                            SettingsStatusPill(
                                text = pageResources.getString(R.string.advanced_http_running, store.httpServerPort),
                                tone = SettingsTone.Green,
                                showDot = true,
                                tabularNumbers = true,
                            )
                        }
                    } else {
                        null
                    },
                )
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    TextSwitch(
                        title = pageResources.getString(R.string.i18n_pages_http_service),
                        subtitle = pageResources.getString(R.string.i18n_pages_connect_from_a_browser_for_debugging),
                        leadingContent = {
                            SettingsIconBadge(
                                imageVector = PerfIcon.Memory,
                                tone = if (httpServerRunning) SettingsTone.Green else SettingsTone.Teal,
                            )
                        },
                        suffixIcon = {
                            PerfCustomIconButton(
                                size = 32.dp,
                                iconSize = 20.dp,
                                onClickLabel = pageResources.getString(R.string.i18n_pages_open_http_settings),
                                onClick = { showHttpSettingDlg = !showHttpSettingDlg },
                                id = R.drawable.ic_page_info,
                                contentDescription = pageResources.getString(R.string.i18n_pages_http_settings),
                                tint = if (showHttpSettingDlg) MaterialTheme.colorScheme.primary else LocalContentColor.current,
                            )
                        },
                        checked = httpServerRunning,
                        onCheckedChange = throttle(
                            fn = vm.viewModelScope.launchAsFn<Boolean> {
                                if (it) {
                                    mainVm.dialogFlow.waitResult(
                                        title = pageResources.getString(R.string.i18n_pages_http_service),
                                        text = pageResources.getString(R.string.http_consent),
                                        dismissRequest = true,
                                    )
                                    requiredPermission(context, foregroundServiceSpecialUseState)
                                    requiredPermission(context, notificationState)
                                    HttpService.start()
                                } else {
                                    HttpService.stop()
                                }
                            },
                        ),
                    )
                    if (httpServerRunning) {
                        LiquidGlassInsetDivider(startIndent = 56.dp)
                        HttpRunningPanel(
                            port = store.httpServerPort,
                            localNetworkIps = localNetworkIps,
                            onOpenUrl = { url -> mainVm.openUrl(url) },
                            onStop = { HttpService.stop() },
                        )
                    }
                    AnimatedVisibility(visible = showHttpSettingDlg) {
                        Column {
                            LiquidGlassInsetDivider(startIndent = 56.dp)
                            SettingItem(
                                title = pageResources.getString(R.string.i18n_pages_server_port),
                                imageVector = PerfIcon.Edit,
                                leadingContent = {
                                    SettingsIconBadge(imageVector = PerfIcon.Edit, tone = SettingsTone.Neutral)
                                },
                                trailingContent = {
                                    SettingsStatusPill(
                                        text = store.httpServerPort.toString(),
                                        tone = SettingsTone.Neutral,
                                        tabularNumbers = true,
                                    )
                                },
                                onClickLabel = pageResources.getString(R.string.i18n_pages_edit_server_port),
                                onClick = {
                                    showHttpSettingDlg = false
                                    showEditPortDlg = true
                                },
                            )
                            LiquidGlassInsetDivider(startIndent = 56.dp)
                            TextSwitch(
                                title = pageResources.getString(R.string.i18n_pages_clear_subscriptions),
                                subtitle = pageResources.getString(R.string.i18n_pages_remove_in_memory_subscriptions_when_the),
                                leadingContent = {
                                    SettingsIconBadge(imageVector = PerfIcon.Delete, tone = SettingsTone.Orange)
                                },
                                checked = store.autoClearMemorySubs,
                                onCheckedChange = {
                                    storeFlow.update {
                                        it.copy(autoClearMemorySubs = !it.autoClearMemorySubs)
                                    }
                                },
                            )
                        }
                    }
                }

                // Section 3: Snapshots & screen capture
                SettingsSectionHeaderRow(title = pageResources.getString(R.string.i18n_pages_snapshots))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    SettingItem(
                        title = pageResources.getString(R.string.i18n_pages_saved_snapshots),
                        subtitle = pageResources.getString(R.string.i18n_pages_app_screen_hierarchy_and_screenshots),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Image, tone = SettingsTone.Blue)
                        },
                        onClick = { mainVm.navigatePage(SnapshotPageRoute) },
                    )

                    if (!AndroidTarget.R) {
                        LiquidGlassInsetDivider(startIndent = 56.dp)
                        val screenshotRunning by ScreenshotService.isRunning.collectAsState()
                        TextSwitch(
                            title = pageResources.getString(R.string.i18n_pages_screen_capture_service),
                            subtitle = pageResources.getString(R.string.i18n_pages_snapshots_require_screen_capture),
                            leadingContent = {
                                SettingsIconBadge(imageVector = PerfIcon.Layers, tone = SettingsTone.Indigo)
                            },
                            checked = screenshotRunning,
                            onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                                if (it) {
                                    requiredPermission(context, notificationState)
                                    val mediaProjectionManager =
                                        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                                    val activityResult =
                                        context.launcher.launchForResult(mediaProjectionManager.createScreenCaptureIntent())
                                    if (activityResult.resultCode == Activity.RESULT_OK && activityResult.data != null) {
                                        ScreenshotService.start(intent = activityResult.data!!)
                                    }
                                } else {
                                    ScreenshotService.stop()
                                }
                            },
                        )
                    }

                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = pageResources.getString(R.string.i18n_pages_snapshot_button),
                        subtitle = pageResources.getString(R.string.i18n_pages_show_a_button_to_save_a),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.CenterFocusWeak, tone = SettingsTone.Teal)
                        },
                        checked = ButtonService.isRunning.collectAsState().value,
                        onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                            if (it) {
                                requiredPermission(context, foregroundServiceSpecialUseState)
                                requiredPermission(context, notificationState)
                                requiredPermission(context, canDrawOverlaysState)
                                ButtonService.start()
                            } else {
                                ButtonService.stop()
                            }
                        },
                    )

                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = pageResources.getString(R.string.i18n_pages_volume_triggered_snapshot),
                        subtitle = pageResources.getString(R.string.i18n_pages_save_a_snapshot_when_the_volume),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Equalizer, tone = SettingsTone.Orange)
                        },
                        checked = store.captureVolumeChange,
                        onCheckedChange = {
                            storeFlow.value = store.copy(captureVolumeChange = it)
                        },
                    )

                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = pageResources.getString(R.string.i18n_pages_screenshot_snapshot),
                        subtitle = pageResources.getString(R.string.i18n_pages_save_a_snapshot_when_taking_a),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.AutoMode, tone = SettingsTone.Green)
                        },
                        checked = store.captureScreenshot,
                        suffixIcon = {
                            PerfCustomIconButton(
                                size = 32.dp,
                                iconSize = 20.dp,
                                onClickLabel = pageResources.getString(R.string.i18n_pages_configure_screenshot_triggered_snapshots),
                                onClick = throttle { showCaptureScreenshotDlg = true },
                                id = R.drawable.ic_page_info,
                                contentDescription = pageResources.getString(R.string.i18n_pages_screenshot_snapshot_settings),
                            )
                        },
                        onCheckedChange = {
                            storeFlow.value = store.copy(captureScreenshot = it)
                            if (needsScreenshotSetup(it, store.screenshotTargetAppId, store.screenshotEventSelector)) {
                                toast(pageResources.getString(R.string.i18n_pages_set_a_target_app_and_an))
                            }
                        },
                    )

                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = pageResources.getString(R.string.i18n_pages_hide_status_bar),
                        subtitle = pageResources.getString(R.string.i18n_pages_hide_the_status_bar_in_snapshot),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Layers, tone = SettingsTone.Neutral)
                        },
                        checked = store.hideSnapshotStatusBar,
                        onCheckedChange = {
                            storeFlow.value = store.copy(hideSnapshotStatusBar = it)
                        },
                    )

                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = pageResources.getString(R.string.snapshot_save_message),
                        subtitle = pageResources.getString(R.string.i18n_pages_show_saving_snapshot),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Notifications, tone = SettingsTone.Blue)
                        },
                        checked = store.showSaveSnapshotToast,
                        onCheckedChange = {
                            storeFlow.value = store.copy(showSaveSnapshotToast = it)
                        },
                    )
                }

                // Section 4: Activity logs & decision recording
                SettingsSectionHeaderRow(title = pageResources.getString(R.string.advanced_section_logs))
                LiquidGlassGroupedCard(
                    modifier = Modifier.padding(horizontal = itemHorizontalPadding),
                ) {
                    DecisionRecording()
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = pageResources.getString(R.string.i18n_pages_screen_log),
                        subtitle = pageResources.getString(R.string.i18n_pages_screen_transition_log),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.FormatListBulleted, tone = SettingsTone.Blue)
                        },
                        onClick = { mainVm.navigatePage(ActivityLogRoute) },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = pageResources.getString(R.string.i18n_pages_screen_information_service),
                        subtitle = pageResources.getString(R.string.i18n_pages_show_current_screen_information),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Info, tone = SettingsTone.Teal)
                        },
                        checked = ActivityService.isRunning.collectAsState().value,
                        onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                            if (it) {
                                requiredPermission(context, foregroundServiceSpecialUseState)
                                requiredPermission(context, notificationState)
                                requiredPermission(context, canDrawOverlaysState)
                                ActivityService.start()
                            } else {
                                ActivityService.stop()
                            }
                        },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    SettingItem(
                        title = pageResources.getString(R.string.i18n_pages_event_log),
                        subtitle = pageResources.getString(R.string.i18n_pages_accessibility_event_log),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Equalizer, tone = SettingsTone.Indigo)
                        },
                        onClick = { mainVm.navigatePage(A11yEventLogRoute) },
                    )
                    LiquidGlassInsetDivider(startIndent = 56.dp)
                    TextSwitch(
                        title = pageResources.getString(R.string.i18n_pages_event_service),
                        subtitle = pageResources.getString(R.string.i18n_pages_show_accessibility_events),
                        leadingContent = {
                            SettingsIconBadge(imageVector = PerfIcon.Notifications, tone = SettingsTone.Orange)
                        },
                        checked = EventService.isRunning.collectAsState().value,
                        onCheckedChange = vm.viewModelScope.launchAsFn<Boolean> {
                            if (it) {
                                requiredPermission(context, foregroundServiceSpecialUseState)
                                requiredPermission(context, notificationState)
                                requiredPermission(context, canDrawOverlaysState)
                                EventService.start()
                            } else {
                                EventService.stop()
                            }
                        },
                    )
                }

                Spacer(modifier = Modifier.height(contentPadding.calculateBottomPadding() + EmptyHeight * 0.5f))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HttpRunningPanel(
    port: Int,
    localNetworkIps: List<String>,
    onOpenUrl: (String) -> Unit,
    onStop: () -> Unit,
) {
    val resources = LocalResources.current
    val greenTone = rememberSettingsToneColors(SettingsTone.Green)
    val panelShape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .clip(panelShape)
            .background(greenTone.container)
            .border(width = 0.75.dp, color = greenTone.border.copy(alpha = 0.8f), shape = panelShape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SettingsStatusPill(
                text = resources.getString(R.string.advanced_http_running, port),
                tone = SettingsTone.Green,
                showDot = true,
                tabularNumbers = true,
            )
            LiquidGlassDestructiveButton(
                onClick = throttle(fn = onStop),
                tonal = true,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Close,
                    modifier = Modifier.size(15.dp),
                    contentDescription = null,
                )
                Text(text = resources.getString(R.string.http_stop))
            }
        }

        Text(
            text = resources.getString(R.string.i18n_pages_select_the_link_below_to_connect),
            style = MaterialTheme.typography.labelMedium,
            color = greenTone.content,
        )

        val localUrl = "http://127.0.0.1:$port"
        HttpAddressCapsule(
            url = localUrl,
            suffix = resources.getString(R.string.i18n_pages_this_device_only),
            onClick = { onOpenUrl(localUrl) },
        )
        localNetworkIps.forEach { host ->
            val lanUrl = "http://$host:$port"
            HttpAddressCapsule(
                url = lanUrl,
                suffix = null,
                onClick = { onOpenUrl(lanUrl) },
            )
        }
    }
}

@Composable
private fun HttpAddressCapsule(
    url: String,
    suffix: String?,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = throttle(fn = onClick))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
                if (suffix != null) {
                    Text(
                        text = suffix,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            PerfIcon(
                imageVector = PerfIcon.OpenInNew,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.primary,
                contentDescription = null,
            )
        }
    }
}
