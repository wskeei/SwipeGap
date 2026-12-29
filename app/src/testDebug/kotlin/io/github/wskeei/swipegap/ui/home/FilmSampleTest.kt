package io.github.wskeei.swipegap.ui.home

import io.github.wskeei.swipegap.data.FilmRecord
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.ui.LocalDay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class FilmSampleTest {
    @Test
    fun syntheticDaysRespectClockZoneAndKeepIdentifiersSeparate() {
        val today = LocalDay(LocalDate.of(2026, 3, 9), ZoneId.of("America/New_York"))
        val clock = Clock.fixed(Instant.parse("2026-03-09T15:00:00Z"), today.zoneId)
        for (offset in 0..FilmWeek.LAST_DAY) {
            val week = FilmWeek(today, offset)
            val rows = sampleFilm(week, clock).strip.rows
            assertEquals(18 - offset, rows.size)
            assertTrue(rows.zipWithNext().all { (a, b) -> a.atMillis < b.atMillis })
            assertTrue(rows.all { it.atMillis in week.start until week.end && it.atMillis <= clock.millis() })
            assertTrue(rows.all { it.id.startsWith("sample_") && (it.kind == FilmRecord.GRANTED) == (it.minutes > 0) })
            assertTrue(rows.all { (it.kind == SelfControlAttempt.KIND_URL_INTERCEPT) == it.appId.isEmpty() })
        }
    }
}
