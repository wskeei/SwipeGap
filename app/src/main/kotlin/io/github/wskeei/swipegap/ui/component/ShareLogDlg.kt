package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.permission.*
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.util.DiagnosticSummaryPolicy
import io.github.wskeei.swipegap.util.copyText

import io.github.wskeei.swipegap.R

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.util.buildLogFile
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.saveFileToDownloads
import io.github.wskeei.swipegap.util.shareFile

@Composable
fun ShareLogDlg(showShareLogDlgFlow: MutableStateFlow<Boolean>) {
    val pageResources = androidx.compose.ui.platform.LocalResources.current
    var visible by showShareLogDlgFlow.asMutableState()
    if (visible) {
        val mainVm = LocalMainViewModel.current
        val context = LocalActivity.current as MainActivity
        val scope = mainVm.viewModelScope
        val summary = DiagnosticSummaryPolicy.render(
            META.versionName, META.versionCode, META.commitId, android.os.Build.VERSION.SDK_INT,
            pageResources.configuration.locales[0].language, storeFlow.value.useA11y,
            accessA11yState.stateFlow.value, canDrawOverlaysState.stateFlow.value,
            notificationState.stateFlow.value, shizukuGrantedState.stateFlow.value,
        )
        fun export(share: Boolean) {
            visible = false
            scope.launchTry {
                val accepted = mainVm.dialogFlow.getResult(
                    title = pageResources.getString(R.string.diagnostic_full),
                    text = pageResources.getString(R.string.diagnostic_warning),
                    confirmText = pageResources.getString(
                        if (share) R.string.i18n_pages_share_to_another_app else R.string.i18n_pages_save_to_downloads
                    ),
                    dismissRequest = true,
                )
                DiagnosticSummaryPolicy.confirmed(accepted) {
                    val file = withContext(Dispatchers.IO) { buildLogFile() }
                    if (share) context.shareFile(file, pageResources.getString(R.string.diagnostic_full))
                    else withContext(Dispatchers.IO) { context.saveFileToDownloads(file) }
                }
            }
        }
        LiquidGlassAlertDialog(
            onDismissRequest = { visible = false },
            title = { Text(pageResources.getString(R.string.i18n_pages_export_logs)) },
            text = {
                androidx.compose.foundation.layout.Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(summary)
                    Text(pageResources.getString(R.string.clipboard_warning))
                    Text(pageResources.getString(R.string.diagnostic_full), Modifier.padding(top = 16.dp))
                    androidx.compose.material3.TextButton(onClick = { export(true) }) {
                        Text(pageResources.getString(R.string.i18n_pages_share_to_another_app))
                    }
                    androidx.compose.material3.TextButton(onClick = { export(false) }) {
                        Text(pageResources.getString(R.string.i18n_pages_save_to_downloads))
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { visible = false; copyText(summary) }) {
                    Text(pageResources.getString(R.string.i18n_pages_copy_text))
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { visible = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }
}
