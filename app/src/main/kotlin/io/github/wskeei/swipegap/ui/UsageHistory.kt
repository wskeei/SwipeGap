package io.github.wskeei.swipegap.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.data.AppInfo
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.ui.component.AppIcon
import io.github.wskeei.swipegap.ui.component.LiquidGlassGroupedCard
import io.github.wskeei.swipegap.ui.component.LiquidGlassTonalButton
import io.github.wskeei.swipegap.ui.component.OverlayStatusPill
import io.github.wskeei.swipegap.ui.component.PerfIcon
import io.github.wskeei.swipegap.ui.component.PerfIconButton
import io.github.wskeei.swipegap.ui.component.overlaySemanticPositiveContainer
import io.github.wskeei.swipegap.ui.component.overlaySemanticWarningContainer
import io.github.wskeei.swipegap.util.UsageGuardReviewPolicy
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed

internal fun LazyListScope.usageHistory(
    history: List<UsageGuardRecord>,
    selectedDate: LocalDate,
    appInfoMap: Map<String, AppInfo>,
    onDate: (LocalDate) -> Unit,
) {
    item(key = "history_date_bar") {
        CenteredPageSlot {
            val pageResources = LocalResources.current
            val context = LocalContext.current
            val today = LocalDate.now()
            val isToday = selectedDate == today
            val totalMinutes = remember(history) { history.sumOf { it.requestedDurationMinutes } }
            LiquidGlassGroupedCard {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        PerfIconButton(
                            imageVector = PerfIcon.ArrowBack,
                            contentDescription = pageResources.getString(R.string.i18n_pages_usage_history_prev_day),
                            onClick = { onDate(selectedDate.minusDays(1)) },
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    DatePickerDialog(
                                        context,
                                        { _, year, month, dayOfMonth ->
                                            onDate(LocalDate.of(year, month + 1, dayOfMonth))
                                        },
                                        selectedDate.year,
                                        selectedDate.monthValue - 1,
                                        selectedDate.dayOfMonth,
                                    ).show()
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            val friendly = when (selectedDate) {
                                today -> "${pageResources.getString(R.string.i18n_pages_usage_history_today)} · ${selectedDate.format(usageGuardDateFormatter)}"
                                today.minusDays(1) -> "${pageResources.getString(R.string.i18n_pages_usage_history_yesterday)} · ${selectedDate.format(usageGuardDateFormatter)}"
                                else -> selectedDate.format(usageGuardDateFormatter)
                            }
                            Text(
                                text = friendly,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = pageResources.getString(
                                    R.string.i18n_pages_usage_history_summary,
                                    history.size,
                                    totalMinutes,
                                ),
                                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        PerfIconButton(
                            imageVector = PerfIcon.ArrowForward,
                            enabled = selectedDate < today,
                            contentDescription = pageResources.getString(R.string.i18n_pages_usage_history_next_day),
                            onClick = { if (selectedDate < today) onDate(selectedDate.plusDays(1)) },
                        )
                    }
                    if (!isToday) {
                        LiquidGlassTonalButton(
                            onClick = { onDate(today) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        ) {
                            Text(pageResources.getString(R.string.i18n_pages_usage_history_back_today))
                        }
                    }
                }
            }
        }
    }

    if (history.isEmpty()) {
        item(key = "history_empty") {
            CenteredPageSlot {
                LiquidGlassGroupedCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PerfIcon(
                            imageVector = PerfIcon.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = LocalResources.current.getString(R.string.i18n_pages_no_requests_on_this_date),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    } else {
        itemsIndexed(history, key = { _, record -> "request-${record.id}" }) { _, record ->
            CenteredPageSlot {
                LiquidGlassGroupedCard {
                    val label = appInfoMap[record.appId]?.name
                    val displayName = if (record.isRuleTarget) {
                        record.appName.ifBlank { label ?: record.appId }
                    } else label ?: record.appName
                    HistoryTimelineRow(record = record, appName = displayName)
                }
            }
        }
    }
}

@Composable
private fun HistoryTimelineRow(
    record: UsageGuardRecord,
    appName: String,
) {
    val pageResources = LocalResources.current
    val cs = MaterialTheme.colorScheme
    val requestedAt = remember(record.requestedAt) {
        Instant.ofEpochMilli(record.requestedAt).atZone(ZoneId.systemDefault()).toLocalDateTime()
    }
    val (stateBg, stateFg) = when (record.endReason) {
        UsageGuardRecord.END_REASON_ACTIVE -> overlaySemanticPositiveContainer()
        UsageGuardRecord.END_REASON_EXPIRED -> overlaySemanticWarningContainer()
        else -> cs.surfaceContainerHighest to cs.onSurfaceVariant
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (record.appId.isNotBlank()) {
            AppIcon(appId = record.appId, modifier = Modifier.size(36.dp))
        } else {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                PerfIcon(
                    imageVector = PerfIcon.Mindful,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (record.isRuleTarget) {
                        OverlayStatusPill(
                            text = pageResources.getString(R.string.i18n_pages_usage_rule_request_badge),
                            containerColor = cs.primaryContainer,
                            contentColor = cs.onPrimaryContainer,
                        )
                    }
                }
                Text(
                    text = requestedAt.format(usageGuardTimeFormatter),
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
            }

            if (record.tagNames.isNotEmpty()) {
                Text(
                    text = record.tagNames.joinToString(" · "),
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.primary,
                )
            }

            Text(
                text = record.reasonText,
                style = MaterialTheme.typography.bodyMedium,
                color = cs.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = pageResources.getString(
                        R.string.i18n_pages_requested_min_used,
                        record.requestedDurationMinutes.toString(),
                        UsageGuardReviewPolicy.formatUsedDuration(UsageGuardReviewPolicy.effectiveUsedSeconds(record)),
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(stateBg)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = record.endStateText(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = stateFg,
                    )
                }
            }
        }
    }
}

private fun UsageGuardRecord.endStateText(): String {
    return when (endReason) {
        UsageGuardRecord.END_REASON_ACTIVE -> pagesText(R.string.i18n_pages_in_progress)
        UsageGuardRecord.END_REASON_EXPIRED -> pagesText(R.string.i18n_pages_expired)
        UsageGuardRecord.END_REASON_LEFT_APP -> pagesText(R.string.i18n_pages_ended_on_leaving_app)
        UsageGuardRecord.END_REASON_REPLACED -> pagesText(R.string.i18n_pages_replaced_by_a_new_request)
        UsageGuardRecord.END_REASON_HOME_BUTTON -> pagesText(R.string.i18n_pages_returned_to_home)
        UsageGuardRecord.END_REASON_USER_TERMINATED -> pagesText(R.string.i18n_pages_ended_manually)
        else -> pagesText(R.string.i18n_pages_unknown_status)
    }
}
