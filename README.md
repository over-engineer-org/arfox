# ARFOX for Android

ARFOX is an Android browser fork based on Firefox for Android (Fenix). It uses **GeckoView** for web content and **Mozilla Android Components** for browser state and actions. Its phone interface takes visual cues from Ardia; this is not Ardia's Chromium engine, account system or tab model. ARFOX is an independent project, not affiliated with or endorsed by Mozilla or Ardia.

## Run the debug pilot

Use **GitHub Actions → Build Fenix**. A push to the maintainer branch `Codex` already starts a build against the pinned Firefox source. **Do not dispatch a second run for the same push.** To deliberately rebuild the pin without a push, select `Codex` and **pinned** in the existing workflow. The manual **stable** mode is a different operation: it attempts to rebase the fork delta onto the resolved Firefox Android stable tag and rejects conflicts or version mismatches.

A successful pinned run produces **`fenix-debug-apk`**: one ARM64 debug APK and `build-provenance.json`. Match the run's head commit to the intended fork revision and verify the APK digest before installing it on a test device. A fresh hosted debug certificate may differ from the installed app's certificate, so an in-place update is **not guaranteed**. Do not clear or uninstall a personal profile to force an update.

- [Build workflow](.github/workflows/build.yml): exact tools, source pin, Gradle tasks, test filters and artifact verification.
- [Phone redesign and acceptance](docs/phone-redesign-acceptance.md): what to test before and after typing, in the page menu and at startup.
- [Tab manager and settings acceptance](docs/tab-manager-settings-acceptance.md): verify explicitly separated settings destinations, the tab drawer, safe areas and native actions.
- [Maintenance guide](MAINTENANCE.md): pinned versus stable builds, updating the mobile snapshot, provenance and rollback.
- [Public release gates](docs/legal-release-gate.md): separate from whether a debug build succeeds.

## Source map

| Path | Responsibility |
| --- | --- |
| `mobile/android/fenix/` | Fenix app: Home, browser screens, tab tray, settings, native menu providers and startup. |
| `mobile/android/android-components/` | Reusable UI, browser store, tab/session use cases and Gecko integrations. |
| `mobile/android/` | Android overlay applied to the exact upstream Firefox source named in the workflow. Not a standalone Mozilla source tree. |
| `tools/ci/` | Source and toolchain pinning, CI checks and APK provenance generation. |

The runner prepares the full pinned Firefox checkout, installs the matching ARM64 Gecko artifact, generates required sources, and invokes `./mach gradle fenix:assembleDebug`. Running Gradle in this overlay alone is not equivalent. The project retains upstream account/Sync integration code; availability of a hosted service for an independent public release is a separate verification requirement.
