# Ardia-Fenix

Ardia-inspired browser built on a Firefox for Android (Fenix/Gecko) fork, keeping real Firefox Sync/FxA.

## Direction

- Base: mozilla-central `mobile/android/fenix` + Android Components (Gecko / Firefox Sync).
- UX/feature reference: [Ardia](https://github.com/ardia-browser/ardia).
- Ardia is Chromium-based; this project reimplements/ports the Ardia-inspired UX on Fenix so Firefox Sync remains native.

## Layout

- `mobile/android/fenix/` — Fenix app source
- `mobile/android/android-components/` — Android Components (FxA / Sync)
- `mobile/android/` — full mozilla-central `mobile/android` overlay source

## Build

**GitHub Actions only.** Pushes build the reviewed snapshot pin; manual Build Fenix dispatch on Codex builds a verified current stable Firefox Android candidate, refusing conflicts or version mismatch. See [MAINTENANCE.md](MAINTENANCE.md) for the repeatable workflow, APK provenance, source upgrade and device verification checklist.

The workflow:
1. checks out this repo
2. clones `mozilla-firefox/firefox` (mozilla-central git mirror)
3. overlays `mobile/android/` on its exact source base; stable dispatch then applies only the reviewed fork delta to the verified stable tag
4. bootstraps, builds `./mach gradle fenix:assembleDebug`, runs focused JVM checks and emits APK provenance
