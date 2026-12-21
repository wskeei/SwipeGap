package io.github.wskeei.swipegap.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.AppRulePreset
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.ui.SubsAppGroupListRoute
import io.github.wskeei.swipegap.ui.home.PauseSubscriptionPolicy
import io.github.wskeei.swipegap.ui.pagesText
import io.github.wskeei.swipegap.ui.share.LocalMainViewModel
import io.github.wskeei.swipegap.ui.style.LiquidGlassShapes
import io.github.wskeei.swipegap.util.LOCAL_SUBS_ID
import io.github.wskeei.swipegap.util.launchTry
import io.github.wskeei.swipegap.util.subsItemsFlow
import io.github.wskeei.swipegap.util.subsMapFlow
import io.github.wskeei.swipegap.util.throttle
import io.github.wskeei.swipegap.util.toast
import io.github.wskeei.swipegap.util.updateSubscription
import kotlinx.coroutines.Dispatchers

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuiltInPresetsSheet(
    onDismissRequest: () -> Unit,
) {
    val resources = LocalResources.current
    val mainVm = LocalMainViewModel.current
    val subsItems by subsItemsFlow.collectAsState()
    val subsMap by subsMapFlow.collectAsState()
    val localItem = subsItems.find { it.id == LOCAL_SUBS_ID }
    val localRaw = subsMap[LOCAL_SUBS_ID]
    val localEnabled = localItem?.enable == true

    val installedKeys = remember(localRaw) {
        buildSet {
            localRaw?.apps?.forEach { rawApp ->
                rawApp.groups.forEach { group ->
                    AppRulePreset.entries.find { it.appId == rawApp.id && it.isPreset(group) }?.let { preset ->
                        add(preset.appId to preset.key)
                    }
                }
            }
        }
    }
    val groups = remember(installedKeys) {
        PauseSubscriptionPolicy.groupBuiltInPresets(installedKeys)
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LiquidGlassModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = resources.getString(R.string.pause_add_builtin_presets_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = resources.getString(
                        R.string.pause_builtin_presets_sheet_subtitle,
                        installedKeys.size,
                        AppRulePreset.entries.size,
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (!localEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(LiquidGlassShapes.Control)
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = resources.getString(R.string.pause_builtin_presets_local_disabled_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = throttle {
                            appScope.launchTry(Dispatchers.IO) {
                                DbSet.subsItemDao.updateEnable(LOCAL_SUBS_ID, true)
                            }
                        },
                    ) {
                        Text(resources.getString(R.string.pause_builtin_presets_enable_local_btn))
                    }
                }
            }

            groups.forEach { group ->
                val displayAppName = group.presets.first().displayAppName
                LiquidGlassGroupedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        AppIcon(appId = group.appId)
                        Text(
                            text = displayAppName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = resources.getString(
                                R.string.pause_builtin_presets_group_count,
                                group.installedCount,
                                group.totalCount,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    group.presets.forEach { preset ->
                        val isInstalled = (preset.appId to preset.key) in installedKeys
                        LiquidGlassInsetDivider()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = preset.displayGroupName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = preset.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (isInstalled) {
                                TextButton(
                                    onClick = throttle {
                                        onDismissRequest()
                                        mainVm.navigatePage(
                                            SubsAppGroupListRoute(
                                                subsItemId = LOCAL_SUBS_ID,
                                                appId = preset.appId,
                                                focusGroupKey = preset.key,
                                            ),
                                        )
                                    },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        PerfIcon(
                                            imageVector = PerfIcon.Check,
                                            modifier = Modifier.size(16.dp),
                                            contentDescription = null,
                                        )
                                        Text(resources.getString(R.string.pause_builtin_presets_added_manage))
                                    }
                                }
                            } else {
                                LiquidGlassTonalButton(
                                    onClick = throttle {
                                        installPresetIntoLocal(preset)
                                    },
                                ) {
                                    Text(resources.getString(R.string.i18n_pages_add))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

private fun installPresetIntoLocal(preset: AppRulePreset) {
    appScope.launchTry(Dispatchers.IO) {
        val source = app.assets.open(preset.asset).bufferedReader().use { it.readText() }
        if (subsItemsFlow.value.find { it.id == LOCAL_SUBS_ID }?.enable == false) {
            DbSet.subsItemDao.updateEnable(LOCAL_SUBS_ID, true)
        }
        updateSubscription {
            val local = checkNotNull(subsMapFlow.value[LOCAL_SUBS_ID]) {
                pagesText(R.string.i18n_pages_local_subscription_not_loaded_yet)
            }
            preset.install(local, source).takeUnless { it === local }
        }
        toast(pagesText(R.string.pause_builtin_preset_added_toast, preset.displayGroupName))
    }
}
