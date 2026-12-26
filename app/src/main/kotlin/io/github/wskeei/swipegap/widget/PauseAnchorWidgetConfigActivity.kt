package io.github.wskeei.swipegap.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.store.PauseAnchorTarget
import io.github.wskeei.swipegap.store.setPauseAnchorTarget
import io.github.wskeei.swipegap.store.widgetConfigFlow
import io.github.wskeei.swipegap.ui.style.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PauseAnchorWidgetConfigActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID,
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID ||
            provider != android.content.ComponentName(this, PauseAnchorWidget::class.java)
        ) {
            finish()
            return
        }

        val currentTarget = widgetConfigFlow.value.pauseAnchorTargets[appWidgetId]

        setContent {
            AppTheme {
                PauseAnchorConfigScreen(
                    currentTarget = currentTarget,
                    onSelect = { target -> saveAndFinish(target) },
                )
            }
        }
    }

    private fun saveAndFinish(target: PauseAnchorTarget) {
        setPauseAnchorTarget(appWidgetId, target)
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val manager = AppWidgetManager.getInstance(applicationContext)
                updatePauseAnchorWidgets(applicationContext, manager, intArrayOf(appWidgetId))
            }
            withContext(Dispatchers.Main) {
                val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                setResult(RESULT_OK, result)
                finish()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PauseAnchorConfigScreen(
    currentTarget: PauseAnchorTarget?,
    onSelect: (PauseAnchorTarget) -> Unit,
) {
    var candidates by remember { mutableStateOf<List<PauseAnchorCandidate>>(emptyList()) }

    LaunchedEffect(Unit) {
        candidates = WidgetSnapshotRepository.loadAvailablePauseAnchorTargets()
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.widget_pause_anchor_config_title)) })
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            Text(
                text = stringResource(R.string.widget_pause_anchor_config_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            HorizontalDivider()

            if (candidates.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.widget_pause_anchor_config_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(
                        items = candidates,
                        key = { "${it.target.targetType}:${it.target.targetId}" },
                    ) { candidate ->
                        val isSelected = currentTarget != null &&
                            currentTarget.targetType == candidate.target.targetType &&
                            currentTarget.targetId == candidate.target.targetId
                        val subtitle = if (candidate.target.targetType == BlockTimeRule.TARGET_TYPE_GROUP) {
                            stringResource(R.string.widget_pause_anchor_config_group_tag, candidate.memberAppCount)
                        } else {
                            stringResource(R.string.widget_pause_anchor_config_app_tag)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelect(candidate.target) }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { onSelect(candidate.target) },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(text = candidate.displayLabel, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}
