# This Source Code Form is subject to the terms of the Mozilla Public
# License, v. 2.0. If a copy of the MPL was not distributed with this
# file, You can obtain one at http://mozilla.org/MPL/2.0/.
"""Apply narrow CI-only build-policy/provenance adaptations to the exact Mozilla checkout."""

import argparse
from pathlib import Path


def replace_one(text, old, new, reason):
    if text.count(old) != 1:
        raise ValueError(f"Cannot safely patch {reason}; upstream code changed")
    return text.replace(old, new, 1)


def patch_bootstrap(text):
    old = "\n".join([
        "        android.ensure_android(",
        '            "linux",',
        "            os_arch,",
        "            artifact_mode=artifact_mode,",
        "            no_interactive=self.no_interactive,",
        "            avd_manifest_path=android.AVD_MANIFEST_X86_64,",
        "        )",
        "",
    ])
    new = "\n".join([
        "        # CI APK builds do not need emulator system images or AVDs.",
        "        original_get_avd_manifest = android.get_avd_manifest",
        "        android.get_avd_manifest = lambda _: None",
        "        packages = android.get_android_packages(android.AndroidPackageList.ALL)",
        '        packages.discard("emulator")',
        "        try:",
        "            android.ensure_android(",
        '                "linux",',
        "                os_arch,",
        "                packages=packages,",
        "                artifact_mode=artifact_mode,",
        "                no_interactive=self.no_interactive,",
        "            )",
        "        finally:",
        "            android.get_avd_manifest = original_get_avd_manifest",
        "",
    ])
    text = replace_one(text, old, new, "Android bootstrap SDK installation")
    return replace_one(
        text,
        "        self.install_toolchain_artifact(android.X86_64_ANDROID_AVD)\n",
        "        # CI builds do not need the emulator AVD toolchain.\n",
        "Android bootstrap AVD",
    )


def patch_toolchains(text):
    old = (
        '    params = {"level": os.environ.get("MOZ_SCM_LEVEL", "3"), '
        '"files_changed": []}\n'
    )
    new = (
        '    params = {\n'
        '        "level": os.environ.get("MOZ_SCM_LEVEL", "3"),\n'
        '        "files_changed": [],\n'
        '        "repository_type": "git",\n'
        '        "head_repository": "https://github.com/mozilla-firefox/firefox",\n'
        '        "base_repository": "https://github.com/mozilla-firefox/firefox",\n'
        '        "head_rev": os.environ["MOZILLA_CENTRAL_REV"],\n'
        "    }\n"
    )
    text = replace_one(text, old, new, "toolchain taskgraph parameters")
    return replace_one(
        text,
        '    env_vars=["TASKCLUSTER_ROOT_URL", "MOZ_SCM_LEVEL"],',
        '    env_vars=["TASKCLUSTER_ROOT_URL", "MOZ_SCM_LEVEL", "MOZILLA_CENTRAL_REV"],',
        "toolchain taskgraph revision cache key",
    )


def patch_artifact_commands(text):
    # Use Mozilla's actual artifact-manifest facility for each bootstrap toolchain download.
    text = replace_one(
        text,
        "    start = time.monotonic()\n    command_context._set_log_level(verbose)",
        '''    provenance_dir = os.environ.get("ARFOX_DOWNLOAD_PROVENANCE")
    if provenance_dir and artifact_manifest is None:
        artifact_manifest = os.path.join(provenance_dir, f"toolchain-{os.getpid()}-{time.time_ns()}.json")
    start = time.monotonic()
    command_context._set_log_level(verbose)''',
        "toolchain artifact manifest",
    )
    # Local toolchain taskgraph hashes for the imported source may not be indexed.
    # Pinned mode uses only reviewed immutable task IDs and digests for that exact source.
    # Stable and other unknown tools still require their own computed hash index.
    text = replace_one(
        text,
        '            task_id = find_task_from_index(optimization.get("index-search", []))',
        '''            hash_indexes = [
                index for index in optimization.get("index-search", [])
                if isinstance(index, str) and ".hash." in index and not index.endswith(".latest")
            ]
            locked_tool = None
            lock_path = os.environ.get("ARFOX_PINNED_TOOLCHAIN_LOCK")
            if lock_path:
                if os.environ.get("ARFOX_STABLE_RUN") != "false":
                    raise RuntimeError("Pinned toolchain lock is forbidden for a stable candidate")
                with open(lock_path, encoding="utf-8") as stream:
                    lock = json.load(stream)
                if (
                    lock.get("schema") != 1
                    or lock["source_revision"] != os.environ["MOZILLA_CENTRAL_REV"]
                    or lock["source_revision"] != os.environ["ARFOX_OVERLAY_BASE"]
                ):
                    raise RuntimeError("Toolchain lock does not match this exact overlay source")
                locked_tool = lock["toolchains"].get(task["label"])
            if locked_tool is not None:
                if artifact_name != locked_tool["artifact"]:
                    raise RuntimeError("Locked toolchain artifact name changed")
                task_id = locked_tool["task_id"]
            else:
                if not hash_indexes:
                    raise RuntimeError(f"No immutable hash index for toolchain {user_value}; refusing fallback")
                task_id = find_task_from_index(hash_indexes)''',
        "immutable toolchain lookup",
    )
    return replace_one(
        text,
        "            record = ArtifactRecord(task_id, artifact_name)\n            record.unpack",
        '''            record = ArtifactRecord(task_id, artifact_name)
            if not record.digest or not record.algorithm:
                raise RuntimeError(f"No chain-of-trust digest for toolchain {artifact_name}")
            if locked_tool is not None and (
                record.url != locked_tool["url"]
                or record.algorithm != "sha256"
                or record.digest != locked_tool["sha256"]
            ):
                raise RuntimeError(f"Immutable toolchain identity/digest mismatch for {artifact_name}")
            record.unpack''',
        "toolchain chain-of-trust digest gate",
    )


