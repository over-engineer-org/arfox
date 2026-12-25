# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.

import copy
import json
import tempfile
import unittest
from pathlib import Path

from toolchain_lock import read_lock, verify_remote


class ToolchainLockTest(unittest.TestCase):
    def setUp(self):
        self.path = Path(__file__).with_name("pinned_toolchains.json")
        self.lock = json.loads(self.path.read_text())
        self.revision = self.lock["source_revision"]
        self.label = "toolchain-linux64-node-24"

    def test_checked_in_lock_is_complete_and_revision_bound(self):
        self.assertEqual(len(read_lock(self.path, self.revision)), 7)
        with self.assertRaisesRegex(ValueError, "source/schema"):
            read_lock(self.path, "c" * 40)

    def test_moving_or_untrusted_artifact_is_rejected(self):
        for key, value in (
            ("url", "https://example.invalid/artifact"),
            ("hash_index", "toolchain-node.latest"),
            ("sha256", "bad"),
        ):
            with tempfile.TemporaryDirectory() as directory:
                changed = copy.deepcopy(self.lock)
                changed["toolchains"][self.label][key] = value
                path = Path(directory) / "lock.json"
                path.write_text(json.dumps(changed))
                with self.subTest(key=key), self.assertRaises(ValueError):
                    read_lock(path, self.revision)

    def test_remote_metadata_must_match_completed_task_and_digest(self):
        entry = self.lock["toolchains"][self.label]
        cot = {"taskId": entry["task_id"], "artifacts": {entry["artifact"]: {"sha256": entry["sha256"]}}}
        task = {"metadata": {"name": self.label}, "payload": {"env": {"GECKO_HEAD_REV": entry["recipe_revision"]}}}

        def fetch(url):
            if url.endswith("/status"):
                return {"status": {"state": "completed"}}
            if url.endswith("chain-of-trust.json"):
                return cot
            return task

        verify_remote(self.label, entry, fetch)
        cot["artifacts"][entry["artifact"]]["sha256"] = "d" * 64
        with self.assertRaisesRegex(ValueError, "digest"):
            verify_remote(self.label, entry, fetch)
