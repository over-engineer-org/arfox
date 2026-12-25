# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.

"""Fail early if a reviewed, immutable Mozilla toolchain input is unavailable."""

import argparse
import concurrent.futures
import json
import re
from pathlib import Path
from urllib.parse import quote
from urllib.request import urlopen

ROOT = "https://firefox-ci-tc.services.mozilla.com"
COMMIT = re.compile(r"[0-9a-f]{40}\Z")
SHA256 = re.compile(r"[0-9a-f]{64}\Z")
TASK = re.compile(r"[A-Za-z0-9_-]{22}\Z")
REQUIRED = {
    "toolchain-linux64-node-24",
    "toolchain-linux64-embedded-uniffi-bindgen",
    "toolchain-linux64-nimbus-fml",
    "toolchain-linux64-fix-stacks",
    "toolchain-linux64-minidump-stackwalk",
    "toolchain-linux64-samply",
    "toolchain-profiler-node-tools",
}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def read_lock(path, revision):
    lock = json.loads(path.read_text(encoding="utf-8"))
    require(lock.get("schema") == 1 and COMMIT.fullmatch(revision)
            and revision == lock.get("source_revision"), "Toolchain lock source/schema mismatch")
    entries = lock["toolchains"]
    require(set(entries) == REQUIRED, "Reviewed bootstrap toolchain set changed")
    for label, entry in entries.items():
        task_id = entry["task_id"]
        artifact = entry["artifact"]
        index_prefix = f'gecko.cache.level-3.toolchains.v3.{label.removeprefix("toolchain-")}.hash.'
        require(TASK.fullmatch(task_id) and SHA256.fullmatch(entry["sha256"])
                and COMMIT.fullmatch(entry["recipe_revision"]), f"Invalid immutable task identity: {label}")
        require(re.fullmatch(r"public/build/[A-Za-z0-9_-]+\.tar\.zst", artifact),
                f"Unreviewed toolchain artifact path: {label}")
        require(entry["url"] == f"{ROOT}/api/queue/v1/task/{task_id}/artifacts/{quote(artifact, safe='')}",
                f"Unexpected artifact URL: {label}")
        require(entry["hash_index"].startswith(index_prefix)
                and SHA256.fullmatch(entry["hash_index"].removeprefix(index_prefix)),
                f"Non-immutable index: {label}")
        require(bool(entry["evidence"]), f"Missing compatibility evidence: {label}")
    return entries


def fetch_json(url):
    with urlopen(url, timeout=30) as response:
        return json.load(response)


def verify_remote(label, entry, fetch=fetch_json):
    task_id = entry["task_id"]
    task_url = f"{ROOT}/api/queue/v1/task/{task_id}"
    task = fetch(task_url)
    status = fetch(task_url + "/status")
    cot = fetch(task_url + "/artifacts/public%2Fchain-of-trust.json")
    require(task["metadata"]["name"] == label
            and task["payload"]["env"]["GECKO_HEAD_REV"] == entry["recipe_revision"]
            and status["status"]["state"] == "completed"
            and cot["taskId"] == task_id, f"Unavailable or changed Taskcluster task: {label}")
    require(cot["artifacts"][entry["artifact"]]["sha256"] == entry["sha256"],
            f"Changed Taskcluster chain-of-trust digest: {label}")
    # A task ID is the immutable identity; the original hash index is recorded as
    # provenance, not required to remain indexed after Mozilla's cache expires.
    print(f"Verified {label}: {task_id} ({entry['sha256']})")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("lock", type=Path)
    parser.add_argument("revision")
    parser.add_argument("--verify-remote", action="store_true")
    args = parser.parse_args()
    entries = read_lock(args.lock, args.revision)
    if args.verify_remote:
        with concurrent.futures.ThreadPoolExecutor(max_workers=4) as executor:
            for future in [executor.submit(verify_remote, label, entry) for label, entry in entries.items()]:
                future.result()
    print(f"Validated {len(entries)} source-bound immutable toolchains")


if __name__ == "__main__":
    main()