def patch_gecko_artifacts(text):
    text = replace_one(
        text,
        "    def find_pushhead_artifacts(self, task_cache, job, tree, pushhead):\n        try:",
        '''    def find_pushhead_artifacts(self, task_cache, job, tree, pushhead):
        if os.environ.get("ARFOX_DOWNLOAD_PROVENANCE"):
            expected = os.environ["MOZ_ARTIFACT_REVISION"]
            if pushhead != expected or expected != os.environ["MOZILLA_CENTRAL_REV"]:
                raise RuntimeError("Refusing Gecko artifact from a different source revision")
        try:''',
        "exact Gecko revision gate",
    )
    return replace_one(
        text,
        '        return self._artifact_cache.fetch(url)\n\n    def install_from_files',
        '''        filename = self._artifact_cache.fetch(url)
        provenance_dir = os.environ.get("ARFOX_DOWNLOAD_PROVENANCE")
        if provenance_dir:
            import hashlib
            import json

            parsed = urlparse(url)
            parts = parsed.path.split("/")
            if (
                parsed.scheme != "https"
                or parsed.netloc != "firefox-ci-tc.services.mozilla.com"
                or parsed.query or parsed.fragment
                or parts[:5] != ["", "api", "queue", "v1", "task"]
                or len(parts) < 9 or parts[6:8] != ["artifacts", "public"]
            ):
                raise RuntimeError("Unexpected Gecko artifact URL")
            digest = hashlib.sha256()
            with open(filename, "rb") as stream:
                for chunk in iter(lambda: stream.read(1024 * 1024), b""):
                    digest.update(chunk)
            record = {
                "url": url,
                "task_id": parts[5],
                "sha256": digest.hexdigest(),
                "bytes": os.path.getsize(filename),
                "source_revision": os.environ["MOZ_ARTIFACT_REVISION"],
            }
            name = "gecko-" + hashlib.sha256(url.encode("utf-8")).hexdigest() + ".json"
            # Thread-safe per-URL write; a failed/interrupted download cannot publish a manifest.
            with tempfile.NamedTemporaryFile(mode="w", dir=provenance_dir, delete=False) as manifest:
                json.dump(record, manifest, sort_keys=True)
                temporary_name = manifest.name
            os.replace(temporary_name, os.path.join(provenance_dir, name))
        return filename

    def install_from_files''',
        "Gecko artifact identity and digest",
    )


PATCHES = {
    "python/mozboot/mozboot/linux_common.py": patch_bootstrap,
    "python/mozbuild/mozbuild/toolchains.py": patch_toolchains,
    "python/mozbuild/mozbuild/artifact_commands.py": patch_artifact_commands,
    "python/mozbuild/mozbuild/artifacts.py": patch_gecko_artifacts,
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("source", type=Path)
    args = parser.parse_args()
    # Validate every transformation before writing any file.
    outputs = {
        args.source / name: patch((args.source / name).read_text(encoding="utf-8"))
        for name, patch in PATCHES.items()
    }
    for path, output in outputs.items():
        compile(output, str(path), "exec")
    for path, output in outputs.items():
        path.write_text(output, encoding="utf-8")
        print(f"Applied CI policy to {path.relative_to(args.source)}")


if __name__ == "__main__":
    main()
