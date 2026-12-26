import unittest
from unittest.mock import patch
from scope import identify, scopes


class PathRouting(unittest.TestCase):
    def test_website(self):
        self.assertEqual(scopes([b'website/app/page.jsx']), (False, True, False))

    def test_demo_inputs(self):
        self.assertEqual(scopes([b'core/analytics/src/commonMain/kotlin/Rhythm.kt']), (True, True, True))
        self.assertEqual(scopes([b'core/analytics/src/jvmMain/kotlin/Sleep.kt']), (True, False, True))

    def test_website_workflow_also_scanned_by_codeql_actions(self):
        self.assertEqual(scopes([b'.github/workflows/website.yml']), (False, True, True))

    def test_android(self):
        self.assertEqual(scopes([b'app/build.gradle.kts']), (True, False, True))
        self.assertEqual(scopes([b'gradle/version.properties']), (True, False, True))

    def test_mixed_or_rename(self):
        self.assertEqual(scopes([b'website/a', b'app/a']), (True, True, True))

    def test_shared_gate_and_unknown_paths_fail_safe(self):
        self.assertEqual(scopes([b'.github/ci/scope.py']), (True, True, True))
        self.assertEqual(scopes([b'new/path']), (True, False, True))
        self.assertEqual(identify({}, 'workflow_dispatch', ''), (True, True, True))
        self.assertEqual(identify({'before': '0'*40}, 'push', '2'*40), (True, True, True))

    def test_documentation_and_images(self):
        docs = [b'README.md', b'README.en.md', b'docs/assets/hero-dark.svg', b'docs/guide.md']
        self.assertEqual(scopes(docs), (False, False, False))
        self.assertEqual(scopes(docs + [b'website/index.html']), (False, True, False))
        for path in (b'app/src/main/res/icon.png', b'scripts/shared.sh', b'docs/build.gradle',
                     b'app/README.md', b'new/image.svg', b'gradle/wrapper/gradle-wrapper.jar'):
            with self.subTest(path=path):
                self.assertEqual(scopes(docs + [path]), (True, False, True))

    @patch("scope.subprocess.check_output")
    def test_first_feature_push_compares_to_main_merge_base(self, command):
        command.side_effect = ["1"*40, b"README.md\0docs/assets/icon.svg\0"]
        event = {"created": True, "before": "0"*40, "ref": "refs/heads/feat/docs"}
        self.assertEqual(identify(event, "push", "2"*40), (False, False, False))
        self.assertIn("1"*40 + "..." + "2"*40, command.call_args.args[0])
