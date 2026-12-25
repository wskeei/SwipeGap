package io.github.wskeei.swipegap.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executors

class TimeExtTest {
    @Test
    fun samePatternFollowsChangesToZoneAndLocale() {
        val zone = TimeZone.getDefault()
        val locale = Locale.getDefault()
        try {
            val pattern = "MMMM dd HH:mm ZZ"
            Locale.setDefault(Locale.US)
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            assertEquals("January 01 00:00 +0000", 0L.format(pattern))
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"))
            assertEquals("January 01 08:00 +0800", 0L.format(pattern))
            Locale.setDefault(Locale.FRANCE)
            assertEquals("janvier 01 08:00 +0800", 0L.format(pattern))
        } finally {
            Locale.setDefault(locale)
            TimeZone.setDefault(zone)
        }
    }

    @Test
    fun concurrentTimestampsKeepTheirOwnMilliseconds() {
        val pool = Executors.newFixedThreadPool(4)
        try {
            val results = (0L..999L).map { ms -> pool.submit<String> { ms.format("SSS") } }
            results.forEachIndexed { index, result ->
                assertEquals(index.toString().padStart(3, '0'), result.get())
            }
        } finally {
            pool.shutdownNow()
        }
    }
}
