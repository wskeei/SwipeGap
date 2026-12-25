package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import io.github.wskeei.swipegap.util.SelfControlElapsedPolicy
import io.github.wskeei.swipegap.util.SelfControlInsightWindowPolicy

@Composable
fun SelfControlElapsedCard(
    context: SelfControlElapsedPolicy.Context,
    state: SelfControlElapsedPolicy.ElapsedState,
    modifier: Modifier = Modifier,
    samples: List<SelfControlInsightWindowPolicy.IntervalSample> = emptyList(),
    insightAnchorAt: Long? = null,
    selectedWindow: SelfControlInsightWindowPolicy.Window =
        SelfControlInsightWindowPolicy.Window.LAST_24_HOURS,
    onWindowSelected: (SelfControlInsightWindowPolicy.Window) -> Unit = {},
    selectedMetric: SelfControlInsightWindowPolicy.Metric = SelfControlInsightWindowPolicy.Metric.INTERVAL,
    onMetricSelected: (SelfControlInsightWindowPolicy.Metric) -> Unit = {},
    supportsUsageRatio: Boolean = false,
    currentReference: SelfControlInsightCurrentReference? = null,
    nowEpochMs: Long? = null,
    defaultInsightExpanded: Boolean = true,
    onUserInteract: () -> Unit = {},
) {
    val copy = remember(context) { SelfControlElapsedPolicy.copyFor(context) }

    OverlayInsetPanel(
        modifier = modifier,
        padding = 16.dp,
    ) {
        when (state) {
            SelfControlElapsedPolicy.ElapsedState.Loading -> {
                Text(
                    text = copy.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = app.getString(R.string.i18n_overlay_loading_previous_record),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            SelfControlElapsedPolicy.ElapsedState.NoHistory -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = copy.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    OverlayStatusPill(
                        text = app.getString(R.string.i18n_overlay_first_record),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
                Text(
                    text = copy.noHistoryText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    text = copy.firstSupportingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            SelfControlElapsedPolicy.ElapsedState.Unavailable -> {
                Text(
                    text = copy.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = app.getString(R.string.i18n_overlay_could_not_read_the_previous_record),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            SelfControlElapsedPolicy.ElapsedState.MissingActualEnd -> {
                Text(
                    text = copy.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = app.getString(R.string.i18n_overlay_previous_end_time_unknown),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }

            is SelfControlElapsedPolicy.ElapsedState.Running -> {
                RunningElapsedContent(
                    copy = copy,
                    state = state,
                    samples = samples,
                    insightAnchorAt = insightAnchorAt,
                    selectedWindow = selectedWindow,
                    onWindowSelected = onWindowSelected,
                    selectedMetric = selectedMetric,
                    onMetricSelected = onMetricSelected,
                    supportsUsageRatio = supportsUsageRatio,
                    currentReference = currentReference,
                    nowEpochMsOverride = nowEpochMs,
                    defaultInsightExpanded = defaultInsightExpanded,
                    onUserInteract = onUserInteract,
                )
            }
        }
        if (state !is SelfControlElapsedPolicy.ElapsedState.Running && samples.isNotEmpty()) {
            SelfControlIntervalInsightCard(
                samples = samples,
                insightAnchorAt = insightAnchorAt ?: nowEpochMs ?: System.currentTimeMillis(),
                selectedWindow = selectedWindow,
                onWindowSelected = onWindowSelected,
                selectedMetric = selectedMetric,
                onMetricSelected = onMetricSelected,
                supportsUsageRatio = supportsUsageRatio,
                currentReference = currentReference,
                defaultExpanded = defaultInsightExpanded,
                onUserInteract = onUserInteract,
            )
        }
    }
}

@Composable
private fun RunningElapsedContent(
    copy: SelfControlElapsedPolicy.Copy,
    state: SelfControlElapsedPolicy.ElapsedState.Running,
    samples: List<SelfControlInsightWindowPolicy.IntervalSample>,
    insightAnchorAt: Long?,
    selectedWindow: SelfControlInsightWindowPolicy.Window,
    onWindowSelected: (SelfControlInsightWindowPolicy.Window) -> Unit,
    selectedMetric: SelfControlInsightWindowPolicy.Metric,
    onMetricSelected: (SelfControlInsightWindowPolicy.Metric) -> Unit,
    supportsUsageRatio: Boolean,
    currentReference: SelfControlInsightCurrentReference?,
    nowEpochMsOverride: Long?,
    defaultInsightExpanded: Boolean,
    onUserInteract: () -> Unit,
) {
    var tickerNowEpochMs by remember(state.anchorAtEpochMs) {
        mutableLongStateOf(System.currentTimeMillis())
    }

    if (nowEpochMsOverride == null) {
        LaunchedEffect(state.anchorAtEpochMs) {
            while (true) {
                tickerNowEpochMs = System.currentTimeMillis()
                delay(1_000L)
            }
        }
    }
    val nowEpochMs = nowEpochMsOverride ?: tickerNowEpochMs
    val compactAnchor = remember(state.anchorAtEpochMs, nowEpochMs / 60_000L) {
        OverlayDesignPolicy.formatCompactTimestamp(state.anchorAtEpochMs, nowEpochMs)
    }

    val anchorCaption = "${if (state.firstOccurrence) copy.firstTimeLabel else copy.previousTimeLabel} $compactAnchor"
    val elapsedText = SelfControlElapsedPolicy.formatElapsed(
        anchorAtEpochMs = state.anchorAtEpochMs,
        nowEpochMs = nowEpochMs,
    )
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val titleStyle = MaterialTheme.typography.labelMedium
    val captionStyle = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
    val largeClockStyle = MaterialTheme.typography.headlineLarge.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    val mediumClockStyle = MaterialTheme.typography.headlineMedium.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )
    val compactClockStyle = MaterialTheme.typography.titleLarge.copy(
        fontWeight = FontWeight.Bold,
        fontFeatureSettings = "tnum",
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val availPx = with(density) { maxWidth.toPx() }
            val gapPx = with(density) { 10.dp.toPx() }
            val titleW = textMeasurer.measure(copy.title, style = titleStyle, maxLines = 1).size.width.toFloat()
            val captionW = textMeasurer.measure(anchorCaption, style = captionStyle, maxLines = 1).size.width.toFloat()

            if (titleW + captionW + gapPx <= availPx) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = copy.title,
                        style = titleStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = anchorCaption,
                        style = captionStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = copy.title,
                        style = titleStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = anchorCaption,
                        style = captionStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val availPx = with(density) { maxWidth.toPx() }
            val clockStyle = when {
                textMeasurer.measure(elapsedText, style = largeClockStyle, maxLines = 1).size.width <= availPx -> largeClockStyle
                textMeasurer.measure(elapsedText, style = mediumClockStyle, maxLines = 1).size.width <= availPx -> mediumClockStyle
                else -> compactClockStyle
            }
            Text(
                text = elapsedText,
                style = clockStyle,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }

        Text(
            text = if (state.firstOccurrence) copy.firstSupportingText else copy.supportingText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (samples.isNotEmpty()) {
        SelfControlIntervalInsightCard(
            samples = samples,
            insightAnchorAt = insightAnchorAt ?: nowEpochMs,
            selectedWindow = selectedWindow,
            onWindowSelected = onWindowSelected,
            selectedMetric = selectedMetric,
            onMetricSelected = onMetricSelected,
            supportsUsageRatio = supportsUsageRatio,
            currentReference = currentReference,
            defaultExpanded = defaultInsightExpanded,
            onUserInteract = onUserInteract,
        )
    }
}
