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
| Browsing dock and group-strip visibility | With tab groups enabled but no visible active-group strip, an otherwise eligible regular tab keeps the adaptive floating dock. Open a real visible group strip (or the native bottom tab strip) and verify the strip-compatible native fallback; close/leave it and verify the eligible dock returns. Search/IME, fixed/top toolbar, private/custom tabs and wide, short or compact window fallbacks retain their existing behavior. |
| Site identity during delayed lookup | Open the native site/trust panel on a harmless fixture; while permissions or tracking-protection lookup is pending, switch to another normal/private tab or navigate the same tab to a different URL. The old panel must not open for the replacement page. For an unchanged selected session, URL and privacy scope, verify current title/security metadata and the native permissions destination. |
| Menu, supported article | Compact navigation/host strip, then **Reader View · Copy link · Share**, then **Find on page** as the first full-width row. Reader reflects native availability and active state; verify reading mode, actual clipboard URL, native share target and search within this tab. Extensions remains accessible lower down, not a top promo. |
| Secondary menu destinations | Open a titled four-item secondary library group (such as Bookmarks, History, Downloads and Passwords). In a wide window it may retain four columns; on a narrow phone, in a longer locale or with 200% text it reflows to two or one column as needed. Complete titles may grow, the destinations/order remain native, and actual clickable bounds remain at least 48×48dp. Verify TalkBack row/column order and RTL. The three primary page actions, first Find row and sticky/native menu groups are not reflowed by this rule. |
| Expand and collapse More | Expand the native More group and verify a visible, accessible Show less control collapses it back to More without losing or reordering destinations. Repeat in normal/private and with large text/TalkBack; other native expandable groups retain their existing behavior. |
| Menu, empty/unsupported page | Unavailable actions visibly disable or follow the native no-page rule. An inactive stale Reader URL must not enable actions for a blank page; active Reader without its original URL must still offer Reader close but not Copy, Share or Find. No stale URL copied/shared from another tab. Scroll lower actions and close/reopen without losing native tab state. |
| Customize menu and Preview | In both section and tools editors, read the fixed-controls notice (including Find and Extensions in the tools editor). Reorder or hide the original sections/tools and confirm fixed page controls, Reader/Copy/Share, Find, Browser settings and Extensions stay in the actual browser menu; other native customization still applies. Preview shows the browser layout, can scroll/expand, but must not open settings, invoke native item actions or act on a selected normal/private page. Verify saved native drag choices, notice readability/200% text and English fallback in localized builds. |
| Native Share chooser (Android 14+) | Use benign test URLs in normal and disposable private profiles. When QR is not offered in single-page or one-item aggregate share chooser actions, the QR generator/cache must not be invoked; normal sharing and remaining actions still work. When QR is explicitly offered, it still follows the existing generation/cache path. Verify absence of unused generation with targeted tests, not merely the chooser's visible buttons. |
| Private, accessibility and window variants | No disclosure of normal history or stale private URL/clipboard state. Verify light/dark/OLED/private themes, TalkBack order, RTL, 200% text size, gesture and button navigation, short landscape, large screen and persisted top-toolbar choice. Compact fallback must keep all actions reachable without overlapping text or shrinking touch targets below 48dp. In the grouped Home/browsing tray, measure the actual clickable tab counter, native page/menu/plus buttons and search-engine selector, not only the surrounding icon artwork. Verify the address node exposes native click and applicable long-click actions, and its spoken title/hint updates even when the URL does not change. Check warning, caution and success menu text/icons across the actual surfaces, including glass/backdrops. |
| Splash and launch | Check the original, smaller mark in light and dark modes on cold launch. Record cold/warm first frame, usable Home and first article timings on the **same physical handset** before claiming a speed change. A smaller logo or the duration of a software-emulated launch is not evidence of a startup speedup. |
| Glass and background | Scroll a high-contrast local page behind the controls. Distinguish true blur from a tint, a solid plate or a wallpaper snapshot. Check text contrast, private/unsupported-device fallback and insets. If page content does not render, mark blur **not tested**. |

## Build and test

**CI is the supported APK producer.** A push to `Codex` runs the pinned pipeline; no separate stable dispatch is needed. The full build requires an upstream Firefox checkout with the overlay applied, exact artifacts and exported sources. In **that configured checkout**, the relevant entry points are:

