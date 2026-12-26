package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.GardenEvent
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.abs
import kotlin.random.Random

/**
 * Pure Kotlin deterministic generator for SwipeGap's Digital Garden 2.0.
 *
 * Design invariants:
 * - Anti-guilt preservation: resting or interrupting focus NEVER wilts, removes, or penalizes
 *   previously grown plants or forest canopy.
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

    /** Botanical plant species shaped by focus category (no raw labels stored). */
    enum class PlantSpecies {
        EVERGREEN_STEM,  // General focus
        CEDAR_PINE,      // Deep work / long focus
        BAMBOO_CULM,     // Reading & study
        GINKGO_FERN,     // Creative work
        LOTUS_ORCHID,    // Mindful reflection / rest
    }

    /** Long-term cumulative focus transforms the landscape from sprout to ancient forest. */
    enum class ForestTier(val minFocusMinutes: Long) {
        SEEDLING(0L),
        MEADOW(120L),         // 2h+
        GROVE(480L),          // 8h+
        WOODLAND(1_500L),     // 25h+
        ANCIENT_FOREST(3_600L), // 60h+
    }

    enum class SeasonalParticleKind {
        SPRING_PETAL,
        SUMMER_FIREFLY,
        AUTUMN_LEAF,
        WINTER_SNOW,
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
        val species: PlantSpecies = if (isDeepFocus) PlantSpecies.CEDAR_PINE else PlantSpecies.EVERGREEN_STEM,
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

    /** Background forest tree silhouette unlocked by cumulative long-term focus. */
    data class ForestCanopyTree(
        val xFraction: Float,
        val heightFraction: Float,
        val widthFraction: Float,
        val depthLayer: Int, // 0 = distant ridge, 1 = mid canopy
        val species: PlantSpecies,
        val alpha: Float,
    )

    /** Subtle ambient seasonal drift particle (petals, fireflies, autumn leaves, snowflakes). */
    data class SeasonalParticle(
        val xFraction: Float,
        val yFraction: Float,
        val sizeFraction: Float,
        val rotationDeg: Float,
        val alpha: Float,
        val kind: SeasonalParticleKind,
    )

    /** Seeded monthly terrain profile so each month forms a distinct landscape silhouette. */
    data class TerrainContour(
        val crestOffsetX: Float,
        val amplitudeFraction: Float,
        val terraceShift: Float,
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
        val dominantSpecies: PlantSpecies? = null,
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
        val forestTier: ForestTier = resolveForestTier(totalFocusMs),
        val forestTrees: List<ForestCanopyTree> = emptyList(),
        val seasonalParticles: List<SeasonalParticle> = emptyList(),
        val terrain: TerrainContour = resolveTerrain(yearMonth),
        val speciesCounts: Map<PlantSpecies, Int> = emptyMap(),
        val upToDayOfMonth: Int? = null,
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
        val forestTier: ForestTier = resolveForestTier(totalFocusMs),
        val speciesCounts: Map<PlantSpecies, Int> = emptyMap(),
    ) {
        val isEmpty: Boolean
            get() = totalMoments == 0
    }

    /** Single snapshot frame in an annual growth timelapse playback (Month 1..12). */
    data class GrowthPlaybackFrame(
        val monthValue: Int,
        val yearMonth: YearMonth,
        val season: SeasonTone,
        val scene: MonthGardenScene,
        val cumulativeFocusMs: Long,
        val cumulativeFocusCount: Int,
        val cumulativeBlooms: Int,
        val cumulativeSavedMs: Long,
        val cumulativeActiveDays: Int,
        val cumulativeForestTier: ForestTier,
    )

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

    fun resolveSpecies(focusCategory: Int, isDeepFocus: Boolean): PlantSpecies = when (focusCategory) {
        GardenEvent.FOCUS_CATEGORY_DEEP_WORK -> PlantSpecies.CEDAR_PINE
        GardenEvent.FOCUS_CATEGORY_STUDY -> PlantSpecies.BAMBOO_CULM
        GardenEvent.FOCUS_CATEGORY_CREATIVE -> PlantSpecies.GINKGO_FERN
        GardenEvent.FOCUS_CATEGORY_MINDFUL -> PlantSpecies.LOTUS_ORCHID
        else -> if (isDeepFocus) PlantSpecies.CEDAR_PINE else PlantSpecies.EVERGREEN_STEM
    }

    fun resolveForestTier(cumulativeFocusMs: Long): ForestTier {
        val minutes = (cumulativeFocusMs.coerceAtLeast(0L)) / 60_000L
        return ForestTier.entries.lastOrNull { minutes >= it.minFocusMinutes } ?: ForestTier.SEEDLING
    }

    fun resolveTerrain(yearMonth: YearMonth): TerrainContour {
        val rng = Random(yearMonth.year * 7_919L + yearMonth.monthValue * 1_009L)
        return TerrainContour(
            crestOffsetX = 0.22f + rng.nextFloat() * 0.56f,
            amplitudeFraction = 0.028f + rng.nextFloat() * 0.036f,
            terraceShift = (rng.nextFloat() - 0.5f) * 0.16f,
        )
    }

    fun buildMonthScene(
        events: List<GardenEvent>,
        yearMonth: YearMonth,
        zoneId: ZoneId = ZoneId.systemDefault(),
        cumulativeFocusBeforeMonthMs: Long = 0L,
        atmosphereOverride: LightAtmosphere? = null,
        upToDayOfMonth: Int? = null,
    ): MonthGardenScene {
        val maxDay = upToDayOfMonth?.coerceIn(1, yearMonth.lengthOfMonth())
        val monthEvents = events
            .filter { isGardenEvent(it.eventType) }
            .mapNotNull { event ->
                val date = parseLocalDate(event, zoneId) ?: return@mapNotNull null
                if (date.year == yearMonth.year && date.monthValue == yearMonth.monthValue &&
                    (maxDay == null || date.dayOfMonth <= maxDay)
                ) {
                    event to date
                } else {
                    null
                }
            }
            .sortedWith(compareBy<Pair<GardenEvent, LocalDate>>({ it.first.occurredAt }, { it.first.id }))

        val season = resolveSeason(yearMonth.monthValue)
        val terrain = resolveTerrain(yearMonth)
        val priorTier = resolveForestTier(cumulativeFocusBeforeMonthMs)

        if (monthEvents.isEmpty()) {
            val baseForest = buildForestCanopy(
                yearMonth = yearMonth,
                forestTier = priorTier,
                dominantSpecies = PlantSpecies.CEDAR_PINE,
            )
            return MonthGardenScene(
                yearMonth = yearMonth,
                season = season,
                atmosphere = atmosphereOverride ?: LightAtmosphere.NIGHT_INDIGO,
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
                forestTier = priorTier,
                forestTrees = baseForest,
                seasonalParticles = buildSeasonalParticles(yearMonth, season, activityScale = 0.25f),
                terrain = terrain,
                speciesCounts = emptyMap(),
                upToDayOfMonth = maxDay,
            )
        }

        val daysInMonth = yearMonth.lengthOfMonth().coerceAtLeast(28)
        val atmosphereCounts = mutableMapOf<LightAtmosphere, Int>()
        val dayBuckets = mutableMapOf<Int, MutableList<Pair<GardenEvent, LightAtmosphere>>>()
        val speciesCounts = mutableMapOf<PlantSpecies, Int>()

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
                GardenEvent.TYPE_FOCUS_SESSION_COMPLETED -> {
                    val effectiveMs = event.usedDurationMs.coerceAtLeast(0L)
                    totalFocusMs += effectiveMs
                    val minutes = (effectiveMs / 60_000f).coerceIn(5f, 120f)
                    val isDeep = minutes >= 45f
                    val species = resolveSpecies(event.focusCategory, isDeep)
                    speciesCounts[species] = (speciesCounts[species] ?: 0) + 1
                    if (stems.size >= 120) continue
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
                            isDeepFocus = isDeep,
                            durationMs = effectiveMs,
                            species = species,
                        ),
                    )
                }

                GardenEvent.TYPE_APP_BLOCKER_EARLY_END,
                GardenEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
                GardenEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT -> {
                    val savedMs = event.savedDurationMs.coerceAtLeast(0L)
                    totalSavedMs += savedMs
                    if (blooms.size >= 160) continue
                    val savedMin = (savedMs / 60_000f).coerceIn(1f, 60f)
                    val petals = (5 + (savedMin / 14f).toInt()).coerceIn(5, 9)
                    val radius = (0.018f + (savedMin / 60f) * 0.020f + rng.nextFloat() * 0.004f).coerceIn(0.018f, 0.042f)
                    val x = (dayCenterX + (rng.nextFloat() - 0.5f) * 0.065f).coerceIn(0.07f, 0.93f)
                    val y = (0.34f + rng.nextFloat() * 0.44f).coerceIn(0.28f, 0.80f)
                    val hue = when {
                        event.eventType == GardenEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT -> BloomHue.AMBER_GOLD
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

                GardenEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED,
                GardenEvent.TYPE_RULE_REQUEST_RESISTED -> {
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

                GardenEvent.TYPE_SLEEP_MODE_ENTERED -> {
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

        val dominantAtmosphere = atmosphereOverride ?: atmosphereCounts.entries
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
            val dSpeciesCounts = mutableMapOf<PlantSpecies, Int>()

            for ((ev, atm) in entries) {
                dAtmCounts[atm] = (dAtmCounts[atm] ?: 0) + 1
                when (ev.eventType) {
                    GardenEvent.TYPE_FOCUS_SESSION_COMPLETED -> {
                        dFocusCount++
                        val ms = ev.usedDurationMs.coerceAtLeast(0L)
                        dFocusMs += ms
                        val sp = resolveSpecies(ev.focusCategory, ms >= 45L * 60_000L)
                        dSpeciesCounts[sp] = (dSpeciesCounts[sp] ?: 0) + 1
                    }

                    GardenEvent.TYPE_APP_BLOCKER_EARLY_END,
                    GardenEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
                    GardenEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT -> {
                        dEarlyCount++
                        dSavedMs += ev.savedDurationMs.coerceAtLeast(0L)
                    }

                    GardenEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED,
                    GardenEvent.TYPE_RULE_REQUEST_RESISTED -> dResisted++

                    GardenEvent.TYPE_SLEEP_MODE_ENTERED -> dSleep++
                }
            }

            val dayAtm = dAtmCounts.entries
                .sortedWith(compareByDescending<Map.Entry<LightAtmosphere, Int>> { it.value }.thenBy { it.key.ordinal })
                .firstOrNull()?.key ?: dominantAtmosphere

            val daySpecies = dSpeciesCounts.entries
                .sortedWith(compareByDescending<Map.Entry<PlantSpecies, Int>> { it.value }.thenBy { it.key.ordinal })
                .firstOrNull()?.key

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
                dominantSpecies = daySpecies,
            )
        }

        val nightVeil = (0.12f + (totalSleep.toFloat() / 16f) * 0.65f).coerceIn(0.12f, 0.80f)
        val combinedFocusMs = cumulativeFocusBeforeMonthMs.coerceAtLeast(0L) + totalFocusMs
        val forestTier = resolveForestTier(combinedFocusMs)
        val dominantSpecies = speciesCounts.entries
            .sortedWith(compareByDescending<Map.Entry<PlantSpecies, Int>> { it.value }.thenBy { it.key.ordinal })
            .firstOrNull()?.key ?: PlantSpecies.CEDAR_PINE
        val forestTrees = buildForestCanopy(yearMonth, forestTier, dominantSpecies)
        val activityScale = ((daySummaries.size / 14f).coerceIn(0.35f, 1.0f))
        val particles = buildSeasonalParticles(yearMonth, season, activityScale)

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
            forestTier = forestTier,
            forestTrees = forestTrees,
            seasonalParticles = particles,
            terrain = terrain,
            speciesCounts = speciesCounts.toMap(),
            upToDayOfMonth = maxDay,
        )
    }

    /**
     * Reconstructs the garden as it existed up through [date] within its month, preserving all
     * prior long-term forest progress without penalizing quiet days.
     */
    fun buildSceneUpToDay(
        events: List<GardenEvent>,
        date: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
        atmosphereOverride: LightAtmosphere? = null,
    ): MonthGardenScene {
        val period = YearMonth.from(date)
        val monthStart = period.atDay(1)
        val priorFocusMs = events
            .filter { it.eventType == GardenEvent.TYPE_FOCUS_SESSION_COMPLETED }
            .sumOf { ev ->
                val d = parseLocalDate(ev, zoneId)
                if (d != null && d.isBefore(monthStart)) ev.usedDurationMs.coerceAtLeast(0L) else 0L
            }
        return buildMonthScene(
            events = events,
            yearMonth = period,
            zoneId = zoneId,
            cumulativeFocusBeforeMonthMs = priorFocusMs,
            atmosphereOverride = atmosphereOverride,
            upToDayOfMonth = date.dayOfMonth,
        )
    }

    fun buildAnnualScroll(
        events: List<GardenEvent>,
        year: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): AnnualGardenScroll {
        val buckets = events.groupBy { parseLocalDate(it, zoneId)?.let(YearMonth::from) }
        var runningFocusMs = events
            .filter { it.eventType == GardenEvent.TYPE_FOCUS_SESSION_COMPLETED }
            .sumOf { ev ->
                val d = parseLocalDate(ev, zoneId)
                if (d != null && d.year < year) ev.usedDurationMs.coerceAtLeast(0L) else 0L
            }
        val months = (1..12).map { month ->
            val period = YearMonth.of(year, month)
            val scene = buildMonthScene(
                events = buckets[period].orEmpty(),
                yearMonth = period,
                zoneId = zoneId,
                cumulativeFocusBeforeMonthMs = runningFocusMs,
            )
            runningFocusMs += scene.totalFocusMs
            scene
        }
        val yearSpecies = mutableMapOf<PlantSpecies, Int>()
        months.forEach { m ->
            m.speciesCounts.forEach { (sp, count) ->
                yearSpecies[sp] = (yearSpecies[sp] ?: 0) + count
            }
        }
        val yearFocusMs = months.sumOf { it.totalFocusMs }
        return AnnualGardenScroll(
            year = year,
            months = months,
            totalMoments = months.sumOf { it.totalMoments },
            totalFocusMs = yearFocusMs,
            totalSavedMs = months.sumOf { it.totalSavedMs },
            totalBlooms = months.sumOf { it.totalBloomCount },
            totalResistedCount = months.sumOf { it.totalResistedCount },
            activeDayCount = months.sumOf { it.activeDayCount },
            forestTier = resolveForestTier(runningFocusMs.coerceAtLeast(yearFocusMs)),
            speciesCounts = yearSpecies.toMap(),
        )
    }

    /**
     * Produces 12 ordered frames for the Annual Garden Growth Playback experience.
     * Forest canopy accumulates across months and never shrinks during quiet months.
     */
    fun buildGrowthPlaybackFrames(
        events: List<GardenEvent>,
        year: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<GrowthPlaybackFrame> {
        val scroll = buildAnnualScroll(events, year, zoneId)
        var cumFocusMs = 0L
        var cumFocusCount = 0
        var cumBlooms = 0
        var cumSavedMs = 0L
        var cumActiveDays = 0
        return scroll.months.map { scene ->
            cumFocusMs += scene.totalFocusMs
            cumFocusCount += scene.totalFocusCount
            cumBlooms += scene.totalBloomCount
            cumSavedMs += scene.totalSavedMs
            cumActiveDays += scene.activeDayCount
            GrowthPlaybackFrame(
                monthValue = scene.yearMonth.monthValue,
                yearMonth = scene.yearMonth,
                season = scene.season,
                scene = scene,
                cumulativeFocusMs = cumFocusMs,
                cumulativeFocusCount = cumFocusCount,
                cumulativeBlooms = cumBlooms,
                cumulativeSavedMs = cumSavedMs,
                cumulativeActiveDays = cumActiveDays,
                cumulativeForestTier = scene.forestTier,
            )
        }
    }

    private fun buildForestCanopy(
        yearMonth: YearMonth,
        forestTier: ForestTier,
        dominantSpecies: PlantSpecies,
    ): List<ForestCanopyTree> {
        val treeCount = when (forestTier) {
            ForestTier.SEEDLING -> 0
            ForestTier.MEADOW -> 3
            ForestTier.GROVE -> 7
            ForestTier.WOODLAND -> 12
            ForestTier.ANCIENT_FOREST -> 18
        }
        if (treeCount == 0) return emptyList()
        val rng = Random(yearMonth.year * 97_531L + yearMonth.monthValue * 4_219L + forestTier.ordinal * 31L)
        return List(treeCount) { idx ->
            val depthLayer = if (idx < treeCount / 2) 0 else 1
            val baseX = (idx + 0.5f) / treeCount.toFloat()
            val x = (baseX + (rng.nextFloat() - 0.5f) * 0.08f).coerceIn(0.04f, 0.96f)
            val heightBase = if (depthLayer == 0) 0.24f else 0.34f
            val tierBoost = forestTier.ordinal * 0.045f
            val h = (heightBase + tierBoost + rng.nextFloat() * 0.14f).coerceIn(0.20f, 0.66f)
            val w = (0.045f + rng.nextFloat() * 0.045f).coerceIn(0.04f, 0.10f)
            val alpha = if (depthLayer == 0) 0.16f + rng.nextFloat() * 0.08f else 0.24f + rng.nextFloat() * 0.12f
            val species = if (idx % 3 == 0) dominantSpecies else PlantSpecies.CEDAR_PINE
            ForestCanopyTree(
                xFraction = x,
                heightFraction = h,
                widthFraction = w,
                depthLayer = depthLayer,
                species = species,
                alpha = alpha,
            )
        }
    }

    private fun buildSeasonalParticles(
        yearMonth: YearMonth,
        season: SeasonTone,
        activityScale: Float,
    ): List<SeasonalParticle> {
        val kind = when (season) {
            SeasonTone.SPRING -> SeasonalParticleKind.SPRING_PETAL
            SeasonTone.SUMMER -> SeasonalParticleKind.SUMMER_FIREFLY
            SeasonTone.AUTUMN -> SeasonalParticleKind.AUTUMN_LEAF
            SeasonTone.WINTER -> SeasonalParticleKind.WINTER_SNOW
        }
        val count = (10 + (18 * activityScale).toInt()).coerceIn(8, 28)
        val rng = Random(yearMonth.year * 13_579L + yearMonth.monthValue * 887L + season.ordinal)
        return List(count) {
            SeasonalParticle(
                xFraction = 0.05f + rng.nextFloat() * 0.90f,
                yFraction = 0.08f + rng.nextFloat() * 0.72f,
                sizeFraction = 0.0045f + rng.nextFloat() * 0.0065f,
                rotationDeg = rng.nextFloat() * 360f,
                alpha = 0.24f + rng.nextFloat() * 0.46f,
                kind = kind,
            )
        }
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
        val nearest = scene.daySummaries.keys.minByOrNull { abs(it - exactDay) }
        return if (nearest != null && abs(nearest - exactDay) <= 2) nearest else exactDay
    }

    // Starts promise an intention, not completed focus. Counting them as finished would
    // duplicate a session when completion arrives and invent time on an abandoned session.
    fun isGardenEvent(eventType: Int): Boolean = when (eventType) {
        GardenEvent.TYPE_APP_BLOCKER_EARLY_END,
        GardenEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
        GardenEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT,
        GardenEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED,
        GardenEvent.TYPE_RULE_REQUEST_RESISTED,
        GardenEvent.TYPE_FOCUS_SESSION_COMPLETED,
        GardenEvent.TYPE_SLEEP_MODE_ENTERED -> true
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
        GardenEvent.TYPE_FOCUS_SESSION_COMPLETED,
        GardenEvent.TYPE_FOCUS_MODE_ENTERED -> GardenGrowthWhisper.STEM_GROWN

        GardenEvent.TYPE_APP_BLOCKER_EARLY_END,
        GardenEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT,
        GardenEvent.TYPE_USAGE_GUARD_RULE_EARLY_EXIT -> GardenGrowthWhisper.BLOOM_OPENED

        GardenEvent.TYPE_SLEEP_MODE_ENTERED -> GardenGrowthWhisper.NIGHT_VEIL

        else -> GardenGrowthWhisper.DEW_SETTLED
    }

    private fun parseLocalDate(event: GardenEvent, zoneId: ZoneId): LocalDate? =
        runCatching {
            if (event.localDate.isNotBlank()) LocalDate.parse(event.localDate)
            else Instant.ofEpochMilli(event.occurredAt).atZone(zoneId).toLocalDate()
        }.getOrNull()
}
