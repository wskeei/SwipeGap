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

    def test_feature_push_builds_without_emulator(self):
        ci = (ROOT / ".github/workflows/ci.yml").read_text(encoding="utf-8")
        triggers = ci.split("permissions:", 1)[0]
        self.assertIn("  workflow_dispatch:", triggers)
        self.assertIn("  pull_request:", triggers)
        branches = triggers.split("  push:\n    branches:", 1)[1]
        for branch in ("main", "'codex/**'", "'feat/**'", "'fix/**'", "'chore/**'"):
            self.assertIn(f"      - {branch}\n", branches)
        steps = ci.split("  build:\n", 1)[1].split("  dependency-review:", 1)[0]
        guard = "if: ${{ github.event_name != 'push' || github.ref == 'refs/heads/main' }}"
        for name in ("Enable KVM permissions", "Install release smoke emulator image",
                     "Smoke test minified release APKs"):
            self.assertIn(f"- name: {name}\n        {guard}", steps)
        self.assertIn("- name: Build debug and release variants\n        run:", steps)
        self.assertIn("  dependency-review:\n    name: dependency-review\n"
                      "    if: ${{ github.event_name == 'pull_request' }}", ci)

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
