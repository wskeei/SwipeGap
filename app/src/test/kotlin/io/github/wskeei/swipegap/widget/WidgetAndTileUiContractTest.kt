package io.github.wskeei.swipegap.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class WidgetAndTileUiContractTest {
    private val projectRoot: File by lazy {
        var dir = File(System.getProperty("user.dir") ?: ".")
        while (!File(dir, "app/src/main/AndroidManifest.xml").exists()) {
            dir = dir.parentFile ?: break
        }
        dir
    }

    private fun readAppFile(relativePath: String): String =
        File(projectRoot, "app/$relativePath").readText()

    @Test
    fun manifestRemovesLegacyWidgetsAndDeclaresNewWidgetsAndTiles() {
        val manifest = readAppFile("src/main/AndroidManifest.xml")

        val removed = listOf(
            "FocusQuickStartWidget",
            "UsageGuardReviewWidget",
            "FocusWidgetConfigActivity",
            "FocusWidgetService",
            "focus_quick_start_widget_info",
            "usage_guard_review_widget_info",
        )
        removed.forEach { legacy ->
            assertFalse("Legacy widget component should be removed: $legacy", manifest.contains(legacy))
        }

        val expectedWidgets = listOf(
            ".widget.DailyRhythmWidget",
            ".widget.FocusCompanionWidget",
            ".widget.PauseAnchorWidget",
            ".widget.SleepGuardWidget",
            ".widget.DigitalGardenWidget",
            ".widget.FocusCompanionWidgetConfigActivity",
            ".widget.PauseAnchorWidgetConfigActivity",
        )
        expectedWidgets.forEach { component ->
            assertTrue("Expected widget component in manifest: $component", manifest.contains(component))
        }

        val expectedTiles = listOf(
            ".service.QuickFocusTileService",
            ".service.SleepModeTileService",
        )
        expectedTiles.forEach { tile ->
            assertTrue("Expected Quick Settings tile in manifest: $tile", manifest.contains(tile))
        }
    }

    @Test
    fun newWidgetsAvoidPeriodicPollingAndUseNativeChronometer() {
        val providerXmls = listOf(
            "src/main/res/xml/daily_rhythm_widget_info.xml",
            "src/main/res/xml/focus_companion_widget_info.xml",
            "src/main/res/xml/pause_anchor_widget_info.xml",
            "src/main/res/xml/sleep_guard_widget_info.xml",
        )
        providerXmls.forEach { xmlPath ->
            val content = readAppFile(xmlPath)
            assertTrue(
                "$xmlPath must set updatePeriodMillis=\"0\" to rely on event-driven refreshes",
                content.contains("""android:updatePeriodMillis="0""""),
            )
        }

        assertTrue(
            "FocusCompanionWidget layout should use native Chronometer",
            readAppFile("src/main/res/layout/widget_focus_companion.xml").contains("<Chronometer"),
        )
        assertTrue(
            "PauseAnchorWidget layout should use native Chronometer",
            readAppFile("src/main/res/layout/widget_pause_anchor.xml").contains("<Chronometer"),
        )
    }

    @Test
    fun widgetsAndTilesRespectDomainEntryLockAndPrivacyInvariants() {
        val focusWidgetSrc = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/widget/FocusCompanionWidget.kt")
        assertFalse(
            "FocusCompanionWidget must not write focusSessionDao directly",
            focusWidgetSrc.contains("focusSessionDao"),
        )
        assertTrue(
            "FocusCompanionWidget must invoke WidgetActionCoordinator",
            focusWidgetSrc.contains("WidgetActionCoordinator"),
        )

        val focusTileSrc = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/service/QuickFocusTileService.kt")
        assertFalse(
            "QuickFocusTileService must not write focusSessionDao directly",
            focusTileSrc.contains("focusSessionDao"),
        )
        assertTrue(
            "QuickFocusTileService must enforce BlockedByLock handling",
            focusTileSrc.contains("FocusActionResult.BlockedByLock"),
        )

        val sleepWidgetSrc = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/widget/SleepGuardWidget.kt")
        assertFalse(
            "SleepGuardWidget must never offer early exit from Sleep Mode",
            sleepWidgetSrc.contains("clearSession") || sleepWidgetSrc.contains("stopOverlay"),
        )

        val sleepTileSrc = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/service/SleepModeTileService.kt")
        assertFalse(
            "SleepModeTileService must never offer early exit from Sleep Mode",
            sleepTileSrc.contains("clearSession") || sleepTileSrc.contains("stopOverlay"),
        )

        val widgetSources = listOf(
            "src/main/kotlin/io/github/wskeei/swipegap/widget/DailyRhythmWidget.kt",
            "src/main/kotlin/io/github/wskeei/swipegap/widget/FocusCompanionWidget.kt",
            "src/main/kotlin/io/github/wskeei/swipegap/widget/PauseAnchorWidget.kt",
            "src/main/kotlin/io/github/wskeei/swipegap/widget/SleepGuardWidget.kt",
            "src/main/kotlin/io/github/wskeei/swipegap/widget/DigitalGardenWidget.kt",
        )
        widgetSources.forEach { srcPath ->
            val src = readAppFile(srcPath)
            assertFalse("$srcPath must never render reasonText", src.contains("reasonText"))
            assertFalse("$srcPath must never render urlPattern", src.contains("urlPattern"))
        }
    }

    @Test
    fun widgetActionsValidateCurrentSessionAndConfigurationIdentity() {
        val action = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/widget/WidgetActionCoordinator.kt")
        assertTrue(action.contains("active?.startTime != expectedStartedAt"))
        assertTrue(action.contains("FocusActionResult.AlreadyActive"))
        val widget = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/widget/FocusCompanionWidget.kt")
        assertTrue(widget.contains("EXTRA_SESSION_START"))
        for (kind in listOf("FocusCompanion", "PauseAnchor")) {
            val config = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/widget/${kind}WidgetConfigActivity.kt")
            assertTrue(config.contains("getAppWidgetInfo(appWidgetId)?.provider"))
            assertTrue(config.contains("provider != android.content.ComponentName"))
        }
    }

    @Test
    fun widgetStringResourcesStayInSyncBetweenEnglishAndChinese() {
        val nameRegex = Regex("""<string\s+name="([^"]+)"""")
        val enKeys = nameRegex.findAll(readAppFile("src/main/res/values/strings_widgets.xml"))
            .map { it.groupValues[1] }
            .toSet()
        val zhKeys = nameRegex.findAll(readAppFile("src/main/res/values-zh/strings_widgets.xml"))
            .map { it.groupValues[1] }
            .toSet()
        assertTrue("strings_widgets.xml should not be empty", enKeys.isNotEmpty())
        assertEquals("English and Chinese widget string keys must match", enKeys, zhKeys)
    }
}
