"""End-to-end tests of the actual CI rebase script, using only disposable local Git repositories."""
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

SCRIPT = Path(__file__).with_name("apply_stable_overlay.sh")
STABLE_VERSION = "162.0.2"
TAG = "FIREFOX_162_0_2_RELEASE"
BASE_UI = "base visual\n\n\n\n\n\nold upstream behavior\n"
ARFOX_UI = BASE_UI.replace("base visual", "Arfox visual")
STABLE_UI = BASE_UI.replace("old upstream behavior", "new security behavior")


def git(cwd, *args):
    return subprocess.run(["git", "-C", str(cwd), *args], check=True, text=True, capture_output=True).stdout.strip()


class StableOverlayTest(unittest.TestCase):
    def fixture(self, conflict=False):
        temporary = tempfile.TemporaryDirectory()
        self.addCleanup(temporary.cleanup)
        root = Path(temporary.name)
        upstream = root / "upstream"
        upstream.mkdir()
        android = upstream / "mobile" / "android"
        android.mkdir(parents=True)
        git(upstream, "init", "-b", "base")
        git(upstream, "config", "user.name", "CI fixture")
        git(upstream, "config", "user.email", "ci@example.invalid")
        (android / "version.txt").write_text("164.0a1\n")
        (android / "ui.kt").write_text(BASE_UI)
        git(upstream, "add", ".")
        git(upstream, "commit", "-m", "Imported base")
        base = git(upstream, "rev-parse", "HEAD")

        git(upstream, "checkout", "-b", "stable")
        (android / "version.txt").write_text(STABLE_VERSION + "\n")
        stable_ui = STABLE_UI.replace("base visual", "stable visual") if conflict else STABLE_UI
        (android / "ui.kt").write_text(stable_ui)
        git(upstream, "add", ".")
        git(upstream, "commit", "-m", "Stable source")
        git(upstream, "tag", TAG)
        target = git(upstream, "rev-parse", "HEAD")

        checkout = root / "checkout"
        git(root, "clone", "--no-tags", "--depth=1", "-b", "base", upstream.as_uri(), str(checkout))
        (checkout / "mobile/android/ui.kt").write_text(ARFOX_UI)
        env_file = root / "environment"
        env = {
            **os.environ,
            "ARFOX_OVERLAY_BASE": base,
            "ARFOX_TARGET_SHA": target,
            "ARFOX_STABLE_TAG": TAG,
            "ARFOX_STABLE_VERSION": STABLE_VERSION,
            "GITHUB_ENV": str(env_file),
            "GITHUB_WORKSPACE": str(root),
            "RUNNER_TEMP": str(root),
        }
        return checkout, root, env

    def run_overlay(self, checkout, env):
        return subprocess.run(["bash", str(SCRIPT)], cwd=checkout, env=env, text=True, capture_output=True)

    def test_stable_changes_preserved_and_candidate_patch_emitted(self):
        checkout, root, env = self.fixture()
        result = self.run_overlay(checkout, env)
        self.assertEqual(result.returncode, 0, msg=result.stdout + result.stderr)
        self.assertEqual((checkout / "mobile/android/ui.kt").read_text(), STABLE_UI.replace("base visual", "Arfox visual"))
        self.assertEqual((checkout / "mobile/android/version.txt").read_text(), STABLE_VERSION + "\n")
        self.assertEqual(git(checkout, "rev-parse", "HEAD"), env["ARFOX_TARGET_SHA"])
        self.assertIn("MOZILLA_CENTRAL_REV=" + env["ARFOX_TARGET_SHA"], (root / "environment").read_text())
        self.assertTrue((root / "arfox-overlay-on-stable.patch").is_file())

    def test_conflict_does_not_produce_candidate(self):
        checkout, root, env = self.fixture(conflict=True)
        result = self.run_overlay(checkout, env)
        self.assertNotEqual(result.returncode, 0)
        self.assertTrue(git(checkout, "ls-files", "-u"))
        self.assertFalse((root / "arfox-overlay-on-stable.patch").exists())

    def test_moved_tag_stops_before_checkout(self):
        checkout, root, env = self.fixture()
        env["ARFOX_TARGET_SHA"] = env["ARFOX_OVERLAY_BASE"]
        result = self.run_overlay(checkout, env)
        self.assertNotEqual(result.returncode, 0)
        self.assertFalse((root / "arfox-overlay-on-stable.patch").exists())
        self.assertEqual(git(checkout, "rev-parse", "HEAD"), env["ARFOX_OVERLAY_BASE"])
