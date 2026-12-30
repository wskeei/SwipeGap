package io.github.wskeei.swipegap.ui

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.a11y.DecisionRecorder
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.ui.component.LiquidGlassButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassDestructiveButton
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.SettingsCalloutBanner
import io.github.wskeei.swipegap.ui.component.SettingsIconBadge
import io.github.wskeei.swipegap.ui.component.SettingsTone
import io.github.wskeei.swipegap.ui.style.itemPadding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DecisionRecording() {
    val context = LocalContext.current.applicationContext
    val active by DecisionRecorder.active.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val text = DecisionRecorder.finish()
        appScope.launch(Dispatchers.IO) {
            val message = try {
                val stream = context.contentResolver.openOutputStream(uri) ?: throw IOException()
                stream.bufferedWriter().use { it.write(text) }
                R.string.decision_saved
            } catch (_: IOException) {
                R.string.decision_failed
            } catch (_: SecurityException) {
                R.string.decision_failed
            }
            withContext(Dispatchers.Main) { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .itemPadding(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsIconBadge(
                imageVector = PerfIcon.History,
                tone = if (active) SettingsTone.Green else SettingsTone.Indigo,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.decision_recording_title),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = stringResource(R.string.decision_recording_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (active) {
            SettingsCalloutBanner(
                text = stringResource(R.string.decision_notice),
                tone = SettingsTone.Green,
                icon = PerfIcon.Info,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassButton(
                    onClick = { picker.launch("swipegap-decisions.txt") },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Save,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Text(stringResource(R.string.decision_export))
                }
                LiquidGlassDestructiveButton(
                    onClick = { DecisionRecorder.finish() },
                    tonal = true,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.Delete,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Text(stringResource(R.string.decision_discard))
                }
            }
        } else {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiquidGlassTonalButton(
                    onClick = { DecisionRecorder.start() },
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    PerfIcon(
                        imageVector = PerfIcon.AutoMode,
                        modifier = Modifier.size(16.dp),
                        contentDescription = null,
                    )
                    Text(stringResource(R.string.decision_start))
                }
            }
        }
    }
}
