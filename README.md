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

No local builds. GitHub Actions builds only (`.github/workflows/build.yml`).

The workflow:
1. checks out this repo
2. clones `mozilla-firefox/firefox` (mozilla-central git mirror)
3. overlays `mobile/android/` from this repo
4. bootstraps and builds `./mach gradle fenix:assembleDebug`