```bash
./mach gradle fenix:assembleDebug
./mach gradle fenix:testDebugUnitTest --tests '*ArfoxMenuLayoutTest' --tests '*ArfoxMenuContextTest' --tests '*FenixMenuItemTest' --tests '*MenuItemProvidersFactoryTest' --tests '*ArfoxQuickPageItemProviderTest' --tests '*ArfoxPageAvailabilityProviderTest' --tests 'org.mozilla.fenix.components.toolbar.BrowserToolbarMiddlewareTest' --tests '*ArfoxBottomDockModeTest' --tests '*ShareSheetLauncherTest' --tests 'org.mozilla.fenix.components.menu.middleware.MenuMiddlewareTest' --tests 'org.mozilla.fenix.browser.menu.MoreMenuItemsProviderTest'
./mach gradle :components:compose-browser-toolbar:testDebugUnitTest --tests '*ArfoxBottomDock*Test' --tests '*ArfoxActiveBrowsingTrayCompositionTest' --tests '*ArfoxBrowsingTrayGeometryTest' --tests '*ArfoxOriginAccessibilityTest' --tests '*ArfoxOriginTextTest'
./mach gradle :components:compose-menu:testDebugUnitTest --tests '*MenuTest' --tests '*ArfoxMenuStatusColorTest' --tests '*ArfoxMenuStatusCompositionTest'
```

The new provider regressions use the native Reader-sensitive `getUrl()` rather than an inactive stale original URL. Reader/Copy events check their captured tab ID; native Share/Find rechecks current-page eligibility, including a replacement blank page, not identity across two eligible tabs. The new provider regression classes do not establish device behavior or broader cross-tab identity guarantees.

The reviewed `BrowserToolbarMiddleware.kt` guard rechecks the currently selected session ID, exact URL and privacy before trust-panel navigation, after permissions and tracking-protection callbacks; an unchanged request uses current title/security metadata. The `Origin.kt` follow-up restores native accessible actions and updates titles/hints without caching solely by URL. `MenuItemColors.kt` chooses warning/caution/success foregrounds against the defined theme surfaces using a 4.5:1 target, falling back to the normal foreground when needed. These are source-level changes with focused regression coverage, not evidence of measured handset contrast or all asynchronous navigation cases passing. The related grouped-tray follow-up scopes explicit 48dp native action/tab-counter targets to `ActiveBrowsingTray`; the search selector reserves a 52×48dp clickable area around its existing 40dp visual pill. The existing `ArfoxActiveBrowsingTrayCompositionTest` is strengthened to check both dimensions and click semantics. This component suite was not reached in run 10, so this is a preventive source fix, not a measured component-test or handset result.

The next reviewed dock route observes the native `TabGroupsStripStore.stateFlow` in `BrowserToolbarComposable.kt`, with the regular browser's store supplied by `BaseBrowserFragment.kt`. A Hidden group strip no longer suppresses the grouped dock simply because the feature is enabled; a visible group strip, ordinary bottom strip outside active search, or unknown enabled group store preserves the strip-compatible fallback. When grouped layout is eligible, known normal dynamic styling remains Adaptive and private/fixed styling Solid. Custom-tab routing and geometry/IME/engine viewport rules remain unchanged. The existing `ArfoxBottomDockModeTest` adds native-state transition and fallback coverage.

The qualifying four-item titled nonsticky layered secondary group in `MenuGridContainer.kt`, `MenuGridItem.kt` and `MenuGridItemCommon.kt` measures localized caption width at actual density/font scale with padding and spacing, selects four, two or one column, and lets titles grow while retaining native destinations and collection semantics. `ArfoxSecondaryGridMenuTest` is covered by the existing `*MenuTest` selector; its label/layout/click tests are not a new build or handset result.

The chooser-only change in `ShareSheetLauncher.kt` gates QR image creation/cache on `QR_CODE` being in the supplied chooser actions (Android 14+, existing identified single-page and one-item aggregate chooser paths). `ShareSheetLauncherTest` covers omitted private actions and preserves explicit QR behavior. This removes unused generation only: explicitly offered QR can still eagerly create/cache an image. It does not implement secure one-shot download tokens, exported-intent validation, collision-free PendingIntent identity, private lock/biometric authorization or a no-persist policy. Treat these source/host checks as limited and pending native suite/device verification, not public-release or comprehensive privacy clearance.

The customization follow-up uses `arfoxMenuLayoutForAccessPoint` in `ArfoxMenuLayout.kt` and `MenuFragment.kt` so Preview shows the same fixed Browser hierarchy, while preserving the distinct `MenuTarget.Preview` and external route. Page actions retain no live page target; Browser settings has no navigation event, and `MenuMiddleware` suppresses item-event and customization-popup navigation in Preview. The section/tools editor notice is hosted in the existing drag-bar item, preserving native drag indices, store/preferences and lower customizations; fixed rows may remain editable in the inherited editor, but the notice explains their actual placement is pinned. The new default English notices need locale review. This is layout/action isolation, not a redesign of other provider metadata such as Extensions notifications. Existing layout/provider/settings tests plus the fully qualified `MenuMiddlewareTest` and `ArfoxCustomizationNoticeMenuTest` (matched by `*MenuTest`) cover the intended boundaries. Host/API/source checks passed; native Android Compose and handset behavior remain to be verified.

The More/Show less follow-up adds an explicit accessible collapse affordance to the native More section in Browser, Home and Preview; external/customizer behavior remains unchanged. The focused provider regression and `ArfoxMoreCollapseMenuTest` (matched by `*MenuTest`) are selected, with handset/native runtime verification still required.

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
