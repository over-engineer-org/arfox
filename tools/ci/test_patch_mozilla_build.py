# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.

import json
import os
import tempfile
import textwrap
from pathlib import Path
from types import SimpleNamespace
from unittest.mock import patch
import unittest

from patch_mozilla_build import patch_artifact_commands, replace_one


class MozillaBuildPolicyTest(unittest.TestCase):
    def test_missing_or_ambiguous_upstream_anchor_is_rejected(self):
        for text in ("nothing", "anchor anchor"):
            with self.subTest(text=text), self.assertRaises(ValueError):
                replace_one(text, "anchor", "replacement", "test")

    def test_real_inserted_lookup_ignores_latest_and_requires_hash(self):
        source = (
            "    start = time.monotonic()\n    command_context._set_log_level(verbose)\n"
            '            task_id = find_task_from_index(optimization.get("index-search", []))\n'
            "            record = ArtifactRecord(task_id, artifact_name)\n            record.unpack"
        )
        patched = patch_artifact_commands(source)
        start = patched.index("            hash_indexes =")
        end = patched.index("            record = ArtifactRecord", start)
        lookup = textwrap.dedent(patched[start:end])
        seen = []

        def fake_lookup(indexes):
            seen.extend(indexes)
            return "exact-task"

        context = {
            "optimization": {"index-search": ["cache.tool.latest", "cache.tool.hash.deadbeef"]},
            "user_value": "tool",
            "os": SimpleNamespace(environ={}),
            "find_task_from_index": fake_lookup,
        }
        exec(lookup, context)
        self.assertEqual(seen, ["cache.tool.hash.deadbeef"])
        self.assertEqual(context["task_id"], "exact-task")
        context["optimization"] = {"index-search": ["cache.tool.latest"]}
        with self.assertRaisesRegex(RuntimeError, "refusing fallback"):
            exec(lookup, context)
        self.assertEqual(seen, ["cache.tool.hash.deadbeef"])

    def test_locked_canonical_label_uses_only_matching_revision_and_digest(self):
        source = (
            "    start = time.monotonic()\n    command_context._set_log_level(verbose)\n"
            '            task_id = find_task_from_index(optimization.get("index-search", []))\n'
            "            record = ArtifactRecord(task_id, artifact_name)\n"
            "            record.unpack = True"
        )
        patched = patch_artifact_commands(source)
        snippet = textwrap.dedent(patched[patched.index("            hash_indexes ="):])
        revision = "a" * 40
        tool = {
            "artifact": "public/build/node.tar.zst", "task_id": "immutable-task",
            "url": "https://example.test/immutable", "sha256": "b" * 64,
        }
        with tempfile.TemporaryDirectory() as directory:
            path = Path(directory) / "toolchain.json"
            path.write_text(json.dumps({"schema": 1, "source_revision": revision,
                                       "toolchains": {"toolchain-linux64-node-24": tool}}))
            environ = {
                "ARFOX_PINNED_TOOLCHAIN_LOCK": str(path),
                "ARFOX_STABLE_RUN": "false",
                "MOZILLA_CENTRAL_REV": revision,
                "ARFOX_OVERLAY_BASE": revision,
            }
            fetched = []

            def no_index(_):
                self.fail("Locked toolchain must never resolve a moving/index fallback")

            def record(task_id, artifact):
                fetched.append((task_id, artifact))
                return SimpleNamespace(url=tool["url"], digest=tool["sha256"], algorithm="sha256")

            context = {
                "task": {"label": "toolchain-linux64-node-24"},
                "user_value": "toolchain-linux64-node",
                "artifact_name": tool["artifact"],
                "optimization": {"index-search": []},
                "find_task_from_index": no_index,
                "ArtifactRecord": record,
                "os": SimpleNamespace(environ=environ),
                "json": json,
            }
            exec(snippet, context)
            self.assertEqual(fetched, [(tool["task_id"], tool["artifact"])])
            for key, value, error in (
                ("ARFOX_STABLE_RUN", "true", "forbidden"),
                ("MOZILLA_CENTRAL_REV", "c" * 40, "exact overlay source"),
            ):
                with patch.dict(environ, {key: value}), self.assertRaisesRegex(RuntimeError, error):
                    exec(snippet, context)
            context["ArtifactRecord"] = lambda *args: SimpleNamespace(
                url=tool["url"], digest="d" * 64, algorithm="sha256"
            )
            with self.assertRaisesRegex(RuntimeError, "identity/digest mismatch"):
                exec(snippet, context)
            context["task"] = {"label": "toolchain-unreviewed"}
            with self.assertRaisesRegex(RuntimeError, "refusing fallback"):
                exec(snippet, context)
