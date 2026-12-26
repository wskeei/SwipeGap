"""Promote only immutable APKs from successful same-repository push CI runs."""
import hashlib
import io
import json
import os
from pathlib import Path
import subprocess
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


def trusted(run, repo, release, head):
    return (run["event"] == "push" and run["conclusion"] == "success"
            and run["status"] == "completed" and run["path"] == ".github/workflows/ci.yml"
            and run["repository"]["full_name"] == repo
            and (run.get("head_repository") or {}).get("full_name") == repo
            and (not release or (run["head_branch"] == "main" and run["head_sha"] == head)))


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


def wait_for_push(repo, tree):
    # A branch update often triggers both push and pull_request within seconds.
    if os.environ["GITHUB_EVENT_NAME"] != "pull_request":
        return
    pr = json.loads(Path(os.environ["GITHUB_EVENT_PATH"]).read_text())["pull_request"]
    sha = pr["head"]["sha"]
    if (pr["head"].get("repo") or {}).get("full_name") != repo or git(sha + "^{tree}") != tree:
        return
    for _ in range(60):
        runs = metadata(f"actions/workflows/ci.yml/runs?event=push&head_sha={sha}&per_page=1")
        if not runs["workflow_runs"] or runs["workflow_runs"][0]["status"] == "completed":
            break
        time.sleep(10)


def restore(release, name, tree):
    repo = os.environ["GITHUB_REPOSITORY"]
    head = git("HEAD")
    if not release:
        wait_for_push(repo, tree)
    for item in metadata(f"actions/artifacts?name={name}&per_page=100")["artifacts"]:
        if item["expired"] or item["name"] != name or not item.get("workflow_run"):
            continue
        run = metadata(f"actions/runs/{item['workflow_run']['id']}")
        if not trusted(run, repo, release, head):
            continue
        if metadata(f"git/commits/{run['head_sha']}")["tree"]["sha"] != tree:
            continue
        download(item)
        return True
    return False


def main(mode):
    if mode not in {"ci", "smoke", "release"}:
        raise ValueError("Unknown candidate operation")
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
        hit = restore(mode == "release", name, tree)
    except subprocess.CalledProcessError:
        print("Candidate lookup unavailable, building locally")
        hit = False
    with open(os.environ["GITHUB_OUTPUT"], "a") as output:
        print(f"name={name}", file=output)
        print(f"hit={str(hit).lower()}", file=output)


if __name__ == "__main__":
    main(sys.argv[1])
