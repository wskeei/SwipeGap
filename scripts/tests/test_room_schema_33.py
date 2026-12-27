import json
import pathlib
import re
import sqlite3
import unittest
from contextlib import closing


ROOT = pathlib.Path(__file__).resolve().parents[2]
SCHEMA_DIR = ROOT / "app" / "schemas" / "io.github.wskeei.swipegap.db.AppDb"
APP_DB = ROOT / "app" / "src" / "main" / "kotlin" / "io" / "github" / "wskeei" / "swipegap" / "db" / "AppDb.kt"


class RoomSchema33Test(unittest.TestCase):
    def load(self, version: int):
        path = SCHEMA_DIR / f"{version}.json"
        self.assertTrue(path.is_file(), f"missing Room schema {path}")
        with path.open(encoding="utf-8") as stream:
            return json.load(stream)

    @staticmethod
    def table(schema, name):
        return next(
            table for table in schema["database"]["entities"]
            if table["tableName"] == name
        )

    def test_schema_32_is_present_and_unchanged_shape(self):
        schema = self.load(32)
        self.assertEqual(32, schema["database"]["version"])
        action_log = self.table(schema, "action_log")
        self.assertNotIn("outcome", {column["columnName"] for column in action_log["fields"]})

    def test_schema_33_contains_both_feature_shapes(self):
        schema_32 = self.load(32)
        schema = self.load(33)
        self.assertEqual(33, schema["database"]["version"])
        self.assertTrue(schema.get("formatVersion"))
        self.assertTrue(schema["database"].get("identityHash"))
        self.assertEqual(
            {table["tableName"] for table in schema_32["database"]["entities"]},
            {table["tableName"] for table in schema["database"]["entities"]},
        )

        action_log = self.table(schema, "action_log")
        action_columns = {column["columnName"]: column for column in action_log["fields"]}
        for name in (
            "outcome",
            "matched_at",
            "subs_name_snapshot",
            "group_name_snapshot",
            "rule_name_snapshot",
        ):
            self.assertIn(name, action_columns)
        self.assertTrue(action_columns["outcome"]["notNull"])
        self.assertEqual("1", action_columns["outcome"]["defaultValue"])
        for name in ("subs_name_snapshot", "group_name_snapshot", "rule_name_snapshot"):
            self.assertFalse(action_columns[name].get("notNull", False))

        usage_record = self.table(schema, "usage_guard_record")
        usage_column_map = {column["columnName"]: column for column in usage_record["fields"]}
        usage_columns = set(usage_column_map)
        self.assertIn("last_usage_ended_at", usage_columns)
        self.assertIn("request_gap_ms", usage_columns)
        self.assertFalse(usage_column_map["last_usage_ended_at"].get("notNull", False))
        self.assertFalse(usage_column_map["request_gap_ms"].get("notNull", False))

        for table_name in ("action_log", "usage_guard_record", "self_control_attempt_event"):
            old_table = self.table(schema_32, table_name)
            new_table = self.table(schema, table_name)
            self.assertEqual(
                {index["name"] for index in old_table.get("indices", [])},
                {index["name"] for index in new_table.get("indices", [])},
            )

    def test_schema_33_has_a_non_destructive_upgrade_path(self):
        source = APP_DB.read_text(encoding="utf-8")
        self.assertIn("version = 39", source)
        self.assertIn("val MIGRATION_32_33", source)
        self.assertIn("Migration(32, 33)", source)
        self.assertIn("val MIGRATION_33_34 = object : Migration(33, 34)", source)
        self.assertIn("val MIGRATION_34_35 = object : Migration(34, 35)", source)
        self.assertIn("val MIGRATION_38_39 = object : Migration(38, 39)", source)
        self.assertIn(".addMigrations(MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39)", source)
        self.assertNotIn("fallbackToDestructiveMigration", source)
        self.assertIn("last_usage_ended_at INTEGER DEFAULT NULL", source)
        self.assertIn("request_gap_ms INTEGER DEFAULT NULL", source)

    def test_daily_group_count_scopes_successful_actions_to_app_and_local_day(self):
        source = (APP_DB.parent.parent / "data" / "ActionLog.kt").read_text(encoding="utf-8")
        query = source.split("fun observeExecutedGroupCount")[0].split('"""')[-2]
        query = query.replace("${ActionLog.OUTCOME_ACTION_EXECUTED}", "1")
        with closing(sqlite3.connect(":memory:")) as db:
            db.execute(self.table(self.load(36), "action_log")["createSql"].replace("${TABLE_NAME}", "action_log"))
            db.executemany(
                "INSERT INTO action_log (ctime, subs_id, app_id, group_type, group_key, outcome, rule_index) "
                "VALUES (?, ?, ?, ?, ?, ?, 0)",
                [(time, 1, "example", 2, 4, 1) for time in (9, 10, 19, 20)] + [
                    (15, 1, "example", 2, 4, 2), (15, 2, "example", 2, 4, 1),
                    (15, 1, "other", 2, 4, 1), (15, 1, "example", 3, 4, 1),
                    (15, 1, "example", 2, 5, 1),
                ],
            )
            args = dict(startAt=10, endAt=20, subsId=1, appId="example", groupType=2, groupKey=4)
            self.assertEqual((2,), db.execute(query, args).fetchone())

    def test_cleanup_preserves_window_only_profiles(self):
        profile = APP_DB.parent.parent / "data" / "UsageGuardAppProfile.kt"
        query = profile.read_text(encoding="utf-8").split("suspend fun deleteUnusedProfiles")[0].split('"""')[-2]
        table = "usage_guard_app_profile"
        with closing(sqlite3.connect(":memory:")) as db:
            db.execute(self.table(self.load(35), table)["createSql"].replace("${TABLE_NAME}", table))
            db.executemany(
                "INSERT INTO usage_guard_app_profile "
                "(app_id, selected_target, global_whitelist, grant_mode, updated_at, "
                "request_window_mode, allowed_request_windows) VALUES (?, 0, 0, 1, 0, ?, ?)",
                [("unused", 0, ""), ("custom", 1, ""), ("allow", 2, ""), ("block", 3, ""), ("json", 0, "[]")],
            )
            db.execute(query, {"defaultGrantMode": 1})
            remaining = db.execute("SELECT app_id FROM usage_guard_app_profile ORDER BY app_id").fetchall()
            self.assertEqual([("allow",), ("block",), ("custom",), ("json",)], remaining)

    @staticmethod
    def queries(name):
        source = (APP_DB.parent.parent / "data" / name).read_text(encoding="utf-8")
        return {method: sql for sql, method in re.findall(
            r'@Query\(\s*"(.*?)"\s*\)\s+(?:suspend )?fun (\w+)', source.replace('"""', '"'), re.S
        )}

    def test_reward_runs_follow_grants_for_one_target_and_action(self):
        query = self.queries("PositiveReinforcementEvent.kt")["rewardDays"]
        with closing(sqlite3.connect(":memory:")) as db:
            for table in ("positive_reinforcement_event", "usage_guard_record"):
                entity = self.table(self.load(38), table)
                db.execute(entity["createSql"].replace("${TABLE_NAME}", table))

            def win(kind, key, at, date="2026-01-01", saved=0):
                db.execute("INSERT INTO positive_reinforcement_event VALUES "
                           "(NULL, ?, ?, 'Example', 0, ?, 0, ?, ?)", (kind, key, saved, date, at))

            def grant(key, at):
                db.execute("INSERT INTO usage_guard_record VALUES "
                           "(NULL, 'app', 'Example', '[]', '', 0, 5, ?, ?, ?, ?, 1, NULL, NULL, ?)",
                           (at, at, at + 300000, at + 300000, key))

            def days(kind, key, at):
                return sorted(db.execute(query, dict(eventType=kind, targetKey=key, atMs=at,
                                                     resetOnGrant=kind in (4, 5))))

            for at in range(1, 11):
                win(5, "moments", at)
            win(5, "other", 10)
            win(4, "app", 10)
            win(3, "moments", 10, saved=50)
            grant("moments", 11)
            win(5, "moments", 300012)
            win(5, "moments", 300013, "2026-01-02")
            self.assertEqual([("2026-01-01", 10, 0)], days(5, "moments", 10))
            self.assertEqual([("2026-01-01", 1, 0)], days(5, "moments", 300012))
            self.assertEqual([("2026-01-01", 1, 0), ("2026-01-02", 1, 0)], days(5, "moments", 300013))
            self.assertEqual([("2026-01-01", 1, 0)], days(5, "other", 300013))
            self.assertEqual([("2026-01-01", 1, 0)], days(4, "app", 300013))
            self.assertEqual([("2026-01-01", 1, 50)], days(3, "moments", 300013))
            grant("", 300014)  # Legacy app grant without target_key
            win(4, "app", 600015, "2026-01-02")
            self.assertEqual([("2026-01-02", 1, 0)], days(4, "app", 600015))

    def test_positive_reinforcement_queries_and_retention(self):
        queries = self.queries("PositiveReinforcementEvent.kt")
        table = "positive_reinforcement_event"
        entity = self.table(self.load(38), table)
        with closing(sqlite3.connect(":memory:")) as db:
            for item in [entity, *entity["indices"]]:
                db.execute(item["createSql"].replace("${TABLE_NAME}", table))
            self.assertEqual((0,), db.execute(queries["sumSavedDurationMs"]).fetchone())
            db.executemany(
                "INSERT INTO positive_reinforcement_event VALUES "
                "(NULL, ?, 'example', 'Example', 0, 5, 5, ?, ?)",
                ((1, "2026-01-01", 1), (2, "2026-01-02", 2), (2, "2026-01-02", 2)),
            )
            self.assertEqual((3,), db.execute(queries["countAll"]).fetchone())
            self.assertEqual((2,), db.execute(queries["countByType"], {"eventType": 2}).fetchone())
            self.assertEqual((2,), db.execute(queries["countForLocalDate"], {"localDate": "2026-01-02"}).fetchone())
            self.assertEqual((15,), db.execute(queries["sumSavedDurationMs"]).fetchone())
            self.assertEqual([("2026-01-02",), ("2026-01-01",)], db.execute(queries["queryDistinctLocalDates"]).fetchall())
            self.assertEqual([3, 2, 1], [row[0] for row in db.execute(queries["queryAllFlow"])])
            self.assertEqual(1, db.execute(queries["deleteOlderThan"], {"cutoffEpochMs": 2}).rowcount)
            self.assertEqual(1, db.execute(queries["deleteOldest"], {"limit": 1}).rowcount)
            self.assertEqual([3], [row[0] for row in db.execute(queries["queryAllFlow"])])

    def test_app_blocker_window_totals_retention_and_overrides(self):
        usage = self.queries("AppBlockerUsageLog.kt")
        overrides = self.queries("AppBlockerWindowOverride.kt")
        with closing(sqlite3.connect(":memory:")) as db:
            for table in ("app_blocker_usage_log", "app_blocker_window_override"):
                entity = self.table(self.load(37), table)
                for item in [entity, *entity["indices"]]:
                    db.execute(item["createSql"].replace("${TABLE_NAME}", table))
            key = dict(targetType=1, targetId="7", windowKey="9:0")
            self.assertEqual((0,), db.execute(usage["sumDurationForWindow"], key).fetchone())
            db.executemany(
                "INSERT INTO app_blocker_usage_log VALUES "
                "(NULL, 1, '7', 'G', ?, 9, '2026-12-24', '9:0', ?, ?, 5)",
                (("a" if i % 2 else "b", i // 2, i // 2 + 5) for i in range(20004)),
            )
            self.assertEqual((100020,), db.execute(usage["sumDurationForWindow"], key).fetchone())
            self.assertEqual([(1, "7", "9:0", 10)], db.execute(
                usage["queryWindowTotalsSince"], {"sinceEpochMs": 10001}
            ).fetchall())
            self.assertEqual(2, db.execute(usage["deleteOlderThan"], {"cutoffEpochMs": 1}).rowcount)
            count, = db.execute(usage["countAll"]).fetchone()
            db.execute(usage["deleteOldest"], {"limit": count - 20000})
            self.assertEqual((5, 20000), db.execute("SELECT MIN(id), COUNT(*) FROM app_blocker_usage_log").fetchone())
            db.executemany("INSERT OR REPLACE INTO app_blocker_window_override VALUES (1, '7', ?, 'k', 1, ?)",
                           [(9, 2), (9, 3), (10, 4)])
            now = {"nowEpochMs": 3}
            self.assertEqual([10], [r[2] for r in db.execute(overrides["queryActive"], now)])
            self.assertEqual(1, db.execute(overrides["deleteExpired"], now).rowcount)
            self.assertEqual(1, db.execute(overrides["deleteByTarget"], key).rowcount)
            self.assertEqual((20000,), db.execute(usage["countAll"]).fetchone())

    def test_focus_session_and_rule_lifecycle_history_queries(self):
        focus = self.queries("FocusSessionLog.kt")
        rules = self.queries("RuleLifecycleEvent.kt")
        with closing(sqlite3.connect(":memory:")) as db:
            for table in ("focus_session_log", "rule_lifecycle_event"):
                entity = self.table(self.load(39), table)
                for item in [entity, *entity["indices"]]:
                    db.execute(item["createSql"].replace("${TABLE_NAME}", table))
            # Completed history, active overlap, and boundary-only rows.
            db.executemany("INSERT INTO focus_session_log VALUES (NULL, 1, 'Focus', 0, ?, ?, ?, ?)",
                           [(1, 10, 10, 3), (9, 20, 0, 0), (20, 30, 0, 0), (2, 9, 9, 3)])
            self.assertEqual([2], [row[0] for row in db.execute(
                focus["queryOverlappingRange"], {"startAt": 10, "endAt": 20})])
            self.assertEqual(1, db.execute(
                focus["closeActiveByRuleId"], {"ruleId": 1, "endedAt": 15, "endReason": 3}).rowcount)
            self.assertEqual((15, 3), db.execute(
                "SELECT ended_at, end_reason FROM focus_session_log WHERE id=2").fetchone())
            db.executemany("INSERT INTO rule_lifecycle_event VALUES (NULL, 'focus_rule:1', 8, 'Focus', '1', ?, ?)",
                           [(1, 9), (2, 10), (3, 19), (2, 20)])
            self.assertEqual([2, 3], [row[0] for row in db.execute(
                rules["queryByOccurredAtRange"], {"startAt": 10, "endAt": 20})])

    def test_upgrade_matches_fresh_database_and_preserves_records(self):
        def create(db, version):
            for table in self.load(version)["database"]["entities"]:
                for item in [table, *table.get("indices", [])]:
                    db.execute(item["createSql"].replace("${TABLE_NAME}", table["tableName"]))

        def describe(db):
            tables = {}
            for name, in db.execute("SELECT name FROM sqlite_master WHERE type='table'"):
                indices = {
                    index[1]: (index[2:], db.execute(f"PRAGMA index_xinfo({index[1]})").fetchall())
                    for index in db.execute(f"PRAGMA index_list({name})")
                }
                tables[name] = (
                    db.execute(f"PRAGMA table_info({name})").fetchall(),
                    db.execute(f"PRAGMA foreign_key_list({name})").fetchall(),
                    indices,
                )
            return tables

        with closing(sqlite3.connect(":memory:")) as old:
            create(old, 32)
            for table in ("usage_guard_record", "usage_guard_app_profile", "intercept_config", "block_time_rule"):
                columns = old.execute(f"PRAGMA table_info({table})").fetchall()
                values = ["example" if c[1] == "app_id" else "[]" if c[2] == "TEXT" else 1 for c in columns]
                old.execute(f"INSERT INTO {table} VALUES ({','.join('?' for _ in values)})", values)
            source = APP_DB.read_text(encoding="utf-8")
            old.execute("INSERT INTO self_control_attempt VALUES ('app_blocker:example', 1, 123)")
            for version in range(32, 39):
                migration = source.split(f"val MIGRATION_{version}_{version + 1} =")[1].split("\n}")[0]
                for statement in re.findall(r'db.execSQL\("(.+?)"\)', migration):
                    old.execute(statement)
                with closing(sqlite3.connect(":memory:")) as expected:
                    create(expected, version + 1)
                    self.assertEqual(describe(expected), describe(old))
                if version == 33:
                    self.assertEqual((None, None, 0), old.execute(
                        "SELECT daily_max_requests, daily_max_minutes, lock_end_time FROM usage_guard_app_profile"
                    ).fetchone())
                    old.execute("UPDATE usage_guard_app_profile SET lock_end_time=123, daily_max_requests=4")
            self.assertEqual((1, 1, 0), old.execute(
                "SELECT id, is_locked, allowed_duration_minutes FROM block_time_rule"
            ).fetchone())
            self.assertEqual(("app_blocker:example", 1, 123, None), old.execute(
                "SELECT event_key, event_kind, last_occurred_at, daily_open_count FROM self_control_attempt"
            ).fetchone())
            self.assertEqual((0, ""), old.execute(
                "SELECT request_window_mode, allowed_request_windows FROM usage_guard_app_profile"
            ).fetchone())
            self.assertEqual(("example",), old.execute("SELECT target_key FROM usage_guard_record").fetchone())
            self.assertEqual((4, None, 123), old.execute(
                "SELECT daily_max_requests, daily_max_minutes, lock_end_time FROM usage_guard_app_profile"
            ).fetchone())
            self.assertEqual((1,), old.execute("SELECT count(*) FROM intercept_config").fetchone())


if __name__ == "__main__":
    unittest.main()
