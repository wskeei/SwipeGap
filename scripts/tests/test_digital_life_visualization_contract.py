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
