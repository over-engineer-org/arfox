"""Execute the exact workflow test gate with a harmless, recording mach fixture."""

import json
import os
import shlex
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
    ":components:feature-toolbar:testDebugUnitTest",
    ":components:ui-widgets:testDebugUnitTest",
    ":components:compose-base:testDebugUnitTest",
]
MACH_FIXTURE = """#!/usr/bin/env python3
import json
import os
from pathlib import Path
import sys
import time

ready = Path(os.environ["ARFOX_SAMPLER_READY"])
sampler_failed = os.environ["ARFOX_SAMPLER_FAIL"] == "true"
deadline = time.monotonic() + 3
while not sampler_failed and not ready.exists() and time.monotonic() < deadline:
    time.sleep(0.02)
if not sampler_failed and not ready.exists():
    raise SystemExit("resource sampler fixture did not start")
with Path(os.environ["ARFOX_FOCUSED_TEST_LOG"]).open("a") as log:
    log.write(json.dumps({
        "args": sys.argv[1:],
        "flags": os.environ.get("GRADLE_FLAGS"),
        "max_heap": os.environ.get("MOZ_GRADLE_MAX_HEAP"),
    }) + "\\n")
failures = json.loads(os.environ["ARFOX_FOCUSED_TEST_EXIT_CODES"])
raise SystemExit(failures.get(sys.argv[2], 0))
"""

SAMPLER_FIXTURE = """#!/usr/bin/env python3
import os
from pathlib import Path
import signal
import sys
import time


def stop(*_):
    Path(os.environ["ARFOX_SAMPLER_STOPPED"]).write_text("stopped")
    raise SystemExit(0)


signal.signal(signal.SIGTERM, stop)
if os.environ["ARFOX_SAMPLER_FAIL"] == "true":
    raise SystemExit(19)
assert sys.argv[1] == "--parent-pid" and int(sys.argv[2]) == os.getppid()
Path(os.environ["ARFOX_SAMPLER_READY"]).write_text(str(os.getpid()))
while True:
    time.sleep(0.1)
"""


def focused_test_script():
    # Extract the real block from the checked-in workflow with no YAML dependency.
    start = "      - name: Run focused Arfox JVM regression tests\n"
    tail = WORKFLOW.read_text().split(start, 1)[1]
    step = tail.split("\n      - name: ", 1)[0]
    return textwrap.dedent(step.split("        run: |\n", 1)[1])


