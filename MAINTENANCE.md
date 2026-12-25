# Arfox maintenance and Firefox stable upgrade guide

Arfox is a Firefox for Android (Fenix + Android Components + GeckoView) fork. Its mobile UI takes conceptual inspiration from Ardia, but it does not use Chromium, Ardia's alternate sync system, or a second session implementation. Keep native Firefox browsing, Firefox Account/Sync, add-ons, permissions, private browsing, accessibility and settings. All APK builds are GitHub CI only.

## Source of truth and current pins

| Role | Verified reference |
|---|---|
| Upstream | [Mozilla Firefox unified Git repository](https://github.com/mozilla-firefox/firefox) |
| Imported Android snapshot | [1d566c853d13bc359b833886e31de753c657e107](https://github.com/mozilla-firefox/firefox/commit/1d566c853d13bc359b833886e31de753c657e107), Android version **164.0a1 (Nightly)**, not a stable release |
| Stable observed on 2026-12-25 | Mozilla's [mobile product feed](https://product-details.mozilla.org/1.0/mobile_versions.json) advertised **162.0.2**. Exact [FIREFOX_162_0_2_RELEASE](https://github.com/mozilla-firefox/firefox/tree/FIREFOX_162_0_2_RELEASE) tag resolved to 240969af5975604545e2a230c17bcb3868808f45. Both Android/browser version files matched. This is an observation, not a future fixed version. |
| UI inspiration | [Ardia Android at 81011879](https://github.com/ardia-browser/ardia/tree/810118798c4bc8411586fb724e2799843030d8e2/apps/android), including actual [phone screenshots](https://github.com/ardia-browser/ardia/tree/810118798c4bc8411586fb724e2799843030d8e2/apps/android/store/screenshots/phone), [sidebar](https://ardia.dev/docs/sidebar-and-tabs), [command bar](https://ardia.dev/docs/command-bar), [appearance](https://ardia.dev/docs/appearance) and [phone](https://ardia.dev/docs/phone) docs |
| Maintainer branch | Codex; main and release refs are not automatically modified |

The fork holds a full mobile/android snapshot. ARFOX_OVERLAY_BASE and the default MOZILLA_CENTRAL_REV in [build.yml](.github/workflows/build.yml) must describe that same immutable import base. Changing only the source checkout ref and copying the old tree over it can reintroduce obsolete Gecko bindings, dependencies or vulnerabilities. Mozilla's [shipping guide](https://source.firefox.dev/docs/contributing/pocket-guide-shipping-firefox.html) explains the distinct release, Beta and Nightly tracks. Use the Android feed's numeric version field, not Desktop's version or an unverified branch tip. The official FIREFOX_<version>_RELEASE tag and checked-out mobile/android/version.txt must agree.

## GitHub-only stable rebuild, every one or two weeks

1. In GitHub **Actions → Build Fenix → Run workflow**, select the reviewed Codex branch. The default mode is stable; optional expected_version is an exact-match guard. If inputs are absent because GitHub initially displays the default branch's legacy dispatch schema, dispatch on Codex without an input: it defaults to stable. Check the run's actual head SHA. The pinned mode intentionally rebuilds the original source instead; do not confuse the two.
2. The resolver reads the official Android stable product feed, checks a strictly numeric stable version, resolves its exact release tag in the Mozilla mirror (including annotated tags) and records an immutable commit. Moved or missing tags and version mismatches stop the build. No Nightly/Beta/ESR substitute.
3. CI checks out the original imported base and layers the fork snapshot. It stages the binary-capable Android-only diff, restores the source base in the throwaway runner, fetches the resolved stable tag, verifies its exact commit, and applies only the Arfox delta with a three-way merge. New upstream Android changes outside that delta survive; conflicting paths, wrong versions and unresolved entries fail closed. No branch is pushed or merged by this runner.
4. CI uses [Mozilla's Fenix build entrypoint](https://source.firefox.dev/docs/mobile/android/fenix.html), ./mach gradle fenix:assembleDebug, with the exact Gecko artifact revision. It runs focused JVM regression tests. On success download **fenix-debug-stable-<version>** containing APK and build-provenance.json, and **arfox-stable-overlay-patch** containing the source delta against the new stable tree. The provenance records the fork commit, imported base, exact stable upstream commit/tag, Android version, APK bytes and SHA-256. Verify the checksum when transferring an APK. An old success or APK cannot certify a new commit.
5. Complete the physical Android acceptance matrix below. If discovery, merge or compile fails, inspect the specific CI step and revise the source in small reviewed commits; then dispatch again. Do not run an unrelated local build as a substitute. The initial snapshot is from a newer Nightly; moving backward to stable can reveal legitimate API incompatibilities. A candidate isn't a guarantee of permanent automatic compatibility.

Pushes to Codex and explicitly pinned manual runs build against the snapshot base and upload fenix-debug-apk. The workflow produces debug-signed test APKs only. It has no recurring timer, signing keys, publishing step, developer-store deployment, or branch mutation. Manual dispatch of a new or modified workflow can depend on GitHub enabling Actions and making that workflow known on the default branch; this project uses the existing Build Fenix workflow, not a newly named one. If dispatch is disabled or input schema validation fails, inspect repository Actions settings and use the existing workflow on Codex. Do not modify main without authorization.

### CI and supply chain

- [stable_release.py](tools/ci/stable_release.py) reads the Mozilla feed and exact release ref. [apply_stable_overlay.sh](tools/ci/apply_stable_overlay.sh) owns the isolated rebase. Eight synthetic tests cover non-stable input, exact tag resolution, moved/missing tags, conflicts and clean preservation of separate upstream edits. CI runs them before expensive source setup.
- Both stable and pinned modes use the reviewed exact Mozilla commit and its own dependencies, Gradle wrapper and Gecko artifacts; stable mode replaces only the runner's target revision. Do not independently upgrade Kotlin, Compose, Android Components, toolchain artifacts or Gecko across incompatible source revisions. The imported base and source version must stay coherent.
- GitHub Actions checkout and upload dependencies are pinned by commit; maintain read-only contents permissions, no persisted checkout credentials, bounded runtime, and no automatic release. Review official Action release notes before changing their pins.
- The existing bootstrap reduces emulator/AVD downloads on the APK-only runner and adapts upstream's Git mirror taskgraph parameters via narrow source assertions. It historically adds moving latest toolchain alias fallbacks to the pinned build. Stable candidates intentionally disable that fallback: unavailable hash-indexed stable artifacts should fail rather than silently substitute another dependency. Review official artifact availability; don't bypass checks or use a mismatched Gecko artifact.
- The hosted runner image and package/SDK environment can still change, so exact source pins and APK checksums are not a claim of bit-identical reproducible releases. Preserve build-provenance manifests and investigate runner/toolchain changes on failure.

## Architecture and patch map

Paths below are relative to mobile/android. Keep the presentation within existing Fenix/Android Components owners, not parallel state machines.

| Area | Ownership and patch locations |
|---|---|
| Engine and platform | Fenix app, Android Components, actual GeckoView sessions/use cases. No renderer replacement. |
| Browser and search chrome | Fenix components/toolbar/BrowserToolbarComposable.kt, home/toolbar/HomeToolbarComposable.kt, search/awesomebar/AwesomeBarComposable.kt plus Android Components components/compose/browser-toolbar (FullDisplayToolbar, BrowserEditToolbar, Origin). Unified rounded fields and anchored suggestions; native store handles address/IME, browser/site/page actions, origin, long-press, custom tabs/PWAs, CFR, position and feature gates. The previous duplicate simplified editor/host is deleted. |
| Home | home/ui/Homepage.kt, HomepageHeader, WorkspaceLibrary, SearchBar, WordmarkAndLogo, home/HomeFragment. Native homepage customization, bookmarks, history and synced-tab navigation; restored configured sections, search, notices, Stories, top sites, wallpaper and mode controls. Normal start screen only contains the personal Library. |
| Tabs | tabstray/ui/tabstray/ArfoxDeckFrame, TabsTray; banner/TabsTrayBanner; tabitems/* and tabpage/TabLayout. Expanded windows >=840 dp wide and >=480 dp high, with text scale below 1.5×, get labeled navigation *inside the tab manager*, not a sidebar covering live webpages. Compact/short windows use labeled native destinations; multi-select retains its original banner. All use the same TabsTrayState/pager, reducers, group/reorder actions, locked-private controls and sync state. |
| Preview performance | TabLayout requests the longest dimension of one actual grid cell, accounting for pane gaps and padding, once per layout. Dispose-cancel obsolete requests before releasing the bitmap; keep the native lazy grid, storage/cache, media indicators and accessible click/close remain. Cards use clear selected boundaries, larger favicons, 48dp close targets and title fallbacks. |
| Menus/settings | components/menu/compose/MenuScaffold and existing providers/actions; res/xml/preferences.xml and customization_preferences.xml; res/layout/arfox_appearance_preview.xml and res/drawable/arfox_appearance_swatch.xml. Menu column readable on wide devices, settings icons, decorative theme swatch, original settings keys, radio choices, visibility, index and navigation. |
| Design system | Android Components compose/base/theme/ArdiaTheme.kt, AcornTypography, Fenix theme/FirefoxTheme.kt and XML colors/styles. Native Light/Dark/OLED/Private modes; distinct elevated surfaces and semantic contrast. Preserve locale strings and logical start/end alignment. |

Keep all existing security/site controls, Enhanced Tracking Protection, account/Sync, add-ons, settings, private lock, downloads, reader/PDF, translation, app links, accessibility, localization and toolbar options. Ardia desktop split panes, Chromium command tools and its independent folder-sync are not implemented or claimed. [Research and design notes](docs/android-workspace.md) document the original direction.

## Updating the complete snapshot safely

Periodic rebuilds apply the current UI delta against the latest official stable. After a stable candidate has passed the exact-source build and device gates, maintainers should periodically migrate the **checked-in Android snapshot** too; continually applying a 164 Nightly-derived delta to future stable releases is not indefinitely maintainable.

1. Retain the successful Actions URL, source tag/SHA, fork SHA, artifact manifest and stable overlay patch. Inspect every changed/deleted path, compare Mozilla security release notes and verify dependency provenance.
2. Have an authorized maintainer/coding agent import the exact stable upstream mobile/android tree into a reviewable work branch and replay just the reviewed Arfox delta in focused commits (theme, chrome, home, tab deck, menu/settings, tests). Preserve upstream security fixes, file modes, deletes, licenses and resource locations; retire upstream-equivalent fork patches. Never just overwrite new source with the old full snapshot.
3. Update both CI source-base pins and this guide together, build via GitHub Actions on the authorized work branch, and complete the entire matrix. Only the owner decides to incorporate it into main. No CI auto-merge or history rewrite. Retain a prior known-good run for rollback.

If upstream moved composables or middleware, identify current native owners using the release call sites. Refactor just presentation wrappers to updated types and interaction handlers; do not build redundant stores, omit site identity, relax permission/privacy checks or suppress compile failures and tests. Check resource IDs, settings navigation/index and translations when APIs change. Resolve conflicts and compile the exact revision; a three-way merge can be syntactically clean yet semantically incompatible.

## Performance and accessibility gates

The [Compose performance guide](https://developer.android.com/develop/ui/compose/performance/bestpractices) recommends lazy containers and avoiding unnecessary recalculation; [Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview) explains controlled startup/frame metrics. Preserve native states, compute preview requests once per layout, cancel superseded loads on resize/disposal, and memoize synced-tab totals by input list. No speed claims from static inspection.

- CI gates: exact Fenix APK, ArfoxDeckFrameTest, ArfoxThumbnailSizingTest and ArfoxThemeContrastTest. The latter checks semantic color pairs >=4.5:1. A JVM pass is not an Android instrumentation pass.
- Compare the prior successful APK and candidate on the same phone/OS using the same benign pages and test profiles. Capture cold/warm startup (10+ trials), 50/100-tab deck scroll/switch, address input, rotate, theme switch, repeated open/close. Track median/p95 frame/startup timing, jank, Java/native heap/GC and peak deck memory. Macrobenchmark/Perfetto or Android Studio profiling on comparable benchmark variants are preferred; debug measurements alone are advisory. Investigate roughly >5% startup or >10% p95 frame time/peak memory regression, with identical thermal, power and network conditions. 
- Validate the 48dp interactive-target guidance, visible focus/selection, meaningful localized labels, TalkBack, switch/keyboard access, 200% text scale, RTL and all theme modes. Palette tests cannot establish arbitrary wallpaper/page/Android-XML contrast.

## Acceptance before distribution

Download the candidate APK from GitHub Actions for test devices. Use a disposable profile/Firefox Account and benign pages only. Device acceptance is deliberately separate from building on a PC.

| Surface | Required checks |
|---|---|
| Compact phone, short landscape, expanded tablet/foldable | Rotate/resize while editing/searching and selecting/dragging tabs; insets, scroll and keyboard; rail only when available; top/bottom toolbar; no clipped dialogs or unreachable settings. |
| Native browsing | Edit/commit URL/search, copy/paste/long-press, site identity/invalid certificate warnings via a safe test fixture, reload/back/forward, find/share, permissions and protected sites. Verify no duplicate editor or obscured warnings. |
| Private vs normal | Lock/unlock and foreground/background; private home never renders normal library; locked counts never disclosed by deck; private thumbnails and history isolation, tracking protection. |
| Tab and home operations | Normal/private/group/synced tabs, sign-in and reauth, grid/list/inactive/search/reorder/close/undo, collections, top sites/add shortcut, bookmarks/history/library/customize, settings search/feature gates. Run WorkspaceLibraryTest Compose instrumentation and existing native suite when a configured test device is available. |
| Sync and Firefox features | Disposable Account sign-in/out and actual bookmark/tab sync, remote tab opening, add-ons, passwords using test data, reader, PDF, translation, downloads, media, Android links/sharing. |
| Visual/accessibility | Real screenshots checked against original mobile-inspired layout; all theme modes/wallpapers, TalkBack focus/traversal, contrast, target sizes, 200% font and RTL. Compare actual performance traces before claiming improvements. |

Debug build success is not production readiness. Device/Account parity, visual review, measured performance, security/privacy review, release build/testing, signing and distribution remain explicit gates. The CI workflow contains no signing or store publishing automation.

## Rollback, licenses and maintenance history

Keep the last successful immutable source+APK pair. If a migration fails, use that exact artifact for test recovery, revert only the relevant authorized work-branch commits with ordinary follow-up history or repair the failing code. Do not force-push main, overwrite a real user's profile or downgrade without verifying backup/profile compatibility, or mislabel old artifacts as updates. Record failed SHA, first failing step, device evidence and fix. Keep timely upstream security fixes ahead of cosmetic work.

Mozilla files retain their [MPL-2.0](https://www.mozilla.org/MPL/2.0/) and third-party notices; retain file-level attribution, dependency licenses and review trademark/distribution requirements. Ardia's [reviewed root LICENSE](https://github.com/ardia-browser/ardia/blob/810118798c4bc8411586fb724e2799843030d8e2/LICENSE) is GPLv3, not a blanket license for copying code/artwork into another browser. New work uses original layout/shapes, existing Mozilla components and icons, not copied Ardia art, source or branding.

For each rebuild, append exact upstream version/tag/SHA, overlay pin, Codex commit, CI run, checksum/manifest, test devices and results, acceptance/rejection and follow-up. Update this guide with pin, workflow, and ownership changes.