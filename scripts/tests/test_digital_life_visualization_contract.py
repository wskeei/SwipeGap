"""Regression contracts for Android boundaries not exercised by pure analytics tests."""
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
APP = ROOT / "app/src/main/kotlin/io/github/wskeei/swipegap"


class DigitalLifeVisualizationContractTest(unittest.TestCase):
    def test_wallpaper_uses_current_privacy_switch_and_single_refresh_job(self):
        src = (APP / "service/DigitalGardenWallpaperService.kt").read_text(encoding="utf-8")
        self.assertIn("if (!storeFlow.value.enableDigitalGarden || scene == null)", src)
        self.assertIn("refreshJob?.isActive == true", src)
        self.assertIn("coroutineContext.ensureActive()", src)
        self.assertNotIn("|| currentScene == null", src)
        self.assertIn("refreshJob?.cancel()", src)

    def test_river_pointer_input_is_not_rekeyed_by_its_own_pan_and_zoom(self):
        src = (APP / "ui/home/AttentionRiverPage.kt").read_text(encoding="utf-8")
        self.assertIn("rememberUpdatedState(viewport)", src)
        self.assertNotIn("pointerInput(snapshot, currentViewport)", src)

    def test_garden_playback_and_annual_report_contracts(self):
        garden = (APP / "ui/home/DigitalGardenPage.kt").read_text(encoding="utf-8")
        self.assertIn("activePlaybackFrame?.let", garden)
        self.assertIn("frame.cumulativeActiveDays", garden)
        self.assertIn("resolveGardenExportFileName(", garden)

        annual = (APP / "ui/home/AnnualReportPage.kt").read_text(encoding="utf-8")
        self.assertIn("if (digitalGardenEnabled)", annual)
        self.assertIn("viz2_yearbook_poster_longest_focus", annual)
        self.assertIn("viz2_yearbook_poster_forest", annual)
        self.assertIn("forestTierLabel(resources, report.annualGarden.forestTier)", annual)
        self.assertNotIn('"Longest Focus"', annual)
        self.assertNotIn('"Forest"', annual)
        self.assertNotIn("forestTier.name", annual)

    def test_river_accessible_list_and_report_rhythm_legend_contracts(self):
        river = (APP / "ui/home/AttentionRiverPage.kt").read_text(encoding="utf-8")
        self.assertEqual(river.count("RiverSegmentDetailCard(\n") - river.count("fun RiverSegmentDetailCard("), 2)
        self.assertIn("attentionRiverReview(activeDate, today, seg)", river)
        self.assertIn("viz2_river_drill_review_range_limit", river)

        cards = (APP / "ui/home/WeeklyReportCards.kt").read_text(encoding="utf-8")
        self.assertIn("weekly_report_rhythm_legend_focus", cards)
        self.assertIn("weekly_report_rhythm_legend_events", cards)
        self.assertIn("weekly_report_rhythm_legend_wins", cards)
        self.assertIn("weekly_report_rhythm_scale_note", cards)

    def test_settings_sleep_film_and_clocks_contracts(self):
        settings = (APP / "ui/home/SettingsPage.kt").read_text(encoding="utf-8")
        self.assertIn("store.customNotifTitle != titleValue || store.customNotifText != textValue", settings)
        self.assertIn("combine(storeFlow, shizukuContextFlow)", settings)

        sleep_controls = (APP / "ui/home/SleepModeControls.kt").read_text(encoding="utf-8")
        self.assertIn("SleepModePolicy.shouldShowCompletionEncouragement(config, nowEpochMs)", sleep_controls)
        self.assertIn("enabled = !isLocked && reminderEnabled", sleep_controls)

        sleep_charts = (APP / "ui/home/SleepCharts.kt").read_text(encoding="utf-8")
        self.assertIn("sleep_chart_legend_goal_met", sleep_charts)

        film = (APP / "ui/home/HomeFilm.kt").read_text(encoding="utf-8")
        self.assertIn("film_open_day_analytics", film)

        for rel in ("ui/FocusModePage.kt", "ui/UrlBlockPage.kt", "ui/BlockerGroupCards.kt"):
            self.assertIn("rememberPeriodicEpochMillis(", (APP / rel).read_text(encoding="utf-8"))

    def test_website_copy_matches_current_home_entry_and_today_range(self):
        start_copy = (ROOT / "website/app/start-copy.js").read_text(encoding="utf-8")
        self.assertNotIn("火箭", start_copy)
        self.assertNotIn("rocket", start_copy.lower())
        self.assertIn("查看授权步骤", start_copy)
        self.assertIn("运行详情", start_copy)
        self.assertIn("View authorization steps", start_copy)
        self.assertIn("Runtime details", start_copy)

        site_copy = (ROOT / "website/app/site-copy.js").read_text(encoding="utf-8")
        self.assertNotIn("24h, 7-day, and 30-day", site_copy)
        self.assertIn("today, 7-day, and 30-day", site_copy)