class FocusedJvmGateTests(unittest.TestCase):
    def run_gate(self, failures, stable=False, sampler_failed=False, configured_flags=""):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            mach = root / "mach"
            mach.write_text(MACH_FIXTURE)
            mach.chmod(0o700)
            sampler = root / "fork/tools/ci/runner_resources.py"
            sampler.parent.mkdir(parents=True)
            sampler.write_text(SAMPLER_FIXTURE)
            ready = root / "sampler-ready"
            stopped = root / "sampler-stopped"
            log = root / "commands.jsonl"
            (root / "arfox-mach-environment.json").write_text(
                json.dumps({"substs": {"GRADLE_FLAGS": configured_flags}})
            )
            result = subprocess.run(
                ["bash", "-e", "-o", "pipefail", "-c", focused_test_script()],
                cwd=root,
                env={
                    **os.environ,
                    "GITHUB_WORKSPACE": str(root),
                    "RUNNER_TEMP": str(root),
                    "ARFOX_STABLE_RUN": "true" if stable else "false",
                    "MOZ_GRADLE_MAX_HEAP": "3g",
                    "GRADLE_FLAGS": "-Pkotlin.daemon.jvmargs=-Xmx2g --max-workers=2",
                    "ARFOX_SAMPLER_FAIL": "true" if sampler_failed else "false",
                    "ARFOX_SAMPLER_READY": str(ready),
                    "ARFOX_SAMPLER_STOPPED": str(stopped),
                    "ARFOX_FOCUSED_TEST_LOG": str(log),
                    "ARFOX_FOCUSED_TEST_EXIT_CODES": json.dumps(failures),
                },
                text=True,
                capture_output=True,
                check=False,
                timeout=15,
            )
            if not sampler_failed:
                self.assertTrue(ready.is_file(), result.stderr)
                self.assertEqual("stopped", stopped.read_text())
            records = [json.loads(line) for line in log.read_text().splitlines()]
            commands = [record["args"] for record in records]
            for record in records:
                flags = shlex.split(record["flags"])
                self.assertEqual(["-Pkotlin.daemon.jvmargs=-Xmx2g", "--max-workers=2"], flags[:2])
                if stable or configured_flags:
                    self.assertEqual("3g", record["max_heap"])
                    self.assertEqual(2, len(flags))
                else:
                    self.assertEqual("", record["max_heap"])
                    self.assertEqual(3, len(flags))
                    self.assertEqual(
                        "-Dorg.gradle.jvmargs=-Xmx3g -Xms512m -XX:MaxMetaspaceSize=6g "
                        "-XX:+HeapDumpOnOutOfMemoryError -XX:+UseParallelGC -XX:ReservedCodeCacheSize=512m",
                        flags[2],
                    )
            self.assertEqual(TASKS, [command[1] for command in commands])
            for command in commands:
                self.assertEqual("gradle", command[0])
                filters = command[2:]
                self.assertGreaterEqual(len(filters), 2)
                self.assertEqual(0, len(filters) % 2)
                self.assertTrue(all(flag == "--tests" for flag in filters[::2]))
                self.assertTrue(all(filters[1::2]))
            self.assertEqual(
                1, commands[0][3::2].count("org.mozilla.fenix.components.TabCollectionViewObserverTest")
            )
            for selector in (
                "org.mozilla.fenix.gecko.ArfoxGeckoLoggingTest",
                "org.mozilla.fenix.compose.ThumbnailFallbackContentTest",
                "org.mozilla.fenix.compose.ArfoxFaviconCompositionLoadTest",
            ):
                self.assertEqual(1, commands[0][3::2].count(selector))
            self.assertEqual(
                ["gradle", TASKS[-3], "--tests", "mozilla.components.feature.toolbar.ToolbarBehaviorControllerTest"],
                commands[-3],
            )
            self.assertEqual(
                ["gradle", TASKS[-2], "--tests", "mozilla.components.ui.widgets.behavior.ViewYTranslationStrategyTest"],
                commands[-2],
            )
            self.assertEqual(
                [
                    "gradle", TASKS[-1], "--tests",
                    "mozilla.components.compose.base.progressbar.ArfoxAnimatedProgressBarCacheTest",
                ],
                commands[-1],
            )
            return result

    def test_all_success_is_required_for_green_gate(self):
        result = self.run_gate({})
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertNotIn("::error::", result.stdout)

    def test_stable_dispatch_keeps_dynamic_upstream_jvm_options(self):
        result = self.run_gate({}, stable=True)
        self.assertEqual(0, result.returncode, result.stderr)

    def test_configured_gradle_flags_retain_existing_heap_guard(self):
        result = self.run_gate({}, configured_flags="--offline")
        self.assertEqual(0, result.returncode, result.stderr)
        self.assertIn("retaining existing 3g heap guard", result.stdout)

    def test_sampler_failure_does_not_change_hard_gate_result(self):
        self.assertEqual(0, self.run_gate({}, sampler_failed=True).returncode)
        result = self.run_gate({TASKS[1]: 13}, sampler_failed=True)
        self.assertNotEqual(0, result.returncode)
        self.assertIn(f"{TASKS[1]} failed (exit 13)", result.stdout)

    def test_first_failure_does_not_skip_other_suites_or_make_gate_green(self):
        result = self.run_gate({TASKS[0]: 17})
        self.assertNotEqual(0, result.returncode)
        self.assertIn(f"{TASKS[0]} failed (exit 17)", result.stdout)

    def test_multiple_failures_are_reported_and_all_suites_still_run(self):
        result = self.run_gate({TASKS[1]: 9, TASKS[3]: 11, TASKS[4]: 19})
        self.assertNotEqual(0, result.returncode)
        for task, status in ((TASKS[1], 9), (TASKS[3], 11), (TASKS[4], 19)):
            self.assertIn(f"{task} failed (exit {status})", result.stdout)

    def test_feature_toolbar_failure_does_not_skip_ui_widgets_or_make_gate_green(self):
        result = self.run_gate({TASKS[-3]: 23})
        self.assertNotEqual(0, result.returncode)
        self.assertIn(f"{TASKS[-3]} failed (exit 23)", result.stdout)
        self.assertIn("canonical APK upload is blocked", result.stdout)

    def test_ui_widgets_failure_does_not_skip_compose_base_or_make_gate_green(self):
        result = self.run_gate({TASKS[-2]: 7})
        self.assertNotEqual(0, result.returncode)
        self.assertIn(f"{TASKS[-2]} failed (exit 7)", result.stdout)
        self.assertIn("canonical APK upload is blocked", result.stdout)

    def test_last_failure_blocks_canonical_gate(self):
        result = self.run_gate({TASKS[-1]: 7})
        self.assertNotEqual(0, result.returncode)
        self.assertIn("canonical APK upload is blocked", result.stdout)


if __name__ == "__main__":
    unittest.main()
