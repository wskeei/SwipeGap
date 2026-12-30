import os
from pathlib import Path
import subprocess
import tempfile
import unittest
from unittest.mock import patch

from scripts import ci_gradle_cache as cache

ROOT = Path(__file__).resolve().parents[2]


class TaskCacheTest(unittest.TestCase):
    def test_byte_budget_and_link_rejection(self):
        with tempfile.TemporaryDirectory() as d:
            path = Path(d)
            (path / "entries").mkdir()
            (path / "entries" / "task").write_bytes(b"12345")
            self.assertEqual(cache.cache_size(path), 5)
            with patch.dict(os.environ, GITHUB_OUTPUT=str(path / "output")):
                with patch.object(cache, "MAX_CACHE_BYTES", 4), patch("sys.argv", ["cache", "budget", d]):
                    cache.main()
                self.assertEqual((path / "output").read_text(), "allowed=false\n")
                (path / "output").unlink()
                with patch.object(cache, "MAX_CACHE_BYTES", 5), patch("sys.argv", ["cache", "budget", d]):
                    cache.main()
                self.assertEqual((path / "output").read_text(), "allowed=true\n")
            (path / "symlink").symlink_to(path / "entries" / "task")
            self.assertIsNone(cache.cache_size(path))
            self.assertIsNone(cache.cache_size(path / "missing"))

    def test_metrics_report_only_task_outcomes_and_gradle_summary(self):
        log = """Calculating task graph...
> Task :compile UP-TO-DATE
> Task :compileJvm FROM-CACHE
> Task :test FAILED
> Task :resources NO-SOURCE
> Task :lint
unrelated potentially sensitive output
5 actionable tasks: 2 executed, 1 from cache, 1 up-to-date
BUILD FAILED in 5s
Configuration cache entry stored.
"""
        tasks, summary = cache.metrics(log)
        self.assertEqual(tasks, {":compile": "UP-TO-DATE", ":compileJvm": "FROM-CACHE",
                                 ":test": "FAILED", ":resources": "NO-SOURCE", ":lint": "UNMARKED"})
        self.assertEqual(summary, ["5 actionable tasks: 2 executed, 1 from cache, 1 up-to-date",
                                   "BUILD FAILED in 5s", "Configuration cache entry stored."])

    def test_workflow_caches_only_independent_task_directories_and_trusted_main_writes(self):
        ci = (ROOT / ".github/workflows/ci.yml").read_text()
        for role, content in (
            ("quality", ci.split("  quality:\n")[1].split("  candidate:\n")[0]),
            ("candidate", ci.split("  candidate:\n")[1].split("  image:\n")[0]),
        ):
            self.assertIn(f"$RUNNER_TEMP/swipegap-task-cache-{role}", content)
            self.assertIn("cache-provider: basic", content)
            self.assertIn(f"key: swipegap-task-v1-{role}-", content)
            self.assertIn(f"swipegap-task-v1-{role}-", content.split("restore-keys: |")[1])
            self.assertIn("github.sha", content)
            save = content.split("- name: Save Gradle task outputs")[1]
            self.assertIn("success() && github.event_name == 'push' && github.ref == 'refs/heads/main'", save)
            self.assertIn("steps.task-cache-budget.outputs.allowed == 'true'", save)
            self.assertIn("cache/save@", save)
            self.assertNotIn("~/.gradle", content)
        self.assertIn("Verify candidate source metadata", ci)
        self.assertIn("needs.candidate.outputs.artifact", ci)
        self.assertIn("needs.smoke.outputs.artifact", ci)
        self.assertIn("Smoke test minified release APK", ci)
        settings = (ROOT / "settings.gradle.kts").read_text()
        self.assertIn('providers.environmentVariable("SWIPEGAP_CI_TASK_CACHE_DIR").orNull', settings)
        self.assertIn("directory = java.io.File(cacheDirectory)", settings)


class ColdStartFailureTest(unittest.TestCase):
    def run_smoke(self, start_output, start_exit=0):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder)
            apk = path / "fixture.apk"
            apk.write_bytes(b"fixture")
            adb = path / "adb"
            adb.write_text('''#!/usr/bin/env bash
shift 2
case "$*" in
    "shell am start "*) printf '%s\\n' "$FIXTURE_START"; exit "$FIXTURE_STATUS";;
    "shell getprop sys.boot_completed") echo 1;;
    "shell pidof "*) echo 123;;
    "shell dumpsys activity activities"*) echo "topResumedActivity io.github.wskeei.swipegap/.MainActivity";;
    "get-state") echo device;;
    "logcat -d -b events "*) echo "I/am_anr: [0,123,io.github.wskeei.swipegap,0,private fixture reason]";;
    "logcat -d -t 400") echo "io.github.wskeei.swipegap fixture log";;
esac
''')
            adb.chmod(0o755)
            return subprocess.run(
                ["bash", str(ROOT / "scripts/smoke-test-release-apk.sh"), "--apk", str(apk),
                 "--serial", "fixture"], capture_output=True, text=True, timeout=10,
                env=dict(os.environ, ADB=str(adb), FIXTURE_START=start_output,
                         FIXTURE_STATUS=str(start_exit)),
            )

    def test_timeout_remains_failure_and_collects_diagnostic_evidence(self):
        result = self.run_smoke("Status: timeout\nWaitTime: 10948")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("WaitTime: 10948", result.stdout)
        self.assertIn("smoke-diagnostics adb=device boot_completed=1 pid=123", result.stderr)
        self.assertIn("resumed=.MainActivity", result.stderr)
        self.assertIn("am_anr=1", result.stderr)
        self.assertNotIn("private fixture reason", result.stderr)

    def test_nonzero_adb_exit_is_not_hidden_by_ok(self):
        self.assertNotEqual(self.run_smoke("Status: ok", 1).returncode, 0)

    def test_success_still_requires_pid_resumed_and_crash_log(self):
        result = self.run_smoke("Status: ok")
        self.assertEqual(result.returncode, 0, result.stderr)
        self.assertIn("release APK cold-start smoke passed", result.stdout)
