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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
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
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.store.setFocusPinnedRules
import io.github.wskeei.swipegap.store.widgetConfigFlow
import io.github.wskeei.swipegap.ui.style.AppTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FocusCompanionWidgetConfigActivity : ComponentActivity() {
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
            provider != android.content.ComponentName(this, FocusCompanionWidget::class.java)
        ) {
            finish()
            return
        }

        val initialSelection = widgetConfigFlow.value.focusPinnedRuleIds[appWidgetId].orEmpty()

        setContent {
            AppTheme {
                FocusCompanionConfigScreen(
                    initialSelectedIds = initialSelection,
                    onSave = { selected -> saveAndFinish(selected) },
                )
            }
        }
    }

    private fun saveAndFinish(selectedIds: List<Long>) {
        setFocusPinnedRules(appWidgetId, selectedIds.take(3))
        lifecycleScope.launch(Dispatchers.IO) {
            runCatching {
                val manager = AppWidgetManager.getInstance(applicationContext)
                updateFocusCompanionWidgets(applicationContext, manager, intArrayOf(appWidgetId))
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
private fun FocusCompanionConfigScreen(
    initialSelectedIds: List<Long>,
    onSave: (List<Long>) -> Unit,
) {
    var rules by remember { mutableStateOf<List<FocusRule>>(emptyList()) }
    var selectedIds by remember { mutableStateOf(initialSelectedIds.take(3)) }

    LaunchedEffect(Unit) {
        rules = withContext(Dispatchers.IO) {
            quickPresets(DbSet.focusRuleDao.getEnabledList())
        }
        val validIds = rules.map { it.id }.toSet()
        selectedIds = selectedIds.filter { it in validIds }.take(3)
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.widget_focus_config_title)) })
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            Text(
                text = stringResource(R.string.widget_focus_config_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            HorizontalDivider()

            if (rules.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.widget_focus_config_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(rules, key = { it.id }) { rule ->
                        val isSelected = rule.id in selectedIds
                        val canSelectMore = isSelected || selectedIds.size < 3
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = canSelectMore) {
                                    selectedIds = if (isSelected) {
                                        selectedIds - rule.id
                                    } else if (selectedIds.size < 3) {
                                        selectedIds + rule.id
                                    } else {
                                        selectedIds
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = isSelected,
                                enabled = canSelectMore,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked && selectedIds.size < 3) {
                                        selectedIds + rule.id
                                    } else if (!checked) {
                                        selectedIds - rule.id
                                    } else {
                                        selectedIds
                                    }
                                },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(text = rule.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    text = rule.formatDuration(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = { onSave(selectedIds) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Text(stringResource(R.string.widget_focus_config_save))
            }
        }
    }
}
