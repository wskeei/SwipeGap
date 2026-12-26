package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Kotlin deterministic generator for SwipeGap's Digital Garden.
 *
 * Design invariants:
 * - Skipped days do not penalize the garden. History follows stored event retention.
 * - Privacy-safe: never exposes app IDs, target labels, URLs, or request reasons.
 * - Deterministic: identical event sets always generate identical botanical artwork.
 */
object DigitalGardenEngine {

    enum class LightAtmosphere {
        DAWN_MIST,
        DAY_CANOPY,
        DUSK_AMBER,
        NIGHT_INDIGO,
    }

    enum class SeasonTone {
        SPRING,
        SUMMER,
        AUTUMN,
        WINTER,
    }

    enum class BloomHue {
        MINT,
        CORAL,
        AMBER_GOLD,
        LAVENDER,
    }

    data class LeafNode(
        val progress: Float,
        val side: Int,
        val lengthFraction: Float,
        val angleDeg: Float,
    )

    data class GardenStem(
        val dayOfMonth: Int,
        val xFraction: Float,
        val heightFraction: Float,
        val leanFraction: Float,
        val thicknessFactor: Float,
        val leaves: List<LeafNode>,
        val isDeepFocus: Boolean,
        val durationMs: Long,
    )

    data class GardenBloom(
        val dayOfMonth: Int,
        val xFraction: Float,
        val yFraction: Float,
        val radiusFraction: Float,
        val petalCount: Int,
        val rotationDeg: Float,
        val hue: BloomHue,
        val savedDurationMs: Long,
    )

    data class GardenDewMote(
        val dayOfMonth: Int,
        val xFraction: Float,
        val yFraction: Float,
        val radiusFraction: Float,
        val alpha: Float,
        val isMossCluster: Boolean,
    )

    data class GardenStar(
        val xFraction: Float,
        val yFraction: Float,
        val radiusFraction: Float,
        val alpha: Float,
    )

    data class DayGardenSummary(
        val dayOfMonth: Int,
        val localDate: String,
        val focusCount: Int,
        val focusDurationMs: Long,
        val earlyExitCount: Int,
        val savedDurationMs: Long,
        val resistedCount: Int,
        val sleepCount: Int,
        val dominantAtmosphere: LightAtmosphere,
    ) {
        val totalMoments: Int
            get() = focusCount + earlyExitCount + resistedCount + sleepCount
    }

    data class MonthGardenScene(
        val yearMonth: YearMonth,
        val season: SeasonTone,
        val atmosphere: LightAtmosphere,
        val stems: List<GardenStem>,
        val blooms: List<GardenBloom>,
        val dewMotes: List<GardenDewMote>,
        val nightStars: List<GardenStar>,
        val nightVeilIntensity: Float,
        val daySummaries: Map<Int, DayGardenSummary>,
        val totalFocusMs: Long,
        val totalSavedMs: Long,
        val totalResistedCount: Int,
        val totalSleepCount: Int,
        val activeDayCount: Int,
    ) {
        val totalMoments: Int
            get() = daySummaries.values.sumOf { it.totalMoments }

        val totalFocusCount: Int
            get() = daySummaries.values.sumOf { it.focusCount }

        val totalBloomCount: Int
            get() = daySummaries.values.sumOf { it.earlyExitCount }

        val isEmpty: Boolean
            get() = totalMoments == 0
    }

    data class AnnualGardenScroll(
        val year: Int,
        val months: List<MonthGardenScene>,
        val totalMoments: Int,
        val totalFocusMs: Long,
        val totalSavedMs: Long,
        val totalBlooms: Int,
        val totalResistedCount: Int,
        val activeDayCount: Int,
    ) {
        val isEmpty: Boolean
            get() = totalMoments == 0
    }

    fun resolveSeason(month: Int): SeasonTone = when (month) {
        3, 4, 5 -> SeasonTone.SPRING
        6, 7, 8 -> SeasonTone.SUMMER
        9, 10, 11 -> SeasonTone.AUTUMN
        else -> SeasonTone.WINTER
    }

    fun resolveHourAtmosphere(hourOfDay: Int): LightAtmosphere = when (hourOfDay) {
        in 5..9 -> LightAtmosphere.DAWN_MIST
        in 10..17 -> LightAtmosphere.DAY_CANOPY
        in 18..21 -> LightAtmosphere.DUSK_AMBER
        else -> LightAtmosphere.NIGHT_INDIGO
    }

