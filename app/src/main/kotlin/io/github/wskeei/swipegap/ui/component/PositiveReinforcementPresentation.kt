package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.HapticTier
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.Snapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin presentation & animation physics policy for positive reinforcement overlays
 * and analytics summaries. All formatting and particle math are deterministic and JVM-testable.
 */
object PositiveReinforcementPresentation {
    const val SLEEP_MODE_SENTINEL_LABEL = "sleep_mode"

    enum class CelebrationTheme {
        EMERALD_WIN,
        GOLD_MILESTONE,
        SKY_FOCUS,
        INDIGO_SLEEP,
    }

    enum class EmblemKind {
        CHECK_SPARK,
        SHIELD_CHECK,
        FOCUS_BOLT,
        MOON_STARS,
        TROPHY_STAR,
    }

    enum class MetricKind {
        USED,
        SAVED,
        TOTAL_SAVED,
        PLANNED,
        FOCUSED,
    }

    data class MetricDisplay(
        val kind: MetricKind,
        val durationMs: Long,
        val emphasize: Boolean = false,
    )

    data class DurationLabels(
        val seconds: (Int) -> String,
        val minutes: (Int) -> String,
        val hours: (Int) -> String,
        val hoursMinutes: (Int, Int) -> String,
        val zero: String,
    )

    enum class ParticleShape {
        PILL,
        DIAMOND,
        CIRCLE,
        STAR,
    }

    data class CelebrationParticle(
        val angleRad: Float,
        val speedFraction: Float,
        val sizeDp: Float,
        val colorIndex: Int,
        val shape: ParticleShape,
        val spinSpeed: Float,
        val flutterPhase: Float,
        val startOffsetX: Float,
        val startOffsetY: Float,
    )

    fun resolveTheme(snapshot: Snapshot): CelebrationTheme = when {
        snapshot.eventType == PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED ->
            CelebrationTheme.INDIGO_SLEEP
        snapshot.isMilestone ->
            CelebrationTheme.GOLD_MILESTONE
        snapshot.eventType == PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED ||
            snapshot.eventType == PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED ->
            CelebrationTheme.SKY_FOCUS
        else -> CelebrationTheme.EMERALD_WIN
    }

    fun resolveEmblem(snapshot: Snapshot): EmblemKind = when {
        snapshot.eventType == PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED ->
            EmblemKind.MOON_STARS
        snapshot.isMilestone ->
            EmblemKind.TROPHY_STAR
        snapshot.eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED ||
            snapshot.eventType == PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED ->
            EmblemKind.SHIELD_CHECK
        snapshot.eventType == PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED ||
            snapshot.eventType == PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED ->
            EmblemKind.FOCUS_BOLT
        else -> EmblemKind.CHECK_SPARK
    }

    fun isCalmStarlight(snapshot: Snapshot): Boolean =
        snapshot.eventType == PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED

    fun autoDismissDurationMs(snapshot: Snapshot): Long = when {
        snapshot.eventType == PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED -> 2_900L
        snapshot.isMilestone -> 3_600L
        snapshot.eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED ||
            snapshot.eventType == PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED -> 2_400L
        else -> 3_000L
    }

    fun resolveMetrics(snapshot: Snapshot): List<MetricDisplay> = when (snapshot.eventType) {
        PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END,
        PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
        PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT -> buildList {
            add(MetricDisplay(MetricKind.USED, snapshot.usedDurationMs.coerceAtLeast(0L)))
            if (snapshot.savedDurationMs > 0L) {
                add(MetricDisplay(MetricKind.SAVED, snapshot.savedDurationMs, emphasize = true))
            }
            if (snapshot.totalSavedDurationMs > snapshot.savedDurationMs && snapshot.totalSavedDurationMs > 0L) {
                add(MetricDisplay(MetricKind.TOTAL_SAVED, snapshot.totalSavedDurationMs))
            }
        }

        PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED,
        PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED -> buildList {
            if (snapshot.plannedDurationMs > 0L) {
                add(MetricDisplay(MetricKind.PLANNED, snapshot.plannedDurationMs, emphasize = true))
            }
        }

        PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED -> buildList {
            if (snapshot.usedDurationMs > 0L) {
                add(MetricDisplay(MetricKind.FOCUSED, snapshot.usedDurationMs, emphasize = true))
            }
        }

        PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED,
        PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED -> buildList {
            if (snapshot.totalSavedDurationMs > 0L) {
                add(MetricDisplay(MetricKind.TOTAL_SAVED, snapshot.totalSavedDurationMs))
            }
        }

        else -> emptyList()
    }

