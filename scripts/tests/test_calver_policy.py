import importlib.util
import datetime as dt
import subprocess
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
SPEC = importlib.util.spec_from_file_location("release_version", ROOT / "scripts/release_version.py")
VERSION = importlib.util.module_from_spec(SPEC)
SPEC.loader.exec_module(VERSION)


class CalVerPolicyTest(unittest.TestCase):
    def test_parses_exact_four_digit_date_and_real_leap_day(self):
        self.assertEqual(VERSION.parse("28.0229.10")[1:], (dt.date(2028, 2, 29), 10))
        for text in ("27.0229.1", "26.0230.1", "26.0001.1", "26.1301.1",
                     "26.101.1", "26.0101.0", "26.0101.01", "26.0101.1-beta.1"):
            with self.subTest(text=text), self.assertRaises(ValueError):
                VERSION.parse(text)

    def test_new_calendar_versions_sort_after_legacy_and_numerically_within_day(self):
        names = ["4.2.3", "2.0.0-beta.6", "26.1231.2", "27.0101.10", "27.0101.2"]
        expected = ["2.0.0-beta.6", "4.2.3", "26.1231.2", "27.0101.2", "27.0101.10"]
        self.assertEqual(sorted(names, key=lambda n: VERSION.parse(n, allow_pre=True)[0]), expected)

    def test_predecessor_published_time_uses_beijing_not_utc(self):
        tool = ROOT / "scripts/release_version.py"
        ok = subprocess.run(["python3", str(tool), "assert-published-predecessor",
                             "v27.0101.1", "2026-12-31T16:00:00Z"], capture_output=True)
        old = subprocess.run(["python3", str(tool), "assert-published-predecessor",
                              "v27.0101.1", "2026-12-31T15:59:59Z"], capture_output=True)
        self.assertEqual(ok.returncode, 0, ok.stderr)
        self.assertNotEqual(old.returncode, 0)
