import sqlite3
import unittest
from pathlib import Path


QUERY = (Path(__file__).resolve().parents[1] / "runtime-perfetto.sql").read_text()


class RuntimePerfettoTest(unittest.TestCase):
    def test_process_filter_percentile_and_missing_signals(self):
        db = sqlite3.connect(":memory:")
        self.addCleanup(db.close)
        db.executescript("""
            CREATE TABLE process(upid, name);
            CREATE TABLE thread(utid, upid);
            CREATE TABLE thread_track(id, utid);
            CREATE TABLE slice(track_id, name);
            CREATE TABLE sched(utid, dur);
            CREATE TABLE actual_frame_timeline_slice(upid, dur);
            CREATE TABLE trace_bounds(start_ts, end_ts);
            INSERT INTO trace_bounds VALUES (0, 1000000000);
            INSERT INTO process VALUES (1, 'io.github.wskeei.swipegap'), (2, 'other');
            INSERT INTO thread VALUES (10, 1), (20, 2);
            INSERT INTO thread_track VALUES (100, 10), (200, 20);
            INSERT INTO slice VALUES (200, 'binder transaction');
            INSERT INTO sched VALUES (20, 1000000), (10, -1);
            INSERT INTO actual_frame_timeline_slice VALUES (2, 90000000), (1, -1);
        """)
        self.assertEqual(db.execute(QUERY).fetchone(), (1, 1, None, None, 0, None, None))
        db.executescript("""
            INSERT INTO sched VALUES (10, 3000000);
            INSERT INTO slice VALUES (100, 'binder transaction'), (100, 'binder reply');
        """)
        db.executemany("INSERT INTO actual_frame_timeline_slice VALUES (1, ?)",
                       [(8000000,)] * 19 + [(10000000,)])
        self.assertEqual(db.execute(QUERY).fetchone(), (1, 1, 3, 1, 20, 8, 5))
