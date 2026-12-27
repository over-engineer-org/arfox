# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.

"""Best-effort numeric resource samples for diagnosing hosted test-runner interruption."""

import argparse
import json
import os
from pathlib import Path
import shutil
import time


SAMPLE_INTERVAL_SECONDS = 10
MAX_DURATION_SECONDS = 30 * 60
MEMORY_KEYS = {"MemTotal", "MemAvailable", "SwapTotal", "SwapFree"}
EVENT_KEYS = {"low", "high", "max", "oom", "oom_kill", "oom_group_kill"}


def read_text(path):
    try:
        return path.read_text(encoding="utf-8")
    except (OSError, UnicodeError):
        return ""


def numeric_fields(text, keys, separator):
    result = {}
    for line in text.splitlines():
        key, _, value = line.partition(separator)
        first = value.split()
        if key in keys and first and first[0].isascii() and first[0].isdigit():
            result[key] = int(first[0])
    return result


def numeric_value(path):
    value = read_text(path).strip()
    if value == "max":
        return value
    return int(value) if value.isascii() and value.isdigit() else None


def current_cgroup(proc_root, cgroup_root):
    # cgroup v2 only. Missing files on other runners are harmless diagnostics.
    for line in read_text(proc_root / "self/cgroup").splitlines():
        if line.startswith("0::/"):
            relative = Path(line[4:])
            if relative.is_absolute() or ".." in relative.parts:
                return None
            return cgroup_root / relative
    return None


def java_rss(proc_root):
    count = 0
    rss_kib = 0
    try:
        entries = list(proc_root.iterdir())
    except OSError:
        return None
    for entry in entries:
        # Read only the kernel process name and VmRSS, never argv or environment.
        if not entry.name.isascii() or not entry.name.isdigit():
            continue
        if read_text(entry / "comm").strip() != "java":
            continue
        rss = numeric_fields(read_text(entry / "status"), {"VmRSS"}, ":").get("VmRSS")
        if rss is not None:
            count += 1
            rss_kib += rss
    return {"processes_with_rss": count, "rss_sum_kib": rss_kib}


def sample(proc_root=Path("/proc"), cgroup_root=Path("/sys/fs/cgroup")):
    data = {
        "host_memory_kib": numeric_fields(read_text(proc_root / "meminfo"), MEMORY_KEYS, ":"),
        "java": java_rss(proc_root),
    }
    try:
        data["root_disk_free_bytes"] = shutil.disk_usage("/").free
    except OSError:
        pass
    cgroup = current_cgroup(proc_root, cgroup_root)
    if cgroup is not None:
        data["cgroup_v2"] = {
            "memory_current_bytes": numeric_value(cgroup / "memory.current"),
            "memory_max_bytes": numeric_value(cgroup / "memory.max"),
            "memory_events": numeric_fields(read_text(cgroup / "memory.events"), EVENT_KEYS, " "),
        }
    return data


def emit_sample(phase, elapsed_seconds):
    data = sample()
    data["phase"] = phase
    data["elapsed_seconds"] = elapsed_seconds
    print("ARFOX_RUNNER_RESOURCES " + json.dumps(data, sort_keys=True), flush=True)


def monitor(parent_pid):
    start = time.monotonic()
    while os.getppid() == parent_pid and time.monotonic() - start < MAX_DURATION_SECONDS:
        emit_sample("focused-tests", int(time.monotonic() - start))
        time.sleep(SAMPLE_INTERVAL_SECONDS)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--parent-pid", type=int)
    mode.add_argument("--once", choices=("before-stop", "after-stop"))
    args = parser.parse_args()
    if args.once is not None:
        emit_sample(args.once, 0)
    else:
        monitor(args.parent_pid)
