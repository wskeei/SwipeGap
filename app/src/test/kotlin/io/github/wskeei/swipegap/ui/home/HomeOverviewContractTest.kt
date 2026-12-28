package io.github.wskeei.swipegap.ui.home

import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class HomeOverviewContractTest {

    @Test
    fun briefingReadyEmptyHintFollowsCountsAndErrorNeverFabricatesZero() {
        val empty = HomeTodayBriefingUiState.Ready(
            requestCount = 0,
            cancelledCount = 0,
            shownBlockCount = 0,
        )
        assertTrue(empty.showEmptyHint)

        val populated = HomeTodayBriefingUiState.Ready(
            requestCount = 2,
            cancelledCount = 1,
            shownBlockCount = 3,
        )
        assertEquals(2, populated.requestCount)
        assertEquals(1, populated.cancelledCount)
        assertEquals(3, populated.shownBlockCount)
        assertFalse(populated.showEmptyHint)

        assertFalse(HomeTodayBriefingUiState.Ready(1, 0, 0).showEmptyHint)
        assertFalse(HomeTodayBriefingUiState.Ready(0, 1, 0).showEmptyHint)
        assertFalse(HomeTodayBriefingUiState.Ready(0, 0, 1).showEmptyHint)

        val nonReadyStates: List<HomeTodayBriefingUiState> = listOf(
            HomeTodayBriefingUiState.Hidden,
            HomeTodayBriefingUiState.Loading,
            HomeTodayBriefingUiState.Error,
        )
        assertEquals(3, nonReadyStates.toSet().size)
        assertTrue(nonReadyStates.none { it is HomeTodayBriefingUiState.Ready })
    }

    @Test
    fun overviewActionsRemainIndependentlyActionableAcrossStates() {
        val switchingState = HomeOverviewUiState(
            layoutMode = HomeOverviewLayoutMode.RecoveryHero,
            statusTone = HomeOverviewStatusTone.Switching,
            statusBadge = "Switching",
            statusTitle = "Switching operating mode",
            statusDescription = "Waiting for status.",
            primaryAction = HomeOverviewPrimaryAction(
                label = "Switching…",
                enabled = false,
                disabledStateDescription = "Unavailable while switching",
            ),
        )
        assertEquals(HomeTodayBriefingUiState.Hidden, switchingState.todayBriefing)
        assertFalse(switchingState.primaryAction.enabled)
        assertEquals("Unavailable while switching", switchingState.primaryAction.disabledStateDescription)

        val errorBriefingState = HomeOverviewUiState(
            layoutMode = HomeOverviewLayoutMode.BriefingHero,
            statusTone = HomeOverviewStatusTone.Ready,
            statusBadge = "Ready",
            statusTitle = "Protection active",
            statusDescription = "Ready.",
            primaryAction = HomeOverviewPrimaryAction(label = "Start focus", enabled = true),
            todayBriefing = HomeTodayBriefingUiState.Error,
        )
        assertTrue(errorBriefingState.primaryAction.enabled)
        assertEquals(HomeTodayBriefingUiState.Error, errorBriefingState.todayBriefing)

        val invoked = mutableListOf<String>()
        val actions = HomeOverviewActions(
            onOpenRuntimeDetails = { invoked += "runtime_details" },
            onCompactStatusClick = { invoked += "compact_status" },
            onPrimaryActionClick = { invoked += "primary" },
            onSecondaryActionClick = { id -> invoked += "secondary:$id" },
            onOpenTodayAnalytics = { invoked += "today_analytics" },
            onRetryTodayBriefing = { invoked += "retry_briefing" },
        )
        actions.onOpenRuntimeDetails()
        actions.onCompactStatusClick()
        actions.onPrimaryActionClick()
        actions.onSecondaryActionClick("view_focus")
        actions.onOpenTodayAnalytics()
        actions.onRetryTodayBriefing()

        assertEquals(
            listOf(
                "runtime_details",
                "compact_status",
                "primary",
                "secondary:view_focus",
                "today_analytics",
                "retry_briefing",
            ),
            invoked,
        )
        assertEquals(
            listOf(
                HomeOverviewStatusTone.Checking,
                HomeOverviewStatusTone.Switching,
                HomeOverviewStatusTone.ActionRequired,
                HomeOverviewStatusTone.Attention,
                HomeOverviewStatusTone.Ready,
            ),
            HomeOverviewStatusTone.entries,
        )
        assertEquals(
            listOf(
                HomeOverviewLayoutMode.BriefingHero,
                HomeOverviewLayoutMode.FocusHero,
                HomeOverviewLayoutMode.SetupHero,
                HomeOverviewLayoutMode.RecoveryHero,
            ),
            HomeOverviewLayoutMode.entries,
        )
    }

    @Test
    fun planBLayoutModesPreserveStructuralOrderSemanticsAndTouchTargets() {
        val source = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewComponents.kt")

        val contentStart = source.indexOf("fun HomeOverviewContent(")
        val compactStripStart = source.indexOf("fun HomeCompactStatusStrip(")
        assertTrue(contentStart in 0 until compactStripStart)
        val contentBody = source.substring(contentStart, compactStripStart)

        // BriefingHero: runtime status precedes the film. Focus is only promoted while active.
        val briefingBranch = extractBranch(contentBody, "HomeOverviewLayoutMode.BriefingHero ->", "HomeOverviewLayoutMode.FocusHero ->")
        assertOrder(briefingBranch, "HomeCompactStatusStrip(", "film()")
        assertFalse(briefingBranch.contains("HomePrimaryActionButton("))
        val film = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeFilm.kt")
        assertOrder(film, "is FilmPage.Loading", "is FilmPage.Error", "is FilmPage.Ready", "displayed.strip.rows.isEmpty()", "FilmPlayer(displayed)")
        assertTrue(film.contains("onClick = retry"))
        assertTrue(film.contains("onClick = { openAnalytics(week) }"))
        assertTrue(film.contains("R.string.home_overview_briefing_open_today_analytics"))
        assertTrue(film.contains("R.string.film_open_day_analytics"))
        assertTrue(film.contains("FilmReel(transport"))
        assertFalse(film.contains("liveRegion"))

        // FocusHero: 1-line status strip -> Focus Countdown Hero -> Compact Briefing
        val focusBranch = extractBranch(contentBody, "HomeOverviewLayoutMode.FocusHero ->", "HomeOverviewLayoutMode.SetupHero ->")
        assertOrder(focusBranch, "HomeCompactStatusStrip(", "HomeFocusHeroCard(", "HomeTodayBriefingSection(")

        // SetupHero: 1-line status strip -> Setup Hero -> Compact Briefing
        val setupBranch = extractBranch(contentBody, "HomeOverviewLayoutMode.SetupHero ->", "HomeOverviewLayoutMode.RecoveryHero ->")
        assertOrder(setupBranch, "HomeCompactStatusStrip(", "HomeStatusHeroCard(", "HomeTodayBriefingSection(")

        // RecoveryHero: Recovery Hero elevated first -> Contextual secondary -> Compact Briefing
        val recoveryBranch = contentBody.substring(contentBody.indexOf("HomeOverviewLayoutMode.RecoveryHero ->"))
        assertOrder(recoveryBranch, "HomeStatusHeroCard(", "HomeInlineSecondaryActions(", "HomeTodayBriefingSection(")

        // Touch targets, semantics, and no liveRegion on ticking countdown
        assertTrue(source.contains("minWidth = 48.dp, minHeight = 48.dp"))
        assertTrue(source.contains("heightIn(min = 48.dp)"))
        assertTrue(source.contains("heightIn(min = 52.dp)"))
        assertTrue(source.contains("heading()"))
        assertTrue(source.contains("stateDescription = primaryAction.disabledStateDescription"))
        assertFalse("Home overview should not set liveRegion", source.contains("liveRegion"))

        // Focus, setup and recovery retain the compact summary contract.
        run {
            val fnMarker = "fun HomeTodayBriefingSection("
            val start = source.indexOf(fnMarker)
            assertTrue("Missing $fnMarker", start >= 0)
            val nextFn = source.indexOf("\n@Composable", start + fnMarker.length)
            val body = if (nextFn > start) source.substring(start, nextFn) else source.substring(start)

            val loadingIdx = body.indexOf("HomeTodayBriefingUiState.Loading ->")
            val readyIdx = body.indexOf("is HomeTodayBriefingUiState.Ready ->")
            val errorIdx = body.indexOf("HomeTodayBriefingUiState.Error ->")
            assertTrue(loadingIdx in 0 until readyIdx)
            assertTrue(readyIdx < errorIdx)

            val loadingBranch = body.substring(loadingIdx, readyIdx)
            assertTrue(loadingBranch.contains("reduceMotion"))
            assertTrue(loadingBranch.contains("R.string.home_overview_briefing_loading"))
            assertFalse(loadingBranch.contains("onOpenTodayAnalytics"))

            val readyBranch = body.substring(readyIdx, errorIdx)
            assertTrue(readyBranch.contains("onClick = onOpenTodayAnalytics"))
            assertTrue(readyBranch.contains("R.string.home_overview_briefing_open_today_analytics"))
            assertTrue(readyBranch.contains("briefing.accessibilitySummary(emptyHint)"))
            assertTrue(readyBranch.contains("contentDescription = a11ySummary"))
            assertTrue(readyBranch.contains("briefing.showEmptyHint"))
            assertTrue(readyBranch.contains("R.string.home_overview_briefing_empty_title"))
            assertTrue(readyBranch.contains("R.string.home_overview_briefing_empty_hint"))

            val errorBranch = body.substring(errorIdx)
            assertTrue(errorBranch.contains("R.string.home_overview_briefing_error_title"))
            assertTrue(errorBranch.contains("R.string.home_overview_briefing_error_body"))
            assertTrue(errorBranch.contains("onClick = onRetry"))
            assertTrue(errorBranch.contains("R.string.home_overview_briefing_retry"))
            assertTrue(errorBranch.contains("R.string.home_overview_briefing_retry_label"))
            assertTrue(errorBranch.contains("heightIn(min = 48.dp)"))
            assertFalse(errorBranch.contains("onOpenTodayAnalytics"))
        }
    }

    @Test
    fun bilingualHomeStringsKeepMatchingKeysAndFormatArguments() {
        val enOverview = parseStringResources(resolveAppFile("src/main/res/values/strings_home_overview.xml"))
        val zhOverview = parseStringResources(resolveAppFile("src/main/res/values-zh/strings_home_overview.xml"))
        assertBilingualParity(enOverview, zhOverview)

        val enActions = parseStringResources(resolveAppFile("src/main/res/values/strings_home_actions.xml"))
        val zhActions = parseStringResources(resolveAppFile("src/main/res/values-zh/strings_home_actions.xml"))
        assertBilingualParity(enActions, zhActions)

        val expectedBriefingArgs = listOf("%1\$d", "%2\$d", "%3\$d")
        listOf("home_overview_briefing_counts", "home_overview_briefing_a11y_summary").forEach { key ->
            listOf(enOverview.getValue(key), zhOverview.getValue(key)).forEach { template ->
                assertEquals(expectedBriefingArgs, extractFormatSpecifiers(template))
                val formatted = String.format(Locale.US, template, 2, 1, 3)
                val idx2 = formatted.indexOf("2")
                val idx1 = formatted.indexOf("1")
                val idx3 = formatted.indexOf("3")
                assertTrue("Formatted '$key' missing expected counts: $formatted", idx2 >= 0 && idx1 > idx2 && idx3 > idx1)
            }
        }

        val referencedKeys = listOf(
            readAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewComponents.kt"),
            readAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewPreview.kt"),
            readAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewUiMapper.kt"),
        ).flatMap { content ->
            HOME_OVERVIEW_STRING_REF_REGEX.findAll(content).map { it.groupValues[1] }.toList()
        }.toSet()

        assertTrue(referencedKeys.isNotEmpty())
        referencedKeys.forEach { key ->
            assertTrue("Missing English key $key", key in enOverview)
            assertTrue("Missing Chinese key $key", key in zhOverview)
        }
    }

    @Test
    fun overviewPreviewsCoverAllPlanBScenariosAtTargetViewport() {
        val source = readAppFile("src/main/kotlin/io/github/wskeei/swipegap/ui/home/HomeOverviewPreview.kt")

        assertTrue(source.contains("actions = HomeOverviewActions()"))
        assertEquals(8, Regex("""@Preview\(""").findAll(source).count())

        val matches = PREVIEW_DECLARATION_REGEX.findAll(source).toList()
        assertEquals(8, matches.size)

        val expectedFixtures = listOf(
            "needsAuthorization",
            "dailyUse",
            "focusMissingOverlay",
            "modeSwitching",
            "emptyTodayData",
            "statsQueryFailed",
            "focusActive",
            "firstRuleSetup",
        )
        assertEquals(expectedFixtures, matches.map { it.groupValues[3] })

        matches.forEach { match ->
            val annotationArgs = match.groupValues[1]
            val previewName = match.groupValues[2]
            assertTrue("$previewName should target widthDp = 360", annotationArgs.contains("widthDp = 360"))
            assertTrue("$previewName should target heightDp = 800", annotationArgs.contains("heightDp = 800"))
        }

        val dailyUse = extractFixtureBody(source, "dailyUse")
        assertTrue(dailyUse.contains("HomeOverviewLayoutMode.BriefingHero"))
        assertTrue(dailyUse.contains("HomeOverviewStatusTone.Ready"))

        val focusActive = extractFixtureBody(source, "focusActive")
        assertTrue(focusActive.contains("HomeOverviewLayoutMode.FocusHero"))
        assertTrue(focusActive.contains("staticCountdownPreview"))

        val firstRule = extractFixtureBody(source, "firstRuleSetup")
        assertTrue(firstRule.contains("HomeOverviewLayoutMode.SetupHero"))

        val needsAuth = extractFixtureBody(source, "needsAuthorization")
        assertTrue(needsAuth.contains("HomeOverviewLayoutMode.RecoveryHero"))
        assertTrue(needsAuth.contains("HomeOverviewStatusTone.ActionRequired"))
    }

    private fun extractBranch(body: String, startMarker: String, endMarker: String): String {
        val start = body.indexOf(startMarker)
        val end = body.indexOf(endMarker)
        assertTrue("Missing branch $startMarker .. $endMarker", start in 0 until end)
        return body.substring(start, end)
    }

    private fun assertOrder(content: String, vararg tokens: String) {
        var previous = -1
        tokens.forEach { token ->
            val idx = content.indexOf(token)
            assertTrue("Expected '$token' after index $previous", idx > previous)
            previous = idx
        }
    }

    private fun assertBilingualParity(enStrings: Map<String, String>, zhStrings: Map<String, String>) {
        assertTrue(enStrings.isNotEmpty())
        assertEquals(enStrings.keys, zhStrings.keys)
        enStrings.forEach { (key, enValue) ->
            val zhValue = zhStrings.getValue(key)
            assertTrue("Blank English string for $key", enValue.isNotBlank())
            assertTrue("Blank Chinese string for $key", zhValue.isNotBlank())
            assertEquals(
                "Format specifiers mismatch for $key",
                extractFormatSpecifiers(enValue).sorted(),
                extractFormatSpecifiers(zhValue).sorted(),
            )
        }
    }

    private fun extractFixtureBody(source: String, name: String): String {
        val marker = "fun $name(): HomeOverviewUiState"
        val start = source.indexOf(marker)
        assertTrue("Missing fixture $name", start >= 0)
        val nextComposable = source.indexOf("@Composable", start + marker.length)
        val end = if (nextComposable >= 0) nextComposable else source.length
        return source.substring(start, end)
    }

    private fun parseStringResources(file: File): Map<String, String> {
        assertTrue("Missing resource file: ${file.path}", file.isFile)
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val document = factory.newDocumentBuilder().parse(file)
        val nodes = document.getElementsByTagName("string")
        val result = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val element = nodes.item(i) as Element
            val name = element.getAttribute("name")
            assertTrue("Blank string name in ${file.path}", name.isNotBlank())
            val previous = result.put(name, unquoteAndroidString(element.textContent))
            assertEquals("Duplicate string key '$name' in ${file.path}", null, previous)
        }
        return result
    }

    private fun unquoteAndroidString(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.length >= 2 && trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            trimmed.substring(1, trimmed.length - 1)
        } else {
            trimmed
        }
    }

    private fun extractFormatSpecifiers(value: String): List<String> =
        FORMAT_SPECIFIER_REGEX.findAll(value)
            .map { it.value }
            .filter { it != "%%" }
            .toList()

    private fun readAppFile(relativePath: String): String =
        resolveAppFile(relativePath).readText(Charsets.UTF_8)

    private fun resolveAppFile(relativePath: String): File =
        File(resolveAppDir(), relativePath)

    private fun resolveAppDir(): File {
        val start = File(System.getProperty("user.dir") ?: ".").canonicalFile
        var dir: File? = start
        while (dir != null) {
            if (File(dir, "src/main/res/values/strings_home_overview.xml").isFile) {
                return dir
            }
            val nested = File(dir, "app")
            if (File(nested, "src/main/res/values/strings_home_overview.xml").isFile) {
                return nested
            }
            dir = dir.parentFile
        }
        error("Cannot locate app module directory from $start")
    }

    private companion object {
        val FORMAT_SPECIFIER_REGEX =
            Regex("""%(?:(\d+)\$)?[-#+ 0,(]*\d*(?:\.\d+)?[a-zA-Z%]""")

        val HOME_OVERVIEW_STRING_REF_REGEX =
            Regex("""R\.string\.(home_overview_[a-z0-9_]+)""")

        val PREVIEW_DECLARATION_REGEX = Regex(
            """@Preview\(([^)]*)\)\s*@Composable\s*private fun (\w+)\(\)\s*\{\s*HomeOverviewPreviewFrame\(state = HomeOverviewPreviewFixtures\.(\w+)\(\)\)\s*\}""",
        )
    }
}
