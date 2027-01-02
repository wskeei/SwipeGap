package io.github.wskeei.swipegap.ui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.wskeei.swipegap.R
import io.github.wskeei.swipegap.ui.home.rememberAnalyticsPalette
import io.github.wskeei.swipegap.ui.share.LocalDarkTheme
import io.github.wskeei.swipegap.ui.style.LiquidGlassHaptics
import io.github.wskeei.swipegap.ui.style.LiquidGlassMotion
import io.github.wskeei.swipegap.ui.style.LocalLiquidGlassAccessibility
import io.github.wskeei.swipegap.util.ReviewPulseBucket
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Interactive Liquid Glass capsule rhythm chart for Overview (All) and Restraint lenses.
 * Built on Spacer + drawWithCache + phase-deferred wheelSpring tracking beam + 1.25x horizontal scrub lock.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewPulseCanvas(
    buckets: List<ReviewPulseBucket>,
    restraintOnly: Boolean,
    activePeriodIndex: Int?,
    previousEvidenceCount: Int?,
    settledEvidenceDelta: Int?,
    isInProgressPeriod: Boolean,
    onTogglePeriodIndex: (Int?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val view = LocalView.current
    val density = LocalDensity.current
    val fontScale = density.fontScale
    val isDark = LocalDarkTheme.current
    val a11y = LocalLiquidGlassAccessibility.current
    val palette = rememberAnalyticsPalette()
    val cs = MaterialTheme.colorScheme

    val scopeKey = remember(
        restraintOnly,
        buckets.size,
        buckets.firstOrNull()?.startAt,
        buckets.lastOrNull()?.endAt,
    ) {
        "${restraintOnly}_${buckets.size}_${buckets.firstOrNull()?.startAt}_${buckets.lastOrNull()?.endAt}"
    }
    var selectedSlot by rememberSaveable(scopeKey) { mutableIntStateOf(-1) }
    var textExpanded by rememberSaveable(scopeKey) { mutableStateOf(false) }

    val defaultSlot = remember(buckets, activePeriodIndex, restraintOnly) {
        activePeriodIndex?.takeIf { it in buckets.indices }
            ?: buckets.indexOfLast { bucket ->
                if (restraintOnly) bucket.restraintCount > 0
                else bucket.requestCount + bucket.restraintCount + bucket.interceptCount > 0
            }.takeIf { it >= 0 }
            ?: buckets.lastIndex.coerceAtLeast(0)
    }
    val effectiveSlot = if (selectedSlot in buckets.indices) selectedSlot else defaultSlot
    val latestSelected by rememberUpdatedState(effectiveSlot)

    val totalCount = remember(buckets, restraintOnly) {
        buckets.sumOf {
            if (restraintOnly) it.restraintCount else it.requestCount + it.restraintCount + it.interceptCount
        }
    }
    val titleText = resources.getString(
        if (restraintOnly) R.string.review_work_rhythm_restraint_title else R.string.review_work_rhythm_title,
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Legend + honest settled period comparison badge (never judges open period totals)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (restraintOnly) {
                PulseLegendDot(palette.resist, resources.getString(R.string.review_work_cancel))
                PulseLegendDot(palette.focus, resources.getString(R.string.review_work_early))
            } else {
                PulseLegendDot(palette.request, resources.getString(R.string.review_work_lens_requests))
                PulseLegendDot(palette.resist, resources.getString(R.string.review_work_lens_restraint))
                PulseLegendDot(palette.intercept, resources.getString(R.string.review_work_lens_blocks))
            }
            if (!isInProgressPeriod && settledEvidenceDelta != null) {
                val deltaText = when {
                    settledEvidenceDelta > 0 -> resources.getString(R.string.review_work_settled_delta_up, settledEvidenceDelta)
                    settledEvidenceDelta < 0 -> resources.getString(R.string.review_work_settled_delta_down, abs(settledEvidenceDelta))
                    else -> resources.getString(R.string.review_work_settled_delta_flat)
                }
                Text(
                    text = deltaText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
            } else if (previousEvidenceCount != null) {
                Text(
                    text = resources.getString(R.string.review_work_previous_period_count, previousEvidenceCount),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = cs.onSurfaceVariant,
                )
            }
        }

        if (buckets.isEmpty() || totalCount == 0) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = cs.surfaceContainerLow,
            ) {
                Text(
                    text = resources.getString(R.string.review_work_pulse_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
            return@Column
        }

        val activeBucket = buckets.getOrNull(effectiveSlot)
        if (activeBucket != null) {
            val detailText = if (restraintOnly) {
                resources.getString(
                    R.string.review_work_pulse_restraint_detail,
                    activeBucket.fullLabel,
                    activeBucket.cancelledCount,
                    activeBucket.earlyExitCount,
                )
            } else {
                resources.getString(
                    R.string.review_work_pulse_all_detail,
                    activeBucket.fullLabel,
                    activeBucket.requestCount,
                    activeBucket.restraintCount,
                    activeBucket.interceptCount,
                )
            }
            val periodFilterIdx = activeBucket.filterablePeriodIndex
            val isSlotFiltered = periodFilterIdx != null && activePeriodIndex == periodFilterIdx
            val pillAccent = if (restraintOnly) palette.resist else cs.primary

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = pillAccent.copy(alpha = if (isDark) 0.14f else 0.08f),
                ) {
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = pillAccent,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    )
                }
                if (periodFilterIdx != null) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSlotFiltered) pillAccent.copy(alpha = if (isDark) 0.22f else 0.14f)
                                else cs.surfaceContainerLow,
                            )
                            .border(
                                width = 0.6.dp,
                                color = if (isSlotFiltered) pillAccent.copy(alpha = 0.45f)
                                else cs.outlineVariant.copy(alpha = 0.45f),
                                shape = CircleShape,
                            )
                            .clickable(role = Role.Button) {
                                LiquidGlassHaptics.selectionChip(view)
                                onTogglePeriodIndex(periodFilterIdx)
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = resources.getString(
                                if (isSlotFiltered) R.string.review_work_clear_slot else R.string.review_work_filter_slot,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = if (isSlotFiltered) pillAccent else cs.onSurfaceVariant,
                        )
                        if (isSlotFiltered) {
                            PerfIcon(
                                imageVector = PerfIcon.Close,
                                modifier = Modifier.size(13.dp),
                                tint = pillAccent,
                                contentDescription = null,
                            )
                        }
                    }
                }
            }
        }

        val beamCenter = remember(scopeKey) {
            val initial = if (buckets.size <= 1) 0.5f else {
                (effectiveSlot.coerceIn(0, buckets.lastIndex) + 0.5f) / buckets.size.toFloat()
            }
            Animatable(initial)
        }
        LaunchedEffect(effectiveSlot, buckets.size, a11y.reduceMotion) {
            val target = if (buckets.size <= 1) 0.5f else {
                (effectiveSlot.coerceIn(0, buckets.lastIndex) + 0.5f) / buckets.size.toFloat()
            }
            if (a11y.reduceMotion) {
                beamCenter.snapTo(target)
            } else if (beamCenter.value != target) {
                beamCenter.animateTo(target, LiquidGlassMotion.wheelSpring(a11y.reduceMotion))
            }
        }

        val maxTotal = remember(buckets, restraintOnly) {
            buckets.maxOf {
                if (restraintOnly) it.restraintCount else it.requestCount + it.restraintCount + it.interceptCount
            }.coerceAtLeast(1)
        }
        val maxAxisLabels = when {
            fontScale >= 1.5f -> 3
            fontScale >= 1.2f -> 4
            else -> 6
        }
        val axisLabelStyle = MaterialTheme.typography.labelSmall.copy(
            fontFeatureSettings = "tnum",
            color = cs.onSurfaceVariant,
        )
        val textMeasurer = rememberTextMeasurer()
        val axisTicks = remember(buckets, maxAxisLabels, axisLabelStyle, textMeasurer) {
            if (buckets.isEmpty()) emptyList()
            else {
                val count = minOf(maxAxisLabels, buckets.size)
                val step = buckets.lastIndex.toDouble() / (count - 1).coerceAtLeast(1)
                List(count) { i ->
                    val idx = (i * step).roundToInt().coerceIn(0, buckets.lastIndex)
                    idx to textMeasurer.measure(buckets[idx].label, style = axisLabelStyle, maxLines = 1)
                }.distinctBy { it.first }
            }
        }
        val axisHeightPx = remember(axisLabelStyle, textMeasurer) {
            textMeasurer.measure("00", style = axisLabelStyle, maxLines = 1).size.height
        }
        val axisHeightDp = with(density) { axisHeightPx.toDp() } + 8.dp
        val dash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) }
        val beamAccent = if (restraintOnly) palette.resist else cs.primary
        val reduceTransparency = a11y.reduceTransparency
        val semanticDesc = resources.getString(
            R.string.review_work_pulse_semantics,
            titleText,
            buckets.size,
            totalCount,
        )

        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(152.dp + axisHeightDp)
                .graphicsLayer {}
                .semantics {
                    contentDescription = semanticDesc
                    if (buckets.size > 1) {
                        customActions = listOf(
                            CustomAccessibilityAction(resources.getString(R.string.review_work_pulse_prev_action)) {
                                selectedSlot = (latestSelected - 1).coerceAtLeast(0)
                                true
                            },
                            CustomAccessibilityAction(resources.getString(R.string.review_work_pulse_next_action)) {
                                selectedSlot = (latestSelected + 1).coerceAtMost(buckets.lastIndex)
                                true
                            },
                        )
                    }
                }
                .chartHorizontalScrub(buckets) { x, width ->
                    if (buckets.isNotEmpty() && width > 0) {
                        val next = ((x / width.toFloat()) * buckets.size)
                            .toInt()
                            .coerceIn(0, buckets.lastIndex)
                        if (next != latestSelected) {
                            LiquidGlassHaptics.scrubTick(view)
                            selectedSlot = next
                        }
                    }
                }
                .drawWithCache {
                    val w = size.width
                    val topY = 10.dp.toPx()
                    val axisSpace = axisHeightPx + 10.dp.toPx()
                    val bottomY = (size.height - axisSpace).coerceAtLeast(topY + 40.dp.toPx())
                    val plotH = (bottomY - topY).coerceAtLeast(1f)
                    val slotW = w / buckets.size.coerceAtLeast(1)
                    val capsuleW = (slotW * 0.44f).coerceIn(10.dp.toPx(), 24.dp.toPx())
                    val capsuleR = CornerRadius(capsuleW * 0.45f)
                    val segGap = 2.dp.toPx()
                    val minSegH = max(5.dp.toPx(), capsuleW * 0.36f)
                    val restH = 4.dp.toPx()
                    val restingColor = cs.surfaceContainerHighest.copy(alpha = if (isDark) 0.45f else 0.72f)
                    val gridColor = palette.gridLine
                    val beamBrush = Brush.verticalGradient(
                        0f to beamAccent.copy(alpha = if (isDark) 0.06f else 0.04f),
                        0.30f to beamAccent.copy(alpha = if (isDark) 0.22f else 0.13f),
                        0.85f to beamAccent.copy(alpha = if (isDark) 0.16f else 0.09f),
                        1f to Color.Transparent,
                        startY = topY - 4.dp.toPx(),
                        endY = bottomY,
                    )
                    val beamW = (slotW * 0.82f).coerceIn(capsuleW + 10.dp.toPx(), 46.dp.toPx())
                    val beamRadius = CornerRadius(10.dp.toPx())
                    val axisTopY = bottomY + 6.dp.toPx()
                    val minGapPx = 6.dp.toPx()

                    onDrawBehind {
                        // Subtle reference lines (top, mid, baseline)
                        for (i in 0..2) {
                            val y = topY + plotH * (i / 2f)
                            drawLine(
                                color = gridColor.copy(alpha = if (i == 2) 0.70f else 0.38f),
                                start = Offset(0f, y),
                                end = Offset(w, y),
                                strokeWidth = if (i == 2) 1.dp.toPx() else 0.75.dp.toPx(),
                                pathEffect = if (i == 2) null else dash,
                            )
                        }

                        // Phase-deferred tracking glass beam
                        if (buckets.isNotEmpty() && !reduceTransparency) {
                            val cx = w * beamCenter.value.coerceIn(0f, 1f)
                            drawRoundRect(
                                brush = beamBrush,
                                topLeft = Offset((cx - beamW * 0.5f).coerceIn(0f, (w - beamW).coerceAtLeast(0f)), topY - 4.dp.toPx()),
                                size = Size(beamW, (bottomY - topY + 4.dp.toPx()).coerceAtLeast(1f)),
                                cornerRadius = beamRadius,
                            )
                        }

                        // Stacked rounded capsules per slot
                        buckets.forEachIndexed { idx, bucket ->
                            val cx = (idx + 0.5f) * slotW
                            val left = cx - capsuleW * 0.5f
                            val isSelected = idx == effectiveSlot
                            val segments = if (restraintOnly) {
                                listOf(
                                    bucket.cancelledCount to palette.resist,
                                    bucket.earlyExitCount to palette.focus,
                                ).filter { it.first > 0 }
                            } else {
                                listOf(
                                    bucket.requestCount to palette.request,
                                    bucket.restraintCount to palette.resist,
                                    bucket.interceptCount to palette.intercept,
                                ).filter { it.first > 0 }
                            }
                            if (segments.isEmpty()) {
                                drawRoundRect(
                                    color = if (isSelected) beamAccent.copy(alpha = 0.45f) else restingColor,
                                    topLeft = Offset(left, bottomY - restH),
                                    size = Size(capsuleW, restH),
                                    cornerRadius = CornerRadius(restH * 0.5f),
                                )
                            } else {
                                val slotTotal = segments.sumOf { it.first }
                                val targetH = ((slotTotal.toFloat() / maxTotal.toFloat()) * plotH)
                                    .coerceIn(minSegH * segments.size + segGap * (segments.size - 1), plotH)
                                val availH = (targetH - segGap * (segments.size - 1)).coerceAtLeast(minSegH)
                                var cursorBottom = bottomY
                                segments.forEach { (count, color) ->
                                    val segH = ((count.toFloat() / slotTotal.toFloat()) * availH)
                                        .coerceAtLeast(minSegH)
                                        .coerceAtMost((cursorBottom - topY).coerceAtLeast(minSegH))
                                    val segTop = (cursorBottom - segH).coerceAtLeast(topY)
                                    val drawColor = if (isSelected) color else color.copy(alpha = if (isDark) 0.76f else 0.78f)
                                    drawRoundRect(
                                        color = drawColor,
                                        topLeft = Offset(left, segTop),
                                        size = Size(capsuleW, (cursorBottom - segTop).coerceAtLeast(2f)),
                                        cornerRadius = capsuleR,
                                    )
                                    cursorBottom = segTop - segGap
                                }
                            }
                        }

                        // X-axis labels
                        var lastRight = Float.NEGATIVE_INFINITY
                        axisTicks.forEach { (idx, measured) ->
                            val cx = (idx + 0.5f) * slotW
                            val x = (cx - measured.size.width * 0.5f)
                                .coerceIn(0f, (w - measured.size.width).coerceAtLeast(0f))
                            if (x >= lastRight + minGapPx || lastRight == Float.NEGATIVE_INFINITY) {
                                drawText(measured, topLeft = Offset(x, axisTopY))
                                lastRight = x + measured.size.width
                            }
                        }
                    }
                },
        )

        TextButton(
            onClick = { textExpanded = !textExpanded },
            modifier = Modifier.semantics {
                contentDescription = resources.getString(
                    if (textExpanded) R.string.review_work_hide_pulse_text else R.string.review_work_show_pulse_text,
                )
            },
        ) {
            Text(
                resources.getString(
                    if (textExpanded) R.string.review_work_hide_pulse_text else R.string.review_work_show_pulse_text,
                ),
            )
        }
        if (textExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                buckets.forEach { bucket ->
                    val line = if (restraintOnly) {
                        resources.getString(
                            R.string.review_work_pulse_restraint_detail,
                            bucket.fullLabel,
                            bucket.cancelledCount,
                            bucket.earlyExitCount,
                        )
                    } else {
                        resources.getString(
                            R.string.review_work_pulse_all_detail,
                            bucket.fullLabel,
                            bucket.requestCount,
                            bucket.restraintCount,
                            bucket.interceptCount,
                        )
                    }
                    Text(
                        text = line,
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PulseLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
