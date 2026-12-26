"""Exercise the production Room projection against synthetic, minimal tables."""
from contextlib import closing
import re
import sqlite3
import unittest
from pathlib import Path

DATA = Path(__file__).resolve().parents[2] / "app/src/main/kotlin/io/github/wskeei/swipegap/data"


class HomeFilmTest(unittest.TestCase):
    def test_day_limits_stable_ties_and_url_redaction(self):
        source = (DATA / "UsageGuardRecord.kt").read_text()
        annotation = source.split("fun filmRecords(", 1)[0].rsplit("@Query(", 1)[1]
        sql = re.fullmatch(r'\s*"""(.*?)"""\s*\)\s*', annotation, re.S)[1]
        kinds = dict(re.findall(r"const val (KIND_\w+) = (\d+)", (DATA / "SelfControlAttempt.kt").read_text()))
        sql = re.sub(r"\$\{SelfControlAttempt\.(KIND_\w+)\}", lambda m: kinds[m[1]], sql)
        with closing(sqlite3.connect(":memory:")) as db:
            db.executescript("""
                CREATE TABLE usage_guard_record(id, requested_at, app_id, requested_duration_minutes, target_key, app_name);
                CREATE TABLE self_control_attempt_event(id, occurred_at, subject_id, event_kind, event_key, subject_label);
                INSERT INTO usage_guard_record VALUES
                    (1, 9, 'earlier', 5, 'earlier', 'Earlier'),
                    (2, 10, 'sample', 10, 'rule:-2:sample:0', 'Sample · Feed'),
                    (3, 20, 'later', 5, 'later', 'Later');
                INSERT INTO self_control_attempt_event VALUES
                    (5, 9, 'earlier', 1, 'app_blocker:earlier', 'Earlier'),
                    (4, 10, 'rule:-2:second:1', 5, 'usage_guard_cancelled:rule:-2:second:1', 'Second · Feed'),
                    (2, 10, 'first', 5, 'usage_guard_cancelled:first', 'First'),
                    (6, 11, 'sample', 1, 'app_blocker:sample', 'Sample'),
                    (7, 12, 'sample', 2, 'selector_intercept:v2:1:sample:2:0:key:1', 'Feed Rule'),
                    (8, 13, 'rule-id', 3, 'url_intercept:8', 'Private URL Rule'),
                    (9, 19, 'sample', 4, 'focus_intercept:sample', 'Sample'),
                    (10, 20, 'later', 1, 'app_blocker:later', 'Later'),
                    (11, 15, 'unknown', 99, 'unknown:11', 'Unknown');
            """)
            self.assertEqual(db.execute(sql, {"startAt": 10, "endAt": 20}).fetchall(), [
                (2, 10, "sample", 0, 10, "rule:-2:sample:0", "Sample · Feed"),
                (2, 10, "first", 5, 0, "usage_guard_cancelled:first", "First"),
                (4, 10, "rule:-2:second:1", 5, 0, "usage_guard_cancelled:rule:-2:second:1", "Second · Feed"),
                (6, 11, "sample", 1, 0, "", "Sample"),
                (7, 12, "sample", 2, 0, "selector_intercept:v2:1:sample:2:0:key:1", "Feed Rule"),
                (8, 13, "", 3, 0, "", ""),
                (9, 19, "sample", 4, 0, "", "Sample"),
            ])