    fun buildMonthScene(
        events: List<PositiveReinforcementEvent>,
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): MonthGardenScene {
        val monthEvents = events
            .filter { isGardenEvent(it.eventType) }
            .mapNotNull { event ->
                val date = parseLocalDate(event, zoneId) ?: return@mapNotNull null
                if (date.year == yearMonth.year && date.monthValue == yearMonth.monthValue) {
                    event to date
                } else {
                    null
                }
            }
            .sortedWith(compareBy<Pair<PositiveReinforcementEvent, LocalDate>>({ it.first.occurredAt }, { it.first.id }))

        val season = resolveSeason(yearMonth.monthValue)
        if (monthEvents.isEmpty()) {
            return MonthGardenScene(
                yearMonth = yearMonth,
                season = season,
                atmosphere = LightAtmosphere.NIGHT_INDIGO,
                stems = emptyList(),
                blooms = emptyList(),
                dewMotes = emptyList(),
                nightStars = emptyList(),
                nightVeilIntensity = 0.15f,
                daySummaries = emptyMap(),
                totalFocusMs = 0L,
                totalSavedMs = 0L,
                totalResistedCount = 0,
                totalSleepCount = 0,
                activeDayCount = 0,
            )
        }

        val daysInMonth = yearMonth.lengthOfMonth().coerceAtLeast(28)
        val atmosphereCounts = mutableMapOf<LightAtmosphere, Int>()
        val dayBuckets = mutableMapOf<Int, MutableList<Pair<PositiveReinforcementEvent, LightAtmosphere>>>()

        val stems = mutableListOf<GardenStem>()
        val blooms = mutableListOf<GardenBloom>()
        val dewMotes = mutableListOf<GardenDewMote>()
        val nightStars = mutableListOf<GardenStar>()

        var totalFocusMs = 0L
        var totalSavedMs = 0L
        var totalResisted = 0
        var totalSleep = 0

        for ((event, date) in monthEvents) {
            val day = date.dayOfMonth
            val hour = Instant.ofEpochMilli(event.occurredAt).atZone(zoneId).hour
            val atm = resolveHourAtmosphere(hour)
            atmosphereCounts[atm] = (atmosphereCounts[atm] ?: 0) + 1
            dayBuckets.getOrPut(day) { mutableListOf() }.add(event to atm)

            val dayCenterX = 0.08f + ((day - 1).toFloat() / (daysInMonth - 1).coerceAtLeast(1)) * 0.84f
            val seed = (yearMonth.year.toLong() * 1_000_003L) xor
                (yearMonth.monthValue.toLong() * 31_337L) xor
                (day.toLong() * 997L) xor
                (event.id * 7_919L) xor
                (event.occurredAt and 0xFFFFL)
            val rng = Random(seed)

            when (event.eventType) {
                PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED -> {
                    val effectiveMs = event.usedDurationMs.coerceAtLeast(0L)
                    totalFocusMs += effectiveMs
                    if (stems.size >= 120) continue
                    val minutes = (effectiveMs / 60_000f).coerceIn(5f, 120f)
                    val height = (0.18f + (minutes / 120f) * 0.44f + rng.nextFloat() * 0.06f).coerceIn(0.18f, 0.68f)
                    val leafCount = (2 + (minutes / 18f).toInt()).coerceIn(2, 8)
                    val leaves = List(leafCount) { idx ->
                        val progress = 0.25f + (idx.toFloat() / leafCount.coerceAtLeast(1)) * 0.68f
                        LeafNode(
                            progress = progress.coerceIn(0.22f, 0.94f),
                            side = if (idx % 2 == 0) 1 else -1,
                            lengthFraction = 0.045f + rng.nextFloat() * 0.035f,
                            angleDeg = 28f + rng.nextFloat() * 24f,
                        )
                    }
                    val x = (dayCenterX + (rng.nextFloat() - 0.5f) * 0.055f).coerceIn(0.06f, 0.94f)
                    stems.add(
                        GardenStem(
                            dayOfMonth = day,
                            xFraction = x,
                            heightFraction = height,
                            leanFraction = (rng.nextFloat() - 0.5f) * 0.09f,
                            thicknessFactor = (0.75f + (minutes / 90f) * 0.65f).coerceIn(0.75f, 1.45f),
                            leaves = leaves,
                            isDeepFocus = minutes >= 45f,
                            durationMs = effectiveMs,
                        ),
                    )
                }

                PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END,
                PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
                PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT -> {
                    val savedMs = event.savedDurationMs.coerceAtLeast(0L)
                    totalSavedMs += savedMs
                    if (blooms.size >= 160) continue
                    val savedMin = (savedMs / 60_000f).coerceIn(1f, 60f)
                    val petals = (5 + (savedMin / 14f).toInt()).coerceIn(5, 9)
                    val radius = (0.018f + (savedMin / 60f) * 0.020f + rng.nextFloat() * 0.004f).coerceIn(0.018f, 0.042f)
                    val x = (dayCenterX + (rng.nextFloat() - 0.5f) * 0.065f).coerceIn(0.07f, 0.93f)
                    val y = (0.34f + rng.nextFloat() * 0.44f).coerceIn(0.28f, 0.80f)
                    val hue = when {
                        event.eventType == PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT -> BloomHue.AMBER_GOLD
                        savedMin >= 20f -> BloomHue.CORAL
                        rng.nextInt(4) == 0 -> BloomHue.LAVENDER
                        else -> BloomHue.MINT
                    }
                    blooms.add(
                        GardenBloom(
                            dayOfMonth = day,
                            xFraction = x,
                            yFraction = y,
                            radiusFraction = radius,
                            petalCount = petals,
                            rotationDeg = rng.nextFloat() * 360f,
                            hue = hue,
                            savedDurationMs = savedMs,
                        ),
                    )
                }

                PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED,
                PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED -> {
                    totalResisted++
                    if (dewMotes.size >= 220) continue
                    val motesToSpawn = 2
                    repeat(motesToSpawn) { idx ->
                        val isMoss = idx == 0
                        val x = (dayCenterX + (rng.nextFloat() - 0.5f) * 0.07f).coerceIn(0.05f, 0.95f)
                        val y = if (isMoss) {
                            0.84f + rng.nextFloat() * 0.08f
                        } else {
                            0.24f + rng.nextFloat() * 0.56f
                        }
                        dewMotes.add(
                            GardenDewMote(
                                dayOfMonth = day,
                                xFraction = x,
                                yFraction = y,
                                radiusFraction = if (isMoss) 0.008f + rng.nextFloat() * 0.006f else 0.004f + rng.nextFloat() * 0.004f,
                                alpha = if (isMoss) 0.55f + rng.nextFloat() * 0.3f else 0.48f + rng.nextFloat() * 0.42f,
                                isMossCluster = isMoss,
                            ),
                        )
                    }
                }

                PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED -> {
                    totalSleep++
                    if (nightStars.size >= 80) continue
                    repeat(2) {
                        nightStars.add(
                            GardenStar(
                                xFraction = (dayCenterX + (rng.nextFloat() - 0.5f) * 0.14f).coerceIn(0.06f, 0.94f),
                                yFraction = 0.08f + rng.nextFloat() * 0.24f,
                                radiusFraction = 0.0035f + rng.nextFloat() * 0.004f,
                                alpha = 0.45f + rng.nextFloat() * 0.45f,
                            ),
                        )
                    }
                }
            }
        }

        val dominantAtmosphere = atmosphereCounts.entries
            .sortedWith(compareByDescending<Map.Entry<LightAtmosphere, Int>> { it.value }.thenBy { it.key.ordinal })
            .firstOrNull()?.key ?: LightAtmosphere.NIGHT_INDIGO

        val daySummaries = dayBuckets.mapValues { (day, entries) ->
            var dFocusCount = 0
            var dFocusMs = 0L
            var dEarlyCount = 0
            var dSavedMs = 0L
            var dResisted = 0
            var dSleep = 0
            val dAtmCounts = mutableMapOf<LightAtmosphere, Int>()

            for ((ev, atm) in entries) {
                dAtmCounts[atm] = (dAtmCounts[atm] ?: 0) + 1
                when (ev.eventType) {
                    PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED -> {
                        dFocusCount++
                        dFocusMs += ev.usedDurationMs.coerceAtLeast(0L)
                    }

                    PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END,
                    PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
                    PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT -> {
                        dEarlyCount++
                        dSavedMs += ev.savedDurationMs.coerceAtLeast(0L)
                    }

                    PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED,
                    PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED -> dResisted++

                    PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED -> dSleep++
                }
            }

            val dayAtm = dAtmCounts.entries
                .sortedWith(compareByDescending<Map.Entry<LightAtmosphere, Int>> { it.value }.thenBy { it.key.ordinal })
                .firstOrNull()?.key ?: dominantAtmosphere

            DayGardenSummary(
                dayOfMonth = day,
                localDate = yearMonth.atDay(day).toString(),
                focusCount = dFocusCount,
                focusDurationMs = dFocusMs,
                earlyExitCount = dEarlyCount,
                savedDurationMs = dSavedMs,
                resistedCount = dResisted,
                sleepCount = dSleep,
                dominantAtmosphere = dayAtm,
            )
        }

        val nightVeil = (0.12f + (totalSleep.toFloat() / 16f) * 0.65f).coerceIn(0.12f, 0.80f)

        return MonthGardenScene(
            yearMonth = yearMonth,
            season = season,
            atmosphere = dominantAtmosphere,
            stems = stems.takeLast(120),
            blooms = blooms.takeLast(160),
            dewMotes = dewMotes.takeLast(220),
            nightStars = nightStars.takeLast(80),
            nightVeilIntensity = nightVeil,
            daySummaries = daySummaries,
            totalFocusMs = totalFocusMs,
            totalSavedMs = totalSavedMs,
            totalResistedCount = totalResisted,
            totalSleepCount = totalSleep,
            activeDayCount = daySummaries.size,
        )
    }

