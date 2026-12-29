#!/usr/bin/env python3
"""Failure-only CI metrics; never dump raw logcat, intents, stack traces or other apps."""
import os
import re
import subprocess
import sys


def summary(adb, package):
    def probe(*parts):
        try:
            return adb(*parts).strip()
        except (OSError, subprocess.SubprocessError):
            return None

    state = probe("get-state")
    boot = probe("shell", "getprop", "sys.boot_completed")
    pid = probe("shell", "pidof", package)
    activities = probe("shell", "dumpsys", "activity", "activities", package)
    component = re.compile(r"(?<![\w.])" + re.escape(package) + r"/([.a-zA-Z0-9_$]+)")
    resumed = "unavailable" if activities is None else "not-target"
    for line in (activities or "").splitlines():
        if re.search(r"\b(?:mResumedActivity|topResumedActivity)\b", line):
            match = component.search(line)
            if match:
                resumed = match[1][:100]
                break
    events = probe("logcat", "-d", "-b", "events", "-t", "200", "-v", "tag",
                   "am_anr:I", "am_crash:I", "am_proc_died:I", "*:S")
    # Event schemas start with user,pid,process; never print the reason/exception message.
    event = re.compile(r"^[A-Z]/(am_anr|am_crash|am_proc_died)\s*:\s*\[\d+,\d+," +
                       re.escape(package) + r"(?::[A-Za-z0-9_.]+)?[,\]]")
    counts = {tag: 0 for tag in ("am_anr", "am_crash", "am_proc_died")}
    for line in (events or "").splitlines():
        match = event.match(line.strip())
        if match:
            counts[match[1]] += 1
    return {
        "adb": state if state in ("device", "offline", "unauthorized") else "unavailable",
        "boot_completed": boot if boot in ("0", "1") else "unknown",
        "pid": pid if re.fullmatch(r"\d+(?: \d+)*", pid or "") else "unknown",
        "resumed": resumed,
        **{k: (v if events is not None else "unavailable") for k, v in counts.items()},
    }


def main(adb_bin, serial, package):
    def adb(*parts):
        return subprocess.check_output([adb_bin, "-s", serial, *parts], text=True,
                                       errors="replace", stderr=subprocess.DEVNULL, timeout=2)
    result = summary(adb, package)
    print("smoke-diagnostics", *(f"{k}={v}" for k, v in result.items()),
          f"runner_cpus={os.cpu_count()}", f"runner_load1={os.getloadavg()[0]:.2f}", flush=True)


if __name__ == "__main__":
    main(*sys.argv[1:])
