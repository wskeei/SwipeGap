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
        self.assertIn("version = 34", source)
        self.assertIn("val MIGRATION_32_33", source)
        self.assertIn("Migration(32, 33)", source)
        self.assertIn("val MIGRATION_33_34 = object : Migration(33, 34)", source)
        self.assertIn(".addMigrations(MIGRATION_32_33, MIGRATION_33_34)", source)
        self.assertNotIn("fallbackToDestructiveMigration", source)
        self.assertIn("last_usage_ended_at INTEGER DEFAULT NULL", source)
        self.assertIn("request_gap_ms INTEGER DEFAULT NULL", source)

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

        with closing(sqlite3.connect(":memory:")) as old, closing(sqlite3.connect(":memory:")) as fresh:
            create(old, 33)
            create(fresh, 34)
            for table in ("usage_guard_record", "usage_guard_app_profile", "intercept_config"):
                columns = old.execute(f"PRAGMA table_info({table})").fetchall()
                values = ["example" if c[1] == "app_id" else "[]" if c[2] == "TEXT" else 1 for c in columns]
                old.execute(f"INSERT INTO {table} VALUES ({','.join('?' for _ in values)})", values)
            source = APP_DB.read_text(encoding="utf-8").split("val MIGRATION_33_34")[1].split("object DbSet")[0]
            for statement in re.findall(r'db.execSQL\("(.+?)"\)', source):
                old.execute(statement)
            self.assertEqual(describe(fresh), describe(old))
            self.assertEqual(("example",), old.execute("SELECT target_key FROM usage_guard_record").fetchone())
            self.assertEqual((None, None, 0), old.execute(
                "SELECT daily_max_requests, daily_max_minutes, lock_end_time FROM usage_guard_app_profile"
            ).fetchone())
            self.assertEqual((1,), old.execute("SELECT count(*) FROM intercept_config").fetchone())


if __name__ == "__main__":
    unittest.main()
