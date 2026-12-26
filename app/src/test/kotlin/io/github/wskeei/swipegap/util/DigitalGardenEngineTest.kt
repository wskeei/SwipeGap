package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class DigitalGardenEngineTest {

    private val zone = ZoneId.of("UTC")

    private fun eventAt(
        id: Long,
        type: Int,
        date: String,
        hour: Int,
        usedMs: Long = 0L,
        savedMs: Long = 0L,
        plannedMs: Long = 0L,
    ): PositiveReinforcementEvent {
        val instant = LocalDate.parse(date).atTime(hour, 15).atZone(zone).toInstant().toEpochMilli()
        return PositiveReinforcementEvent(
            id = id,
            eventType = type,
            targetKey = "com.example.secret",
            targetLabel = "SecretApp",
            usedDurationMs = usedMs,
            savedDurationMs = savedMs,
            plannedDurationMs = plannedMs,
            localDate = date,
            occurredAt = instant,
        )
    }

    @Test
    fun `empty month yields calm empty scene with no negative state`() {
        val scene = DigitalGardenEngine.buildMonthScene(
            events = emptyList(),
            yearMonth = YearMonth.of(2026, 12),
            zoneId = zone,
        )
        assertTrue(scene.isEmpty)
        assertEquals(0, scene.totalMoments)
        assertEquals(DigitalGardenEngine.SeasonTone.WINTER, scene.season)
        assertEquals(DigitalGardenEngine.LightAtmosphere.NIGHT_INDIGO, scene.atmosphere)
    }

    @Test
    fun `all positive event types map deterministically into botanical elements`() {
        val events = listOf(
            eventAt(1L, PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED, "2026-12-03", 8, usedMs = 50L * 60_000L),
            eventAt(2L, PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT, "2026-12-03", 9, savedMs = 18L * 60_000L),
            eventAt(3L, PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED, "2026-12-05", 19),
            eventAt(4L, PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED, "2026-12-05", 23, plannedMs = 8L * 3_600_000L),
        )

        val sceneA = DigitalGardenEngine.buildMonthScene(events, YearMonth.of(2026, 12), zone)
        val sceneB = DigitalGardenEngine.buildMonthScene(events, YearMonth.of(2026, 12), zone)

        assertEquals(sceneA, sceneB)
        assertFalse(sceneA.isEmpty)
        assertEquals(1, sceneA.stems.size)
        assertTrue(sceneA.stems.first().isDeepFocus)
        assertEquals(1, sceneA.blooms.size)
        assertEquals(18L * 60_000L, sceneA.totalSavedMs)
        assertEquals(1, sceneA.totalResistedCount)
        assertEquals(2, sceneA.dewMotes.size)
        assertEquals(1, sceneA.totalSleepCount)
        assertEquals(2, sceneA.nightStars.size)
        assertEquals(2, sceneA.activeDayCount)
        assertEquals(DigitalGardenEngine.LightAtmosphere.DAWN_MIST, sceneA.atmosphere)
    }

    @Test
    fun `annual scroll spans 12 months and aggregates yearly totals`() {
        val events = listOf(
            eventAt(10L, PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED, "2026-03-10", 14, usedMs = 40L * 60_000L),
            eventAt(11L, PositiveReinforcementEvent.TYPE_APP_BLOCKER_EARLY_END, "2026-07-21", 20, savedMs = 25L * 60_000L),
            eventAt(12L, PositiveReinforcementEvent.TYPE_RULE_REQUEST_RESISTED, "2026-11-02", 22),
        )

        val scroll = DigitalGardenEngine.buildAnnualScroll(events, 2026, zone)
        assertEquals(12, scroll.months.size)
        assertEquals(3, scroll.totalMoments)
        assertEquals(40L * 60_000L, scroll.totalFocusMs)
        assertEquals(25L * 60_000L, scroll.totalSavedMs)
        assertEquals(1, scroll.totalBlooms)
        assertEquals(1, scroll.totalResistedCount)
        assertEquals(3, scroll.activeDayCount)
        assertEquals(DigitalGardenEngine.SeasonTone.SPRING, scroll.months[2].season)
        assertEquals(DigitalGardenEngine.SeasonTone.SUMMER, scroll.months[6].season)
        assertEquals(DigitalGardenEngine.SeasonTone.AUTUMN, scroll.months[10].season)
    }

    @Test
    fun `whisper categories map cleanly for all reinforcement events`() {
        assertEquals(
            DigitalGardenEngine.GardenGrowthWhisper.STEM_GROWN,
            DigitalGardenEngine.resolveGrowthWhisper(PositiveReinforcementEvent.TYPE_FOCUS_SESSION_COMPLETED),
        )
        assertEquals(
            DigitalGardenEngine.GardenGrowthWhisper.BLOOM_OPENED,
            DigitalGardenEngine.resolveGrowthWhisper(PositiveReinforcementEvent.TYPE_USAGE_GUARD_APP_EARLY_EXIT),
        )
        assertEquals(
            DigitalGardenEngine.GardenGrowthWhisper.DEW_SETTLED,
            DigitalGardenEngine.resolveGrowthWhisper(PositiveReinforcementEvent.TYPE_USAGE_GUARD_REQUEST_RESISTED),
        )
        assertEquals(
            DigitalGardenEngine.GardenGrowthWhisper.NIGHT_VEIL,
            DigitalGardenEngine.resolveGrowthWhisper(PositiveReinforcementEvent.TYPE_SLEEP_MODE_ENTERED),
        )
    }
}
