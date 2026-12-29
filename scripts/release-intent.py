#!/usr/bin/env python3
"""Prepare or verify an explicitly requested combined feature/release PR.

Preparation only changes two files in a clean checkout; never pushes, tags,
merges, signs or publishes. The normal exact-main release gates remain required.
"""
import argparse
import datetime as dt
import json
import os
from pathlib import Path
import re
import runpy
import subprocess
import sys

from release_version import code, git, history, next_version, parse, today

REPO = "wskeei/SwipeGap"
PROPS = "gradle/version.properties"
LOG = "CHANGELOG.md"
SHA = re.compile(r"[0-9a-f]{40}")
extract_notes = runpy.run_path(str(Path(__file__).with_name("release-notes.py")))["extract"]


def tracked_regular_file(root, relative):
    # Never read/write feature-controlled symlinks, including a symlinked
    # parent directory. The two permitted outputs must be tracked regular files.
    root = root.resolve(strict=True)
    current = root
    for part in Path(relative).parts:
        current = current / part
        if current.is_symlink():
            raise ValueError(f"release metadata path cannot be a symlink: {relative}")
    if not current.is_file():
        raise ValueError(f"release metadata path is not a regular file: {relative}")
    entry = git(root, "ls-files", "--stage", "--", relative)
    if not re.fullmatch(r"100(?:644|755) [0-9a-f]{40} 0\t" + re.escape(relative), entry):
        raise ValueError(f"release metadata is not one tracked regular file: {relative}")
    return current


def property_map(source):
    values = {}
    for line in source.splitlines():
        if not line or line.startswith(("#", "!")):
            continue
        if not re.fullmatch(r"[A-Za-z][A-Za-z0-9]*=[^=]*", line):
            raise ValueError("non-canonical version property")
        key, val = line.split("=", 1)
        if key in values:
            raise ValueError(f"duplicate version property: {key}")
        values[key] = val
    for key in ("versionName", "versionCode", "upstreamBase", "upstreamVersionCode"):
        if key not in values:
            raise ValueError(f"missing version property: {key}")
    return values


def gh(*args):
    return subprocess.check_output(["gh", *args], text=True).strip()


def require_fresh_base(base):
    if not SHA.fullmatch(base) or gh("api", f"repos/{REPO}/git/ref/heads/main", "--jq", ".object.sha") != base:
        raise ValueError("main advanced; refresh the feature branch and recalculate the release intent")


def require_published_predecessor(name):
    _, day, serial = parse(name)
    if day != today() or serial is None:
        raise ValueError("release intent must use today's Beijing CalVer date")
    if serial > 1:
        prior = f"v{day:%y.%m%d}.{serial - 1}"
        data = json.loads(gh("release", "view", prior, "--repo", REPO,
                             "--json", "tagName,isDraft,isPrerelease,publishedAt"))
        if data.get("tagName") != prior or data.get("isDraft") is not False or data.get("isPrerelease") is not False:
            raise ValueError(f"prior daily release {prior} is not public and stable")
        published = dt.datetime.fromisoformat((data.get("publishedAt") or "").replace("Z", "+00:00"))
        from release_version import SHANGHAI
        if published.tzinfo is None or published.astimezone(SHANGHAI).date() != day:
            raise ValueError(f"prior daily release {prior} was not published on its tagged date")


def validate_notes(source, name, section_only=False):
    notes = extract_notes(source, name, section_only)["localizedChangelog"]
    for language, text in notes.items():
        content = re.sub(r"<!--.*?-->", "", text, flags=re.S)
        if not any(line.strip() and not line.lstrip().startswith("#") for line in content.splitlines()):
            raise ValueError(f"release notes for {language} require reviewed text, not placeholders")


def move_unreleased(source, name, day):
    matches = list(re.finditer(r"^## \[Unreleased\][ \t]*$", source, re.M))
    if len(matches) != 1:
        raise ValueError("CHANGELOG must have one Unreleased section")
    match = matches[0]
    tail = source[match.end():]
    following = re.search(r"^## ", tail, re.M)
    body = tail[:following.start()] if following else tail
    rest = tail[following.start():] if following else ""
    validate_notes(body, name, section_only=True)
    # The single reviewed bilingual Unreleased section is moved, never invented.
    result = (source[:match.start()] + "## [Unreleased]\n\n"
              + f"## [{name}] - {day.isoformat()}\n\n" + body.strip() + "\n\n" + rest)
    validate_notes(result, name)
    return result


