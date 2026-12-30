from pathlib import Path
import re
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
        image = ci.split("  image:\n", 1)[1].split("  smoke:\n", 1)[0]
        self.assertIn("github.event_name != 'push' || github.ref == 'refs/heads/main'", image)
        self.assertIn("needs: image", ci)
        self.assertIn("needs.smoke.outputs.artifact", ci)
        self.assertIn("needs: [changes, candidate, image, smoke]", ci)
        self.assertIn('test "$SMOKE_RESULT" = success', ci)
        self.assertIn("  dependency-review:\n    name: dependency-review\n"
                      "    if: ${{ github.event_name == 'pull_request' }}", ci)

    def test_single_candidate_and_bilingual_smoke(self):
        ci = (ROOT / ".github/workflows/ci.yml").read_text()
        for task in (":app:testDebugUnitTest", ":app:lintDebug", ":selector:jvmTest",
                     ":app:assembleRelease", ":app:assembleDebug"):
            self.assertEqual(ci.count(task), 1)
        self.assertIn("inputs.debug_apk || inputs.nightly", ci)
        self.assertIn("--configuration-cache", ci)
        self.assertIn('SWIPEGAP_BILINGUAL_SMOKE: "1"', ci)
        self.assertIn("scripts/run-release-apk-smoke-emulator.sh", ci)
        self.assertIn("smoke-test-release-apk.sh",
                      (ROOT / "scripts/run-release-apk-smoke-emulator.sh").read_text())
        self.assertNotIn("secrets.GKD_", ci)
        release = (ROOT / ".github/workflows/release.yml").read_text()
        self.assertEqual(release.count(":app:assembleRelease"), 1)
        self.assertIn("python3 scripts/ci_candidate.py release", release)
        self.assertLess(release.index(":app:assembleRelease"), release.index("secrets.GKD_"))
        self.assertIn('--out signed.apk candidate.apk', release)
        self.assertNotIn("ORG_GRADLE_PROJECT_", release)

    def test_historical_tag_build_is_verified_before_formal_signing(self):
        release = (ROOT / ".github/workflows/release.yml").read_text()
        # The verifier is preserved from the trusted workflow checkout, not the old tag.
        self.assertLess(release.index('install -m 600 scripts/ci_candidate.py'),
                        release.index('git checkout --detach'))
        self.assertIn("steps.build_mode.outputs.legacy != 'true'", release)
        legacy = release.split('if [[ "$LEGACY" == true ]]; then', 1)[1].split('else', 1)[0]
        self.assertIn(":app:testGkdDebugUnitTest", legacy)
        self.assertIn(":app:lintGkdDebug :app:lintPlayDebug", legacy)
        self.assertIn(":app:assembleGkdRelease", legacy)
        self.assertIn("app/build/outputs/apk/gkd/release/app-gkd-release.apk candidate.apk", legacy)
        self.assertNotIn("GKD_STORE", legacy)
        self.assertLess(release.index('swipegap-ci-candidate.py" verify'), release.index('secrets.GKD_'))
        self.assertIn("RELEASE_LEGACY: ${{ steps.build_mode.outputs.legacy }}", release)
        self.assertIn("RELEASE_PUBLISH: ${{ steps.context.outputs.publish }}", release)
        # Signer count and explicit v2/v3 behavior are exercised on real and negative SDK fixtures.
        self.assertIn("RELEASE_CERT_SHA256", release)
        self.assertIn("gh attestation verify", release)

    def test_release_checks_signed_apk_before_copying_assets(self):
        release = (ROOT / ".github/workflows/release.yml").read_text(encoding="utf-8")
        step = release.split("- name: Verify APK signature and prepare assets", 1)[1].split("- name:", 1)[0]
        verifier = 'python3 "$RUNNER_TEMP/swipegap-release-tools/verify_signed_apk.py"'
        self.assertLess(step.index(verifier), step.index('cp "$source_apk"'))
        self.assertIn('source_apk="signed.apk"', step)
        self.assertIn('"$source_apk" "$apksigner_path" "$apkanalyzer_path" "$apk_version_name" "$version_code"', step)
        self.assertIn("verify_signed_apk.py; do", release.split("- name: Check out requested tag")[0])

    def test_direct_install_is_the_only_product(self):
        gradle = (ROOT / "app/build.gradle.kts").read_text()
        for obsolete in ("productFlavors", "flavorDimensions", "PLAY_STORE", '["channel"]'):
            self.assertNotIn(obsolete, gradle)
        self.assertIn('applicationId = "io.github.wskeei.swipegap"', gradle)
        main = ROOT / "app/src/main"
        self.assertIn("android.permission.REQUEST_INSTALL_PACKAGES", (main / "AndroidManifest.xml").read_text())
        self.assertIn('android:isAccessibilityTool="true"', (main / "res/xml/ab_desc.xml").read_text())
        for file in main.rglob("*.kt"):
            self.assertNotRegex(file.read_text(), r"isGkdChannel|strictChannelAvailable", str(file))
