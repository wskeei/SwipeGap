package io.github.wskeei.swipegap.util

import kotlin.math.max

/**
 * Pure Kotlin Sankey behavior transition engine for 7.2 Behavior Flow (行为流向图).
 *
 * Answers four concrete behavioral transition questions transparently from local events:
 * 1. Which activities precede entering entertainment apps (INTO_ENTERTAINMENT)
 * 2. Which managed apps frequently switch back and forth (APP_SWITCHING)
 * 3. What state typically follows after managed usage ends (AFTER_USAGE)
 * 4. Which activities frequently trigger consecutive usage requests (CONSECUTIVE_TRIGGERS)
 *
 * Always produces both visual Sankey layout geometry and equivalent tabular / text summaries
 * for full accessibility. Never accepts request reasons, raw URLs, or node text.
 */
object BehaviorFlowPolicy {

    enum class FlowPerspective {
        ALL_TRANSITIONS,
        INTO_ENTERTAINMENT,
        APP_SWITCHING,
        AFTER_USAGE,
        CONSECUTIVE_TRIGGERS,
    }

    enum class NodeCategory {
        FOCUS,
        ENTERTAINMENT,
        SOCIAL,
        MANAGED_APP,
        USAGE_REQUEST,
        INTERCEPTION,
        VOLUNTARY_EXIT,
        IDLE_GAP,
        SLEEP_OR_BEDTIME,
    }

    /** Normalized chronological behavior event used to compute transitions. */
    data class FlowEvent(
        val id: String,
        val startAt: Long,
        val endAt: Long,
        val nodeKey: String,
        val label: String,
        val category: NodeCategory,
        val isEntertainment: Boolean = category == NodeCategory.ENTERTAINMENT,
        val isUsageRequest: Boolean = false,
        val endedEarly: Boolean = false,
        val appKey: String = nodeKey,
        val appLabel: String = label,
    )

    data class SankeyNode(
        val id: String,
        val label: String,
        val category: NodeCategory,
        val column: Int, // 0 = source (left), 1 = target (right)
        val totalWeight: Int,
        val topFraction: Float,
        val bottomFraction: Float,
    )

    data class SankeyLink(
        val sourceId: String,
        val targetId: String,
        val sourceLabel: String,
        val targetLabel: String,
        val sourceCategory: NodeCategory,
        val targetCategory: NodeCategory,
        val count: Int,
        val shareOfTotal: Float,
        val sourceTopFraction: Float,
        val sourceBottomFraction: Float,
        val targetTopFraction: Float,
        val targetBottomFraction: Float,
        val medianGapMs: Long?,
    )

    data class SankeyDiagram(
        val perspective: FlowPerspective,
        val sourceNodes: List<SankeyNode>,
        val targetNodes: List<SankeyNode>,
        val links: List<SankeyLink>,
        val totalTransitions: Int,
    ) {
        val isEmpty: Boolean get() = links.isEmpty()
    }

    data class BehaviorFlowSnapshot(
        val allTransitions: SankeyDiagram,
        val intoEntertainment: SankeyDiagram,
        val appSwitching: SankeyDiagram,
        val afterUsage: SankeyDiagram,
        val consecutiveTriggers: SankeyDiagram,
        val totalObservedEvents: Int,
        val consecutiveBurstCount: Int,
    ) {
        val isEmpty: Boolean get() = allTransitions.isEmpty

        fun diagramFor(perspective: FlowPerspective): SankeyDiagram = when (perspective) {
            FlowPerspective.ALL_TRANSITIONS -> allTransitions
            FlowPerspective.INTO_ENTERTAINMENT -> intoEntertainment
            FlowPerspective.APP_SWITCHING -> appSwitching
            FlowPerspective.AFTER_USAGE -> afterUsage
            FlowPerspective.CONSECUTIVE_TRIGGERS -> consecutiveTriggers
        }
    }

