import re
import unittest
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SOURCE = ROOT / "app/src/main"
CODE = SOURCE / "kotlin/io/github/wskeei/swipegap"
ANDROID = "{http://schemas.android.com/apk/res/android}"


class SwipeGapPublicRoutesTest(unittest.TestCase):
    def test_notifications_widgets_use_swipegap_for_all_new_routes(self):
        sources = (
            "notif/Notif.kt",
            "service/StatusService.kt",
            "service/QuickFocusTileService.kt",
            "service/SleepModeTileService.kt",
            "widget/DailyRhythmWidget.kt",
            "widget/FocusCompanionWidget.kt",
            "widget/PauseAnchorWidget.kt",
            "widget/SleepGuardWidget.kt",
            "widget/DigitalGardenWidget.kt",
            "widget/WidgetSnapshotRepository.kt",
        )
        expected = {"", "/1", "/2", "/3", "/4", "/analytics", "/focus", "/sleep", "/garden"}
        for path in sources:
            text = (CODE / path).read_text(encoding="utf-8")
            self.assertNotIn("gkd://", text, path)
            paths = re.findall(r"swipegap://page(/[a-z0-9-]+)?", text)
            self.assertTrue(paths, path)
            self.assertLessEqual(set(paths), expected, path)

    def test_sleep_actions_and_review_keep_distinct_routes(self):
        notify = (CODE / "notif/Notif.kt").read_text()
        reminder, completion = notify.split("fun sleepCompleteNotif", 1)
        self.assertIn('uri = "swipegap://page/sleep?confirm=1"', reminder.split("val sleepReminderNotif", 1)[1])
        self.assertIn('uri = "swipegap://page/sleep"', completion)
        routes = (CODE / "MainViewModel.kt").read_text()
        sleep = routes.split('"/sleep" ->', 1)[1].split('"/garden" ->', 1)[0]
        self.assertIn('uri.getQueryParameter("confirm") == "1"', sleep)
        self.assertIn("pendingSleepModeConfirmFlow.value = true", sleep)
        self.assertIn("openSleepPage(SleepGuardRoute)", sleep)
        self.assertIn("openSleepPage(SleepEstimateRoute)", sleep)
        self.assertIn('"/flow" -> openAnalyticsTab(Range.SevenDays)', routes)
        activity = (CODE / "MainActivity.kt").read_text()
        self.assertIn("entry<SleepGuardRoute> { SleepGuardPage() }", activity)
        self.assertIn("entry<SleepEstimateRoute> { SleepEstimatePage() }", activity)
        guard = (CODE / "ui/home/SleepGuardPage.kt").read_text()
        review = (CODE / "ui/home/SleepEstimatePage.kt").read_text()
        for symbol in ("SleepModeControlCard(", "SleepScheduleCard(", "BlockerLockSheet(",
                       "SleepTrackingAndGoalCard(", "SleepGoalBottomSheet(", "pendingSleepModeConfirmFlow"):
            self.assertIn(symbol, guard)
            self.assertNotIn(symbol, review)
        for symbol in ("SleepCorrectionBottomSheet(", "SleepHeroOverviewCard(", "SleepInteractiveChartCard("):
            self.assertIn(symbol, review)
            self.assertNotIn(symbol, guard)
        self.assertIn("openSleepPage(SleepEstimateRoute)", guard)
        self.assertIn("openSleepPage(SleepGuardRoute)", review)
        self.assertIn("navigatePage(SleepGuardRoute)", (CODE / "ui/FocusModePage.kt").read_text())
        self.assertIn("DecisionRecording()", (CODE / "ui/AdvancedPage.kt").read_text())
        self.assertNotIn("DecisionRecording()", (CODE / "ui/FocusLockPage.kt").read_text())

    def test_manifest_and_receiver_keep_existing_shortcuts_compatible(self):
        manifest = ET.parse(SOURCE / "AndroidManifest.xml")
        links = next(a for a in manifest.findall("./application/activity")
                     if a.get(ANDROID + "name", "").endswith("OpenSchemeActivity"))
        schemes = {d.get(ANDROID + "scheme") for d in links.findall("./intent-filter/data")}
        self.assertLessEqual({"swipegap", "gkd"}, schemes)
        source = (CODE / "MainViewModel.kt").read_text(encoding="utf-8")
        self.assertRegex(source, r'uri != null && \(uri.scheme == "swipegap" \|\| uri.scheme == "gkd"\)')

    def test_applications_move_to_settings_without_changing_tab_keys(self):
        home = (CODE / "ui/home/HomePage.kt").read_text(encoding="utf-8")
        # Public IDs and localized labels are the API, not the internal Kotlin symbol.
        nav = re.findall(r'object \w+ : BottomNavItem\(\s*key = (\d+),\s*'
                         r'labelRes = R\.string\.(\w+),', home)
        self.assertEqual([key for key, _ in nav], ["0", "1", "4", "3"])
        pages = home.split("val pages = arrayOf(", 1)[1].split("\n    )", 1)[0]
        self.assertEqual(re.findall(r"use(\w+)Page\(\)", pages),
                         ["Control", "SubsManage", "Analytics", "Settings"])
        for folder, expected in (("values-zh", "知止"), ("values", "Pause")):
            strings = {
                node.get("name"): "".join(node.itertext()).strip('"')
                for resource in (SOURCE / "res" / folder).glob("*.xml")
                for node in ET.parse(resource).getroot().findall("string")
            }
            self.assertEqual(strings[dict(nav)["1"]], expected)
        self.assertNotIn("useAppListPage()", home)
        settings = (CODE / "ui/home/SettingsPage.kt").read_text(encoding="utf-8")
        self.assertRegex(settings, r'title = APP_LIST_TITLE,[\s\S]*?navigatePage\(AppListRoute\)')
        activities = (CODE / "MainActivity.kt").read_text(encoding="utf-8")
        self.assertIn("entry<AppListRoute> { AppListPage() }", activities)

    def test_old_applications_tab_link_opens_settings_child(self):
        home = (CODE / "ui/home/HomePage.kt").read_text(encoding="utf-8")
        self.assertIn("LEGACY_APP_LIST_KEY = 2", home)
        self.assertIn("if (key == LEGACY_APP_LIST_KEY) Settings.key else key", home)
        vm = (CODE / "MainViewModel.kt").read_text(encoding="utf-8")
        self.assertRegex(
            vm,
            r'tab == BottomNavItem\.LEGACY_APP_LIST_KEY -> \{\s*'
            r'tabFlow\.value = BottomNavItem\.Settings\.key\s*navigatePage\(AppListRoute\)',
        )
