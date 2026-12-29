"""Promote only immutable APKs from successful same-repository push CI runs."""
import hashlib
import io
import json
import os
from pathlib import Path
import subprocess
import shutil
import xml.etree.ElementTree as ET
import sys
import time
import zipfile


APK = Path("candidate.apk")


def git(ref):
    return subprocess.check_output(["git", "rev-parse", ref], text=True).strip()


def api(path):
    return subprocess.check_output(["gh", "api", f"repos/{os.environ['GITHUB_REPOSITORY']}/{path}"])


def metadata(path):
    return json.loads(api(path))


def trusted(run, repo, require_main, head):
    return (run["event"] == "push" and run["conclusion"] == "success"
            and run["status"] == "completed" and run["path"] == ".github/workflows/ci.yml"
            and run["repository"]["full_name"] == repo
            and (run.get("head_repository") or {}).get("full_name") == repo
            and run["head_sha"] == head
            and (not require_main or run["head_branch"] == "main"))


def unpack(data, digest):
    if "sha256:" + hashlib.sha256(data).hexdigest() != digest:
        raise ValueError("GitHub artifact SHA-256 mismatch")
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        if archive.namelist() != [APK.name]:
            raise ValueError("Unexpected candidate archive")
        return archive.read(APK.name)


def download(artifact):
    data = api(f"actions/artifacts/{artifact['id']}/zip")
    APK.write_bytes(unpack(data, artifact["digest"]))
    print(f"Verified artifact {artifact['id']} ({artifact['digest']})")


def reuse_source(release, repo, tree):
    head = git("HEAD")
    require_main = release or os.environ.get("GITHUB_REF") == "refs/heads/main"
    if release or os.environ.get("GITHUB_EVENT_NAME") != "pull_request":
        return head, require_main
    pr = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text())["pull_request"]
    sha = pr["head"]["sha"]
    if (pr["head"].get("repo") or {}).get("full_name") != repo or git(sha + "^{tree}") != tree:
        return None
    return sha, False


def integrated_release_pr():
    # Only a current version-bound marker distinct from the PR base shortens
    # optional polling. The actual release authorization/metadata gate is
    # separate; this changes no artifact trust or provenance validation.
    try:
        def value(source, key):
            return next((line.split("=", 1)[1] for line in source.splitlines()
                         if line.startswith(key + "=")), None)
        current = Path("gradle/version.properties").read_text(encoding="utf-8")
        name = value(current, "versionName")
        if not name or value(current, "releaseIntent") != name:
            return False
        base = subprocess.check_output(
            ["git", "show", "HEAD^1:gradle/version.properties"], text=True
        )
        return value(base, "versionName") != name
    except (OSError, subprocess.CalledProcessError):
        return False


def wait_for_push(sha):
    # Bound the latency of optional reuse; always build if the branch is not ready.
    if os.environ.get("GITHUB_EVENT_NAME") != "pull_request":
        return
    # Version branches are opened immediately after their push: a new full
    # candidate cannot finish within this polling budget. Still try a ready
    # artifact below, and retain the ordinary feature PR reuse window.
    if os.environ.get("GITHUB_HEAD_REF", "").startswith("chore/release-") or integrated_release_pr():
        return
    for _ in range(12):
        runs = metadata(f"actions/workflows/ci.yml/runs?event=push&head_sha={sha}&per_page=1")
        if not runs["workflow_runs"] or runs["workflow_runs"][0]["status"] == "completed":
            break
        time.sleep(10)


ANDROID = "{http://schemas.android.com/apk/res/android}"


def validate_manifest(xml, source_sha, commit_time, expected_tag=None):
    root = ET.fromstring(xml)
    if root.get("package") != "io.github.wskeei.swipegap":
        raise ValueError("Unexpected candidate package")
    required = {"commitId": source_sha, "commitTime": commit_time}
    if expected_tag:
        required["tagName"] = expected_tag
    for name, value in required.items():
        matches = [item.get(ANDROID + "value") for item in root.findall("application/meta-data")
                   if item.get(ANDROID + "name") == name]
        if matches != [value]:
            raise ValueError(f"Candidate manifest {name} does not match expected source")


def verify_identity(source_sha, expected_tag=None):
    analyzer = shutil.which("apkanalyzer")
    if analyzer is None:
        analyzer = str(Path(os.environ["ANDROID_HOME"]) / "cmdline-tools/latest/bin/apkanalyzer")
    xml = subprocess.check_output([analyzer, "manifest", "print", str(APK)], text=True)
    commit_time = subprocess.check_output(
        ["git", "show", "-s", "--format=%ct", source_sha], text=True
    ).strip() + "000"
    validate_manifest(xml, source_sha, commit_time, expected_tag)


def stable_tag():
    for line in Path("gradle/version.properties").read_text().splitlines():
        if line.startswith("versionName="):
            return "v" + line.split("=", 1)[1]
    raise ValueError("Missing versionName")


def restore(release, name, tree):
    repo = os.environ["GITHUB_REPOSITORY"]
    source = reuse_source(release, repo, tree)
    if source is None:
        return None
    head, require_main = source
    if not release:
        wait_for_push(head)
    for item in metadata(f"actions/artifacts?name={name}&per_page=100")["artifacts"]:
        if item["expired"] or item["name"] != name or not item.get("workflow_run"):
            continue
        run = metadata(f"actions/runs/{item['workflow_run']['id']}")
        if not trusted(run, repo, require_main, head):
            continue
        if metadata(f"git/commits/{run['head_sha']}")["tree"]["sha"] != tree:
            continue
        download(item)
        try:
            verify_identity(head, stable_tag())
        except ValueError as e:
            print(f"Ignoring candidate with mismatched source identity: {e}")
            APK.unlink(missing_ok=True)
            continue
        return head
    return None


def main(mode):
    if mode not in {"ci", "smoke", "release", "verify"}:
        raise ValueError("Unknown candidate operation")
    if mode == "verify":
        verify_identity(os.environ.get("EXPECTED_SOURCE_SHA") or git("HEAD"),
                        os.environ.get("EXPECTED_TAG"))
        return
    if mode == "smoke":
        item = metadata(f"actions/artifacts/{int(os.environ['ARTIFACT_ID'])}")
        if str(item["workflow_run"]["id"]) != os.environ["GITHUB_RUN_ID"]:
            raise ValueError("Unexpected smoke run")
        download(item)
        return
    tree = git("HEAD^{tree}")
    # The tree includes version.properties, wrapper, SDK settings and workflow options.
    platform = f"{os.environ['RUNNER_OS']}-{os.environ['RUNNER_ARCH']}"
    name = f"unsigned-release-{platform}-zulu{os.environ['JAVA_VERSION']}-{tree}"
    try:
        source_sha = restore(mode == "release", name, tree)
    except subprocess.CalledProcessError:
        print("Candidate lookup unavailable, building locally")
        source_sha = None
    with open(os.environ["GITHUB_OUTPUT"], "a") as output:
        print(f"name={name}", file=output)
        print(f"hit={str(source_sha is not None).lower()}", file=output)
        print(f"source_sha={source_sha or git('HEAD')}", file=output)


if __name__ == "__main__":
    main(sys.argv[1])