    fun buildAnnualScroll(
        events: List<PositiveReinforcementEvent>,
        year: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): AnnualGardenScroll {
        val buckets = events.groupBy { parseLocalDate(it, zoneId)?.let(YearMonth::from) }
        val months = (1..12).map { month ->
            val period = YearMonth.of(year, month)
            buildMonthScene(buckets[period].orEmpty(), period, zoneId)
        }
        return AnnualGardenScroll(
            year = year,
            months = months,
            totalMoments = months.sumOf { it.totalMoments },
            totalFocusMs = months.sumOf { it.totalFocusMs },
            totalSavedMs = months.sumOf { it.totalSavedMs },
            totalBlooms = months.sumOf { it.totalBloomCount },
            totalResistedCount = months.sumOf { it.totalResistedCount },
            activeDayCount = months.sumOf { it.activeDayCount },
        )
    }

    /**
     * Maps a normalized tap X coordinate (0f..1f) on the monthly canvas to the nearest active day,
     * falling back to the calendar day at that horizontal position.
     */
    fun resolveDayAtX(scene: MonthGardenScene, xFraction: Float): Int {
        val daysInMonth = scene.yearMonth.lengthOfMonth().coerceAtLeast(28)
        val clampedX = xFraction.coerceIn(0f, 1f)
        val rawRatio = ((clampedX - 0.08f) / 0.84f).coerceIn(0f, 1f)
        val exactDay = (1 + (rawRatio * (daysInMonth - 1)).toInt()).coerceIn(1, daysInMonth)
        if (scene.daySummaries.containsKey(exactDay) || scene.daySummaries.isEmpty()) {
            return exactDay
        }
        val nearest = scene.daySummaries.keys.minByOrNull { kotlin.math.abs(it - exactDay) }
        return if (nearest != null && kotlin.math.abs(nearest - exactDay) <= 2) nearest else exactDay
    }

