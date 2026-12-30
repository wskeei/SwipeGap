package io.github.wskeei.swipegap.ui

import android.content.Intent
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.AppInstallLog
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.MonitoredApp
import io.github.wskeei.swipegap.data.installTransition
import io.github.wskeei.swipegap.receiver.installBroadcastState
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class InstallMonitorPresentationTest {
    @Test
    fun monthLabelsFitPartialWeeksAndWideNames() {
        for (columns in 13..14) {
            val widths = listOf(48, 48, 48, 48)
            val offsets = installMonthOffsets(420, columns, 26, listOf(0, 1, 6, columns - 1), widths)
            assertEquals(0, offsets.first())
            assertEquals(420, offsets.last() + widths.last())
            assertTrue((1..3).all { offsets[it] >= offsets[it - 1] + widths[it - 1] })
        }
        assertArrayEquals(intArrayOf(0), installMonthOffsets(48, 1, 48, listOf(0), listOf(48)))
    }

    private val target = MonitoredApp("demo.app", "Demo")
    private val zone = ZoneOffset.ofHours(8)
    private val clock = LocalDay(LocalDate.of(1970, 1, 2), zone)
    private val midnight = clock.date.atStartOfDay(zone).toInstant().toEpochMilli()
    private fun event(id: Long, installed: Boolean, time: Long) = AppInstallLog(
        id, target.packageName, "History",
        if (installed) AppInstallLog.ACTION_INSTALL else AppInstallLog.ACTION_UNINSTALL, time, "ignored",
    )

    @Test
    fun replacementsAreIgnoredOnBothSides() {
        for (action in listOf(Intent.ACTION_PACKAGE_ADDED, Intent.ACTION_PACKAGE_REMOVED)) {
            assertNull(installBroadcastState(action, true))
        }
        assertTrue(installBroadcastState(Intent.ACTION_PACKAGE_ADDED, false)!!)
        assertFalse(installBroadcastState(Intent.ACTION_PACKAGE_REMOVED, false)!!)
        assertNull(installBroadcastState(Intent.ACTION_PACKAGE_REPLACED, false))
    }

    @Test
    fun reconciliationUsesLatestTransitionAndPreservesLabel() {
        val first = event(1, true, 10)
        val removed = installTransition(target, first, false, 20, null, null, zone, false)!!
        assertEquals("History", removed.appName)
        assertEquals(25L, installTransition(target, removed, true, 30, 25, null, zone, false)!!.timestamp)
        assertEquals(30L, installTransition(target, removed, true, 30, 5, null, zone, false)!!.timestamp)
        assertNull(installTransition(target, first, true, 20, 10, null, zone, true))
        assertNull(installTransition(target, null, false, 20, null, null, zone, false))
        assertNull(installTransition(target.copy(enabled = false), null, true, 20, 10, null, zone, true))
    }

    @Test
    fun sameTimestampReinstallUsesIdOrderAndLocalDay() {
        val logs = listOf(
            event(4, true, midnight + 1000), event(3, true, midnight),
            event(2, false, midnight), event(1, true, midnight - 1),
        )
        val result = installMonitorPresentation(listOf(target), logs, emptyList(), emptyList(), emptyMap(), clock)
        val day = result.days.getValue(clock.date)
        assertEquals(3, result.eventCount)
        assertEquals(listOf(0, 1, 1, 1), listOf(day.installs, day.reinstalls, day.uninstalls, day.distinctApps))
        assertEquals("00:00:00", day.events.first().time)
        assertEquals(InstallEventKind.Reinstall, day.events.first().kind)
        assertEquals(1, installHeatmap(logs, clock.date, zone)[clock.date])
        assertEquals(listOf(null, midnight), presenceOnDate(logs, clock.date, zone) { true }.map { it.uninstallTime })
    }

    @Test
    fun currentMembershipAndEnabledCoverageAreSeparateFromHistory() {
        val group = AppGroup(7, "Group", enabled = false).withAppList(listOf(target.packageName))
        val rule = BlockTimeRule(1, BlockTimeRule.TARGET_TYPE_GROUP, "7", "00:00", "00:00", "1")
        val direct = rule.copy(id = 2, targetType = BlockTimeRule.TARGET_TYPE_APP, targetId = target.packageName)
        fun build(rules: List<BlockTimeRule>) = installMonitorPresentation(
            listOf(target), listOf(event(1, true, midnight)), listOf(group), rules,
            mapOf(target.packageName to "Local"), clock,
        ).targets.single()
        assertFalse(build(emptyList()).hasRule)
        assertFalse(build(listOf(rule)).hasEnabledRule)
        val row = build(listOf(rule, direct))
        assertTrue(row.hasEnabledRule)
        assertEquals("Local", row.name)
        assertEquals(listOf(group), row.groups)
        assertEquals(listOf(1L), row.groupRuleIds)
        assertEquals(listOf(2L), row.directRuleIds)
        val removed = installMonitorPresentation(emptyList(), listOf(event(1, true, midnight)), emptyList(), emptyList(), emptyMap(), clock)
        assertNull(removed.days.getValue(clock.date).events.single().app.target)
    }
}
