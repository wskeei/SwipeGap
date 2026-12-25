import os
import shutil
import subprocess
import tempfile
from pathlib import Path
import unittest


ROOT = Path(__file__).resolve().parents[2]


class CiQualityPolicyTest(unittest.TestCase):
    def test_ci_keeps_lightweight_required_checks(self):
        ci = (ROOT / ".github/workflows/ci.yml").read_text(encoding="utf-8")
        for job in (
            "quality:",
            "build:",
            "dependency-review:",
        ):
            self.assertIn(job, ci)
        for removed_job in (
            "coverage:",
            "visual-regression:",
            "managed-device-api26:",
            "managed-device-api35:",
            "performance:",
        ):
            self.assertNotIn(removed_job, ci)

    def test_ci_runs_on_pr_main_and_manual_dispatch(self):
        ci = (ROOT / ".github/workflows/ci.yml").read_text(encoding="utf-8")
        triggers = ci.split("on:\n", 1)[1].split("permissions:", 1)[0]
        self.assertEqual(triggers.strip().splitlines(), [
            "workflow_dispatch:", "  pull_request:", "  push:", "    branches:", "      - main",
        ])
        steps = ci.split("  build:\n", 1)[1].split("  dependency-review:", 1)[0]
        for name in ("Enable KVM permissions", "Install release smoke emulator image",
                     "Smoke test minified release APKs"):
            step = steps.split(f"- name: {name}\n", 1)[1].split("      - ", 1)[0]
            self.assertNotIn("        if:", step)
            self.assertIn("        run:", step)
        self.assertIn("- name: Build debug and release variants\n        run:", steps)
        self.assertIn("  dependency-review:\n    name: dependency-review\n"
                      "    if: ${{ github.event_name == 'pull_request' }}", ci)

    def test_local_hook_uses_staged_paths_and_propagates_failures(self):
        with tempfile.TemporaryDirectory() as directory:
            repo = Path(directory)
            env = {k: v for k, v in os.environ.items() if not k.startswith("GIT_")}

            def git(*args, check=True):
                return subprocess.run(["git", *args], cwd=repo, env=env, check=check,
                                      capture_output=True, text=True)

            git("init")
            git("config", "core.hooksPath", ".githooks")
            (repo / ".githooks").mkdir()
            hook = repo / ".githooks/pre-commit"
            shutil.copy(ROOT / ".githooks/pre-commit", hook)
            hook.chmod(0o755)
            (repo / "scripts").mkdir()
            (repo / "scripts/verify-local.sh").write_text(
                'echo "$@" > invoked\nexit 42\n', encoding="utf-8", newline="\n")
            (repo / "website").mkdir()
            (repo / "website/index.html").touch()
            (repo / "README.md").touch()
            source = repo / "Example.kt"
            git("add", "website")
            git("hook", "run", "pre-commit")
            source.write_text("clean\n", encoding="utf-8")
            for path in ("README.md", "Example.kt"):
                git("add", path)
                self.assertNotEqual(git("hook", "run", "pre-commit", check=False).returncode, 0)
                invoked = repo / "invoked"
                self.assertEqual(invoked.read_text().strip(), "--full --no-diff-check")
                invoked.unlink()
            source.write_text("bad \n", encoding="utf-8")
            git("add", "Example.kt")
            self.assertNotEqual(git("hook", "run", "pre-commit", check=False).returncode, 0)
            self.assertFalse((repo / "invoked").exists())

    def test_ci_builds_all_variants_and_smoke_tests_minified_releases(self):
        ci = (ROOT / ".github/workflows/ci.yml").read_text(encoding="utf-8")
        for variant in (
            ":app:assembleGkdDebug",
            ":app:assemblePlayDebug",
            ":app:assembleGkdRelease",
            ":app:assemblePlayRelease",
        ):
            self.assertIn(variant, ci)
        self.assertIn("scripts/run-release-apk-smoke-emulator.sh", ci)
        self.assertIn(
            "smoke-test-release-apk.sh",
            (ROOT / "scripts/run-release-apk-smoke-emulator.sh").read_text(encoding="utf-8"),
        )


if __name__ == "__main__":
    unittest.main()
