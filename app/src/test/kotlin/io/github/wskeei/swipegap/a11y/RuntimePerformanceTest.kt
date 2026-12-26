package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.util.AppBlockerDecision
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset

class RuntimePerformanceTest {
    @Test
    fun replay() {
        val now = LocalDateTime.of(2026, 8, 3, 12, 0)
        val groups = List(1000) { AppGroup(it.toLong(), "group").withAppList(listOf("app.$it")) }
        val snapshot = AppBlockerDecisionPolicy.Snapshot(
            groups.map {
                BlockTimeRule(it.id, BlockTimeRule.TARGET_TYPE_GROUP, it.id.toString(),
                    "09:00", "13:00", "1,2,3", createdAt = it.id)
            },
            groups,
        )
        val browser = BrowserRuleIndex(
            List(1000) { UrlBlockRule(it.toLong(), "site$it.example", it % 2) },
            UrlSchedule(emptyList(), emptyList()),
        )
        measure("group-hit", 999L) {
            (AppBlockerDecisionPolicy.decide("app.999", snapshot, now, zoneId = ZoneOffset.UTC)
                as AppBlockerDecision.Block).ruleId
        }
        measure("no-target", AppBlockerDecision.NoMatchingTarget) {
            AppBlockerDecisionPolicy.decide("other", snapshot, now, zoneId = ZoneOffset.UTC)
        }
        measure("browser-hit", 998L) {
            browser.match(now) { "HTTPS://sub.site998.example/path" }?.id
        }
    }

    private fun measure(name: String, expected: Any, action: () -> Any?) {
        repeat(1000) { assertEquals(expected, action()) }
        val samples = LongArray(5000) {
            val start = System.nanoTime()
            val actual = action()
            val duration = System.nanoTime() - start
            assertEquals(expected, actual)
            duration
        }
        samples.sort()
        println("runtime $name ns p50=${samples[2499]} p95=${samples[4749]} p99=${samples[4949]}")
    }
}
