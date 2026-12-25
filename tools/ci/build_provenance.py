# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.

"""Verify and record the identities of the actual APK and Mozilla inputs from this CI run."""

import argparse
import hashlib
import json
import os
import re
import subprocess
import zipfile
from pathlib import Path
from urllib.parse import unquote, urlsplit

from toolchain_lock import read_lock

SHA256 = re.compile(r"[0-9a-f]{64}\Z")
COMMIT = re.compile(r"[0-9a-f]{40}\Z")
GECKO_HOST = "firefox-ci-tc.services.mozilla.com"
TOOLTOOL_HOST = "tooltool.mozilla-releng.net"


def sha256_file(path):
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(block)
    return digest.hexdigest()


def require(condition, message):
    if not condition:
        raise ValueError(message)


def command(*args):
    result = subprocess.run(
        [str(arg) for arg in args], check=True, capture_output=True, text=True, timeout=120,
    )
    return result.stdout + result.stderr


def public_artifact_url(url):
    parts = urlsplit(url)
    require(
        parts.scheme == "https" and not parts.username and not parts.password
        and not parts.query and not parts.fragment,
        "Artifact provenance must be a public HTTPS URL without credentials or tokens",
    )
    if parts.netloc == GECKO_HOST:
        # Taskcluster's queue client percent-encodes the artifact name (including slashes).
        # Preserve the original identity in the manifest, but validate the decoded path.
        path = unquote(parts.path, errors="strict").split("/")
        require(path[:5] == ["", "api", "queue", "v1", "task"] and len(path) >= 9
                and path[6:8] == ["artifacts", "public"]
                and all(segment not in ("", ".", "..") and "%" not in segment
                        and "\\" not in segment and "\x00" not in segment for segment in path[5:]),
                "Invalid public Taskcluster artifact path")
    else:
        require(parts.netloc == TOOLTOOL_HOST and parts.path.startswith(("/sha256/", "/sha512/")),
                "Unexpected artifact provenance host")
    return url


def read_downloads(directory, revision):
    toolchains = {}
    gecko = {}
    for path in sorted(directory.glob("toolchain-*.json")):
        data = json.loads(path.read_text())
        for url, entry in data.items():
            public_artifact_url(url)
            require(SHA256.fullmatch(entry["sha256"]), "Missing toolchain SHA-256")
            previous = toolchains.setdefault(url, entry["sha256"])
            require(previous == entry["sha256"], "Toolchain bytes changed during the build")
    for path in sorted(directory.glob("gecko-*.json")):
        entry = json.loads(path.read_text())
        url = public_artifact_url(entry["url"])
        parts = unquote(urlsplit(url).path, errors="strict").split("/")
        require(urlsplit(url).netloc == GECKO_HOST and parts[5] == entry["task_id"], "Invalid Gecko task identity")
        require(entry["source_revision"] == revision, "Gecko archive did not match configured source")
        require(SHA256.fullmatch(entry["sha256"]) and entry["bytes"] > 0, "Invalid Gecko archive digest/size")
        previous = gecko.setdefault(url, entry)
        require(previous == entry, "Gecko archive changed during the build")
    require(bool(toolchains), "No actual Mozilla toolchain download manifests")
    require(bool(gecko), "No actual Gecko archive identity recorded")
    return {
        "toolchains": [{"url": url, "sha256": digest} for url, digest in sorted(toolchains.items())],
        "gecko_artifacts": [entry for _, entry in sorted(gecko.items())],
    }


def parse_badging(output):
    package = re.search(r"^package: name='([^']+)' versionCode='([^']+)' versionName='([^']*)'", output, re.M)
    require(package, "Could not read APK package/version metadata")
    sdk = re.search(r"^sdkVersion:'([^']+)'", output, re.M)
    target = re.search(r"^targetSdkVersion:'([^']+)'", output, re.M)
    require(sdk and target, "Missing SDK level in APK metadata")
    return {
        "package_id": package[1],
        "version_code": package[2],
        "version_name": package[3],
        "min_sdk": sdk[1],
        "target_sdk": target[1],
    }


def parse_signers(output):
    signers = sorted({
        match.lower().replace(":", "")
        for match in re.findall(r"certificate SHA-256 digest:\s*([0-9A-Fa-f:]+)", output)
    })
    require(signers and all(SHA256.fullmatch(digest) for digest in signers),
            "Missing or invalid APK signing certificate SHA-256")
    return signers


def apk_abis(apk):
    with zipfile.ZipFile(apk) as archive:
        return sorted({
            parts[1]
            for name in archive.namelist()
            if len(parts := name.split("/")) >= 3 and parts[0] == "lib" and name.endswith(".so")
        })


def verify_apk(apk, object_root, tools, expected_abi):
    require(apk.is_file(), "APK not found")
    abis = apk_abis(apk)
    require(expected_abi in abis, f"APK lacks expected native ABI {expected_abi}: {abis}")
    metadata = parse_badging(command(tools / "aapt2", "dump", "badging", apk))
    certs = parse_signers(command(tools / "apksigner", "verify", "--verbose", "--print-certs", apk))
    return {
        "path": str(apk.relative_to(object_root)),
        "bytes": apk.stat().st_size,
        "sha256": sha256_file(apk),
        **metadata,
        "native_abis": abis,
        "signer_certificate_sha256": certs,
    }


