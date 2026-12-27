# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.

"""Check the bounded build policy without weakening the focused JVM success gate."""

import re
from pathlib import Path
import unittest


WORKFLOW = Path(__file__).resolve().parents[2] / ".github/workflows/build.yml"
JOB_TIMEOUT_MINUTES = 75
FOCUSED_STEP = "Run focused Arfox JVM regression tests"
POST_ASSEMBLY_TIMEOUTS = {
    "Record configured Android tools before tests": 3,
    "Verify test-pending APK identity and provenance": 5,
    "Upload test-pending APK (diagnostics only)": 5,
    FOCUSED_STEP: 30,
    "Record configured Android tools": 3,
    "Verify build identity and generate APK provenance": 5,
    "Upload APK": 5,
    "Upload reviewed stable overlay candidate": 5,
}


class WorkflowTimeoutTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        text = WORKFLOW.read_text()
        header, step_text = text.split("\n    steps:\n", 1)
        cls.header = header
        cls.steps = {}
        for name, body in re.findall(
            r"^      - name: ([^\n]+)\n(.*?)(?=^      - name: |\Z)",
            step_text,
            flags=re.M | re.S,
        ):
            if name in cls.steps:
                raise AssertionError(f"Duplicate workflow step: {name}")
            cls.steps[name] = body

    def test_overall_job_timeout_is_exact_positive_integer(self):
        values = re.findall(r"^    timeout-minutes: (\d+)$", self.header, re.M)
        self.assertEqual([str(JOB_TIMEOUT_MINUTES)], values)
        self.assertGreater(JOB_TIMEOUT_MINUTES, POST_ASSEMBLY_TIMEOUTS[FOCUSED_STEP])

    def test_every_post_assembly_step_is_explicitly_bounded(self):
        names = list(self.steps)
        build = names.index("Build Fenix debug APK")
        self.assertEqual(list(POST_ASSEMBLY_TIMEOUTS), names[build + 1 :])
        for name, limit in POST_ASSEMBLY_TIMEOUTS.items():
            with self.subTest(step=name):
                actual = re.findall(r"^        timeout-minutes: (\d+)$", self.steps[name], re.M)
                self.assertEqual([str(limit)], actual)
                self.assertTrue(0 < limit <= JOB_TIMEOUT_MINUTES)

    def test_diagnostics_only_for_pinned_and_no_success_bypass(self):
        self.assertNotRegex(self.header, r"(?m)^    continue-on-error:")
        pending_names = list(POST_ASSEMBLY_TIMEOUTS)[:3]
        for name in pending_names:
            self.assertEqual(
                ["env.ARFOX_STABLE_RUN != 'true'"],
                re.findall(r"^        if: (.+)$", self.steps[name], re.M),
            )
        for name in (
            FOCUSED_STEP,
            "Record configured Android tools",
            "Verify build identity and generate APK provenance",
            "Upload APK",
        ):
            with self.subTest(step=name):
                self.assertNotRegex(self.steps[name], r"(?m)^        if:")
        self.assertEqual(
            ["env.ARFOX_STABLE_RUN == 'true'"],
            re.findall(r"^        if: (.+)$", self.steps["Upload reviewed stable overlay candidate"], re.M),
        )
        for name, body in self.steps.items():
            with self.subTest(step=name):
                self.assertNotRegex(body, r"(?m)^        (?:continue-on-error|background):")
        self.assertIn('exit "$test_status"', self.steps[FOCUSED_STEP])

    def test_checkpoint_remains_before_hard_gate_and_canonical_upload_after(self):
        names = list(self.steps)
        pending = names.index("Upload test-pending APK (diagnostics only)")
        gate = names.index(FOCUSED_STEP)
        provenance = names.index("Verify build identity and generate APK provenance")
        canonical = names.index("Upload APK")
        self.assertLess(pending, gate)
        self.assertLess(gate, provenance)
        self.assertLess(provenance, canonical)
        pending_step = self.steps["Upload test-pending APK (diagnostics only)"]
        canonical_step = self.steps["Upload APK"]
        self.assertIn("name: ${{ env.ARFOX_APK_ARTIFACT_NAME }}-test-pending", pending_step)
        self.assertIn("${{ steps.pending_apk_provenance.outputs.apk_path }}", pending_step)
        self.assertIn("test-pending-build-provenance.json", pending_step)
        self.assertIn("retention-days: 1", pending_step)
        self.assertIn("name: ${{ env.ARFOX_APK_ARTIFACT_NAME }}\n", canonical_step)
        self.assertIn("${{ steps.apk_provenance.outputs.apk_path }}", canonical_step)
        self.assertIn("build-provenance.json", canonical_step)
        self.assertNotIn("test-pending", canonical_step)
        self.assertIn("tools/ci/verify_checkpoint.py", self.steps["Verify build identity and generate APK provenance"])


if __name__ == "__main__":
    unittest.main()
