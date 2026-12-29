"""Exercise the independent Room projections used by the shared Home timeline."""
from contextlib import closing
import re
import sqlite3
import unittest
from pathlib import Path

DATA = Path(__file__).resolve().parents[2] / "app/src/main/kotlin/io/github/wskeei/swipegap/data"


class HomeFilmTest(unittest.TestCase):
    def test_grants_include_overlaps_without_reasons_or_tags(self):
        source = (DATA / "UsageGuardRecord.kt").read_text()
        self.assertIn("@Query(FILM_USAGE_SQL)", source)
        queries = dict(re.findall(r'const val (\w+) = """(.*?)"""', source, re.S))
        sql = queries["FILM_USAGE_SQL"] + queries["OVERLAPPING_RANGE_SQL"]
        with closing(sqlite3.connect(":memory:")) as db:
            db.executescript("""
                CREATE TABLE usage_guard_record(id, requested_at, app_id, requested_duration_minutes,
                    target_key, app_name, grant_mode DEFAULT 0, granted_at, expires_at, ended_at,
                    end_reason DEFAULT 0, last_usage_ended_at, request_gap_ms);
                INSERT INTO usage_guard_record(id, requested_at, granted_at, expires_at, ended_at, app_name, target_key)
                VALUES (1, 5, 5, 15, 10, 'Earlier', ''), (2, 9, 9, 12, 0, 'Overlap', ''),
                    (3, 10, 10, 15, 0, 'Sample · Feed', 'rule:-2:sample:0'),
                    (4, 20, 20, 25, 0, 'Later', '');
            """)
            rows = db.execute(sql, {"startAt": 10, "endAt": 20}).fetchall()
            self.assertEqual([row[0] for row in rows], [2, 3])
            self.assertEqual(rows[1][2:5], ("Sample · Feed", "[]", ""))
            self.assertEqual(rows[1][-1], "rule:-2:sample:0")
            self.assertEqual(db.execute(sql, {"startAt": 9, "endAt": 20}).fetchone()[0], 1)

    def test_day_limits_stable_ties_and_url_redaction(self):
        source = (DATA / "SelfControlAttempt.kt").read_text()
        annotation = source.split("fun filmAttempts(", 1)[0].rsplit("@Query(", 1)[1]
        sql = re.fullmatch(r'\s*"""(.*?)"""\s*\)\s*', annotation, re.S)[1]
        kinds = dict(re.findall(r"const val (KIND_\w+) = (\d+)", source))
        sql = re.sub(r"\$\{SelfControlAttempt\.(KIND_\w+)\}", lambda m: kinds[m[1]], sql)
        with closing(sqlite3.connect(":memory:")) as db:
            db.executescript("""
                CREATE TABLE self_control_attempt_event(id, occurred_at, subject_id, event_kind,
                    event_key, subject_label, interval_ms);
                INSERT INTO self_control_attempt_event(id, occurred_at, subject_id, event_kind, event_key, subject_label)
                VALUES (5, 9, 'earlier', 1, 'app_blocker:earlier', 'Earlier'),
                    (4, 10, 'rule:-2:second:1', 5, 'usage_guard_cancelled:rule:-2:second:1', 'Second · Feed'),
                    (2, 10, 'first', 5, 'usage_guard_cancelled:first', 'First'),
                    (6, 11, 'sample', 1, 'app_blocker:sample', 'Sample'),
                    (7, 12, 'sample', 2, 'selector_intercept:v2:1:sample:2:0:key:1', 'Feed Rule'),
                    (8, 13, '8', 3, 'url_intercept:8', 'Private URL Rule'),
                    (9, 19, 'sample', 4, 'focus_intercept:sample', 'Sample'),
                    (10, 20, 'later', 1, 'app_blocker:later', 'Later'),
                    (11, 15, 'unknown', 99, 'unknown:11', 'Unknown');
            """)
            self.assertEqual(db.execute(sql, {"startAt": 10, "endAt": 20}).fetchall(), [
                (2, 10, 5, "first", None, "First", ""),
                (4, 10, 5, "rule:-2:second:1", None, "Second · Feed", ""),
                (6, 11, 1, "sample", None, "Sample", ""),
                (7, 12, 2, "sample", None, "Feed Rule", "selector_intercept:v2:1:sample:2:0:key:1"),
                (8, 13, 3, "8", None, "", ""),
                (9, 19, 4, "sample", None, "Sample", ""),
            ])
