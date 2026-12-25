# Arfox workspace: Ardia interaction patterns, Firefox behavior

## What the reference actually offers

Ardia's [sidebar guide](https://ardia.dev/docs/sidebar-and-tabs) and [command bar guide](https://ardia.dev/docs/command-bar) describe switching contexts and navigating to a site or existing tab without leaving the browser chrome. Its [phone guide](https://ardia.dev/docs/phone) is a different reference from its desktop sidebar. The [Android source README](https://github.com/ardia-browser/ardia/blob/810118798c4bc8411586fb724e2799843030d8e2/apps/android/README.md) describes a Compose/WebView/Rust project. Neither that rendering stack nor Ardia's separate sync implementation belongs in this fork.

Arfox imports Firefox's Android mobile tree over the pinned [Mozilla revision](https://github.com/mozilla-firefox/firefox/tree/1d566c853d13bc359b833886e31de753c657e107/mobile/android). Fenix owns the home, tab and library UI; the Android Components toolbar owns editing and interactions; [GeckoView](https://mozilla.github.io/geckoview/) renders pages. The nearest analogue to a desktop sidebar is **the existing [Firefox tab manager](https://support.mozilla.org/en-US/kb/manage-tabs-firefox-android)**, not another session store or a second web view.

## Decisions in this branch

| Surface | What changed | What stays native |
| --- | --- | --- |
| Navigation | A labeled rail replaces just the deck's page selector when the window is at least 840 × 480 dp. Compact, short-landscape and selection layouts use the existing controls. It is a rail *inside the tab manager*, not a persistent webpage sidebar. | The same pager handles normal/private/synced tabs and optional groups. Selection, undo, reorder, private lock, group actions and sign-in still use their existing owners. The rail does not expose locked private-tab counts. |
| Address and search | One real editor with a bounded suggestion card at the chosen toolbar edge. The previous custom bottom host only rendered selected actions and returned nothing in edit mode; its companion simplified editor duplicated the native field. | BrowserToolbar receives its complete action state: site controls, context menu, text editing, IME, supported actions, accessibility and native origin handling. No new parser, global key interceptor or search provider. |
| Home | Normal browsing gets a Library panel for Bookmarks, History and Synced tabs, followed by the existing configured content. Cards can grow vertically and stack when space or text scale requires it. | The private branch never instantiates the personal library. Search pinning, shortcut editing, Firefox Account, remote-tab sign-in/reauthentication, and homepage preferences remain Fenix paths. |
| Menu and settings | Menu actions form one readable column on wide windows. General and privacy preferences gain visual landmarks using the existing icon set. | No menu order, setting key, preference visibility, stored value, accessibility label, add-on entry or permission screen is replaced. |

Arfox previously had a monogram, color tokens, search card and themed tab deck. These changes build on those rather than introducing a parallel browser. Android's [adaptive sizing guide](https://developer.android.com/develop/ui/compose/layouts/adaptive/use-window-size-classes) motivates the expanded-width and minimum-height thresholds. [Compose accessibility defaults](https://developer.android.com/develop/ui/compose/accessibility/api-defaults) motivate at least 48 dp targets; new controls use at least 52 dp, localized labels, theme colors and logical start/end placement. New labels have an English fallback; translated strings are reused wherever possible.

## Scope and provenance

Ardia's reviewed [root LICENSE](https://github.com/ardia-browser/ardia/blob/810118798c4bc8411586fb724e2799843030d8e2/LICENSE) is GPLv3; do not assume all assets share one license. This work borrows interaction concepts, **not** Ardia code, art, icons or branding. Existing Mozilla files retain their MPL notices; new frontend source uses MPL-2.0. Desktop-only split panes and custom profile synchronization are not claimed. The goal is a familiar mobile workspace without substituting a different engine or claiming every Firefox feature was retested.

## Validation and release gate

Before publication, the 11 changed/new Kotlin implementation and test files parsed with a Kotlin syntax grammar; the two changed/new Android XML resources parsed. All 24 preference icons resolve in the imported tree; removing those icon attributes reproduces the original settings XML. The original deck pager/action block is unchanged apart from indentation. These are source checks, not an Android build.

The repository [build workflow](../.github/workflows/build.yml) runs Mozilla's [documented entry point](https://source.firefox.dev/docs/mobile/android/fenix.html), `./mach gradle fenix:assembleDebug`, with the project's pinned artifact-mode setup. Build status and APK artifacts live in the Actions run for the exact branch commit; an old green run is not evidence about this branch.

