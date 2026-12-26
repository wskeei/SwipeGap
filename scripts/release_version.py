#!/usr/bin/env python3
"""Current SwipeGap CalVer policy; historical 0–4.x tags remain recognizable."""
import argparse
import datetime as dt
import re
import subprocess
import sys
from pathlib import Path
from zoneinfo import ZoneInfo

SHANGHAI = ZoneInfo("Asia/Shanghai")
CALVER = re.compile(r"([0-9]{2})\.([0-9]{4})\.([1-9][0-9]*)")
LEGACY = re.compile(r"([0-4])\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)(?:-(alpha|beta|rc)\.(0|[1-9][0-9]*))?")
MAX_CODE = 2_147_483_647


def parse(name, allow_pre=False):
    """Return (order key, calendar date/None, sequence/None). Never normalize MMDD."""
    match = CALVER.fullmatch(name)
    if match:
        yy, mmdd, sequence = match.groups()
        date = dt.date(2000 + int(yy), int(mmdd[:2]), int(mmdd[2:]))
        serial = int(sequence)
        if serial > MAX_CODE:
            raise ValueError("release sequence exceeds supported range")
        return (1, date.toordinal(), serial), date, serial
    match = LEGACY.fullmatch(name)
    if match and (allow_pre or not match[4]):
        major, minor, patch = map(int, match.groups()[:3])
        rank = {"alpha": 0, "beta": 1, "rc": 2, None: 3}[match[4]]
        return (0, major, minor, patch, rank, int(match[5] or 0)), None, None
    raise ValueError(f"invalid stable CalVer or historical SemVer: {name}")


def tag_name(tag):
    if not tag.startswith("v"):
        raise ValueError(f"invalid tag: {tag}")
    return tag[1:]


def git(root, *args):
    return subprocess.check_output(["git", "-C", str(root), *args], text=True).strip()


def code(value):
    if not re.fullmatch(r"[1-9][0-9]*", value) or int(value) > MAX_CODE:
        raise ValueError(f"invalid Android versionCode: {value}")
    return int(value)


def history(root):
    result = []
    for tag in git(root, "tag", "--list", "v*").splitlines():
        name = tag_name(tag)
        # Upstream v1 and unrelated historical tags are not SwipeGap releases.
        if not CALVER.fullmatch(name) and not (LEGACY.fullmatch(name) and int(name[0]) >= 2):
            continue
        key, date, serial = parse(name, allow_pre=True)
        props = git(root, "show", f"{tag}:gradle/version.properties")
        values = re.findall(r"^versionCode=([^\n]+)$", props, re.M)
        if len(values) != 1:
            raise ValueError(f"{tag} has missing or duplicate versionCode")
        result.append((tag, key, date, serial, code(values[0])))
    return result


def next_version(root, date, upstream):
    if not 2000 <= date.year <= 2099:
        raise ValueError("CalVer two-digit year supports 2000–2099")
    tags = history(root)
    if any(day and day > date for _, _, day, _, _ in tags):
        raise ValueError("cannot cut a release before the latest tagged date")
    sequence = max((seq for _, _, day, seq, _ in tags if day == date), default=0) + 1
    next_code = max([upstream, *(c for _, _, _, _, c in tags)]) + 1
    if sequence > MAX_CODE or next_code > MAX_CODE:
        raise ValueError("version counter exhausted")
    return f"{date:%y.%m%d}.{sequence}", next_code


def verify(root, name, current_code, upstream, changelog_date, explicit_tag=None):
    key, date, _ = parse(name)
    if date and changelog_date != date:
        raise ValueError(f"CalVer date {date} must match CHANGELOG date {changelog_date}")
    tags = history(root)
    own = next((t for t in tags if t[0] == "v" + name), None)
    if own is not None:
        if current_code != own[4]:
            raise ValueError("tagged versionCode cannot be changed")
        # Explicit historical inspection does not require it to be the latest.
        if explicit_tag == own[0]:
            return
        if any(t[1] > key or t[4] > current_code for t in tags if t != own):
            raise ValueError("version metadata is older than an existing release tag")
        return
    if date is None:
        raise ValueError("new public versions must use CalVer YY.MMDD.R")
    expected, expected_code = next_version(root, date, upstream)
    if name != expected:
        raise ValueError(f"next date version must be {expected}")
    if current_code != expected_code:
        raise ValueError(f"versionCode must advance exactly to {expected_code}")


def today():
    return dt.datetime.now(SHANGHAI).date()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="cmd", required=True)
    for command in ("validate-name", "validate-tag", "require-calver-tag", "predecessor", "assert-publish-date", "require-publish-window"):
        sub.add_parser(command).add_argument("value")
    p = sub.add_parser("assert-published-predecessor")
    p.add_argument("value")
    p.add_argument("published_at")
    p = sub.add_parser("verify")
    p.add_argument("root", type=Path)
    p.add_argument("name")
    p.add_argument("version_code", type=code)
    p.add_argument("upstream", type=code)
    p.add_argument("date", type=dt.date.fromisoformat)
    p.add_argument("--tag")
    p = sub.add_parser("next")
    p.add_argument("root", type=Path)
    p.add_argument("upstream", type=code)
    p.add_argument("--date", type=dt.date.fromisoformat)
    args = parser.parse_args()
    try:
        if args.cmd == "verify":
            verify(args.root, args.name, args.version_code, args.upstream, args.date, args.tag)
        elif args.cmd == "next":
            print(*next_version(args.root, args.date or today(), args.upstream))
        else:
            name = args.value if args.cmd == "validate-name" else tag_name(args.value)
            _, date, sequence = parse(name)
            if args.cmd in ("require-calver-tag", "predecessor", "assert-publish-date", "require-publish-window") and date is None:
                raise ValueError("new public releases require CalVer YY.MMDD.R")
            if args.cmd in ("assert-publish-date", "require-publish-window") and date != today():
                raise ValueError(f"release date {date} is not the current Beijing date {today()}; do not publish this tag")
            if args.cmd == "require-publish-window":
                now = dt.datetime.now(SHANGHAI)
                if (now + dt.timedelta(minutes=2)).date() != date:
                    raise ValueError("too close to Beijing midnight to safely publish; keep the tag immutable")
            if args.cmd == "assert-published-predecessor":
                published = dt.datetime.fromisoformat(args.published_at.replace("Z", "+00:00"))
                if date is None or published.tzinfo is None or published.astimezone(SHANGHAI).date() != date:
                    raise ValueError("previous daily release was not published on its tagged Beijing date")
            if args.cmd == "predecessor" and sequence > 1:
                print(f"v{date:%y.%m%d}.{sequence - 1}")
    except (ValueError, subprocess.CalledProcessError) as exc:
        print(f"release version error: {exc}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
