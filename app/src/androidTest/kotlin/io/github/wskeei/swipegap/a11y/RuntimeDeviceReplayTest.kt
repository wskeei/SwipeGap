package io.github.wskeei.swipegap.a11y

import android.os.Bundle
import android.os.Debug
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.util.AppBlockerDecision
import io.github.wskeei.swipegap.util.AppBlockerDecisionPolicy
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class RuntimeDeviceReplayTest {
    @Test
    fun replay() {
        val now = LocalDateTime.of(2026, 8, 3, 12, 0)
        val groups = List(1000) { AppGroup(it.toLong(), "group").withAppList(listOf("app.$it")) }
        val snapshot = AppBlockerDecisionPolicy.Snapshot(
            groups.map {
                BlockTimeRule(
                    it.id, BlockTimeRule.TARGET_TYPE_GROUP, it.id.toString(),
                    "09:00", "13:00", "1,2,3", createdAt = it.id,
                )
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
        measure("browser-miss", null) {
            browser.match(now) { "https://other.example/path" }?.id
        }
    }

    private fun measure(name: String, expected: Any?, action: () -> Any?) {
        repeat(300) { assertEquals(expected, action()) }
        val samples = LongArray(1000)
        val startCpu = Debug.threadCpuTimeNanos()
        for (i in samples.indices) {
            val start = System.nanoTime()
            val actual = action()
            samples[i] = System.nanoTime() - start
            assertEquals(expected, actual)
        }
        val cpu = Debug.threadCpuTimeNanos() - startCpu
        samples.sort()
        InstrumentationRegistry.getInstrumentation().sendStatus(2, Bundle().apply {
            putString("runtime", "$name p50_ns=${samples[499]} p95_ns=${samples[949]} p99_ns=${samples[989]} cpu_ns=$cpu")
        })
    }
}
