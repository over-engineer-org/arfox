# Android build and visual acceptance

This is the source-level acceptance record for the follow-up to the failed
[Actions run 51787332917](https://github.com/praveenxsharma/arfox/actions/runs/51787332917).
That run passed its preflight but stopped during Mozilla bootstrap while looking
for `toolchain-linux64-node`; neither Kotlin compilation nor an updated APK
was reached. The last two successful artifacts predate the new dock and native
menu work. Do not compare those artifacts to this candidate.

## Why this is not another moving toolchain fallback

The imported Android source is [Mozilla 1d566c85](https://github.com/mozilla-firefox/firefox/commit/1d566c853d13bc359b833886e31de753c657e107).
The source's own toolchain taskgraph may compute a hash for which no cached
artifact is indexed. A former CI implementation made builds succeed by appending
moving latest aliases. We removed those aliases; the subsequent bootstrap could
not resolve the Node hash. We have now explicitly reviewed all seven tools that
the previous successful build consumed. The lock belongs **only** to this
imported revision; it is not a stable-source toolchain lock.

| Mozilla input | Immutable task | Compatibility check |
|---|---|---|
| Node 24 | cF_NdrV6R9G9tZqC7o005w | Identical Node v24.22.3 fetch URL/SHA-256, Node recipe/repack script; historical successful download matched the same task URL. |
| fix-stacks | F6mO0aznQR2a2Bc61v0Kcg | Identical fetch revision, Linux recipe and build script; historical successful download. |
| minidump-stackwalk | Ql_1QP4QTta_EglzvORv3g | Identical fetch revision, relevant task defaults and Linux recipe/script. An unrelated injector task differs; historical successful download. |
| samply | L4LyrBteTbWlXv_0F3MfRA | Identical fetch revision, recipe and script; historical successful download. |
| embedded UniFFI bindgen | H0P-q7WyQkuG9GkHq4Zb3Q | Same entire Cargo.lock blob and all four declared source-resource tree SHAs, YAML recipe and Rust toolchain script. |
| Nimbus FML | JTqmtUFOQpyUUuIf3aO3qw | Same entire Cargo.lock and all seventeen declared resource files/trees, YAML recipe and Rust toolchain script. The old successful moving-alias tool corresponded to a newer Nimbus/Glean version and is NOT reused. |
| Profiler node tools | Kk8DNkG5S0aC6LMcUuUqwQ | Identical profiler fetch revision e8f3149158a30636f263c307c4f3755d38078c68, Node recipe and build script. The old moving-alias tool used a different profiler checkout and is NOT reused. |

The official Taskcluster hash route for each task, task metadata and completed
status, recipe revision and published chain-of-trust artifact SHA-256 were
checked. The complete URLs and hashes are in
[pinned_toolchains.json](../tools/ci/pinned_toolchains.json). The lock is
preflighted before Android bootstrap and native artifact download validation is
not disabled. A provenance fixture covers Taskcluster's real percent-encoded
`public%2Fbuild%2F...` path. This is an exact task/digest review, not proof
that separate upstream builds had bit-identical dependency environments or
that every future stable release can reuse these tools.

## Ardia Android vs. the actual Android Components composition

Reference: the public Ardia Android source at
[81011879](https://github.com/ardia-browser/ardia/tree/810118798c4bc8411586fb724e2799843030d8e2/apps/android),
especially [BottomBar.kt](https://github.com/ardia-browser/ardia/blob/810118798c4bc8411586fb724e2799843030d8e2/apps/android/app/src/main/kotlin/com/ardia/android/ui/BottomBar.kt),
[Pieces.kt](https://github.com/ardia-browser/ardia/blob/810118798c4bc8411586fb724e2799843030d8e2/apps/android/app/src/main/kotlin/com/ardia/android/ui/Pieces.kt),
[PageMenu.kt](https://github.com/ardia-browser/ardia/blob/810118798c4bc8411586fb724e2799843030d8e2/apps/android/app/src/main/kotlin/com/ardia/android/ui/PageMenu.kt)
and the [public phone screenshots](https://github.com/ardia-browser/ardia/tree/810118798c4bc8411586fb724e2799843030d8e2/apps/android/store/screenshots/phone).
The store screenshot set illustrates the start, settings, synchronized tabs,
deck and appearance screens, but crops part of the actual bottom chrome.
Consequently the placement and dimensions here are taken from source, not
inferred from cropped images. All Arfox code, theme shapes, and renderable
assets remain original or Mozilla-native. No Ardia assets were imported.

| Surface | Reference Android arrangement | Arfox candidate, actual native entry point |
|---|---|---|
| Display dock | Classic: 56dp row with 48dp rounded wells, tabs left, centered address and horizontal overflow inside, add right. The material style groups these into one capsule. | `BrowserBottomDock.kt`, called by actual Fenix browser/home `BrowserToolbar`: two 48dp rounded native wells around a 48dp center capsule. Horizontal overflow glyph inside field, native security and highlighted domain, centered short origin, decorative search glyph only in a blank origin without a site action. |
| Viewport | Reference own 56dp bar. | Fenix's Gecko viewport expects 64dp simple or 56dp toolbar + 48dp expanded navigation. Candidate exactly reserves these (64/104dp); earlier candidate had 64/112dp and could obscure or jump webpage content. Simple mode never adds a second row. |
| Toolbar actions | The reference offers swipe and long-press deck/tab controls. | Firefox native click/long-press/site info, private-aware plus, search engine selector (native 60dp), and address edit/contextual-copy actions remain. One simple extra fixed action may live in the field when at least 96dp origin space remains; expanded preserves additional actions on a 48dp strip. A complex simple action arrangement uses native fallback. No claim of every reference gesture; keep Firefox's existing gesture support. |
| Page menu | PageMenu modal bottom sheet: low surface, top quick-actions capsule and grouped menu actions. | Actual Android Components `Menu.kt` and `MenuGridContainer.kt` retain MenuStore, configured ordering, state, click/long-press, scroll, sticky header/footer, translated labels/semantics and normal dismissal. The sticky icon-only group shares one tonal capsule only when every action can keep a 48dp target; other groups remain the native grid/list. Opaque surface contrast and narrow border rather than expensive live glass blur. |
| Position/theme | User chooses appearance and native navigation. | Restored persisted top/bottom radio preferences (default bottom), native top/middle-home search path, both native layouts, distinct normal/dark/OLED/private theme semantics. Short landscape, tablets, large font and IME preserve native fallback. |

### Deterministic source-level sizing (dp)

`dockOriginWidth` uses 16dp outer margins total, 96dp for the two wells,
two 4dp gaps below 360dp (otherwise two 8dp gaps), 48dp inside-field overflow
and 48dp per normal leading/inline action. Native search selector adds 12dp
to that reservation. Blank field padding/glyph reserves its own width. The
minimum acceptable usable origin is 96dp.

| Window | Site info + overflow; no extra | Site info + overflow; one extra |
|---|---:|---:|
| 320dp phone | 104dp | 56dp → native fallback |
| 360dp phone | 136dp | 88dp → native fallback |
| 400dp phone | 176dp | 128dp |
| 599dp phone width | 375dp | 327dp |

600dp+ width, less than 480dp height, font scale 1.5+, multiple leading actions
or unresolved roles use the native layout. A portrait expanded dock retains
its own 48dp supplemental row even when momentarily empty to avoid viewport
height drift. Keyboard/edit entry stays native; no fabricated security icon
or new browser store. A user with top toolbar selected gets the actual native
top toolbar, not an unexpected bottom-dock override.

## Required real-device acceptance after exact green CI

A JVM/Compose test is not evidence of the handset's pixels. Do not mark visual
parity achieved until reviewing the actual new debug APK on Android:

- Record the exact Actions SHA, APK SHA-256 from the manifest, and Android
  device/display/font scale. Confirm no stale APK by comparing version and
  source provenance. Keep one retained green artifact for rollback.
- On a 320–400dp portrait phone in normal and private browsing, observe the
  native tabs well, field/menu and plus well, visible security/origin, page
  loading progress, real tab/recent/close operations, and private plus routing.
  Verify the address edit and long-press menu with the IME, website input
  fields and repeated toolbar collapse/expand over a scrolling page.
- Toggle simple vs expanded and every available toolbar shortcut; rotate and
  test a tablet, narrow split window, RTL, 1.5+ font scale, and TalkBack.
  Validate no webpage content is hidden beneath chrome and targets remain
  reachable. Test top position, restart and return to bottom.
- Open the actual browser overflow in normal and private modes. Check sticky
  quick-action targets, scroll to the last group, customize group order and
  verify it is retained, use long-press and disabled controls, open Settings,
  bookmarks, history, downloads, add-ons, reader mode, site permissions,
  share and navigation. Test dismiss/back.
- Review dark/light/OLED/private surfaces and native Sync with a test account.
  Compare actual screenshots to the public reference, noting intentional
  Firefox-specific differences. Capture before/after frame timings only on
  the same device, same workload and build type; never infer a speedup merely
  from simpler colors or geometry.

No emulator or compatible Android device was available in the implementation
environment. The offline Python fixtures and assertions against real Mozilla
source can qualify the candidate for one deliberate GitHub CI run; the device
checks above remain required before visual approval or distribution.
