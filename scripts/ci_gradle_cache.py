"""Bound optional CI task-cache uploads; publish Gradle outcome telemetry.

The dependency cache remains managed by setup-gradle. This directory is
outside Gradle User Home and contains only Gradle's local task-output cache.
"""
import argparse
from collections import Counter
import os
from pathlib import Path
import re

MAX_CACHE_BYTES = 256 * 1024 * 1024
TASK = re.compile(r"^> Task (:\S+)(?: (FROM-CACHE|UP-TO-DATE|NO-SOURCE|SKIPPED|FAILED))?\s*$")
SUMMARY = re.compile(r"^\d+ actionable tasks: .+$|^BUILD (?:SUCCESSFUL|FAILED) in .+$|^Configuration cache entry (?:stored|reused).*$")


def cache_size(path):
    # Do not follow links or permit linked content in an uploaded cache.
    if not path.is_dir() or path.is_symlink():
        return None
    size = 0
    for child in path.rglob("*"):
        if child.is_symlink():
            return None
        if child.is_file():
            size += child.stat().st_size
    return size


def metrics(log):
    tasks, summaries = {}, []
    for line in log.splitlines():
        match = TASK.fullmatch(line)
        if match:
            tasks[match[1]] = match[2] or "UNMARKED"
        elif SUMMARY.fullmatch(line):
            summaries.append(line)
    return tasks, summaries


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("action", choices=["budget", "report"])
    parser.add_argument("path", type=Path)
    args = parser.parse_args()
    if args.action == "budget":
        size = cache_size(args.path)
        allowed = size is not None and 0 < size <= MAX_CACHE_BYTES
        print(f"Task-cache bytes: {size}; upload allowed: {allowed}")
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
            print(f"allowed={str(allowed).lower()}", file=output)
    else:
        tasks, summary = metrics(args.path.read_text(encoding="utf-8", errors="replace"))
        for line in summary:
            print(line)
        counts = Counter(tasks.values())
        # Unmarked console tasks include lifecycle tasks, not only executed actions.
        print("Task outcomes (Gradle plain console; UNMARKED is not an execution count):", dict(sorted(counts.items())))
        expensive = {task: outcome for task, outcome in sorted(tasks.items())
                     if re.search(r"compileReleaseKotlin|transformReleaseClassesWithAsm|minifyReleaseWithR8", task)}
        if expensive:
            print("Candidate hot-path task outcomes:", expensive)
        directory = os.environ.get("SWIPEGAP_CI_TASK_CACHE_DIR")
        size_line = None
        if directory:
            size = cache_size(Path(directory))
            allowed = size is not None and 0 < size <= MAX_CACHE_BYTES
            size_line = f"Task-cache bytes: {size}; within upload budget: {allowed}"
            if os.environ.get("SWIPEGAP_CANDIDATE_SNAPSHOT"):
                size_line = f"R8 working cache bytes before snapshot selection: {size}"
            print(size_line)
        # Only task names and outcomes: never upload raw logs or environment data.
        if os.environ.get("GITHUB_STEP_SUMMARY"):
            with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as output:
                print("### Gradle task-cache outcomes\n", file=output)
                for key, count in sorted(counts.items()):
                    print(f"- {key}: {count}", file=output)
                for line in summary:
                    print(f"- {line}", file=output)
                if size_line is not None:
                    print(f"- {size_line}", file=output)
                print("- UNMARKED console entries include lifecycle tasks; use Gradle\x27s actionable task summary for execution counts.", file=output)
                print("\n<details><summary>Task outcomes</summary>\n\n```", file=output)
                for task, outcome in sorted(tasks.items()):
                    print(f"{task}: {outcome}", file=output)
                print("```\n</details>", file=output)


if __name__ == "__main__":
    main()