    fun formatDuration(durationMs: Long, labels: DurationLabels): String {
        val safeMs = durationMs.coerceAtLeast(0L)
        if (safeMs == 0L) return labels.zero
        val totalSeconds = (safeMs / 1_000L).toInt().coerceAtLeast(1)
        if (totalSeconds < 60) {
            return labels.seconds(totalSeconds)
        }
        val totalMinutes = ((safeMs + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> labels.hoursMinutes(hours, minutes)
            hours > 0 -> labels.hours(hours)
            else -> labels.minutes(minutes)
        }
    }

    fun generateParticles(
        seed: Long,
        count: Int,
        calmStarlight: Boolean,
    ): List<CelebrationParticle> {
        if (count <= 0) return emptyList()
        val rng = Random(seed)
        return List(count) { index ->
            if (calmStarlight) {
                CelebrationParticle(
                    angleRad = (-PI / 2.0 + (rng.nextDouble() - 0.5) * 0.65).toFloat(),
                    speedFraction = 0.25f + rng.nextFloat() * 0.45f,
                    sizeDp = 3.5f + rng.nextFloat() * 4.5f,
                    colorIndex = index % 4,
                    shape = if (index % 3 == 0) ParticleShape.STAR else ParticleShape.CIRCLE,
                    spinSpeed = (rng.nextFloat() - 0.5f) * 90f,
                    flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
                    startOffsetX = (rng.nextFloat() - 0.5f) * 0.84f,
                    startOffsetY = 0.15f + rng.nextFloat() * 0.65f,
                )
            } else {
                val baseAngle = (2.0 * PI * index / count) + (rng.nextDouble() - 0.5) * 0.32
                val shape = when (index % 4) {
                    0 -> ParticleShape.PILL
                    1 -> ParticleShape.DIAMOND
                    2 -> ParticleShape.STAR
                    else -> ParticleShape.CIRCLE
                }
                CelebrationParticle(
                    angleRad = baseAngle.toFloat(),
                    speedFraction = 0.48f + rng.nextFloat() * 0.62f,
                    sizeDp = 4.5f + rng.nextFloat() * 4.5f,
                    colorIndex = index % 6,
                    shape = shape,
                    spinSpeed = (if (index % 2 == 0) 1f else -1f) * (140f + rng.nextFloat() * 240f),
                    flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
                    startOffsetX = cos(baseAngle).toFloat() * 0.04f,
                    startOffsetY = sin(baseAngle).toFloat() * 0.04f,
                )
            }
        }
    }

    /** Sample snapshots used for Settings interactive preview. */
    fun previewSnapshot(
        eventType: Int,
        targetLabel: String,
        milestone: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Snapshot {
        val total = if (milestone) 10 else 6
        val streak = if (milestone) 7 else 4
        val tier = when {
            eventType == PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED -> HapticTier.CALM_SETTLE
            milestone -> HapticTier.MILESTONE_FANFARE
            eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED ||
                eventType == PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED -> HapticTier.GENTLE_SPARK
            else -> HapticTier.CELEBRATION_CHIME
        }
        return when (eventType) {
            PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED -> Snapshot(
                eventType = eventType,
                targetKey = "sleep_mode",
                targetLabel = targetLabel,
                usedDurationMs = 0L,
                savedDurationMs = 0L,
                plannedDurationMs = 8L * 60L * 60_000L,
                totalSuccessCount = total,
                todaySuccessCount = 2,
                typeSuccessCount = 5,
                streakDays = streak,
                totalSavedDurationMs = 145L * 60_000L,
                isMilestone = milestone,
                hapticTier = tier,
                occurredAt = nowEpochMs,
            )

            PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED -> Snapshot(
                eventType = eventType,
                targetKey = "focus_mode",
                targetLabel = targetLabel,
                usedDurationMs = 0L,
                savedDurationMs = 0L,
                plannedDurationMs = 45L * 60_000L,
                totalSuccessCount = total,
                todaySuccessCount = 2,
                typeSuccessCount = 4,
                streakDays = streak,
                totalSavedDurationMs = 145L * 60_000L,
                isMilestone = milestone,
                hapticTier = tier,
                occurredAt = nowEpochMs,
            )

            else -> Snapshot(
                eventType = eventType,
                targetKey = "preview",
                targetLabel = targetLabel,
                isGroupTarget = eventType == PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END,
                usedDurationMs = 6L * 60_000L,
                savedDurationMs = 14L * 60_000L,
                plannedDurationMs = 20L * 60_000L,
                totalSuccessCount = total,
                todaySuccessCount = 3,
                typeSuccessCount = 5,
                streakDays = streak,
                totalSavedDurationMs = 145L * 60_000L,
                isMilestone = milestone,
                hapticTier = tier,
                occurredAt = nowEpochMs,
            )
        }
    }
}