Before distribution:
- Run the included JVM breakpoint tests (`ArfoxDeckFrameTest`) and the Compose instrumentation test (`WorkspaceLibraryTest`) on the project SDK; an APK build alone does not run instrumentation.
- Check a compact phone, a short landscape window, an expanded window and an RTL locale at large font scale. Rotate with a selected tab and with multi-select active.
- In normal and locked/private modes, inspect the actual origin and site controls, edit/commit an address with the IME, use a long-press action and switch toolbar position. Check that private home shows no history, bookmarks or remotely synced content.
- Exercise add-on menus, reader mode, downloads, protected sites, accessibility services, and Firefox Account sign-in/sign-out on a test account; no authenticated account or device was used to certify these paths.


## Second visual and interaction pass

The reference review included the public [Android store screenshot set](https://github.com/ardia-browser/ardia/tree/810118798c4bc8411586fb724e2799843030d8e2/apps/android/store/screenshots/phone) (start, site settings, remote tabs, card deck, and theme choices). The Android interface is phone-first, not the desktop sidebar shrunk down: a sparse central start mark, direct personalization, restrained sheets/settings, readable page previews, and a coherent appearance selection. Arfox retains the visual distinction between light, dark, true OLED, and private while keeping Firefox architecture.

- Start: center the existing Arfox mark and expose the native customization destination while keeping the normal mode toggle, Story controls and all enabled sections. The library stacks or uses width-adaptive tiles; private home never renders it.
- Browser chrome: consistent rounded elevation for native editing, display and middle search fields. One real editor; existing toolbar actions and origin/site information remain visible.
- Deck: labeled compact destinations as well as the expanded navigation rail (fallback to full-width navigation at large font scale), 48dp close/selection target, larger favicon and fallback page title, bordered thumbnail with actual native preview. The locked private count is not exposed through either tab selector. No custom picture cache.
- Settings: the current theme is previewed with original vector silhouettes; all original functional theme choices are intact. Native settings keys and menu actions were not reordered or removed.
- Theme: private and OLED chrome uses distinct elevated surfaces rather than generic charcoal. Text and controls in the test's semantic palette pairs now exceed 4.5:1 contrast. Test arbitrary wallpaper, XML settings and real device state separately.
- Performance: code inspection identified the original grid passing whole-pane width into each thumbnail load. The revised request uses only the column's actual available width and aspect ratio, conservatively rounded up; the native loader/storage remain. For a 1080px viewport with two columns, 36px side padding and 24px gap, the calculation requests 638px longest dimension rather than a roughly full-width request; this is geometry, not measured memory or speed. Cancel a disposed thumbnail coroutine so an obsolete request cannot write back after a resize. Cache synced-tab aggregate by input list.

The candidate includes deterministic sizing and contrast checks and existing workspace interaction tests. Review manually against real handset/tablet screenshots with TalkBack and native Firefox test-account Sync; source-based design research and syntax checks are not runtime visual approval. See [MAINTENANCE.md](../MAINTENANCE.md) for stable CI, acceptance and performance protocols.


## Third interaction pass: actual bottom dock and menu

The official Ardia Android reference (same pinned public reference and screenshot set above) emphasizes three reachable regions: tabs at the start, address plus inside-field overflow in the center, dedicated new tab at the end. The first two revisions preserved Firefox's full toolbar but did not match this arrangement. This revision implements an original dock as an opt-in presentation inside native BrowserToolbar. It partitions the actual store action objects by stable resource/type identity, retaining all additional browser/page/customized actions in a supplementary strip. It keeps native Origin security controls, edit/IME, page progress, and every click/long-press route; if there is no existing plus it constructs the native Fenix normal/private tab event preserving source. Fallback preserves original layout in a narrow, short-landscape or wide window, large font scale, unsupported security-control arrangement or unresolved action role. Firefox's actual main menu comes from Android Components compose/menu/Menu, so the visual changes are at that entry point: layered original rounded groups, outlined icon controls, bounded sheet, native MenuStore, sticky and customized order. There is no glass blur, screenshot or pixel-parity claim; both changes require owner device feedback.

Technical review: the old UI-only thumbnail cancellation did not stop its storage-scope producer; the new structured ownership helper propagates cancellation to queued/suspended work and releases any bitmap abandoned at continuation delivery. Blocking decoder work already executing can still finish; request sizes and cancellation are not a measured performance result. Strict immutable CI removes the prior moving toolchain alias entirely, and checks actual Mozilla artifact/SDK/APK evidence; see the maintenance guide. Focused tests cover action identity/partition, responsive breakpoints, native mode and events, layout bounds/click routes, menu reorder/scroll, cancellation ownership and provenance validation. Final runtime visual/accessibility/device QA remains separate.