def prepare(root, base, head, apply=False):
    if not SHA.fullmatch(head) or git(root, "rev-parse", "HEAD") != head:
        raise ValueError("checkout HEAD does not match the requested feature SHA")
    if git(root, "status", "--porcelain"):
        raise ValueError("release preparation requires a clean checkout; commit reviewed notes first")
    require_fresh_base(base)
    if git(root, "merge-base", base, head) != base:
        raise ValueError("feature is not based on current main; update it first")
    if head == base:
        raise ValueError("use the existing standalone release PR flow for main-only releases")
    props_file = tracked_regular_file(root, PROPS)
    notes_file = tracked_regular_file(root, LOG)
    version = property_map(props_file.read_text(encoding="utf-8"))
    old = property_map(git(root, "show", f"{base}:{PROPS}"))
    for key in ("versionName", "versionCode", "releaseRetry", "releaseIntent"):
        if version.get(key) != old.get(key):
            raise ValueError("feature already changes release metadata; do not overwrite an existing release intent")
    tags = history(root)
    if not any(t[0] == "v" + old["versionName"] and t[4] == code(old["versionCode"]) for t in tags):
        raise ValueError("main has an untagged release candidate; use its established recovery flow")
    day = today()
    name, number = next_version(root, day, code(version["upstreamVersionCode"]))
    require_published_predecessor(name)
    new_log = move_unreleased(notes_file.read_text(encoding="utf-8"), name, day)
    version.update(versionName=name, versionCode=str(number), releaseIntent=name)
    version.pop("releaseRetry", None)
    new_props = "".join(f"{key}={value}\n" for key, value in version.items())
    if apply:
        # All validations above complete before either file is written.
        props_file.write_text(new_props, encoding="utf-8")
        notes_file.write_text(new_log, encoding="utf-8")
    print(f"release intent v{name}, versionCode={number}; " + ("two files prepared" if apply else "dry run only"))


def verify_pr(root, event):
    pr = event["pull_request"]
    base = pr["base"]["sha"]
    head = pr["head"]["sha"]
    if not SHA.fullmatch(base) or not SHA.fullmatch(head):
        raise ValueError("malformed PR source identity")
    old = property_map(git(root, "show", f"{base}:{PROPS}"))
    props_file = tracked_regular_file(root, PROPS)
    notes_file = tracked_regular_file(root, LOG)
    current = property_map(props_file.read_text(encoding="utf-8"))
    if all(current.get(k) == old.get(k) for k in ("versionName", "releaseRetry", "releaseIntent")):
        if current["versionCode"] != old["versionCode"]:
            raise ValueError("versionCode cannot change without explicit release metadata")
        return False  # Ordinary PRs do not request releases.
    if git(root, "rev-parse", "HEAD^1") != base or git(root, "rev-parse", "HEAD^2") != head:
        raise ValueError("release verification requires the actual PR merge tree and both event parents")
    if pr["base"]["ref"] != "main" or (pr["base"].get("repo") or {}).get("full_name") != REPO or (
            pr["head"].get("repo") or {}).get("full_name") != REPO:
        raise ValueError("formal release intent must be a same-repository PR into main")
    # A marker alone is not a release trigger. Reject it rather than mislead a maintainer.
    new_name = current["versionName"]
    changed_version = new_name != old["versionName"]
    changed_retry = current.get("releaseRetry") != old.get("releaseRetry")
    if not changed_version and not changed_retry:
        raise ValueError("releaseIntent requires a new version or an explicit existing recovery")
    if changed_version and "releaseRetry" in current:
        raise ValueError("a new release must remove an earlier recovery marker")
    if not changed_version:
        if not re.fullmatch(re.escape(new_name) + r":[1-9][0-9]*", current.get("releaseRetry", "")) or current["versionCode"] != old["versionCode"]:
            raise ValueError("release recovery must retain the versionCode and use an explicit retry marker")
    if current.get("releaseIntent") not in (None, new_name):
        raise ValueError("releaseIntent does not match versionName")
    paths = set(git(root, "diff", "--name-only", "--no-renames", base, "HEAD").splitlines())
    if paths - {PROPS, LOG} and current.get("releaseIntent") != new_name:
        raise ValueError("combined feature/release PR requires explicit releaseIntent matching versionName")
    require_fresh_base(base)
    if any(t[0] == "v" + new_name for t in history(root)):
        raise ValueError("release tag already exists; do not reuse or move it")
    require_published_predecessor(new_name)
    validate_notes(notes_file.read_text(encoding="utf-8"), new_name)
    subprocess.check_call(["bash", str(Path(__file__).with_name("verify-release-metadata.sh")), "--no-tag"],
                          cwd=root, env=dict(os.environ, RELEASE_ROOT=str(root.resolve())))
    return True


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    prep = sub.add_parser("prepare")
    prep.add_argument("--root", type=Path, default=Path.cwd())
    prep.add_argument("--base", required=True)
    prep.add_argument("--head", required=True)
    prep.add_argument("--apply", action="store_true", help="explicitly prepare an authorized formal release")
    check = sub.add_parser("verify-pr")
    check.add_argument("--root", type=Path, default=Path.cwd())
    check.add_argument("--event", type=Path, required=True)
    args = parser.parse_args()
    try:
        if args.command == "prepare":
            prepare(args.root, args.base, args.head, args.apply)
        elif verify_pr(args.root, json.loads(args.event.read_text(encoding="utf-8"))):
            print("Release intent preflight passed for the integrated PR tree")
        else:
            print("Ordinary PR: no release intent")
    except (ValueError, OSError, KeyError, subprocess.CalledProcessError) as exc:
        print(f"release intent error: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