    private data class RawTransition(
        val sourceKey: String,
        val sourceLabel: String,
        val sourceCategory: NodeCategory,
        val targetKey: String,
        val targetLabel: String,
        val targetCategory: NodeCategory,
        val gapMs: Long,
    )

    const val TRANSITION_WINDOW_MS = 30L * 60_000L
    const val CONSECUTIVE_REQUEST_WINDOW_MS = 15L * 60_000L

    private const val KEY_IDLE = "state:idle_gap"
    private const val KEY_EARLY_EXIT = "state:early_exit"
    private const val KEY_FOCUS = "state:focus"
    private const val KEY_SLEEP = "state:sleep"
    private const val KEY_CONSECUTIVE = "state:consecutive_request"

    fun analyze(
        events: List<FlowEvent>,
        idleLabel: String = "静默间隔",
        earlyExitLabel: String = "主动提前结束",
        focusStateLabel: String = "进入专注",
        sleepStateLabel: String = "进入睡眠/睡前",
        consecutiveRequestLabel: String = "连续申请",
        maxLinksPerDiagram: Int = 14,
    ): BehaviorFlowSnapshot {
        val sorted = events
            .filter { it.startAt > 0L }
            .sortedWith(compareBy<FlowEvent> { it.startAt }.thenBy { it.endAt }.thenBy { it.id })

        if (sorted.size < 2) {
            val empty = { p: FlowPerspective -> SankeyDiagram(p, emptyList(), emptyList(), emptyList(), 0) }
            return BehaviorFlowSnapshot(
                allTransitions = empty(FlowPerspective.ALL_TRANSITIONS),
                intoEntertainment = empty(FlowPerspective.INTO_ENTERTAINMENT),
                appSwitching = empty(FlowPerspective.APP_SWITCHING),
                afterUsage = empty(FlowPerspective.AFTER_USAGE),
                consecutiveTriggers = empty(FlowPerspective.CONSECUTIVE_TRIGGERS),
                totalObservedEvents = sorted.size,
                consecutiveBurstCount = 0,
            )
        }

        val allEdges = mutableListOf<RawTransition>()
        val entertainmentEdges = mutableListOf<RawTransition>()
        val appSwitchEdges = mutableListOf<RawTransition>()
        val afterUsageEdges = mutableListOf<RawTransition>()
        val consecutiveEdges = mutableListOf<RawTransition>()
        var burstCount = 0

        for (i in 0 until sorted.lastIndex) {
            val prev = sorted[i]
            val next = sorted[i + 1]
            val prevEnd = max(prev.startAt, prev.endAt)
            // Overlapping activity (e.g. an interception during focus) does not prove a
            // sequential transition or an app switch. Same-time event ordering is unknown.
            if (next.startAt < prevEnd || next.startAt == prev.startAt) continue
            val gapMs = next.startAt - prevEnd
            val isDirect = gapMs <= TRANSITION_WINDOW_MS

            // 1. General transitions (only direct transitions or explicit idle gap)
            if (isDirect) {
                if (prev.nodeKey != next.nodeKey || prev.isUsageRequest) {
                    allEdges.add(
                        RawTransition(
                            sourceKey = prev.nodeKey,
                            sourceLabel = prev.label,
                            sourceCategory = prev.category,
                            targetKey = next.nodeKey,
                            targetLabel = next.label,
                            targetCategory = next.category,
                            gapMs = gapMs,
                        ),
                    )
                }
            } else {
                // Record honest idle return for managed usage rather than a fabricated direct hop
                if (isUsageCategory(prev.category)) {
                    allEdges.add(
                        RawTransition(
                            sourceKey = prev.nodeKey,
                            sourceLabel = prev.label,
                            sourceCategory = prev.category,
                            targetKey = KEY_IDLE,
                            targetLabel = idleLabel,
                            targetCategory = NodeCategory.IDLE_GAP,
                            gapMs = gapMs,
                        ),
                    )
                }
            }

            // 2. Into entertainment apps
            if (next.isEntertainment) {
                if (isDirect && prev.nodeKey != next.nodeKey) {
                    entertainmentEdges.add(
                        RawTransition(
                            sourceKey = prev.nodeKey,
                            sourceLabel = prev.label,
                            sourceCategory = prev.category,
                            targetKey = next.nodeKey,
                            targetLabel = next.label,
                            targetCategory = NodeCategory.ENTERTAINMENT,
                            gapMs = gapMs,
                        ),
                    )
                } else if (!isDirect) {
                    entertainmentEdges.add(
                        RawTransition(
                            sourceKey = KEY_IDLE,
                            sourceLabel = idleLabel,
                            sourceCategory = NodeCategory.IDLE_GAP,
                            targetKey = next.nodeKey,
                            targetLabel = next.label,
                            targetCategory = NodeCategory.ENTERTAINMENT,
                            gapMs = gapMs,
                        ),
                    )
                }
            }

            // 3. Frequent app-to-app switching (distinct managed apps within window)
            if (isDirect && isUsageCategory(prev.category) && isUsageCategory(next.category) &&
                prev.appKey != next.appKey
            ) {
                appSwitchEdges.add(
                    RawTransition(
                        sourceKey = prev.appKey,
                        sourceLabel = prev.appLabel,
                        sourceCategory = prev.category,
                        targetKey = next.appKey,
                        targetLabel = next.appLabel,
                        targetCategory = next.category,
                        gapMs = gapMs,
                    ),
                )
            }

            // 4. Post-usage outcome (what state follows a managed usage session)
            if (isUsageCategory(prev.category)) {
                val (postKey, postLabel, postCat) = when {
                    prev.endedEarly -> Triple(KEY_EARLY_EXIT, earlyExitLabel, NodeCategory.VOLUNTARY_EXIT)
                    !isDirect -> Triple(KEY_IDLE, idleLabel, NodeCategory.IDLE_GAP)
                    next.category == NodeCategory.FOCUS -> Triple(KEY_FOCUS, focusStateLabel, NodeCategory.FOCUS)
                    next.category == NodeCategory.SLEEP_OR_BEDTIME ->
                        Triple(KEY_SLEEP, sleepStateLabel, NodeCategory.SLEEP_OR_BEDTIME)
                    next.category == NodeCategory.VOLUNTARY_EXIT ->
                        Triple(KEY_EARLY_EXIT, earlyExitLabel, NodeCategory.VOLUNTARY_EXIT)
                    next.isUsageRequest && gapMs <= CONSECUTIVE_REQUEST_WINDOW_MS ->
                        Triple(KEY_CONSECUTIVE, consecutiveRequestLabel, NodeCategory.USAGE_REQUEST)
                    else -> Triple(next.nodeKey, next.label, next.category)
                }
                afterUsageEdges.add(
                    RawTransition(
                        sourceKey = prev.nodeKey,
                        sourceLabel = prev.label,
                        sourceCategory = prev.category,
                        targetKey = postKey,
                        targetLabel = postLabel,
                        targetCategory = postCat,
                        gapMs = gapMs,
                    ),
                )
            }

            // 5. Consecutive usage request triggers (rapid follow-up request <= 15m)
            if (next.isUsageRequest && gapMs <= CONSECUTIVE_REQUEST_WINDOW_MS) {
                val isRepeatBurst = prev.isUsageRequest || isUsageCategory(prev.category) ||
                    prev.category == NodeCategory.INTERCEPTION
                if (isRepeatBurst) {
                    burstCount++
                    consecutiveEdges.add(
                        RawTransition(
                            sourceKey = prev.nodeKey,
                            sourceLabel = prev.label,
                            sourceCategory = prev.category,
                            targetKey = next.nodeKey,
                            targetLabel = next.label,
                            targetCategory = NodeCategory.USAGE_REQUEST,
                            gapMs = gapMs,
                        ),
                    )
                }
            }
        }

        // Handle final event post-usage state if it ended early
        val last = sorted.last()
        if (isUsageCategory(last.category) && last.endedEarly) {
            afterUsageEdges.add(
                RawTransition(
                    sourceKey = last.nodeKey,
                    sourceLabel = last.label,
                    sourceCategory = last.category,
                    targetKey = KEY_EARLY_EXIT,
                    targetLabel = earlyExitLabel,
                    targetCategory = NodeCategory.VOLUNTARY_EXIT,
                    gapMs = 0L,
                ),
            )
        }

        return BehaviorFlowSnapshot(
            allTransitions = buildDiagram(FlowPerspective.ALL_TRANSITIONS, allEdges, maxLinksPerDiagram),
            intoEntertainment = buildDiagram(FlowPerspective.INTO_ENTERTAINMENT, entertainmentEdges, maxLinksPerDiagram),
            appSwitching = buildDiagram(FlowPerspective.APP_SWITCHING, appSwitchEdges, maxLinksPerDiagram),
            afterUsage = buildDiagram(FlowPerspective.AFTER_USAGE, afterUsageEdges, maxLinksPerDiagram),
            consecutiveTriggers = buildDiagram(FlowPerspective.CONSECUTIVE_TRIGGERS, consecutiveEdges, maxLinksPerDiagram),
            totalObservedEvents = sorted.size,
            consecutiveBurstCount = burstCount,
        )
    }

