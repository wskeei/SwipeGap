"""Gate-preserving release-smoke scheduling, UI and failure-evidence contracts."""
from pathlib import Path
import runpy
import subprocess
import unittest
from unittest.mock import Mock

ROOT = Path(__file__).resolve().parents[2]
SCRIPTS = ROOT / "scripts"
smoke = runpy.run_path(str(SCRIPTS / "smoke-test-bilingual.py"))
diagnose = runpy.run_path(str(SCRIPTS / "smoke-diagnostics.py"))["summary"]


class SmokePhaseThreeTest(unittest.TestCase):
    def test_launch_status_not_adb_exit_is_authoritative_no_retry(self):
        adb = Mock(return_value="Status: timeout\nWaitTime: 12214")
        with self.assertRaisesRegex(RuntimeError, "zh-CN cold launch failed"):
            smoke["check_launch"](adb, "zh-CN")
        adb.assert_called_once()
        adb.reset_mock()
        adb.return_value = "Status: ok\nTotalTime: 8136\nWaitTime: 8178"
        smoke["check_launch"](adb, "en-US")
        adb.assert_called_once()

    def test_every_shortcut_starts_at_verified_settings_and_returns_to_verified_hub(self):
        tab = smoke["TAB_IDS"]
        keys = list(tab)
        hub, pause, settings = (smoke[k] for k in ("HUB", "PAUSE", "SETTINGS"))
        app_list = smoke["APP_LIST"]
        frames = []
        def locate(labels, *, selected=None, tab_ids):
            self.assertEqual(tab_ids, tab)
            frames.append((set(labels), selected))
            # Different coordinates in every dump catch reuse across transitions.
            return {k: (str(len(frames)), str(keys.index(k))) for k in keys}
        adb = Mock(return_value="Status: ok")
        smoke["verify_hub"](adb, locate, lambda *labels: labels)
        self.assertEqual(frames, [
            (set(keys), None), ({hub, *keys}, pause),
            ({app_list, settings}, settings), ({hub, *keys}, pause),
            ({app_list, settings}, settings), ({hub, *keys}, pause)])
        taps = [c.args[-2:] for c in adb.call_args_list if "tap" in c.args]
        self.assertEqual(taps, [("1", str(keys.index(pause))), ("2", str(keys.index(settings))),
                                ("4", str(keys.index(settings)))])
        self.assertEqual([c.args[c.args.index("-d") + 1] for c in adb.call_args_list if "-d" in c.args],
                         list(smoke["PAUSE_SHORTCUTS"]))

    def test_failure_evidence_is_bounded_and_ignores_unrelated_packages_and_payloads(self):
        package = smoke["PKG"]
        events = (f"I/am_anr  : [0,123,{package},0,do-not-print-reason]\n"
                  f"I/am_crash: [0,124,{package}.other,0,do-not-print]\n"
                  f"I/am_crash: [0,125,{package}:service,0,do-not-print]")
        def adb(*cmd):
            if cmd[0] == "logcat":
                self.assertIn("200", cmd)
                return events
            if "dumpsys" in cmd:
                return f"topResumedActivity=ActivityRecord{{123 u0 {package}/.MainActivity t1}}"
            if "getprop" in cmd:
                raise subprocess.TimeoutExpired("adb", 2)
            return "device" if cmd[0] == "get-state" else "123"
        result = diagnose(adb, package)
        self.assertEqual((result["am_anr"], result["am_crash"], result["am_proc_died"]), (1, 1, 0))
        self.assertEqual(result["boot_completed"], "unknown")
        self.assertEqual(result["resumed"], ".MainActivity")
        self.assertNotIn("do-not-print", str(result))
        result = diagnose(Mock(side_effect=OSError), package)
        self.assertEqual(result["am_crash"], "unavailable")
        self.assertEqual(result["resumed"], "unavailable")

    def test_overlap_preserves_exact_candidate_gate_and_clean_emulator(self):
        ci = (ROOT / ".github/workflows/ci.yml").read_text().split("  smoke:\n", 1)[1].split("  build:\n", 1)[0]
        self.assertIn("needs: image", ci)
        self.assertIn("steps.test.outputs.artifact", ci)
        self.assertIn("--await-run-candidate", ci)
        gate = (ROOT / ".github/workflows/ci.yml").read_text().split("  build:\n", 1)[1]
        self.assertIn("needs.candidate.outputs.artifact", gate)
        self.assertIn("needs.smoke.outputs.artifact", gate)
        self.assertIn('"$TESTED_ID" == "$PRODUCED_ID"', gate)
        runner = (SCRIPTS / "run-release-apk-smoke-emulator.sh").read_text()
        self.assertIn("-no-snapshot -wipe-data", runner)
        self.assertLess(runner.index("receive-smoke"), runner.index("unsigned_apk=candidate.apk"))
        self.assertLess(runner.index("unsigned_apk=candidate.apk"), runner.index("smoke-test-release-apk.sh"))
        self.assertLess(runner.index("emulator_pid=$!"), runner.index("keytool -genkeypair"))
        self.assertLess(runner.index('"$signer" verify'), runner.index("smoke-test-release-apk.sh"))
        self.assertLess(runner.index("smoke-test-release-apk.sh"), runner.index("smoke-test-bilingual.py"))
