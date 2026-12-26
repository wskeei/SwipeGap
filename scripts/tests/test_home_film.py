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
                CREATE TABLE usage_guard_record(id, requested_at, app_id, requested_duration_minutes);
                CREATE TABLE self_control_attempt_event(id, occurred_at, subject_id, event_kind);
                INSERT INTO usage_guard_record VALUES
                    (1, 9, 'earlier', 5), (2, 10, 'sample', 10), (3, 20, 'later', 5);
                INSERT INTO self_control_attempt_event VALUES
                    (5, 9, 'earlier', 1), (4, 10, 'second', 5), (2, 10, 'first', 5),
                    (6, 11, 'sample', 1), (7, 12, 'sample', 2), (8, 13, 'rule-id', 3),
                    (9, 19, 'sample', 4), (10, 20, 'later', 1), (11, 15, 'unknown', 99);
            """)
            self.assertEqual(db.execute(sql, {"startAt": 10, "endAt": 20}).fetchall(), [
                (2, 10, "sample", 0, 10), (2, 10, "first", 5, 0), (4, 10, "second", 5, 0),
                (6, 11, "sample", 1, 0), (7, 12, "sample", 2, 0), (8, 13, "", 3, 0),
                (9, 19, "sample", 4, 0),
            ])
