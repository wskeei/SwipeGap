package io.github.wskeei.swipegap.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.component.BuiltInPresetsSheet
import io.github.wskeei.swipegap.ui.component.LiquidGlassAlertDialog
import io.github.wskeei.swipegap.ui.component.LiquidGlassModalBottomSheet
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SubscriptionDialogs(
    vm: SubscriptionDetailVm,
    currentLockTarget: LockTarget?,
    currentRuleRequestTarget: RuleUsageRequestTarget?,
    showPresetsSheet: Boolean,
    showPermissionDialog: Boolean,
    dismissLock: () -> Unit,
    dismissRequest: () -> Unit,
    dismissPresets: () -> Unit,
    dismissPermission: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val lockSheetState = rememberModalBottomSheetState()
    val ruleRequestSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    if (currentLockTarget != null) {
        val target = currentLockTarget
        LiquidGlassModalBottomSheet(
            onDismissRequest = { dismissLock() },
            sheetState = lockSheetState,
        ) {
            LockDurationSheet(
                targetName = target.name,
                currentEndTime = target.currentEndTime,
                lockState = vm.lockState,
                onConfirm = {
                    vm.lockTarget(
                        targetType = target.type,
                        appId = target.appId,
                        groupKey = target.groupKey,
                    )
                    scope.launch { lockSheetState.hide() }.invokeOnCompletion {
                        if (!lockSheetState.isVisible) dismissLock()
                    }
                },
            )
        }
    }

    if (currentRuleRequestTarget != null) {
        val target = currentRuleRequestTarget
        LiquidGlassModalBottomSheet(
            onDismissRequest = { dismissRequest() },
            sheetState = ruleRequestSheetState,
        ) {
            RuleUsageRequestSheet(
                target = target,
                onConfirm = { enabled, grantMode, dailyMaxRequests, dailyMaxMinutes ->
                    if (target.groupKey != null) {
                        vm.updateRuleUsageRequestConfig(
                            appId = target.appId,
                            groupKey = target.groupKey,
                            enabled = enabled,
                            grantMode = grantMode,
                            dailyMaxRequests = dailyMaxRequests,
                            dailyMaxMinutes = dailyMaxMinutes,
                        )
                    } else {
                        vm.batchUpdateRuleUsageRequestConfig(
                            appId = target.appId,
                            enabled = enabled,
                            grantMode = grantMode,
                            dailyMaxRequests = dailyMaxRequests,
                            dailyMaxMinutes = dailyMaxMinutes,
                        )
                    }
                    scope.launch { ruleRequestSheetState.hide() }.invokeOnCompletion {
                        if (!ruleRequestSheetState.isVisible) dismissRequest()
                    }
                },
            )
        }
    }

    if (showPresetsSheet) {
        BuiltInPresetsSheet(
            onDismissRequest = { dismissPresets() },
        )
    }

    if (showPermissionDialog) {
        LiquidGlassAlertDialog(
            onDismissRequest = { dismissPermission() },
            title = { Text(resources.getString(R.string.i18n_pages_display_over_other_apps_required)) },
            text = { Text(resources.getString(R.string.i18n_pages_full_screen_blocking_needs_permission_to)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        dismissPermission()
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}"),
                            ),
                        )
                    },
                ) {
                    Text(resources.getString(R.string.i18n_pages_open_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { dismissPermission() }) {
                    Text(resources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }
}