def sdk_inventory(sdk):
    packages = {}
    for category in ("build-tools", "platforms", "platform-tools", "cmdline-tools"):
        directory = sdk / category
        if not directory.is_dir():
            continue
        properties = [directory / "source.properties"] + sorted(directory.glob("*/source.properties"))
        for source in properties:
            if source.is_file():
                values = {}
                for line in source.read_text(errors="strict").splitlines():
                    key, separator, value = line.partition("=")
                    if separator and key.strip() in ("Pkg.Revision", "AndroidVersion.ApiLevel"):
                        values[key.strip()] = value.strip()
                if values:
                    packages[str(source.parent.relative_to(sdk))] = values
    return packages


def configured_android_tools(environment):
    substitutions = environment["substs"]
    sdk = Path(substitutions["ANDROID_SDK_ROOT"])
    version = substitutions["ANDROID_BUILD_TOOLS_VERSION"]
    require(isinstance(version, str) and re.fullmatch(r"[0-9]+(?:\.[0-9]+){1,3}", version),
            "Unexpected configured Android build-tools version")
    tools = sdk / "build-tools" / version
    require((tools / "aapt2").is_file() and (tools / "apksigner").is_file(),
            "Configured Android build-tools are not installed")
    packages = sdk_inventory(sdk)
    require(packages.get(f"build-tools/{version}", {}).get("Pkg.Revision") == version,
            "Installed Android build-tools metadata does not match configuration")
    return tools, version, packages, substitutions


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, required=True)
    parser.add_argument("--fork", type=Path, required=True)
    parser.add_argument("--mach-environment", type=Path, required=True)
    parser.add_argument("--downloads", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    source = args.source.resolve()
    fork = args.fork.resolve()
    revision = os.environ["MOZILLA_CENTRAL_REV"]
    base = os.environ["ARFOX_OVERLAY_BASE"]
    fork_commit = os.environ["GITHUB_SHA"]
    require(all(COMMIT.fullmatch(sha) for sha in (revision, base, fork_commit)), "Invalid immutable source ID")
    require(command("git", "-C", source, "rev-parse", "HEAD").strip() == revision, "Unexpected Mozilla checkout")
    require(command("git", "-C", fork, "rev-parse", "HEAD").strip() == fork_commit, "Unexpected fork checkout")
    require(os.environ["MOZ_ARTIFACT_REVISION"] == revision, "Gecko target revision mismatch")
    android_version = (source / "mobile/android/version.txt").read_text().strip()
    stable = os.environ["ARFOX_STABLE_RUN"] == "true"
    if stable:
        require(revision == os.environ["ARFOX_TARGET_SHA"] and android_version == os.environ["ARFOX_STABLE_VERSION"],
                "Stable candidate did not build the selected version")
        require(os.environ["ARFOX_STABLE_TAG"] == "FIREFOX_" + android_version.replace(".", "_") + "_RELEASE",
                "Stable tag mismatch")
    else:
        require(revision == base, "Pinned build drifted from the imported source base")
    environment = json.loads(args.mach_environment.read_text())
    tools, build_tools_version, sdk_packages, substitutions = configured_android_tools(environment)
    object_root = Path(environment["topobjdir"]).resolve()
    require(object_root.is_relative_to(source), "Unexpected object directory")
    apks = sorted(object_root.glob("gradle/build/mobile/android/fenix/app/outputs/apk/debug/*.apk"))
    require(apks, "No debug APK in the configured object directory")
    dependency_files = ["gradle/libs.versions.toml",
                        "mobile/android/android-components/gradle/wrapper/gradle-wrapper.properties"]
    verified = {}
    for relative in dependency_files:
        candidate = source / relative
        require(candidate.is_file(), f"Missing dependency metadata {relative}")
        verified[relative] = sha256_file(candidate)
    downloads = read_downloads(args.downloads, revision)
    lock_path = os.environ.get("ARFOX_PINNED_TOOLCHAIN_LOCK")
    lock_sha256 = None
    if stable:
        require(lock_path is None, "Pinned toolchain lock must not be reused in stable mode")
    else:
        require(lock_path is not None, "Missing reviewed toolchain lock")
        locked = read_lock(Path(lock_path), revision)
        actual = {entry["url"]: entry["sha256"] for entry in downloads["toolchains"]}
        for label, entry in locked.items():
            require(actual.get(entry["url"]) == entry["sha256"],
                    f"Missing exact downloaded toolchain provenance for {label}")
        lock_sha256 = sha256_file(Path(lock_path))
    manifest = {
        "kind": "stable-candidate" if stable else "pinned-debug",
        "fork_commit": fork_commit,
        "overlay_base": base,
        "upstream_commit": revision,
        "android_version": android_version,
        "stable_tag": os.environ.get("ARFOX_STABLE_TAG"),
        "expected_native_abi": os.environ["ARFOX_EXPECTED_ABI"],
        "android_build_tools": build_tools_version,
        "android_sdk_packages": sdk_packages,
        "java_version": command(substitutions["JAVA"], "-version").strip(),
        "dependency_file_sha256": verified,
        "toolchain_selection": "hash-index" if stable else "reviewed-source-lock",
        "pinned_toolchain_lock_sha256": lock_sha256,
        "mozilla_downloads": downloads,
        "files": [verify_apk(apk, object_root, tools, os.environ["ARFOX_EXPECTED_ABI"]) for apk in apks],
    }
    args.output.write_text(json.dumps(manifest, indent=2, sort_keys=True) + "\n")
    print(f"Verified {len(apks)} signed debug APK(s), exact source and actual Mozilla artifact metadata")


if __name__ == "__main__":
    main()
