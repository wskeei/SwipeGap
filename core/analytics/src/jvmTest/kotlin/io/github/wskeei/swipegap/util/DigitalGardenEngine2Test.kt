package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.data.GardenEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class DigitalGardenEngine2Test {

    private val zone = ZoneId.of("UTC")

    private class TestGardenEvent(
        override val id: Long,
        override val eventType: Int,
        override val usedDurationMs: Long,
        override val savedDurationMs: Long,
        override val localDate: String,
        override val occurredAt: Long,
        override val focusCategory: Int,
    ) : GardenEvent

    private fun focusEvent(id: Long, date: String, hour: Int, minutes: Long, label: String): GardenEvent {
        val ms = minutes * 60_000L
        val ts = LocalDate.parse(date).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        return TestGardenEvent(
            id = id,
            eventType = GardenEvent.TYPE_FOCUS_SESSION_COMPLETED,
            usedDurationMs = ms,
            savedDurationMs = 0L,
            localDate = date,
            occurredAt = ts,
            focusCategory = GardenEvent.classifyFocusCategory(label, ms),
        )
    }

    @Test
    fun `different focus categories grow distinct botanical plant species`() {
        val events = listOf(
            focusEvent(1, "2026-04-02", 9, 60, "Deep Coding"),
            focusEvent(2, "2026-04-04", 14, 30, "阅读笔记"),
            focusEvent(3, "2026-04-06", 16, 30, "界面设计"),
            focusEvent(4, "2026-04-08", 21, 20, "晚间冥想复盘"),
            focusEvent(5, "2026-04-10", 11, 20, "专注"),
        )
        val scene = DigitalGardenEngine.buildMonthScene(events, YearMonth.of(2026, 4), zone)
        val speciesSet = scene.stems.map { it.species }.toSet()
        assertEquals(
            setOf(
                DigitalGardenEngine.PlantSpecies.CEDAR_PINE,
                DigitalGardenEngine.PlantSpecies.BAMBOO_CULM,
                DigitalGardenEngine.PlantSpecies.GINKGO_FERN,
                DigitalGardenEngine.PlantSpecies.LOTUS_ORCHID,
                DigitalGardenEngine.PlantSpecies.EVERGREEN_STEM,
            ),
            speciesSet,
        )
    }

    @Test
    fun `long term focus builds forest canopy and quiet months never wilt or shrink forest tier`() {
        // 10 hours in Jan -> GROVE tier; zero events in Feb -> still GROVE tier (preserved!)
        val janEvents = (1L..10L).map { idx ->
            focusEvent(idx, "2026-01-%02d".format(idx), 9, 60, "深度工作")
        }
        val frames = DigitalGardenEngine.buildGrowthPlaybackFrames(janEvents, 2026, zone)
        assertEquals(12, frames.size)
        assertEquals(DigitalGardenEngine.ForestTier.GROVE, frames[0].cumulativeForestTier)
        assertEquals(DigitalGardenEngine.ForestTier.GROVE, frames[1].cumulativeForestTier)
        assertTrue(frames[1].scene.forestTrees.isNotEmpty())
        assertEquals(DigitalGardenEngine.SeasonTone.WINTER, frames[0].season)
        assertEquals(DigitalGardenEngine.SeasonTone.SPRING, frames[3].season)
        assertEquals(DigitalGardenEngine.SeasonTone.SUMMER, frames[6].season)
        assertEquals(DigitalGardenEngine.SeasonTone.AUTUMN, frames[9].season)
    }

    @Test
    fun `buildSceneUpToDay replays garden state up through a past day`() {
        val events = listOf(
            focusEvent(1, "2026-05-05", 9, 45, "阅读"),
            focusEvent(2, "2026-05-20", 10, 45, "写作"),
        )
        val day10 = DigitalGardenEngine.buildSceneUpToDay(events, LocalDate.of(2026, 5, 10), zone)
        val day25 = DigitalGardenEngine.buildSceneUpToDay(events, LocalDate.of(2026, 5, 25), zone)
        assertEquals(1, day10.totalFocusCount)
        assertEquals(2, day25.totalFocusCount)
        assertEquals(10, day10.upToDayOfMonth)
    }
}
