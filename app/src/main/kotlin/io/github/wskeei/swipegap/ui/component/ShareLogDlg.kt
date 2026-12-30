package io.github.wskeei.swipegap.ui.component

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewModelScope
import io.github.wskeei.swipegap.META
import io.github.wskeei.swipegap.MainActivity
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.service.A11yService
import io.github.wskeei.swipegap.permission.canDrawOverlaysState
import io.github.wskeei.swipegap.permission.notificationState
import io.github.wskeei.swipegap.permission.shizukuGrantedState
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.share.asMutableState
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassPalette
import io.github.wskeei.swipegap.util.DiagnosticSummaryPolicy
import io.github.wskeei.swipegap.util.buildLogFile
import io.github.wskeei.swipegap.util.copyText
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.saveFileToDownloads
import io.github.wskeei.swipegap.util.shareFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareLogDlg(showShareLogDlgFlow: MutableStateFlow<Boolean>) {
    val pageResources = LocalResources.current
    var visible by showShareLogDlgFlow.asMutableState()
    if (visible) {
        val mainVm = LocalMainViewModel.current
        val context = LocalActivity.current as MainActivity
        val scope = mainVm.viewModelScope
        val serviceRunning by A11yService.isRunning.collectAsState()
        val settings by storeFlow.collectAsState()
        val overlay by canDrawOverlaysState.stateFlow.collectAsState()
        val notifications by notificationState.stateFlow.collectAsState()
        val shizuku by shizukuGrantedState.stateFlow.collectAsState()
        val summary = DiagnosticSummaryPolicy.render(
            META.versionName,
            META.versionCode,
            META.commitId,
            Build.VERSION.SDK_INT,
            pageResources.configuration.locales[0].language,
            settings.useA11y,
            serviceRunning,
            overlay,
            notifications,
            shizuku,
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
                    if (share) {
                        context.shareFile(file, pageResources.getString(R.string.diagnostic_full))
                    } else {
                        withContext(Dispatchers.IO) { context.saveFileToDownloads(file) }
                    }
                }
            }
        }

        val palette = LocalLiquidGlassPalette.current
        val orangeTone = rememberSettingsToneColors(SettingsTone.Orange)
        val previewShape = RoundedCornerShape(14.dp)
        val archiveShape = RoundedCornerShape(16.dp)

        LiquidGlassAlertDialog(
            onDismissRequest = { visible = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SettingsIconBadge(
                        imageVector = PerfIcon.VerifiedUser,
                        tone = SettingsTone.Teal,
                        size = 32.dp,
                        iconSize = 17.dp,
                    )
                    Text(
                        text = pageResources.getString(R.string.i18n_pages_export_logs),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Primary recommended path: sanitized summary preview
                    SettingsStatusPill(
                        text = pageResources.getString(R.string.diagnostic_recommended),
                        tone = SettingsTone.Green,
                        leadingIcon = PerfIcon.Check,
                    )
                    Text(
                        text = pageResources.getString(R.string.diagnostic_summary_label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(previewShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(width = 0.75.dp, color = palette.cardHairlineBorder, shape = previewShape)
                            .padding(12.dp),
                    ) {
                        Text(
                            text = summary,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = FontFamily.Monospace,
                                fontFeatureSettings = "tnum",
                                lineHeight = 19.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    SettingsCalloutBanner(
                        text = pageResources.getString(R.string.clipboard_warning),
                        tone = SettingsTone.Neutral,
                        icon = PerfIcon.Info,
                    )

                    LiquidGlassInsetDivider(startIndent = 0.dp, endIndent = 0.dp)

                    // Clearly separated secondary path: full local diagnostic archive
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(archiveShape)
                            .background(orangeTone.container.copy(alpha = 0.55f))
                            .border(width = 0.75.dp, color = orangeTone.border.copy(alpha = 0.75f), shape = archiveShape)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PerfIcon(
                                imageVector = PerfIcon.WarningAmber,
                                modifier = Modifier.size(18.dp),
                                tint = orangeTone.content,
                                contentDescription = null,
                            )
                            Text(
                                text = pageResources.getString(R.string.diagnostic_full),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Text(
                            text = pageResources.getString(R.string.no_public_zip),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = orangeTone.content,
                        )
                        Text(
                            text = pageResources.getString(R.string.diagnostic_full_section_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiquidGlassTonalButton(
                                onClick = { export(true) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                            ) {
                                PerfIcon(
                                    imageVector = PerfIcon.Share,
                                    modifier = Modifier.size(15.dp),
                                    contentDescription = null,
                                )
                                Text(pageResources.getString(R.string.i18n_pages_share_to_another_app))
                            }
                            LiquidGlassTonalButton(
                                onClick = { export(false) },
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp),
                            ) {
                                PerfIcon(
                                    imageVector = PerfIcon.Download,
                                    modifier = Modifier.size(15.dp),
                                    contentDescription = null,
                                )
                                Text(pageResources.getString(R.string.i18n_pages_save_to_downloads))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                LiquidGlassButton(
                    onClick = {
                        visible = false
                        copyText(summary)
                    },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.ContentCopy,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Text(pageResources.getString(R.string.i18n_pages_copy_text))
                }
            },
            dismissButton = {
                TextButton(onClick = { visible = false }) {
                    Text(pageResources.getString(R.string.i18n_pages_cancel))
                }
            },
        )
    }
}