    private fun buildDiagram(
        perspective: FlowPerspective,
        edges: List<RawTransition>,
        maxLinks: Int,
    ): SankeyDiagram {
        if (edges.isEmpty()) {
            return SankeyDiagram(perspective, emptyList(), emptyList(), emptyList(), 0)
        }

        val grouped = edges
            .groupBy { it.sourceKey to it.targetKey }
            .map { (pair, list) ->
                val sample = list.first()
                val sortedGaps = list.map { it.gapMs }.sorted()
                val median = sortedGaps[sortedGaps.size / 2]
                AggregatedEdge(
                    sourceKey = pair.first,
                    sourceLabel = sample.sourceLabel,
                    sourceCategory = sample.sourceCategory,
                    targetKey = pair.second,
                    targetLabel = sample.targetLabel,
                    targetCategory = sample.targetCategory,
                    count = list.size,
                    medianGapMs = median,
                )
            }
            .sortedWith(
                compareByDescending<AggregatedEdge> { it.count }
                    .thenBy { it.sourceLabel }
                    .thenBy { it.targetLabel },
            )
            .take(maxLinks.coerceAtLeast(1))

        val totalWeight = grouped.sumOf { it.count }.coerceAtLeast(1)

        // Build left (source) and right (target) node layouts with clean inter-node padding
        val sourceGroups = grouped.groupBy { it.sourceKey }
            .map { (key, list) ->
                NodeMeta(
                    id = "src:$key",
                    rawKey = key,
                    label = list.first().sourceLabel,
                    category = list.first().sourceCategory,
                    weight = list.sumOf { it.count },
                )
            }
            .sortedWith(compareByDescending<NodeMeta> { it.weight }.thenBy { it.label })

        val targetGroups = grouped.groupBy { it.targetKey }
            .map { (key, list) ->
                NodeMeta(
                    id = "dst:$key",
                    rawKey = key,
                    label = list.first().targetLabel,
                    category = list.first().targetCategory,
                    weight = list.sumOf { it.count },
                )
            }
            .sortedWith(compareByDescending<NodeMeta> { it.weight }.thenBy { it.label })

        val sourceNodes = layoutColumn(sourceGroups, column = 0)
        val targetNodes = layoutColumn(targetGroups, column = 1)
        val sourceByKey = sourceNodes.associateBy { it.id.removePrefix("src:") }
        val targetByKey = targetNodes.associateBy { it.id.removePrefix("dst:") }

        val sourceCursor = sourceByKey.mapValues { it.value.topFraction }.toMutableMap()
        val targetCursor = targetByKey.mapValues { it.value.topFraction }.toMutableMap()

        // Sort links by source vertical order then target vertical order to minimize ribbon crossings
        val sourceOrder = sourceNodes.mapIndexed { idx, n -> n.id.removePrefix("src:") to idx }.toMap()
        val targetOrder = targetNodes.mapIndexed { idx, n -> n.id.removePrefix("dst:") to idx }.toMap()
        val orderedEdges = grouped.sortedWith(
            compareBy<AggregatedEdge> { sourceOrder[it.sourceKey] ?: Int.MAX_VALUE }
                .thenBy { targetOrder[it.targetKey] ?: Int.MAX_VALUE },
        )

        val links = orderedEdges.mapNotNull { edge ->
            val src = sourceByKey[edge.sourceKey] ?: return@mapNotNull null
            val dst = targetByKey[edge.targetKey] ?: return@mapNotNull null
            val srcHeight = (src.bottomFraction - src.topFraction).coerceAtLeast(0f)
            val dstHeight = (dst.bottomFraction - dst.topFraction).coerceAtLeast(0f)
            val srcBand = srcHeight * (edge.count.toFloat() / src.totalWeight.coerceAtLeast(1))
            val dstBand = dstHeight * (edge.count.toFloat() / dst.totalWeight.coerceAtLeast(1))
            val sTop = sourceCursor.getValue(edge.sourceKey)
            val tTop = targetCursor.getValue(edge.targetKey)
            sourceCursor[edge.sourceKey] = (sTop + srcBand).coerceAtMost(src.bottomFraction)
            targetCursor[edge.targetKey] = (tTop + dstBand).coerceAtMost(dst.bottomFraction)
            SankeyLink(
                sourceId = src.id,
                targetId = dst.id,
                sourceLabel = edge.sourceLabel,
                targetLabel = edge.targetLabel,
                sourceCategory = edge.sourceCategory,
                targetCategory = edge.targetCategory,
                count = edge.count,
                shareOfTotal = edge.count.toFloat() / totalWeight.toFloat(),
                sourceTopFraction = sTop,
                sourceBottomFraction = (sTop + srcBand).coerceAtMost(src.bottomFraction),
                targetTopFraction = tTop,
                targetBottomFraction = (tTop + dstBand).coerceAtMost(dst.bottomFraction),
                medianGapMs = edge.medianGapMs,
            )
        }

        return SankeyDiagram(
            perspective = perspective,
            sourceNodes = sourceNodes,
            targetNodes = targetNodes,
            links = links,
            totalTransitions = edges.size,
        )
    }

