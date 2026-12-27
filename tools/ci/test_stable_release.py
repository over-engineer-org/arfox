import unittest

from stable_release import resolve_tag, stable_version

TAG = "FIREFOX_162_0_2_RELEASE"
REF = "refs/tags/" + TAG
SHA = "a" * 40
PEELED = "b" * 40


class StableReleaseTest(unittest.TestCase):
    def test_only_android_stable_field_is_used(self):
        self.assertEqual(
            stable_version({"version": "162.0.2", "beta_version": "163.0b7", "nightly_version": "164.0a1"}),
            "162.0.2",
        )

    def test_unstable_or_injected_versions_refused(self):
        for version in ("162.0b1", "162.0a1", "162.0esr", "162.0.2\nX=1", None, ""):
            with self.subTest(version=version), self.assertRaises(ValueError):
                stable_version({"version": version})

    def test_expected_release_must_match_feed(self):
        with self.assertRaises(ValueError):
            stable_version({"version": "162.0.2"}, expected="162.0.1")

    def test_lightweight_and_annotated_tags(self):
        self.assertEqual(resolve_tag(f"{SHA}\t{REF}\n", TAG), SHA)
        self.assertEqual(resolve_tag(f"{SHA}\t{REF}\n{PEELED}\t{REF}^{{}}\n", TAG), PEELED)

    def test_missing_duplicate_and_wrong_tags_fail_closed(self):
        for output in ("", f"{SHA}\trefs/tags/FIREFOX_OTHER_RELEASE", f"{SHA}\t{REF}\n{PEELED}\t{REF}", f"{PEELED}\t{REF}^{{}}"):
            with self.subTest(output=output), self.assertRaises(ValueError):
                resolve_tag(output, TAG)


if __name__ == "__main__":
    unittest.main()
