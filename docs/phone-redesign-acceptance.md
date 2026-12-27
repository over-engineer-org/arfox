# Phone redesign: implementation and acceptance

## Which APK and interface are we comparing?

| Evidence | What it establishes |
| --- | --- |
| [ARFOX baseline `ea24e09d`](https://github.com/praveenxsharma/arfox/commit/ea24e09d7840597063b84fd6f765b8a0b64c51b8), [successful build](https://github.com/praveenxsharma/arfox/actions/runs/51811768795) | Existing ARM64 debug APK. On the offline Android 17 guest, tapping **+** on Home advanced the tab counter from 0 to 1. On the owner's phone, the empty address field could still appear as a generic left-aligned rounded box; the loaded-page appearance did not establish the fresh-tab appearance. |
| [Official Ardia Android 1.1.4](https://github.com/ardia-browser/ardia/releases/tag/android-v1.1.4), [release source](https://github.com/ardia-browser/ardia/tree/ec629e83de166299de29a0204e26eea0f2592e55) | Installed alongside ARFOX in the same offline guest. Empty Start shows Archive, + and Settings. Tapping + opens a search sheet. In browsing, the dock and page menu were captured on an offline error page. This establishes chrome layout, not successful article rendering or live backdrop blur. |
| ARFOX redesign | The reference is **latest Ardia**, but ARFOX preserves its own tab creation and native Gecko/Fenix actions. A source diff, XML preview, unit-test pass or screenshot from the baseline is **not** a screenshot of a rebuilt candidate. Record the candidate revision, artifact hash and device result separately. |

Ardia 1.1.4's [menu](https://github.com/ardia-browser/ardia/blob/ec629e83de166299de29a0204e26eea0f2592e55/apps/android/app/src/main/kotlin/com/ardia/android/ui/PageMenu.kt#L138-L292) has a navigation/host strip, **four** page tiles (Reader, Find, Share, Copy), then grouped rows. Its [dock](https://github.com/ardia-browser/ardia/blob/ec629e83de166299de29a0204e26eea0f2592e55/apps/android/app/src/main/kotlin/com/ardia/android/ui/BottomBar.kt#L84-L145) adapts to style and system insets. ARFOX deliberately keeps only **three** primary tiles, with Find as the first full-width row. An [older Ardia layout](https://github.com/ardia-browser/ardia/blob/f5d6f11a49d4611eeb8743d47922a22c1b4a1bfd/apps/phone/src/components/browsing/PageMenuWords.tsx#L55-L89) used this three-tile hierarchy; it is not the release used for the latest visual comparison.

## Phone acceptance matrix

Use a disposable normal/private profile with the bottom toolbar selected. Record theme, wallpaper, orientation, font scale, navigation mode, screen size, APK SHA-256 and **actual fork commit**. For each state, capture the whole screen, including the navigation inset. A centered tray means the **address field is in its central slot**, not that a left-aligned field with two appended right-hand icons has rounded corners.

| State / interaction | Pass condition |
| --- | --- |
| Cold open, no tabs, empty address, keyboard hidden | Before a single input or URL navigation, the dock floats above the navigation inset. Tab control is on the left in LTR, search/address is central, overflow is reachable, and the trailing + is distinct. No generic left-aligned Firefox field with tab count and dots crowded on its right. Check contrast against both a plain background and a configured wallpaper. |
| Tap + from fresh Home, leave new tab empty | Count changes for a new ARFOX tab. The same centered floating treatment survives on the newly created Home, with no URL required. Repeat from tab tray and from a loaded tab. |
| Focus, type, clear, dismiss keyboard | Native search/URL editing and suggestions remain usable, including the search-engine selector and optional microphone. Clearing all text and dismissing the keyboard returns to the floating empty state; no duplicate field or overlay intercepts a tap. |
| Normal browsing and navigation | On a benign local article, check site identity, current URL, tab count, overflow, +, back/forward/reload and tab tray. Controls neither cover site warnings nor sit under system gestures. Repeat after navigation and rotation. |
| Site identity during delayed lookup | Open the native site/trust panel on a harmless fixture; while permissions or tracking-protection lookup is pending, switch to another normal/private tab or navigate the same tab to a different URL. The old panel must not open for the replacement page. For an unchanged selected session, URL and privacy scope, verify current title/security metadata and the native permissions destination. |
| Menu, supported article | Compact navigation/host strip, then **Reader View · Copy link · Share**, then **Find on page** as the first full-width row. Reader reflects native availability and active state; verify reading mode, actual clipboard URL, native share target and search within this tab. Extensions remains accessible lower down, not a top promo. |
| Menu, empty/unsupported page | Unavailable actions visibly disable or follow the native no-page rule. An inactive stale Reader URL must not enable actions for a blank page; active Reader without its original URL must still offer Reader close but not Copy, Share or Find. No stale URL copied/shared from another tab. Scroll lower actions and close/reopen without losing native tab state. |
| Private, accessibility and window variants | No disclosure of normal history or stale private URL/clipboard state. Verify light/dark/OLED/private themes, TalkBack order, RTL, 200% text size, gesture and button navigation, short landscape, large screen and persisted top-toolbar choice. Compact fallback must keep all actions reachable without overlapping text or shrinking touch targets below 48dp. In the grouped Home/browsing tray, measure the actual clickable tab counter, native page/menu/plus buttons and search-engine selector, not only the surrounding icon artwork. Verify the address node exposes native click and applicable long-click actions, and its spoken title/hint updates even when the URL does not change. Check warning, caution and success menu text/icons across the actual surfaces, including glass/backdrops. |
| Splash and launch | Check the original, smaller mark in light and dark modes on cold launch. Record cold/warm first frame, usable Home and first article timings on the **same physical handset** before claiming a speed change. A smaller logo or the duration of a software-emulated launch is not evidence of a startup speedup. |
| Glass and background | Scroll a high-contrast local page behind the controls. Distinguish true blur from a tint, a solid plate or a wallpaper snapshot. Check text contrast, private/unsupported-device fallback and insets. If page content does not render, mark blur **not tested**. |

## Build and test

**CI is the supported APK producer.** A push to `Codex` runs the pinned pipeline; no separate stable dispatch is needed. The full build requires an upstream Firefox checkout with the overlay applied, exact artifacts and exported sources. In **that configured checkout**, the relevant entry points are:

```bash
./mach gradle fenix:assembleDebug
./mach gradle fenix:testDebugUnitTest --tests '*ArfoxMenuLayoutTest' --tests '*ArfoxMenuContextTest' --tests '*FenixMenuItemTest' --tests '*MenuItemProvidersFactoryTest' --tests '*ArfoxQuickPageItemProviderTest' --tests '*ArfoxPageAvailabilityProviderTest' --tests 'org.mozilla.fenix.components.toolbar.BrowserToolbarMiddlewareTest'
./mach gradle :components:compose-browser-toolbar:testDebugUnitTest --tests '*ArfoxBottomDock*Test' --tests '*ArfoxActiveBrowsingTrayCompositionTest' --tests '*ArfoxBrowsingTrayGeometryTest' --tests '*ArfoxOriginAccessibilityTest' --tests '*ArfoxOriginTextTest'
./mach gradle :components:compose-menu:testDebugUnitTest --tests '*MenuTest' --tests '*ArfoxMenuStatusColorTest' --tests '*ArfoxMenuStatusCompositionTest'
```

The new provider regressions use the native Reader-sensitive `getUrl()` rather than an inactive stale original URL. Reader/Copy events check their captured tab ID; native Share/Find rechecks current-page eligibility, including a replacement blank page, not identity across two eligible tabs. The new provider regression classes do not establish device behavior or broader cross-tab identity guarantees.

The reviewed `BrowserToolbarMiddleware.kt` guard rechecks the currently selected session ID, exact URL and privacy before trust-panel navigation, after permissions and tracking-protection callbacks; an unchanged request uses current title/security metadata. The `Origin.kt` follow-up restores native accessible actions and updates titles/hints without caching solely by URL. `MenuItemColors.kt` chooses warning/caution/success foregrounds against the defined theme surfaces using a 4.5:1 target, falling back to the normal foreground when needed. These are source-level changes with focused regression coverage, not evidence of measured handset contrast or all asynchronous navigation cases passing. The related grouped-tray follow-up scopes explicit 48dp native action/tab-counter targets to `ActiveBrowsingTray`; the search selector reserves a 52×48dp clickable area around its existing 40dp visual pill. The existing `ArfoxActiveBrowsingTrayCompositionTest` is strengthened to check both dimensions and click semantics. This component suite was not reached in run 10, so this is a preventive source fix, not a measured component-test or handset result.

These are targeted checks, not a replacement for the [complete workflow](../.github/workflows/build.yml) or device acceptance above. Confirm that the run's test filters actually select the new tests and that the selected test suites pass. A parse-only check is not Kotlin or Android compilation; resource compilation is not an installed APK; a JVM layout test is not a physical-device interaction check. For startup benchmarking, see [the startup verification procedure](arfox-startup-verification.md).

## Verify the artifact before testing

Open the **successful run for the exact candidate commit**, download its `fenix-debug-apk` artifact, and extract it into an empty directory. The [provenance verifier](../tools/ci/build_provenance.py) records fork and upstream commits, package and version, ABI, APK hash and signer certificate. In the extracted directory:

```bash
# Replace with the intended full 40-character fork commit, not a branch name.
python3 - YOUR_EXPECTED_FORK_COMMIT <<'PY'
import hashlib, json, pathlib, sys
root = pathlib.Path(".")
manifests = list(root.rglob("build-provenance.json"))
apks = list(root.rglob("*.apk"))
if len(manifests) != 1 or len(apks) != 1:
    raise SystemExit("Expected exactly one manifest and one APK")
p = json.loads(manifests[0].read_text())
if p["fork_commit"] != sys.argv[1] or len(p["files"]) != 1:
    raise SystemExit("Wrong fork revision or artifact set")
f = p["files"][0]
if (p["kind"] != "pinned-debug" or f["package_id"] != "org.mozilla.fenix.debug"
        or f["native_abis"] != ["arm64-v8a"]):
    raise SystemExit("Unexpected build mode, package or ABI")
apk_hash = hashlib.sha256(apks[0].read_bytes()).hexdigest()
if apk_hash != f["sha256"] or apks[0].stat().st_size != f["bytes"]:
    raise SystemExit("APK bytes differ from manifest")
print("Verified file:", apks[0], "\nSHA-256:", apk_hash)
print("Recorded signer SHA-256:", f["signer_certificate_sha256"])
PY
```

Use the Android SDK's `apksigner verify --verbose --print-certs <path-to-apk>` on the actual APK; match its signer SHA-256 with the recorded value. An APK hash and certificate digest identify different things. Verification of the new artifact does **not** prove it has the same signing key as a previous debug APK. If Android rejects an update, do not delete app data as an automatic remedy. Check certificates first, back up anything needed, and use a dedicated test profile/device.

This pilot deliberately uses the existing debug build, **not** the proposed persistent-signing kit. The latter needs a separately configured, owner-custodied key, a recoverable backup and signer verification before it can establish a stable update track. Do not commit a keystore, signing password or private key to Git or include one in an artifact. A green debug build does not authorize a public release; see [public release gates](legal-release-gate.md).