    private fun layoutColumn(nodes: List<NodeMeta>, column: Int): List<SankeyNode> {
        if (nodes.isEmpty()) return emptyList()
        val total = nodes.sumOf { it.weight }.coerceAtLeast(1).toFloat()
        val gap = if (nodes.size > 1) minOf(0.04f, 0.24f / (nodes.size - 1)) else 0f
        val usable = (1f - gap * (nodes.size - 1)).coerceAtLeast(0.4f)
        var cursor = 0f
        return nodes.map { meta ->
            val h = (meta.weight / total) * usable
            val node = SankeyNode(
                id = meta.id,
                label = meta.label,
                category = meta.category,
                column = column,
                totalWeight = meta.weight,
                topFraction = cursor.coerceIn(0f, 1f),
                bottomFraction = (cursor + h).coerceIn(0f, 1f),
            )
            cursor += h + gap
            node
        }
    }

    private fun isUsageCategory(cat: NodeCategory): Boolean = when (cat) {
        NodeCategory.ENTERTAINMENT,
        NodeCategory.SOCIAL,
        NodeCategory.MANAGED_APP,
        NodeCategory.USAGE_REQUEST -> true
        else -> false
    }

    private data class AggregatedEdge(
        val sourceKey: String,
        val sourceLabel: String,
        val sourceCategory: NodeCategory,
        val targetKey: String,
        val targetLabel: String,
        val targetCategory: NodeCategory,
        val count: Int,
        val medianGapMs: Long,
    )

    private data class NodeMeta(
        val id: String,
        val rawKey: String,
        val label: String,
        val category: NodeCategory,
        val weight: Int,
    )
}
