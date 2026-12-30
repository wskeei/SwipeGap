package io.github.wskeei.swipegap.util

import io.github.wskeei.swipegap.store.SettingsStore
import io.github.wskeei.swipegap.store.forRestoreOn
import io.github.wskeei.swipegap.store.stableChannel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SettingsSafetyTest {
    @Test fun summaryRejectsFreeTextAndCancellationHasNoSideEffects() {
        val private = "SENSITIVE https://example.invalid/ /data/user/0"
        val summary = DiagnosticSummaryPolicy.render(private, 127, private, 35, private,
            true, null, true, false, null)
        assertFalse(summary.contains("SENSITIVE"))
        assertFalse(summary.contains("/"))
        assertTrue(summary.contains("Overlay: on"))
        assertTrue(summary.contains("Shizuku: unknown"))
        var calls = 0
        DiagnosticSummaryPolicy.confirmed(false) { calls++ }
        assertEquals(0, calls)
        DiagnosticSummaryPolicy.confirmed(true) { calls++ }
        assertEquals(1, calls)
    }

    @Test fun summarySeparatesSelectedModeFromRunningService() {
        for (mode in listOf(true, false)) {
            for ((running, state) in listOf(true to "on", false to "off", null to "unknown")) {
                val lines = DiagnosticSummaryPolicy.render(
                    "26.1230.3", 127, "0123456789abcdef", 35, "zh",
                    accessibilityMode = mode, serviceRunning = running,
                    overlay = null, notifications = null, shizuku = null,
                ).lines()
                assertEquals("SwipeGap 26.1230.3 (127)", lines.first())
                assertEquals("Commit: 0123456789ab", lines[1])
                assertTrue((if (mode) "Mode: Accessibility" else "Mode: Automation") in lines)
                assertTrue("Accessibility service: $state" in lines)
            }
        }
    }

    @Test fun screenshotAndChannel() {
        for (enabled in listOf(false, true)) for (app in listOf("", "app")) {
            for (selector in listOf("", "selector")) {
                assertEquals(enabled && (app == "" || selector == ""),
                    needsScreenshotSetup(enabled, app, selector))
            }
        }
        val old = SettingsStore(actionToast = "", customNotifTitle = "", updateChannel = 1)
        assertEquals(old.copy(updateChannel = 0), old.stableChannel())
    }

    @Test fun restoreKeepsInstallSeedAndGuardStateOnThisDevice() {
        val incoming = SettingsStore(actionToast = "", customNotifTitle = "", installMonitorSeeded = false)
        val local = incoming.copy(installMonitorSeeded = true, accessibilityGuardEnabled = true)
        assertTrue(incoming.forRestoreOn(local).installMonitorSeeded)
        assertFalse(local.forRestoreOn(incoming).installMonitorSeeded)
        assertTrue(incoming.forRestoreOn(local).enableStatusService)
        assertTrue(BackupUtils.hasKnownSetting(setOf("enableMatch")))
        assertFalse(BackupUtils.hasKnownSetting(setOf("future_unknown")))
    }

    private fun zip(vararg names: String) = ByteArrayOutputStream().apply {
        ZipOutputStream(this).use { zip ->
            for (name in names) {
                zip.putNextEntry(ZipEntry(name))
                zip.write("{}".toByteArray())
                zip.closeEntry()
            }
        }
    }.toByteArray()

    @Test fun archiveBoundariesAndCleanup() {
        val cache = Files.createTempDirectory("restore-test").toFile()
        try {
            val duplicate = zip("db.json", "ab.json")
            for (index in 0..duplicate.size - 7) {
                if (String(duplicate, index, 7) == "ab.json") duplicate[index] = 'd'.code.toByte()
            }
            for (bad in listOf(byteArrayOf(1), zip(), zip("other"), zip("db.json", "../x"), duplicate,
                    zip("db.json").dropLast(12).toByteArray())) {
                assertThrows(Exception::class.java) { BackupPreflight.read(bad.inputStream(), cache) }
            }
            val legacy = zip("store/store.json", "db.json")
            assertEquals(2, BackupPreflight.read(legacy.inputStream(), cache).size)
            assertTrue(cache.listFiles()!!.isEmpty())
        } finally {
            cache.delete()
        }
    }

    @Test fun preflightCountsInvalidAndUnknownEntriesWithoutApplyingAnything() {
        val empty = BackupUtils.prepare(mapOf("db.json" to "{}"))
        assertEquals(0, empty.count)
        val plan = BackupUtils.prepare(mapOf(
            "db.json" to "{",
            "store/action_count.txt" to "42",
            "subscription/8.json" to "{}",
            "future.txt" to "ignored",
        ))
        assertEquals(1, plan.count)
        assertEquals(0, plan.applied)
        assertEquals(2, plan.failed)
        assertEquals(1, plan.skipped)
    }

    @Test fun mixedOutcomesAreReportedSeparately() = runBlocking {
        val plan = RestorePlan()
        plan.validate { error("invalid field") }
        plan.replace { }
        plan.add { false }
        plan.add { error("write failed") }
        assertEquals(0, plan.applied)
        plan.applyAll()
        assertEquals(1, plan.applied)
        assertEquals(1, plan.replaced)
        assertEquals(1, plan.kept)
        assertEquals(2, plan.failed)
    }
}
