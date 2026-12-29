import datetime as dt
import importlib.util
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[2]
with patch.object(sys, "path", [str(ROOT / "scripts"), *sys.path]):
    spec = importlib.util.spec_from_file_location("release_intent", ROOT / "scripts/release-intent.py")
    intent = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(intent)

NOTES = "### 中文\n\n- 更新。\n\n### English\n\n- Updated.\n"
OLD = "versionName=3.0.0\nversionCode=106\nupstreamBase=1.12.1\nupstreamVersionCode=92\n"


class IntegratedReleaseTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.repo = Path(tmp.name)
        self.git("init", "-q", "-b", "main")
        self.git("config", "user.email", "release-test@example.invalid")
        self.git("config", "user.name", "Release Test")
        (self.repo / "gradle").mkdir()
        self.props = self.repo / intent.PROPS
        self.log = self.repo / intent.LOG
        (self.repo / "scripts").mkdir()
        for name in ("verify-release-metadata.sh", "release_version.py", "release-notes.py"):
            (self.repo / "scripts" / name).write_bytes((ROOT / "scripts" / name).read_bytes())
        self.props.write_text(OLD, encoding="utf-8")
        self.log.write_text("# Changelog\n\n## [Unreleased]\n\n## [3.0.0] - 2020-01-01\n\nOld release.\n",
                            encoding="utf-8")
        self.base = self.commit("base")
        self.git("tag", "-a", "v3.0.0", "-m", "Release")
        self.git("checkout", "-qb", "feat/release")
        (self.repo / "feature.txt").write_text("new feature", encoding="utf-8")
        changelog = self.log.read_text(encoding="utf-8").replace("## [Unreleased]\n\n", "## [Unreleased]\n\n" + NOTES + "\n")
        self.log.write_text(changelog, encoding="utf-8")
        self.head = self.commit("reviewed feature")
        self.day = intent.today()
        self.version = f"{self.day:%y.%m%d}.1"

    def git(self, *args):
        return subprocess.check_output(["git", *args], cwd=self.repo, text=True).strip()

    def commit(self, message):
        self.git("add", ".")
        self.git("commit", "-qm", message, "--allow-empty")
        return self.git("rev-parse", "HEAD")

    def prep(self, apply=False, base=None, head=None):
        with patch.object(intent, "require_fresh_base") as fresh, patch.object(intent, "require_published_predecessor"):
            result = intent.prepare(self.repo, base or self.base, head or self.head, apply)
            fresh.assert_called_once_with(base or self.base)
            return result

    def merge_event(self, head):
        self.git("checkout", "-q", "main")
        self.git("merge", "--no-ff", "-qm", "reviewed integrated PR", head)
        return {"pull_request": {
            "base": {"sha": self.base, "ref": "main", "repo": {"full_name": intent.REPO}},
            "head": {"sha": head, "ref": "feat/release", "repo": {"full_name": intent.REPO}},
        }}

    def verify(self, event):
        with patch.object(intent, "require_fresh_base"), patch.object(intent, "require_published_predecessor"):
            return intent.verify_pr(self.repo, event)

    def test_explicit_prepare_moves_bilingual_notes_with_no_commit_or_tag(self):
        before = self.log.read_bytes()
        self.prep()
        self.assertEqual(self.log.read_bytes(), before)
        self.assertEqual(self.props.read_text(), OLD)
        self.prep(True)
        self.assertEqual(self.git("rev-parse", "HEAD"), self.head)
        self.assertEqual(self.git("tag", "--list"), "v3.0.0")
        props = intent.property_map(self.props.read_text())
        self.assertEqual((props["versionName"], props["versionCode"], props["releaseIntent"]), (self.version, "107", self.version))
        self.assertEqual(intent.extract_notes(self.log.read_text(), self.version)["localizedChangelog"],
                         {"zh": "- 更新。", "en": "- Updated."})
        self.assertIn("## [Unreleased]\n\n## [" + self.version + "]", self.log.read_text())
        self.assertIn("## [3.0.0] - 2020-01-01\n\nOld release.", self.log.read_text())
        self.assertEqual(set(self.git("diff", "--name-only").splitlines()), {intent.PROPS, intent.LOG})

    def test_integrated_pr_passes_existing_metadata_and_exact_parent_gate(self):
        self.prep(True)
        final = self.commit("explicit release intent")
        event = self.merge_event(final)
        self.assertTrue(self.verify(event))
        self.git("update-ref", "refs/remotes/origin/main", self.git("rev-parse", "HEAD"))
        plan = subprocess.run(["bash", str(ROOT / "scripts/plan-auto-release.sh"), self.git("rev-parse", "HEAD")],
                              cwd=self.repo, capture_output=True, text=True)
        self.assertEqual((plan.returncode, plan.stdout.strip()), (0, "v" + self.version), plan.stderr)
        self.props.write_text(self.props.read_text().replace(f"releaseIntent={self.version}\n", ""), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "combined feature"):
            self.verify(event)
        self.props.write_text(self.props.read_text() + "releaseIntent=26.0101.1\n", encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "does not match"):
            self.verify(event)
        self.props.write_text(self.props.read_text().replace("releaseIntent=26.0101.1", f"releaseIntent={self.version}"), encoding="utf-8")
        event["pull_request"]["head"]["repo"]["full_name"] = "fork/repo"
        with self.assertRaisesRegex(ValueError, "same-repository"):
            self.verify(event)

    def test_ordinary_pr_does_not_require_network_or_emit_release(self):
        event = self.merge_event(self.head)
        with patch.object(intent, "gh") as gh:
            self.assertFalse(intent.verify_pr(self.repo, event))
            gh.assert_not_called()

    def test_version_code_only_change_is_not_an_ordinary_pr(self):
        self.props.write_text(OLD.replace("versionCode=106", "versionCode=107"), encoding="utf-8")
        head = self.commit("invalid code-only increment")
        event = self.merge_event(head)
        with self.assertRaisesRegex(ValueError, "versionCode cannot change"):
            self.verify(event)

    def test_preparation_rejects_symlink_metadata_and_parent_path(self):
        with tempfile.TemporaryDirectory() as outer:
            sentinel = Path(outer) / "outside"
            sentinel.write_text(OLD, encoding="utf-8")
            self.props.unlink()
            try:
                self.props.symlink_to(sentinel)
            except OSError:
                self.skipTest("symlink creation not available")
            self.head = self.commit("invalid symlink")
            with self.assertRaisesRegex(ValueError, "cannot be a symlink"):
                self.prep(True)
            self.assertEqual(sentinel.read_text(), OLD)
            self.props.unlink()
            (self.repo / "gradle").rmdir()
            (self.repo / "gradle").symlink_to(Path(outer), target_is_directory=True)
            with self.assertRaisesRegex(ValueError, "cannot be a symlink"):
                intent.tracked_regular_file(self.repo, intent.PROPS)

    def test_marker_retained_on_main_does_not_trigger_an_ordinary_pr(self):
        self.prep(True)
        self.merge_event(self.commit("explicit release intent"))
        self.base = self.git("rev-parse", "HEAD")
        self.git("checkout", "-qb", "feat/later")
        (self.repo / "feature.txt").write_text("another feature")
        event = self.merge_event(self.commit("ordinary feature"))
        with patch.object(intent, "gh") as gh:
            self.assertFalse(intent.verify_pr(self.repo, event))
            gh.assert_not_called()

    def test_existing_untagged_release_can_retry_with_retained_marker(self):
        self.prep(True)
        self.merge_event(self.commit("explicit release intent"))
        self.base = self.git("rev-parse", "HEAD")
        self.git("checkout", "-qb", "chore/retry")
        with self.props.open("a", encoding="utf-8") as output:
            output.write(f"releaseRetry={self.version}:1\n")
        event = self.merge_event(self.commit("retry"))
        self.assertTrue(self.verify(event))

    def test_bad_notes_and_stale_head_cannot_prepare(self):
        before = self.props.read_bytes()
        with self.assertRaisesRegex(ValueError, "HEAD"):
            self.prep(True, head=self.base)
        self.log.write_text(self.log.read_text().replace("- Updated.", "<!-- TODO -->"), encoding="utf-8")
        self.head = self.commit("incomplete translation")
        with self.assertRaisesRegex(ValueError, "placeholder"):
            self.prep(True)
        self.assertEqual(self.props.read_bytes(), before)

    def test_fresh_main_and_published_same_day_predecessor(self):
        with patch.object(intent, "gh", return_value="0" * 40):
            with self.assertRaisesRegex(ValueError, "main advanced"):
                intent.require_fresh_base(self.base)
        name = f"{self.day:%y.%m%d}.2"
        prior = f"v{self.day:%y.%m%d}.1"
        record = dict(tagName=prior, isDraft=False, isPrerelease=False,
                      publishedAt=self.day.isoformat() + "T12:00:00+08:00")
        with patch.object(intent, "gh", return_value=json.dumps(record)):
            intent.require_published_predecessor(name)
        for bad in (dict(record, isDraft=True), dict(record, isPrerelease=True),
                    dict(record, publishedAt=(self.day - dt.timedelta(days=1)).isoformat() + "T12:00:00+08:00")):
            with patch.object(intent, "gh", return_value=json.dumps(bad)):
                with self.assertRaises(ValueError):
                    intent.require_published_predecessor(name)

    def test_next_standalone_release_must_remove_stale_marker(self):
        self.prep(True)
        self.merge_event(self.commit("explicit release intent"))
        self.base = self.git("rev-parse", "HEAD")
        self.git("tag", "-a", "v" + self.version, "-m", "Integrated release")
        self.git("checkout", "-qb", "chore/next")
        next_name = f"{self.day:%y.%m%d}.2"
        self.props.write_text(self.props.read_text().replace("versionName=" + self.version, "versionName=" + next_name)
                              .replace("versionCode=107", "versionCode=108"), encoding="utf-8")
        self.log.write_text(self.log.read_text().replace("## [Unreleased]\n\n",
                            f"## [Unreleased]\n\n## [{next_name}] - {self.day.isoformat()}\n\n" + NOTES + "\n"),
                            encoding="utf-8")
        event = self.merge_event(self.commit("next release with stale marker"))
        with self.assertRaisesRegex(ValueError, "does not match"):
            self.verify(event)
        self.props.write_text(self.props.read_text().replace("releaseIntent=" + self.version + "\n", ""), encoding="utf-8")
        self.assertTrue(self.verify(event))

    def test_existing_metadata_only_release_pr_still_works(self):
        self.prep(True)
        files = {path: (self.repo / path).read_text() for path in (intent.PROPS, intent.LOG)}
        self.git("restore", "--", intent.PROPS, intent.LOG)  # Disposable test repository only.
        self.git("checkout", "-q", "main")
        self.git("checkout", "-qb", "chore/release")
        # Use the existing standalone release path (no feature file or releaseIntent marker).
        self.props.write_text(files[intent.PROPS].replace(f"releaseIntent={self.version}\n", ""), encoding="utf-8")
        self.log.write_text(files[intent.LOG], encoding="utf-8")
        final = self.commit("standalone release")
        event = self.merge_event(final)
        self.assertTrue(self.verify(event))

    def test_read_only_preparation_workflow_keeps_trusted_tools_and_no_release_permissions(self):
        workflow = (ROOT / ".github/workflows/prepare-release-intent.yml").read_text()
        self.assertIn("permissions:\n  contents: read", workflow)
        self.assertIn("github.ref == 'refs/heads/main'", workflow)
        self.assertIn('python3 trusted/scripts/release-intent.py prepare --root candidate', workflow)
        self.assertNotIn("contents: write", workflow)
        self.assertNotIn("git push", workflow)
        self.assertNotIn("secrets.", workflow)
