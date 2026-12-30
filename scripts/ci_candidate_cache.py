"""Bounded snapshots of the release candidate's isolated Gradle task-output cache.

Gradle DirectoryBuildCache uses top-level content keys, not task names. Never
copy its locks, temp files or access journal. The working directory is separate
from the archive; packing cannot delete a live entry. Only trusted main saves.
"""
import argparse
import os
from pathlib import Path
import re
import stat
import tempfile

try:
    from .ci_gradle_cache import MAX_CACHE_BYTES
except ImportError:  # Executed directly by Actions.
    from ci_gradle_cache import MAX_CACHE_BYTES

KEY = re.compile(r"(?:[0-9a-f]{32}|[0-9a-f]{64})")
HISTORY = ".swipegap-access-v1"
SENTINEL_NS = 1_000_000_000
MAX_HISTORY_BYTES = 2 * 1024 * 1024


def payloads(root):
    if root.is_symlink() or not root.is_dir():
        raise ValueError("not a real task-cache directory")
    for path in root.iterdir():
        if not KEY.fullmatch(path.name):
            continue
        info = path.lstat()
        if not stat.S_ISREG(info.st_mode):
            raise ValueError("unexpected non-regular cache payload")
        if info.st_size:
            yield path, info


def arm(path, info):
    # Archive timestamps do not tell us which keys this build uses. Arm a
    # fresh atime marker after restore; preserve payload bytes and mtime.
    os.utime(path, ns=(SENTINEL_NS, info.st_mtime_ns), follow_symlinks=False)


def prepare(snapshot, live):
    # Both paths are runner-local siblings on one filesystem. Never merge
    # into an existing live directory or follow a restored directory link.
    live.mkdir()
    if snapshot.is_symlink():
        raise ValueError("invalid snapshot")
    if not snapshot.exists():
        snapshot.mkdir()
    count = 0
    for path, info in payloads(snapshot):
        target = live / path.name
        os.link(path, target, follow_symlinks=False)
        arm(target, info)
        count += 1
    ready = supports_read_tracking(live)
    print(f"Candidate cache: imported={count}; read tracking available={ready}")
    return ready


def supports_read_tracking(live):
    # Linux relatime/strictatime both update a deliberately old marker.
    # If the runner is mounted noatime, keep the restored inputs for Gradle,
    # but do not publish guessed usage history or replace a good snapshot.
    with tempfile.NamedTemporaryFile(dir=live) as probe:
        probe.write(b"x")
        probe.flush()
        path = Path(probe.name)
        arm(path, path.stat())
        with path.open("rb") as handle:
            handle.read(1)
        return path.stat().st_atime_ns != SENTINEL_NS


def history(root):
    path = root / HISTORY
    if not path.exists() and not path.is_symlink():  # first migration from v1
        return {}
    info = path.lstat()
    if not stat.S_ISREG(info.st_mode) or info.st_size > MAX_HISTORY_BYTES:
        raise ValueError("invalid bounded usage manifest")
    records = {}
    for line in path.read_text(encoding="ascii").splitlines():
        parts = line.split(" ")
        if (len(parts) != 2 or not KEY.fullmatch(parts[0])
                or not re.fullmatch("[0-9a-f]{2}", parts[1]) or parts[0] in records):
            raise ValueError("invalid usage record")
        records[parts[0]] = int(parts[1], 16)
    return records


def pack(snapshot, live, limit):
    previous = history(snapshot)
    restored = {p.name: s for p, s in payloads(snapshot)}
    rows = []
    read = produced = 0
    for path, info in payloads(live):
        old = restored.get(path.name)
        new = old is None or not os.path.samestat(old, info)
        seen = new or info.st_atime_ns != SENTINEL_NS
        produced += int(new)
        read += int(seen and not new)
        mask = ((previous.get(path.name, 0) << 1) | int(seen)) & 0xff
        rows.append((path, info.st_size, mask))
    # Current working set first; then distinct builds used in the last 8,
    # recency, and a stable key tie-breaker. Skip individual oversized entries.
    def priority(row):
        path, _, mask = row
        # Bit 0 denotes this run. Compare recent bits before old ones when
        # equally frequent (ordinary integer comparison reverses recency).
        return (-(mask & 1), -mask.bit_count(), tuple(-(mask >> bit & 1) for bit in range(8)), path.name)
    rows.sort(key=priority)
    stage = Path(tempfile.mkdtemp(prefix="candidate-cache-stage-", dir=snapshot.parent))
    records, total, manifest_size = [], 0, 0
    for path, size, mask in rows:
        record = f"{path.name} {mask:02x}\n"
        if total + size + len(record) > limit or manifest_size + len(record) > MAX_HISTORY_BYTES:
            continue
        os.link(path, stage / path.name, follow_symlinks=False)
        records.append(record)
        total += size + len(record)
        manifest_size += len(record)
    if not records:
        print("No candidate cache entries fit; skip optional upload")
        return False
    (stage / HISTORY).write_text("".join(records), encoding="ascii")
    # Final independent size check (including manifest). Only this private
    # stage will be uploaded: no unknown files, active Gradle metadata or APK.
    if sum(p.lstat().st_size for p in stage.iterdir()) != total or total > limit:
        raise ValueError("snapshot changed while staging")
    old = snapshot.with_name(snapshot.name + "-restored")
    if old.exists() or old.is_symlink():
        raise ValueError("unexpected previous snapshot location")
    snapshot.rename(old)
    stage.rename(snapshot)
    raw = sum(size for _, size, _ in rows)
    line = (f"Candidate cache: payload bytes={raw}; retained={len(records)}/{len(rows)}; "
            f"read keys={read}; new keys={produced}; excluded bytes={raw - total + manifest_size}; "
            f"upload bytes including history={total}/{limit}")
    print(line)
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as out:
            print(line, file=out)
    return True


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("action", choices=("prepare", "pack"))
    parser.add_argument("snapshot", type=Path)
    parser.add_argument("live", type=Path)
    args = parser.parse_args()
    result = False
    try:
        if args.snapshot.parent != args.live.parent or args.snapshot == args.live:
            raise ValueError("cache paths must be distinct siblings")
        if args.action == "prepare":
            result = prepare(args.snapshot, args.live)
        else:
            result = pack(args.snapshot, args.live, MAX_CACHE_BYTES)
    except (OSError, ValueError) as exc:
        print(f"Optional candidate cache unavailable: {exc}")
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as out:
        print(f"allowed={str(result).lower()}", file=out)


if __name__ == "__main__":
    main()