    // Starts promise an intention, not completed focus. Counting them as finished would
    // duplicate a session when completion arrives and invent time on an abandoned session.
    fun isGardenEvent(eventType: Int): Boolean = when (eventType) {
        PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END,
        PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
        PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT,
        PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED,
        PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED,
        PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED,
        PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED -> true
        else -> false
    }

    /** Returns a subtle whisper hint category for the positive reinforcement overlay. */
    enum class GardenGrowthWhisper {
        STEM_GROWN,
        BLOOM_OPENED,
        DEW_SETTLED,
        NIGHT_VEIL,
    }

    fun resolveGrowthWhisper(eventType: Int): GardenGrowthWhisper = when (eventType) {
        PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED,
        PositiveReinforcementEvent.TYPE_FOCUS_MODE_ENTERED -> GardenGrowthWhisper.STEM_GROWN

        PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END,
        PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
        PositiveReinforcementEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT -> GardenGrowthWhisper.BLOOM_OPENED

        PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED -> GardenGrowthWhisper.NIGHT_VEIL

        else -> GardenGrowthWhisper.DEW_SETTLED
    }

    private fun parseLocalDate(event: PositiveReinforcementEvent, zoneId: ZoneId): LocalDate? =
        runCatching {
            if (event.localDate.isNotBlank()) LocalDate.parse(event.localDate)
            else Instant.ofEpochMilli(event.occurredAt).atZone(zoneId).toLocalDate()
        }.getOrNull()
}
