import hashlib
import io
from pathlib import Path
import subprocess
import tempfile
import unittest
import zipfile
from unittest.mock import patch

from scripts import ci_candidate as candidate


class CandidateTest(unittest.TestCase):
    def setUp(self):
        self.run_info = dict(event="push", status="completed", conclusion="success",
                             path=".github/workflows/ci.yml", head_branch="main", head_sha="abc",
                             repository={"full_name": "org/repo"}, head_repository={"full_name": "org/repo"})

    def test_release_requires_exact_main_push(self):
        self.assertTrue(candidate.trusted(self.run_info, "org/repo", True, "abc"))
        self.assertFalse(candidate.trusted(self.run_info, "org/repo", True, "def"))
        branch = dict(self.run_info, head_branch="feat/example")
        self.assertFalse(candidate.trusted(branch, "org/repo", True, "abc"))
        self.assertTrue(candidate.trusted(branch, "org/repo", False, "def"))
        for change in (dict(event="pull_request"), dict(status="in_progress"),
                       dict(conclusion="failure"), dict(path="other.yml"),
                       dict(head_repository={"full_name": "fork/repo"})):
            for release in (True, False):
                self.assertFalse(candidate.trusted(dict(self.run_info, **change), "org/repo", release, "abc"))

    @patch.dict("os.environ", GITHUB_REPOSITORY="org/repo")
    @patch.object(candidate, "git", return_value="abc")
    @patch.object(candidate, "download")
    @patch.object(candidate, "metadata")
    def test_restore_checks_parameters_expiry_and_git_tree(self, metadata, download, git):
        item = dict(name="key", expired=False, workflow_run={"id": 123})
        for changes, tree, expected in [({}, "tree", True), ({"expired": True}, "tree", False),
                                        ({"name": "other"}, "tree", False), ({}, "wrong", False)]:
            download.reset_mock()
            metadata.side_effect = [{"artifacts": [dict(item, **changes)]}, self.run_info, {"tree": {"sha": tree}}]
            self.assertEqual(candidate.restore(True, "key", "tree"), expected)
            self.assertEqual(download.called, expected)

    def test_archive_integrity_and_exact_contents(self):
        for name in ("candidate.apk", "../candidate.apk"):
            buf = io.BytesIO()
            with zipfile.ZipFile(buf, "w") as archive:
                archive.writestr(name, b"fixture")
            data = buf.getvalue()
            digest = "sha256:" + hashlib.sha256(data).hexdigest()
            with self.assertRaises(ValueError):
                candidate.unpack(data + b"modified", digest)
            if name == "candidate.apk":
                self.assertEqual(candidate.unpack(data, digest), b"fixture")
            else:
                with self.assertRaises(ValueError):
                    candidate.unpack(data, digest)

    @patch.dict("os.environ", ARTIFACT_ID="123", GITHUB_RUN_ID="456")
    @patch.object(candidate, "metadata")
    @patch.object(candidate, "download")
    def test_smoke_is_bound_to_the_current_run(self, download, metadata):
        metadata.return_value = {"workflow_run": {"id": 999}}
        with self.assertRaises(ValueError):
            candidate.main("smoke")
        download.assert_not_called()
        metadata.return_value = {"workflow_run": {"id": 456}}
        candidate.main("smoke")
        download.assert_called_once_with(metadata.return_value)

    def test_unknown_operation_cannot_relax_release_policy(self):
        with self.assertRaises(ValueError):
            candidate.main("publish")

    @patch.dict("os.environ", JAVA_VERSION="21", RUNNER_OS="Linux", RUNNER_ARCH="X64")
    @patch.object(candidate, "git", return_value="tree")
    @patch.object(candidate, "restore", side_effect=subprocess.CalledProcessError(1, "gh"))
    def test_lookup_failure_requests_local_build_with_same_parameters(self, restore, git):
        with tempfile.TemporaryDirectory() as folder:
            output = Path(folder) / "outputs"
            with patch.dict("os.environ", GITHUB_OUTPUT=str(output)):
                candidate.main("release")
            key = "unsigned-release-Linux-X64-zulu21-tree"
            git.assert_called_once_with("HEAD^{tree}")
            restore.assert_called_once_with(True, key, "tree")
            self.assertEqual(output.read_text().splitlines(), [f"name={key}", "hit=false"])
