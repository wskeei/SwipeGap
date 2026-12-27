package io.github.wskeei.swipegap.ui.component

import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.HapticTier
import io.github.wskeei.swipegap.util.PositiveReinforcementPolicy.Snapshot
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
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
        RIBBON,
        FOIL,
    }

    enum class ParticleWave {
        CENTER_BURST,
        LEFT_CANNON,
        RIGHT_CANNON,
        TOP_SHOWER,
        SECONDARY_BURST,
        CALM_STARLIGHT,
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
        val wave: ParticleWave = ParticleWave.CENTER_BURST,
        val delayFraction: Float = 0f,
        val durationFraction: Float = 1f,
        val tumbleSpeed: Float = 10f,
        val tumblePhase: Float = 0f,
        val swayAmplitudeDp: Float = 14f,
        val gravityScale: Float = 1f,
        val ribbonLengthRatio: Float = 3.2f,
        val foreground: Boolean = false,
    )

    data class ParticleSample(
        val x: Float,
        val y: Float,
        val alpha: Float,
        val rotationDeg: Float,
        val tumbleCos: Float,
        val scale: Float,
        val ribbonPhase: Float,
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
        snapshot.eventType == PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED -> 3_400L
        snapshot.isMilestone -> 4_300L
        snapshot.eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED ||
            snapshot.eventType == PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED -> 2_800L
        else -> 3_600L
    }

    fun particleCount(snapshot: Snapshot): Int = when {
        isCalmStarlight(snapshot) -> 56
        snapshot.isMilestone -> 148
        snapshot.eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED ||
            snapshot.eventType == PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED -> 76
        else -> 112
    }

    fun particleAnimationDurationMs(snapshot: Snapshot): Int = when {
        isCalmStarlight(snapshot) -> 3_200
        snapshot.isMilestone -> 3_950
        snapshot.eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED ||
            snapshot.eventType == PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED -> 2_550
        else -> 3_250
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
        isMilestone: Boolean = false,
    ): List<CelebrationParticle> {
        if (count <= 0) return emptyList()
        val rng = Random(seed)
        if (calmStarlight) {
            return List(count) { index ->
                val delay = rng.nextFloat() * 0.24f
                val duration = (0.64f + rng.nextFloat() * 0.28f).coerceAtMost(1f - delay)
                CelebrationParticle(
                    angleRad = (-PI / 2.0 + (rng.nextDouble() - 0.5) * 0.55).toFloat(),
                    speedFraction = 0.28f + rng.nextFloat() * 0.62f,
                    sizeDp = 3.2f + rng.nextFloat() * 5.6f,
                    colorIndex = index % 4,
                    shape = if (index % 3 == 0) ParticleShape.STAR else ParticleShape.CIRCLE,
                    spinSpeed = (rng.nextFloat() - 0.5f) * 65f,
                    flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
                    startOffsetX = 0.04f + rng.nextFloat() * 0.92f,
                    startOffsetY = 0.14f + rng.nextFloat() * 0.92f,
                    wave = ParticleWave.CALM_STARLIGHT,
                    delayFraction = delay,
                    durationFraction = duration.coerceAtLeast(0.35f),
                    tumbleSpeed = 4f + rng.nextFloat() * 4f,
                    tumblePhase = rng.nextFloat() * (2f * PI.toFloat()),
                    swayAmplitudeDp = 12f + rng.nextFloat() * 18f,
                    gravityScale = 0f,
                    ribbonLengthRatio = 1f,
                    foreground = index % 5 == 0,
                )
            }
        }

        // Partition total count into coordinated full-screen waves:
        // Wave 1: Hero center burst (immediate bloom)
        // Wave 2A & 2B: Twin side party cannons sweeping across the whole viewport
        // Wave 3: Upper-left & upper-right secondary celebratory airbursts
        // Wave 4: Sustained full-width top confetti & curling ribbon rain
        val centerCount = ((count * 0.24f).toInt()).coerceAtLeast(1)
        val leftCannonCount = ((count * 0.18f).toInt()).coerceAtLeast(if (count >= 4) 1 else 0)
        val rightCannonCount = ((count * 0.18f).toInt()).coerceAtLeast(if (count >= 4) 1 else 0)
        val secondaryCount = if (count >= 8) {
            ((count * if (isMilestone) 0.14f else 0.08f).toInt()).coerceAtLeast(2)
        } else {
            0
        }
        val showerCount = (count - centerCount - leftCannonCount - rightCannonCount - secondaryCount)
            .coerceAtLeast(0)

        val particles = ArrayList<CelebrationParticle>(count)
        var globalIdx = 0

        fun pickFestiveShape(idx: Int, favorRibbon: Boolean): ParticleShape {
            val roll = if (favorRibbon) idx % 7 else idx % 8
            return when {
                favorRibbon && (roll == 0 || roll == 3) -> ParticleShape.RIBBON
                !favorRibbon && roll == 0 -> ParticleShape.RIBBON
                roll == 1 || roll == 5 -> ParticleShape.FOIL
                roll == 2 -> ParticleShape.PILL
                roll == 4 -> ParticleShape.STAR
                roll == 6 -> ParticleShape.DIAMOND
                else -> ParticleShape.CIRCLE
            }
        }

        // Wave 1: Hero center 360-degree burst
        for (i in 0 until centerCount) {
            val baseAngle = (2.0 * PI * i / centerCount) + (rng.nextDouble() - 0.5) * 0.34
            val shape = pickFestiveShape(globalIdx, favorRibbon = false)
            val delay = rng.nextFloat() * 0.04f
            val duration = 0.44f + rng.nextFloat() * 0.18f
            particles += CelebrationParticle(
                angleRad = baseAngle.toFloat(),
                speedFraction = 0.54f + rng.nextFloat() * 0.68f,
                sizeDp = if (shape == ParticleShape.RIBBON) 6.5f + rng.nextFloat() * 4.2f else 5.2f + rng.nextFloat() * 5.2f,
                colorIndex = globalIdx % 6,
                shape = shape,
                spinSpeed = (if (globalIdx % 2 == 0) 1f else -1f) * (180f + rng.nextFloat() * 280f),
                flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
                startOffsetX = cos(baseAngle).toFloat() * 0.03f,
                startOffsetY = sin(baseAngle).toFloat() * 0.03f,
                wave = ParticleWave.CENTER_BURST,
                delayFraction = delay,
                durationFraction = duration,
                tumbleSpeed = 9f + rng.nextFloat() * 11f,
                tumblePhase = rng.nextFloat() * (2f * PI.toFloat()),
                swayAmplitudeDp = 10f + rng.nextFloat() * 14f,
                gravityScale = 0.85f + rng.nextFloat() * 0.45f,
                ribbonLengthRatio = 3.0f + rng.nextFloat() * 1.6f,
                foreground = globalIdx % 4 == 0,
            )
            globalIdx++
        }

        // Wave 2A: Left-edge party cannon sweeping diagonally up and across screen
        for (i in 0 until leftCannonCount) {
            val angleDeg = -76.0 + rng.nextDouble() * 52.0 // -76 deg (steep up-right) to -24 deg (wide across)
            val shape = pickFestiveShape(globalIdx, favorRibbon = true)
            val delay = 0.08f + rng.nextFloat() * 0.06f
            val duration = 0.52f + rng.nextFloat() * 0.22f
            particles += CelebrationParticle(
                angleRad = (angleDeg * PI / 180.0).toFloat(),
                speedFraction = 0.68f + rng.nextFloat() * 0.56f,
                sizeDp = if (shape == ParticleShape.RIBBON) 7.0f + rng.nextFloat() * 4.5f else 5.8f + rng.nextFloat() * 5.4f,
                colorIndex = globalIdx % 6,
                shape = shape,
                spinSpeed = (if (globalIdx % 2 == 0) 1f else -1f) * (200f + rng.nextFloat() * 320f),
                flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
                startOffsetX = -0.02f,
                startOffsetY = 0.72f + rng.nextFloat() * 0.18f,
                wave = ParticleWave.LEFT_CANNON,
                delayFraction = delay,
                durationFraction = duration.coerceAtMost(1f - delay),
                tumbleSpeed = 10f + rng.nextFloat() * 12f,
                tumblePhase = rng.nextFloat() * (2f * PI.toFloat()),
                swayAmplitudeDp = 12f + rng.nextFloat() * 18f,
                gravityScale = 0.85f + rng.nextFloat() * 0.40f,
                ribbonLengthRatio = 3.4f + rng.nextFloat() * 1.8f,
                foreground = globalIdx % 3 == 0,
            )
            globalIdx++
        }

        // Wave 2B: Right-edge party cannon crossing paths across screen
        for (i in 0 until rightCannonCount) {
            val angleDeg = -156.0 + rng.nextDouble() * 52.0 // -156 deg (wide left) to -104 deg (steep up-left)
            val shape = pickFestiveShape(globalIdx, favorRibbon = true)
            val delay = 0.11f + rng.nextFloat() * 0.06f
            val duration = 0.52f + rng.nextFloat() * 0.22f
            particles += CelebrationParticle(
                angleRad = (angleDeg * PI / 180.0).toFloat(),
                speedFraction = 0.68f + rng.nextFloat() * 0.56f,
                sizeDp = if (shape == ParticleShape.RIBBON) 7.0f + rng.nextFloat() * 4.5f else 5.8f + rng.nextFloat() * 5.4f,
                colorIndex = globalIdx % 6,
                shape = shape,
                spinSpeed = (if (globalIdx % 2 == 0) 1f else -1f) * (200f + rng.nextFloat() * 320f),
                flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
                startOffsetX = 1.02f,
                startOffsetY = 0.72f + rng.nextFloat() * 0.18f,
                wave = ParticleWave.RIGHT_CANNON,
                delayFraction = delay,
                durationFraction = duration.coerceAtMost(1f - delay),
                tumbleSpeed = 10f + rng.nextFloat() * 12f,
                tumblePhase = rng.nextFloat() * (2f * PI.toFloat()),
                swayAmplitudeDp = 12f + rng.nextFloat() * 18f,
                gravityScale = 0.85f + rng.nextFloat() * 0.40f,
                ribbonLengthRatio = 3.4f + rng.nextFloat() * 1.8f,
                foreground = globalIdx % 3 == 0,
            )
            globalIdx++
        }

        // Wave 3: Twin upper-side secondary airbursts for a memorable second act
        for (i in 0 until secondaryCount) {
            val leftCluster = i % 2 == 0
            val clusterIndex = i / 2
            val clusterTotal = ((secondaryCount + 1) / 2).coerceAtLeast(1)
            val baseAngle = (2.0 * PI * clusterIndex / clusterTotal) + (rng.nextDouble() - 0.5) * 0.42
            val shape = pickFestiveShape(globalIdx, favorRibbon = false)
            val delay = (if (leftCluster) 0.26f else 0.34f) + rng.nextFloat() * 0.04f
            val duration = (0.42f + rng.nextFloat() * 0.18f).coerceAtMost(1f - delay)
            particles += CelebrationParticle(
                angleRad = baseAngle.toFloat(),
                speedFraction = 0.50f + rng.nextFloat() * 0.64f,
                sizeDp = if (shape == ParticleShape.RIBBON) 6.4f + rng.nextFloat() * 3.8f else 4.8f + rng.nextFloat() * 4.8f,
                colorIndex = globalIdx % 6,
                shape = shape,
                spinSpeed = (if (globalIdx % 2 == 0) 1f else -1f) * (170f + rng.nextFloat() * 260f),
                flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
                startOffsetX = if (leftCluster) 0.22f else 0.78f,
                startOffsetY = if (leftCluster) 0.22f else 0.27f,
                wave = ParticleWave.SECONDARY_BURST,
                delayFraction = delay,
                durationFraction = duration.coerceAtLeast(0.28f),
                tumbleSpeed = 9f + rng.nextFloat() * 11f,
                tumblePhase = rng.nextFloat() * (2f * PI.toFloat()),
                swayAmplitudeDp = 10f + rng.nextFloat() * 14f,
                gravityScale = 0.80f + rng.nextFloat() * 0.45f,
                ribbonLengthRatio = 3.0f + rng.nextFloat() * 1.4f,
                foreground = globalIdx % 4 == 1,
            )
            globalIdx++
        }

        // Wave 4: Continuous full-width top confetti & curling ribbon shower
        for (i in 0 until showerCount) {
            val shape = pickFestiveShape(globalIdx, favorRibbon = true)
            val lane = (i.toFloat() + rng.nextFloat() * 0.85f) / showerCount.coerceAtLeast(1).toFloat()
            val delay = 0.05f + rng.nextFloat() * 0.40f
            val duration = (0.50f + rng.nextFloat() * 0.24f).coerceAtMost(1f - delay)
            particles += CelebrationParticle(
                angleRad = (rng.nextDouble() * 2.0 * PI).toFloat(),
                speedFraction = 0.65f + rng.nextFloat() * 0.55f,
                sizeDp = if (shape == ParticleShape.RIBBON) 7.4f + rng.nextFloat() * 4.6f else 5.6f + rng.nextFloat() * 5.2f,
                colorIndex = globalIdx % 6,
                shape = shape,
                spinSpeed = (if (globalIdx % 2 == 0) 1f else -1f) * (140f + rng.nextFloat() * 240f),
                flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
                startOffsetX = (0.03f + lane * 0.94f).coerceIn(0.03f, 0.97f),
                startOffsetY = -0.06f - rng.nextFloat() * 0.06f,
                wave = ParticleWave.TOP_SHOWER,
                delayFraction = delay,
                durationFraction = duration.coerceAtLeast(0.32f),
                tumbleSpeed = 8f + rng.nextFloat() * 10f,
                tumblePhase = rng.nextFloat() * (2f * PI.toFloat()),
                swayAmplitudeDp = 16f + rng.nextFloat() * 22f,
                gravityScale = 0.90f + rng.nextFloat() * 0.35f,
                ribbonLengthRatio = 3.6f + rng.nextFloat() * 2.0f,
                foreground = globalIdx % 3 == 0,
            )
            globalIdx++
        }

        return particles
    }

    /**
     * Pure deterministic physics sampler for a single particle at [globalProgress] in `[0f, 1f]`.
     * Returns `null` when the particle has not yet launched or has completed its lifecycle.
     */
    fun sampleParticle(
        particle: CelebrationParticle,
        globalProgress: Float,
        widthPx: Float,
        heightPx: Float,
        density: Float,
    ): ParticleSample? {
        if (widthPx <= 1f || heightPx <= 1f || density <= 0f) return null
        val duration = particle.durationFraction.coerceAtLeast(0.01f)
        val local = (globalProgress - particle.delayFraction) / duration
        if (local <= 0f || local >= 1f) return null

        val span = maxOf(widthPx, heightPx)
        val minSpan = minOf(widthPx, heightPx)
        val tumbleCos = cos(local * particle.tumbleSpeed + particle.tumblePhase)
        val ribbonPhase = local * 11f + particle.flutterPhase

        return when (particle.wave) {
            ParticleWave.CALM_STARLIGHT -> {
                val ease = 1f - (1f - local) * (1f - local) * 0.55f
                val x = widthPx * particle.startOffsetX +
                    sin(local * 5.2f + particle.flutterPhase) * particle.swayAmplitudeDp * density
                val y = heightPx * particle.startOffsetY -
                    ease * heightPx * (0.30f + 0.26f * particle.speedFraction)
                val twinkle = (0.42f + 0.58f * sin(local * 9.5f + particle.flutterPhase)).coerceIn(0f, 1f)
                val fade = when {
                    local < 0.18f -> local / 0.18f
                    local > 0.72f -> ((1f - local) / 0.28f).coerceIn(0f, 1f)
                    else -> 1f
                }
                ParticleSample(
                    x = x,
                    y = y,
                    alpha = (fade * twinkle * 0.86f).coerceIn(0f, 1f),
                    rotationDeg = particle.spinSpeed * local,
                    tumbleCos = 1f,
                    scale = 0.85f + 0.25f * twinkle,
                    ribbonPhase = ribbonPhase,
                )
            }

            ParticleWave.CENTER_BURST -> {
                val originX = widthPx * 0.5f + particle.startOffsetX * minSpan
                val originY = heightPx * 0.34f + particle.startOffsetY * minSpan
                val drag = 1f - (1f - local) * (1f - local) * (1f - local)
                val distance = span * 0.58f * particle.speedFraction * drag
                val gravityY = local * local * heightPx * 0.36f * particle.gravityScale
                val flutterX = sin(local * 9.5f + particle.flutterPhase) *
                    particle.swayAmplitudeDp * density * local
                val popScale = if (local < 0.08f) 0.4f + (local / 0.08f) * 0.6f else 1f
                val alpha = when {
                    local < 0.05f -> local / 0.05f
                    local > 0.68f -> ((1f - local) / 0.32f).coerceIn(0f, 1f)
                    else -> 1f
                }
                ParticleSample(
                    x = originX + cos(particle.angleRad) * distance + flutterX,
                    y = originY + sin(particle.angleRad) * distance + gravityY,
                    alpha = alpha,
                    rotationDeg = particle.spinSpeed * local,
                    tumbleCos = tumbleCos,
                    scale = popScale,
                    ribbonPhase = ribbonPhase,
                )
            }

            ParticleWave.LEFT_CANNON,
            ParticleWave.RIGHT_CANNON,
            -> {
                val originX = widthPx * particle.startOffsetX
                val originY = heightPx * particle.startOffsetY
                val dragH = 1f - (1f - local).toDouble().pow(2.4).toFloat()
                val dragV = 1f - (1f - local).toDouble().pow(2.2).toFloat()
                val dx = cos(particle.angleRad) * widthPx * (0.98f * particle.speedFraction) * dragH
                val dyUp = sin(particle.angleRad) * heightPx * (0.94f * particle.speedFraction) * dragV
                val dyGravity = local * local * heightPx * 0.66f * particle.gravityScale
                val flutterX = sin(local * 10.5f + particle.flutterPhase) *
                    particle.swayAmplitudeDp * density * local
                val alpha = when {
                    local < 0.05f -> local / 0.05f
                    local > 0.72f -> ((1f - local) / 0.28f).coerceIn(0f, 1f)
                    else -> 1f
                }
                ParticleSample(
                    x = originX + dx + flutterX,
                    y = originY + dyUp + dyGravity,
                    alpha = alpha,
                    rotationDeg = particle.spinSpeed * local,
                    tumbleCos = tumbleCos,
                    scale = if (local < 0.07f) 0.5f + (local / 0.07f) * 0.5f else 1f,
                    ribbonPhase = ribbonPhase,
                )
            }

            ParticleWave.SECONDARY_BURST -> {
                val originX = widthPx * particle.startOffsetX
                val originY = heightPx * particle.startOffsetY
                val drag = 1f - (1f - local) * (1f - local) * (1f - local)
                val distance = minSpan * 0.52f * particle.speedFraction * drag
                val gravityY = local * local * heightPx * 0.34f * particle.gravityScale
                val flutterX = sin(local * 9f + particle.flutterPhase) *
                    particle.swayAmplitudeDp * density * local
                val alpha = when {
                    local < 0.06f -> local / 0.06f
                    local > 0.66f -> ((1f - local) / 0.34f).coerceIn(0f, 1f)
                    else -> 1f
                }
                ParticleSample(
                    x = originX + cos(particle.angleRad) * distance + flutterX,
                    y = originY + sin(particle.angleRad) * distance + gravityY,
                    alpha = alpha,
                    rotationDeg = particle.spinSpeed * local,
                    tumbleCos = tumbleCos,
                    scale = if (local < 0.08f) 0.45f + (local / 0.08f) * 0.55f else 1f,
                    ribbonPhase = ribbonPhase,
                )
            }

            ParticleWave.TOP_SHOWER -> {
                val startX = widthPx * particle.startOffsetX
                val startY = heightPx * particle.startOffsetY
                val fallProgress = 0.46f * local + 0.54f * local * local
                val travelY = heightPx * (1.08f + 0.22f * particle.speedFraction) * particle.gravityScale
                val windDrift = cos(particle.angleRad) * widthPx * 0.09f * local
                val flutterX = sin(local * 8.5f + particle.flutterPhase) *
                    particle.swayAmplitudeDp * density
                val alpha = when {
                    local < 0.08f -> local / 0.08f
                    local > 0.76f -> ((1f - local) / 0.24f).coerceIn(0f, 1f)
                    else -> 1f
                }
                ParticleSample(
                    x = startX + windDrift + flutterX,
                    y = startY + travelY * fallProgress,
                    alpha = alpha,
                    rotationDeg = particle.spinSpeed * local,
                    tumbleCos = tumbleCos,
                    scale = 1f,
                    ribbonPhase = ribbonPhase,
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
                typeSuccessCount = total,
                streakDays = streak,
                totalSavedDurationMs = 0L,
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
                typeSuccessCount = total,
                streakDays = streak,
                totalSavedDurationMs = 0L,
                isMilestone = milestone,
                hapticTier = tier,
                occurredAt = nowEpochMs,
            )

            PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED,
            PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED -> Snapshot(
                eventType = eventType,
                targetKey = "preview",
                targetLabel = targetLabel,
                totalSuccessCount = total,
                todaySuccessCount = 2,
                typeSuccessCount = total,
                streakDays = streak,
                totalSavedDurationMs = 0L,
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
                typeSuccessCount = total,
                streakDays = streak,
                totalSavedDurationMs = 145L * 60_000L,
                isMilestone = milestone,
                hapticTier = tier,
                occurredAt = nowEpochMs,
            )
        }
    }
}
