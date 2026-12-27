# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.

import json
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import runner_resources


class RunnerResourcesTests(unittest.TestCase):
    def test_numeric_sample_aggregates_only_java_rss_and_current_v2_cgroup(self):
        with tempfile.TemporaryDirectory() as root:
            root = Path(root)
            proc = root / "proc"
            cgroups = root / "cgroups"
            (proc / "self").mkdir(parents=True)
            (proc / "self/cgroup").write_text("0::/runner/job\n")
            (proc / "meminfo").write_text(
                "MemTotal: 8192000 kB\nMemAvailable: 819200 kB\n"
                "SwapFree: 0 kB\nUnrelated: deliberately-not-logged\n"
            )
            for number, name, rss in (("10", "java", 111), ("20", "java", 222), ("30", "other", 999)):
                (proc / number).mkdir()
                (proc / number / "comm").write_text(name + "\n")
                (proc / number / "status").write_text(f"VmRSS: {rss} kB\nName: identity-not-logged\n")
                (proc / number / "cmdline").write_text("secret-command-not-logged")
                (proc / number / "environ").write_text("secret-environment-not-logged")
            group = cgroups / "runner/job"
            group.mkdir(parents=True)
            (group / "memory.current").write_text("7000000\n")
            (group / "memory.max").write_text("max\n")
            (group / "memory.events").write_text("oom 2\noom_kill 1\ncustom 999\n")
            result = runner_resources.sample(proc, cgroups)
            self.assertEqual(819200, result["host_memory_kib"]["MemAvailable"])
            self.assertEqual({"processes_with_rss": 2, "rss_sum_kib": 333}, result["java"])
            self.assertEqual(
                {"memory_current_bytes": 7000000, "memory_max_bytes": "max",
                 "memory_events": {"oom": 2, "oom_kill": 1}},
                result["cgroup_v2"],
            )
            self.assertNotIn("not-logged", json.dumps(result))

    def test_missing_and_invalid_files_do_not_invent_values(self):
        with tempfile.TemporaryDirectory() as root:
            root = Path(root)
            (root / "proc/self").mkdir(parents=True)
            (root / "proc/self/cgroup").write_text("0::/../outside\n")
            (root / "proc/meminfo").write_text("MemTotal: invalid\nMemAvailable: 42 kB\n")
            result = runner_resources.sample(root / "proc", root / "cgroups")
            self.assertEqual({"MemAvailable": 42}, result["host_memory_kib"])
            self.assertNotIn("cgroup_v2", result)
            self.assertEqual({"processes_with_rss": 0, "rss_sum_kib": 0}, result["java"])

    def test_monitor_exits_when_own_parent_is_gone(self):
        with patch.object(runner_resources.os, "getppid", return_value=222), \
                patch.object(runner_resources, "sample") as sample:
            runner_resources.monitor(111)
            sample.assert_not_called()

    def test_monitor_stops_after_time_limit(self):
        with patch.object(runner_resources.os, "getppid", return_value=111), \
                patch.object(runner_resources.time, "monotonic", side_effect=[0, 1800]), \
                patch.object(runner_resources, "sample") as sample:
            runner_resources.monitor(111)
            sample.assert_not_called()


if __name__ == "__main__":
    unittest.main()
