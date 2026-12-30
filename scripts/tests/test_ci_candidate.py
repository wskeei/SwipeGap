import hashlib
import io
import json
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
        self.assertTrue(candidate.trusted(branch, "org/repo", False, "abc"))
        self.assertFalse(candidate.trusted(branch, "org/repo", False, "def"))
        for change in (dict(event="pull_request"), dict(status="in_progress"),
                       dict(conclusion="failure"), dict(path="other.yml"),
                       dict(head_repository={"full_name": "fork/repo"})):
            for release in (True, False):
                self.assertFalse(candidate.trusted(dict(self.run_info, **change), "org/repo", release, "abc"))

    @patch.dict("os.environ", GITHUB_REPOSITORY="org/repo")
    @patch.object(candidate, "git", return_value="abc")
    @patch.object(candidate, "stable_tag", return_value="v4.2.3")
    @patch.object(candidate, "verify_identity")
    @patch.object(candidate, "download")
    @patch.object(candidate, "metadata")
    def test_restore_checks_parameters_expiry_and_git_tree(self, metadata, download, verify_identity, stable_tag, git):
        item = dict(name="key", expired=False, workflow_run={"id": 123})
        for changes, tree, expected in [({}, "tree", True), ({"expired": True}, "tree", False),
                                        ({"name": "other"}, "tree", False), ({}, "wrong", False)]:
            download.reset_mock()
            metadata.side_effect = [{"artifacts": [dict(item, **changes)]}, self.run_info, {"tree": {"sha": tree}}]
            self.assertEqual(candidate.restore(True, "key", "tree"), "abc" if expected else None)
            self.assertEqual(download.called, expected)

    @patch.dict("os.environ", GITHUB_REPOSITORY="org/repo", GITHUB_REF="refs/heads/main",
                GITHUB_EVENT_NAME="push")
    @patch.object(candidate, "git", return_value="abc")
    @patch.object(candidate, "metadata")
    @patch.object(candidate, "download")
    @patch.object(candidate, "stable_tag", return_value="v4.2.3")
    @patch.object(candidate, "verify_identity", side_effect=ValueError("wrong commitId"))
    def test_exact_main_manifest_mismatch_falls_back(self, verify, tag, download, metadata, git):
        item = dict(name="key", expired=False, workflow_run={"id": 123})
        branch = dict(self.run_info, head_branch="feat/branch", head_sha="old")
        # Same tree is not enough: reject the old branch before attempting its download.
        metadata.side_effect = [
            {"artifacts": [item, item]}, branch, self.run_info, {"tree": {"sha": "tree"}}
        ]
        with patch.object(Path, "unlink") as unlink:
            self.assertIsNone(candidate.restore(False, "key", "tree"))
            unlink.assert_called_once_with(missing_ok=True)
        download.assert_called_once_with(item)
        verify.assert_called_once_with("abc", "v4.2.3")

    def test_pr_reuse_requires_same_repo_and_identical_merge_tree(self):
        with tempfile.TemporaryDirectory() as folder:
            path = Path(folder) / "event.json"
            with patch.dict("os.environ", GITHUB_EVENT_NAME="pull_request",
                            GITHUB_EVENT_PATH=str(path), GITHUB_REF="refs/pull/1/merge"):
                for repo, tree, expected in [
                    ("org/repo", "tree", ("feature", False)),
                    ("fork/repo", "tree", None),
                    ("org/repo", "different", None),
                ]:
                    path.write_text(json.dumps({"pull_request": {"head": {
                        "sha": "feature", "repo": {"full_name": repo}
                    }}}))
                    with patch.object(candidate, "git", side_effect=lambda ref: "merge" if ref == "HEAD" else tree):
                        self.assertEqual(candidate.reuse_source(False, "org/repo", "tree"), expected)

    def test_manifest_requires_exact_source_time_tag_and_package(self):
        xml = """<manifest xmlns:android="http://schemas.android.com/apk/res/android"
                           package="io.github.wskeei.swipegap"><application>
          <meta-data android:name="commitId" android:value="abc"/>
          <meta-data android:name="commitTime" android:value="123000"/>
          <meta-data android:name="tagName" android:value="v4.2.3"/>
        </application></manifest>"""
        candidate.validate_manifest(xml, "abc", "123000", "v4.2.3")
        for changed in (xml.replace("abc", "def"), xml.replace("123000", "456000"),
                        xml.replace("v4.2.3", "v4.2.2"), xml.replace("io.github.wskeei.swipegap", "other")):
            with self.assertRaises(ValueError):
                candidate.validate_manifest(changed, "abc", "123000", "v4.2.3")
        duplicate = xml.replace("</application>", '<meta-data android:name="commitId" android:value="abc"/></application>')
        with self.assertRaises(ValueError):
            candidate.validate_manifest(duplicate, "abc", "123000", "v4.2.3")

    @patch.dict("os.environ", GITHUB_REPOSITORY="org/repo", GITHUB_EVENT_NAME="pull_request", GITHUB_HEAD_REF="feat/example")
    @patch.object(candidate, "integrated_release_pr", return_value=False)
    def test_only_follow_matching_active_push_with_a_bounded_clock(self, intent):
        from itertools import count
        run = dict(self.run_info, id=123, status="in_progress", conclusion=None, head_branch="feat/example")
        def response(path, *, deadline):
            self.assertEqual(deadline, 360)
            if "jobs?" in path:
                return {"jobs": [{"name": "candidate", "status": "in_progress"}]}
            return {"workflow_runs": [run]}
        with patch.object(candidate, "metadata", side_effect=response) as calls, patch.object(
                candidate.time, "monotonic", side_effect=count(0, 10)), patch.object(candidate.time, "sleep") as sleep:
            candidate.wait_for_push("abc")
            self.assertGreater(sleep.call_count, 0)
            self.assertLessEqual(sleep.call_count, 36)
            self.assertTrue(any("runs/123/jobs" in c.args[0] for c in calls.call_args_list))
        for changed in ({"head_sha":"wrong"}, {"head_branch":"other"}, {"event":"pull_request"},
                        {"head_repository":{"full_name":"fork/repo"}}):
            with patch.object(candidate, "metadata", return_value={"workflow_runs":[dict(run, **changed)]}) as calls, patch.object(
                    candidate.time, "monotonic", side_effect=count(0, 5)), patch.object(candidate.time, "sleep"):
                candidate.wait_for_push("abc")
                self.assertFalse(any("/jobs?" in c.args[0] for c in calls.call_args_list))

    @patch.dict("os.environ", GITHUB_REPOSITORY="org/repo")
    @patch.object(candidate.subprocess, "check_output")
    def test_wait_deadline_also_caps_a_slow_api_request(self, execute):
        with patch.object(candidate.time, "monotonic", return_value=358):
            candidate.api("actions/runs", deadline=360)
            self.assertEqual(execute.call_args.kwargs["timeout"], 2)
        execute.reset_mock()
        with patch.object(candidate.time, "monotonic", return_value=361):
            with self.assertRaises(subprocess.TimeoutExpired):
                candidate.api("actions/runs", deadline=360)
        execute.assert_not_called()

    @patch.dict("os.environ", RUNNER_OS="Linux", RUNNER_ARCH="X64", JAVA_VERSION="21")
    def test_only_unique_expected_artifact_from_successful_local_job(self):
        job = {"name":"candidate","status":"completed","conclusion":"success"}
        item = {"id":42,"name":"unsigned-release-Linux-X64-zulu21-tree","expired":False,"workflow_run":{"id":10}}
        for jobs, items, good in (([job],[item],True), ([dict(job, name="nightly / candidate")],[item],True), ([job],[item,item],False),
                ([job],[dict(item, workflow_run={"id":11})],False),
                ([job],[dict(item, name="different-tree")],False),
                ([job],[dict(item, expired=True)],False),
                ([dict(job, conclusion="failure")],[item],False), ([job,job],[item],False)):
            with patch.object(candidate, "metadata", side_effect=[{"jobs":jobs},{"artifacts":items}]):
                if good:
                    self.assertEqual(candidate.current_attempt_artifact(10, "tree"),item)
                else:
                    with self.assertRaises(ValueError):
                        candidate.current_attempt_artifact(10, "tree")

    @patch.object(candidate.time, "monotonic", side_effect=[0, 99999])
    @patch.object(candidate, "metadata")
    def test_rendezvous_cannot_wait_forever(self, metadata, clock):
        with patch.dict("os.environ", RUNNER_OS="Linux", RUNNER_ARCH="X64", JAVA_VERSION="21"):
            with self.assertRaises(TimeoutError):
                candidate.current_attempt_artifact(1, "tree")
        metadata.assert_not_called()

    @patch.dict("os.environ", GITHUB_EVENT_NAME="pull_request", GITHUB_HEAD_REF="chore/release-v26.1229.1")
    @patch.object(candidate, "metadata")
    @patch.object(candidate.time, "sleep")
    def test_release_pr_does_not_wait_for_push(self, sleep, metadata):
        candidate.wait_for_push("feature")
        metadata.assert_not_called()
        sleep.assert_not_called()

    @patch.dict("os.environ", GITHUB_REPOSITORY="org/repo", GITHUB_EVENT_NAME="pull_request",
                GITHUB_HEAD_REF="chore/release-v26.1229.1")
    @patch.object(candidate, "reuse_source", return_value=("abc", False))
    @patch.object(candidate, "stable_tag", return_value="v26.1229.1")
    @patch.object(candidate, "verify_identity")
    @patch.object(candidate, "download")
    @patch.object(candidate, "metadata")
    @patch.object(candidate.time, "sleep")
    def test_release_pr_can_still_reuse_already_verified_push(self, sleep, metadata, download, verify, tag, source):
        item = dict(name="key", expired=False, workflow_run={"id": 123})
        metadata.side_effect = [{"artifacts": [item]}, self.run_info, {"tree": {"sha": "tree"}}]
        self.assertEqual(candidate.restore(False, "key", "tree"), "abc")
        sleep.assert_not_called()
        download.assert_called_once_with(item)
        verify.assert_called_once_with("abc", "v26.1229.1")

    def test_integrated_release_only_skips_polling_for_new_marker(self):
        for current, base, expected in (
            ("versionName=26.1229.2\nreleaseIntent=26.1229.2", "versionName=26.1229.1", True),
            ("versionName=26.1229.2\nreleaseIntent=26.1229.2", "versionName=26.1229.2", False),
            ("versionName=26.1229.2\nreleaseIntent=26.1229.1", "versionName=26.1229.1", False),
            ("versionName=26.1229.2", "versionName=26.1229.1", False),
        ):
            with patch.object(Path, "read_text", return_value=current), patch.object(
                candidate.subprocess, "check_output", return_value=base
            ):
                self.assertEqual(candidate.integrated_release_pr(), expected)

    @patch.dict("os.environ", GITHUB_EVENT_NAME="pull_request", GITHUB_HEAD_REF="feat/integrated-release")
    @patch.object(candidate, "integrated_release_pr", return_value=True)
    @patch.object(candidate, "metadata")
    @patch.object(candidate.time, "sleep")
    def test_integrated_release_pr_uses_ready_only_lookup(self, sleep, metadata, intent):
        candidate.wait_for_push("feature")
        sleep.assert_not_called()
        metadata.assert_not_called()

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
    @patch.object(candidate, "git", side_effect=["tree", "abc"])
    @patch.object(candidate, "restore", side_effect=subprocess.CalledProcessError(1, "gh"))
    def test_lookup_failure_requests_local_build_with_same_parameters(self, restore, git):
        with tempfile.TemporaryDirectory() as folder:
            output = Path(folder) / "outputs"
            with patch.dict("os.environ", GITHUB_OUTPUT=str(output)):
                candidate.main("release")
            key = "unsigned-release-Linux-X64-zulu21-tree"
            self.assertEqual([call.args for call in git.call_args_list], [("HEAD^{tree}",), ("HEAD",)])
            restore.assert_called_once_with(True, key, "tree")
            self.assertEqual(output.read_text().splitlines(), [f"name={key}", "hit=false", "source_sha=abc"])
