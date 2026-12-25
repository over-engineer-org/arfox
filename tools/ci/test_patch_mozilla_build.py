# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.

import textwrap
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
            "find_task_from_index": fake_lookup,
        }
        exec(lookup, context)
        self.assertEqual(seen, ["cache.tool.hash.deadbeef"])
        self.assertEqual(context["task_id"], "exact-task")
        context["optimization"] = {"index-search": ["cache.tool.latest"]}
        with self.assertRaisesRegex(RuntimeError, "refusing fallback"):
            exec(lookup, context)
        self.assertEqual(seen, ["cache.tool.hash.deadbeef"])
