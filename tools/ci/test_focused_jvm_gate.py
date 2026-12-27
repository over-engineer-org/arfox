"""Execute the exact workflow test gate with a harmless, recording mach fixture."""

import json
import os
from pathlib import Path
import subprocess
import tempfile
import textwrap
import unittest


WORKFLOW = Path(__file__).resolve().parents[2] / ".github/workflows/build.yml"
TASKS = [
    "fenix:testDebugUnitTest",
    ":components:browser-thumbnails:testDebugUnitTest",
    ":components:compose-browser-toolbar:testDebugUnitTest",
    ":components:compose-menu:testDebugUnitTest",
    ":components:browser-engine-gecko:testDebugUnitTest",
]
MACH_FIXTURE = """#!/usr/bin/env python3
import json
import os
from pathlib import Path
import sys

with Path(os.environ["ARFOX_FOCUSED_TEST_LOG"]).open("a") as log:
    log.write(json.dumps(sys.argv[1:]) + "\\n")
failures = json.loads(os.environ["ARFOX_FOCUSED_TEST_EXIT_CODES"])
raise SystemExit(failures.get(sys.argv[2], 0))
"""


def focused_test_script():
    # Extract the real block from the checked-in workflow with no YAML dependency.
    start = "      - name: Run focused Arfox JVM regression tests\n"
    tail = WORKFLOW.read_text().split(start, 1)[1]
    step = tail.split("\n      - name: ", 1)[0]
    return textwrap.dedent(step.split("        run: |\n", 1)[1])


class FocusedJvmGateTests(unittest.TestCase):
    def run_gate(self, failures):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            mach = root / "mach"
            mach.write_text(MACH_FIXTURE)
            mach.chmod(0o700)
            log = root / "commands.jsonl"
            result = subprocess.run(
                ["bash", "-e", "-o", "pipefail", "-c", focused_test_script()],
                cwd=root,
                env={
                    **os.environ,
                    "ARFOX_FOCUSED_TEST_LOG": str(log),
                    "ARFOX_FOCUSED_TEST_EXIT_CODES": json.dumps(failures),
                },
                text=True,
                capture_output=True,
                check=False,
            )
            commands = [json.loads(line) for line in log.read_text().splitlines()]
            self.assertEqual(TASKS, [command[1] for command in commands])
            for command in commands:
                self.assertEqual("gradle", command[0])
                filters = command[2:]
                self.assertGreaterEqual(len(filters), 2)
                self.assertEqual(0, len(filters) % 2)
                self.assertTrue(all(flag == "--tests" for flag in filters[::2]))
                self.assertTrue(all(filters[1::2]))
            return result

    def test_all_success_is_required_for_green_gate(self):
        result = self.run_gate({})
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertNotIn("::error::", result.stdout)

    def test_first_failure_does_not_skip_other_suites_or_make_gate_green(self):
        result = self.run_gate({TASKS[0]: 17})
        self.assertNotEqual(0, result.returncode)
        self.assertIn(f"{TASKS[0]} failed (exit 17)", result.stdout)

    def test_multiple_failures_are_reported_and_all_suites_still_run(self):
        result = self.run_gate({TASKS[1]: 9, TASKS[3]: 11, TASKS[4]: 19})
        self.assertNotEqual(0, result.returncode)
        for task, status in ((TASKS[1], 9), (TASKS[3], 11), (TASKS[4], 19)):
            self.assertIn(f"{task} failed (exit {status})", result.stdout)

    def test_last_failure_blocks_canonical_gate(self):
        result = self.run_gate({TASKS[-1]: 7})
        self.assertNotEqual(0, result.returncode)
        self.assertIn("canonical APK upload is blocked", result.stdout)


if __name__ == "__main__":
    unittest.main()
