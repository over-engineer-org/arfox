# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.

import json
from pathlib import Path
import tempfile
import unittest
import zipfile

from build_provenance import (
    apk_abis,
    parse_badging,
    parse_signers,
    public_artifact_url,
    read_downloads,
)

SHA = "a" * 64
REV = "b" * 40
GECKO_URL = "https://firefox-ci-tc.services.mozilla.com/api/queue/v1/task/gecko-task/artifacts/public/build/target.apk"
TOOL_URL = "https://firefox-ci-tc.services.mozilla.com/api/queue/v1/task/tool-task/artifacts/public%2Fbuild%2Ftool.tar.zst"


class BuildProvenanceTest(unittest.TestCase):
    def test_apk_metadata_and_signer_are_parsed(self):
        actual = parse_badging(
            "package: name='org.mozilla.fenix.debug' versionCode='5' versionName='162.0.2'\n"
            "sdkVersion:'26'\ntargetSdkVersion:'36'\n"
        )
        self.assertEqual(actual["package_id"], "org.mozilla.fenix.debug")
        self.assertEqual(actual["version_name"], "162.0.2")
        self.assertEqual(actual["min_sdk"], "26")
        self.assertEqual(parse_signers("Signer #1 certificate SHA-256 digest: " + SHA), [SHA])
        with self.assertRaises(ValueError):
            parse_signers("no signer")
        with self.assertRaises(ValueError):
            parse_badging("not an APK")

    def test_actual_zip_members_not_config_name_identify_native_abi(self):
        with tempfile.TemporaryDirectory() as directory:
            apk = Path(directory) / "fake.apk"
            with zipfile.ZipFile(apk, "w") as archive:
                archive.writestr("lib/arm64-v8a/libxul.so", "test")
                archive.writestr("lib/arm64-v8a/libmozglue.so", "test")
                archive.writestr("res/not-native.so", "test")
            self.assertEqual(apk_abis(apk), ["arm64-v8a"])

    def test_private_or_unexpected_artifact_urls_are_rejected(self):
        self.assertEqual(public_artifact_url(GECKO_URL), GECKO_URL)
        self.assertEqual(public_artifact_url(TOOL_URL), TOOL_URL)
        for url in (
            GECKO_URL + "?token=secret",
            GECKO_URL.replace("https://", "http://"),
            GECKO_URL.replace("/public/", "/private/"),
            TOOL_URL.replace("public%2F", "private%2F"),
            TOOL_URL.replace("build%2F", "%2E%2E%2F"),
            TOOL_URL.replace("%2F", "%252F"),
            GECKO_URL.replace("firefox-ci-tc.services.mozilla.com", "example.com"),
        ):
            with self.subTest(url=url), self.assertRaises(ValueError):
                public_artifact_url(url)

    def test_download_identity_and_source_revision_fail_closed(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            with self.assertRaises(ValueError):
                read_downloads(root, REV)
            toolchains = root / "toolchain-1.json"
            toolchains.write_text(json.dumps({TOOL_URL: {"sha256": SHA}}))
            gecko = root / "gecko-1.json"
            record = {
                "url": GECKO_URL, "task_id": "gecko-task", "sha256": SHA,
                "bytes": 123, "source_revision": REV,
            }
            gecko.write_text(json.dumps(record))
            self.assertEqual(read_downloads(root, REV)["gecko_artifacts"], [record])
            with self.assertRaisesRegex(ValueError, "configured source"):
                read_downloads(root, "c" * 40)
            (root / "toolchain-2.json").write_text(json.dumps({TOOL_URL: {"sha256": "c" * 64}}))
            with self.assertRaisesRegex(ValueError, "changed during"):
                read_downloads(root, REV)
