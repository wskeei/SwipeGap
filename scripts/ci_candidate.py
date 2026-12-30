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


def api(path, *, deadline=None):
    command = ["gh", "api", f"repos/{os.environ['GITHUB_REPOSITORY']}/{path}"]
    timeout = 60 if deadline is None else min(60, deadline - time.monotonic())
    if timeout <= 0:
        raise subprocess.TimeoutExpired(command, 0)
    return subprocess.check_output(command, timeout=timeout)


def metadata(path, *, deadline=None):
    return json.loads(api(path, deadline=deadline))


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
    branch = os.environ.get("GITHUB_HEAD_REF", "")
    if not branch.startswith(("codex/", "feat/", "fix/", "chore/")):
        return  # outside the push trigger: never wait for a phantom producer
    repo = os.environ["GITHUB_REPOSITORY"]
    start = time.monotonic()
    deadline = start + 360  # #147 and #151 needed ~4m50s; limit the slow-producer tail
    while time.monotonic() < deadline:
        runs = metadata(f"actions/workflows/ci.yml/runs?event=push&head_sha={sha}&per_page=10", deadline=deadline)
        run = next((r for r in runs["workflow_runs"] if r.get("head_branch") == branch
                    and r.get("head_sha") == sha and r.get("event") == "push"
                    and r.get("path") == ".github/workflows/ci.yml"
                    and (r.get("repository") or {}).get("full_name") == repo
                    and (r.get("head_repository") or {}).get("full_name") == repo), None)
        elapsed = time.monotonic() - start
        if not run or run["status"] == "completed":
            # Briefly cover a push event still being registered. Never wait
            # for a fork, an integrated release, or a nonexistent long build.
            if not run and elapsed < 10:
                time.sleep(max(0, min(5, deadline - time.monotonic())))
                continue
            return
        jobs = metadata(f"actions/runs/{int(run['id'])}/jobs?filter=latest&per_page=100", deadline=deadline)["jobs"]
        producer = next((j for j in jobs if j["name"] == "candidate"), {})
        # Do not queue behind a stalled queue, failing/unscheduled run, or
        # another candidate that is itself awaiting promotion.
        if any(j.get("conclusion") in ("failure", "cancelled", "timed_out") for j in jobs):
            return
        if producer.get("conclusion") not in (None, "success"):
            return
        started = producer.get("status") in ("in_progress", "completed")
        if not started and elapsed >= 25:
            return
        if elapsed < 1 and started:
            print(f"Following same-head push run {run['id']} for verified R8 promotion", flush=True)
        time.sleep(max(0, min(10, deadline - time.monotonic())))
    print("Push producer wait budget exhausted; compiling this PR candidate")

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


def current_attempt_artifact(run_id, tree):
    """The final build gate compares the consumed immutable ID with the producer output."""
    expected = f"unsigned-release-{os.environ['RUNNER_OS']}-{os.environ['RUNNER_ARCH']}-zulu{os.environ['JAVA_VERSION']}-{tree}"
    start = time.monotonic()
    while time.monotonic() - start < 42 * 60:
        jobs = metadata(f"actions/runs/{run_id}/jobs?filter=latest&per_page=100")["jobs"]
        candidates = [j for j in jobs if j.get("name") in ("candidate", "nightly / candidate")]
        if len(candidates) > 1:
            raise ValueError("Ambiguous candidate job")
        if candidates and candidates[0].get("status") == "completed":
            if candidates[0].get("conclusion") != "success":
                raise ValueError("Candidate producer did not succeed")
            items = metadata(f"actions/runs/{run_id}/artifacts?per_page=100")["artifacts"]
            found = [a for a in items if not a["expired"] and a.get("name") == expected
                     and (a.get("workflow_run") or {}).get("id") == run_id]
            if len(found) != 1:
                raise ValueError("Missing/ambiguous immutable run-local candidate")
            return found[0]
        time.sleep(8)
    raise TimeoutError("Waiting for the current run's candidate timed out")


def receive_smoke_candidate():
    tree = git("HEAD^{tree}")
    item = current_attempt_artifact(int(os.environ["GITHUB_RUN_ID"]), tree)
    download(item)  # checks archive digest and shape before writing a byte to test
    with open(os.environ["GITHUB_OUTPUT"], "a") as output:
        print(f"artifact={int(item['id'])}", file=output)
    print(f"Smoke received candidate {item['id']} for tree {tree}", flush=True)


def main(mode):
    if mode == "receive-smoke":
        receive_smoke_candidate()
        return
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
    except (subprocess.CalledProcessError, subprocess.TimeoutExpired):
        print("Candidate lookup unavailable, building locally")
        source_sha = None
    with open(os.environ["GITHUB_OUTPUT"], "a") as output:
        print(f"name={name}", file=output)
        print(f"hit={str(source_sha is not None).lower()}", file=output)
        print(f"source_sha={source_sha or git('HEAD')}", file=output)


if __name__ == "__main__":
    main(sys.argv[1])
