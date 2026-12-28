package io.github.wskeei.swipegap.ui.component

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChartGesturePolicyTest {

    @Test
    fun staysUndecidedWithinTouchSlop() {
        assertEquals(ChartDragDecision.UNDECIDED, ChartScrubGesturePolicy.decide(4f, 4f, touchSlop = 16f))
        assertEquals(ChartDragDecision.UNDECIDED, ChartScrubGesturePolicy.decide(15f, 0f, touchSlop = 16f))
        assertEquals(ChartDragDecision.UNDECIDED, ChartScrubGesturePolicy.decide(0f, -15f, touchSlop = 16f))
    }

    @Test
    fun yieldsVerticalAndSlightlyDiagonalSwipesToParentVerticalScroll() {
        assertEquals(ChartDragDecision.YIELD_TO_VERTICAL_SCROLL, ChartScrubGesturePolicy.decide(0f, -24f, touchSlop = 16f))
        assertEquals(ChartDragDecision.YIELD_TO_VERTICAL_SCROLL, ChartScrubGesturePolicy.decide(10f, -24f, touchSlop = 16f))
        assertEquals(ChartDragDecision.YIELD_TO_VERTICAL_SCROLL, ChartScrubGesturePolicy.decide(18f, -18f, touchSlop = 16f))
        assertEquals(ChartDragDecision.YIELD_TO_VERTICAL_SCROLL, ChartScrubGesturePolicy.decide(-20f, 17f, touchSlop = 16f))
    }

    @Test
    fun claimsClearlyHorizontalScrubbing() {
        assertEquals(ChartDragDecision.CLAIM_HORIZONTAL_SCRUB, ChartScrubGesturePolicy.decide(24f, 0f, touchSlop = 16f))
        assertEquals(ChartDragDecision.CLAIM_HORIZONTAL_SCRUB, ChartScrubGesturePolicy.decide(-24f, 8f, touchSlop = 16f))
        assertEquals(ChartDragDecision.CLAIM_HORIZONTAL_SCRUB, ChartScrubGesturePolicy.decide(30f, -12f, touchSlop = 16f))
    }

    @Test
    fun discreteSliderStepClampsAndRoundsAccurately() {
        assertEquals(1, ChartScrubGesturePolicy.resolveDiscreteSliderStep(0f, 320f, 10f, 1, 31))
        assertEquals(1, ChartScrubGesturePolicy.resolveDiscreteSliderStep(10f, 320f, 10f, 1, 31))
        assertEquals(16, ChartScrubGesturePolicy.resolveDiscreteSliderStep(160f, 320f, 10f, 1, 31))
        assertEquals(31, ChartScrubGesturePolicy.resolveDiscreteSliderStep(310f, 320f, 10f, 1, 31))
        assertEquals(31, ChartScrubGesturePolicy.resolveDiscreteSliderStep(400f, 320f, 10f, 1, 31))
        assertEquals(5, ChartScrubGesturePolicy.resolveDiscreteSliderStep(50f, 200f, 10f, 5, 5))
    }

    @Test
    fun visualizationAndAnalyticsChartsDoNotUseVerticalScrollBlockingDetectors() {
        val chartFiles = listOf(
            "src/main/kotlin/io/github/wskeei/swipegap/ui/home/AnalyticsCharts.kt",
            "src/main/kotlin/io/github/wskeei/swipegap/ui/home/AnalyticsInsightsComponents.kt",
            "src/main/kotlin/io/github/wskeei/swipegap/ui/home/AppBlockerAnalyticsComponents.kt",
            "src/main/kotlin/io/github/wskeei/swipegap/ui/home/SleepCharts.kt",
            "src/main/kotlin/io/github/wskeei/swipegap/ui/component/DigitalSelfDisciplineTrendChart.kt",
        )
        chartFiles.forEach { rel ->
            val src = resolveAppFile(rel).readText()
            assertFalse("$rel must not use omnidirectional detectDragGestures", src.contains("detectDragGestures"))
            assertTrue("$rel must use chartHorizontalScrub", src.contains("chartHorizontalScrub"))
        }

        val horizontalControls = listOf(
            "src/main/kotlin/io/github/wskeei/swipegap/ui/component/LiquidGlassSegmentedControl.kt",
            "src/main/kotlin/io/github/wskeei/swipegap/ui/component/PerfSwitch.kt",
            "src/main/kotlin/io/github/wskeei/swipegap/ui/home/FilmReel.kt",
        )
        horizontalControls.forEach { rel ->
            val src = resolveAppFile(rel).readText()
            assertFalse("$rel must not use raw detectHorizontalDragGestures", src.contains("detectHorizontalDragGestures"))
            assertFalse("$rel must not use raw .draggable(", src.contains(".draggable("))
            assertTrue("$rel must use directionLockedHorizontalDrag", src.contains("directionLockedHorizontalDrag"))
        }

        val gardenSrc = resolveAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/DigitalGardenPage.kt").readText()
        assertFalse("DigitalGardenPage must not use Material Slider inside verticalScroll", Regex("""\bSlider\(""").containsMatchIn(gardenSrc))
        assertTrue("DigitalGardenPage must use ScrollSafeDiscreteSlider", gardenSrc.contains("ScrollSafeDiscreteSlider"))

        val riverSrc = resolveAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/AttentionRiverPage.kt").readText()
        assertFalse("AttentionRiverPage must not use detectTransformGestures", riverSrc.contains("detectTransformGestures"))
        assertTrue("AttentionRiverPage must arbitrate single-finger drag via AttentionRiverPolicy", riverSrc.contains("shouldClaimSingleFingerDrag"))
        assertTrue("AttentionRiverPage must forward boundary overflow via panViewportByPixels", riverSrc.contains("panViewportByPixels"))

        val lifeMapSrc = resolveAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/AnnualLifeMapPage.kt").readText()
        val hScrollCount = Regex("""\.horizontalScroll\(hScroll\)""").findAll(lifeMapSrc).count()
        assertEquals("AnnualLifeMapPage must bind hScroll to a single horizontalScroll container", 1, hScrollCount)
        assertTrue("AnnualLifeMapPage must keep fresh onSelectDate callback", lifeMapSrc.contains("rememberUpdatedState(onSelectDate)"))

        val flowSrc = resolveAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/BehaviorFlowPage.kt").readText()
        assertTrue("BehaviorFlowPage must keep fresh onNodeTap callback", flowSrc.contains("rememberUpdatedState(onNodeTap)"))
    }

    @Test
    fun digitalLifeVisualizationUserFacingStringsOmitVersionSuffix() {
        val zh = resolveAppFile("src/main/res/values-zh/strings_visualization_2.xml").readText()
        assertTrue(zh.contains("<string name=\"viz2_hub_title\">数字生活可视化</string>"))
        assertFalse(zh.contains("数字生活可视化 2.0"))
        assertFalse(zh.contains("数字花园 2.0"))

        val en = resolveAppFile("src/main/res/values/strings_visualization_2.xml").readText()
        assertTrue(en.contains("<string name=\"viz2_hub_title\">Digital Life Visualization</string>"))
        assertFalse(en.contains("Digital Life Visualization 2.0"))
    }

    private fun resolveAppFile(relPath: String): File {
        val direct = File(relPath)
        if (direct.isFile) return direct
        val fromRoot = File("app", relPath)
        require(fromRoot.isFile) { "Cannot locate $relPath from ${File(".").absolutePath}" }
        return fromRoot
    }
}
