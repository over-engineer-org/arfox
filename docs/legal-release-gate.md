# Legal and open-source release gate

**Status: public source publication and public APK redistribution are on hold
pending the applicable gates below.** This is a technical licensing and
provenance review, not legal clearance or a legal opinion.

Review basis: the private ARFOX source snapshot
`ea24e09d7840597063b84fd6f765b8a0b64c51b8`, including Mozilla base
`1d566c853d13bc359b833886e31de753c657e107`, and published Ardia reference
`ec629e83de166299de29a0204e26eea0f2592e55`. Re-evaluate every final release
candidate, its full history (if publishing the existing repository), and the
actual bytes included in the APK. This patch does not change application
identity, service endpoints, telemetry, branding assets, signing policy, or
release destinations.

## 1. Source licensing and provenance evidence

- ARFOX contains a full imported Mozilla `mobile/android` subtree, not only
  original fork code. MPL-2.0 is the applicable license for covered source
  files and their modifications, not a blanket relicense of all contents.
  Keep file-level notices and the applicable licenses of third-party source.
  The root [LICENSE](../LICENSE) is the byte-identical complete upstream
  Android MPL-2.0 text (Git blob
  `a612ad9813b006ce81d1ee438dd784da99a54007`); it is also already in
  `mobile/android/LICENSE`.
- Compared Git blob/tree identities for the fork's imported Android subtree
  against its exact Mozilla import base. Only Fenix and Android Components'
  browser, compose, and feature component subtrees differ; 21 added and
  97 modified source/resource files, no deleted files. All 118 changed
  files had the MPL notice in their opening eight lines at the review
  snapshot. This is a spot-of-header license/provenance check, not proof of
  the copyright origin or licensing of every line or embedded asset.
- At `c2fd5ce1`, the exact comparison from the review baseline has 113
  changed paths. Of its 103 Kotlin/XML/Python files, 101 have an MPL
  notice in the initial eight lines. The two added files
  `mobile/android/fenix/app/src/main/res/values/arfox_menu_strings.xml` and
  `tools/ci/test_focused_jvm_gate.py` have no file-level license notice in
  their full contents. Before source publication confirm provenance,
  copyright authority and the applicable license for both. Supply the
  appropriate notice; make any new license grant only with the rights
  holder's authorization. This check
  is not a determination of noncompliance, a grant of rights or a full
  history/asset inventory.
- Confirmed Apache-2.0 source in the inherited Gradle wrapper scripts and
  the two inherited Arc90 Reader View JavaScript assets. These notices are
  not changed by the fork. See [NOTICE](../NOTICE) for exact scope; the full
  [Apache license](../licenses/Apache-2.0.txt) is preserved unmodified from
  Ardia's own license file (Git blob
  `d645695673349e3947e8e5ae42332d0ac3164cd7`). Preserve any applicable
  original NOTICE content as well as the license text. The three inherited
  Fenix, Android Components and Focus Gradle wrapper JARs share Git blob
  `51cbd2a6f8121b2ce12daf979b128058fb9672ee`; their SHA-256 matches the
  [official Gradle 9.9.4 wrapper checksum](https://services.gradle.org/distributions/gradle-9.9.4-wrapper.jar.sha256),
  with embedded Apache license and SPDX manifest. Preserve that evidence
  and inventory any other binaries in the published source snapshot.
- Existing `ArdiaTheme.kt` (fork blob
  `afc16e855cc713dc7d9236132cb345965742ed7d`) credits Ardia tokens in code
  and contains the same distinct accent/primary action color pairs,
  success/panel/border/toast group, six named corner radii, and concentric
  expression as upstream design token source (blob
  `00f4b2ab00a241fa51b74cb3d03b981b99fb5338`). This is concrete source
  similarity, not a determination that copyright subsists in each constant.
  Treat it conservatively as reference-derived. The local MPL header stays;
  the source NOTICE identifies the Apache-2.0 material, original copyright
  and the adaptation. At `c2fd5ce1`, this exact file still has its MPL
  header and design-token comment but no direct Apache attribution or
  modified-file notice. Confirm actual derivation and rights; if adapted
  from Apache-covered code, preserve applicable source attribution and
  prominent modification notice under Apache section 4, alongside the
  MPL header and existing supplemental NOTICE. If provenance cannot be
  resolved, obtain permission or use independently documented material.
  Do not grant new rights or assign copyright without authority. Review
  the remaining custom files/assets and full history before publication.
- Ardia's [upstream NOTICE](https://github.com/ardia-browser/ardia/blob/ec629e83de166299de29a0204e26eea0f2592e55/NOTICE)
  (blob `4fe746016a4d683262f2f476ae3a061b8701f55c`) and
  [README licensing section](https://github.com/ardia-browser/ardia/blob/ec629e83de166299de29a0204e26eea0f2592e55/README.md)
  distinguish Apache-2.0 for Ardia-authored source from GPL-3.0 for the
  distributed combined application/engine. Do not copy GPL-only code,
  Chromium/Helium material, third-party artwork or MIT shaders on that
  general source-license statement. No copied MIT shader was established
  in the reviewed ARFOX delta. If any MIT or other separately licensed
  material is included, use its exact per-component copyright and license
  text. Preserve attribution when incorporating permissive code into
  MPL-covered files per Mozilla's
  [developer guidance](https://www.mozilla.org/en-US/MPL/2.0/permissive-code-into-mpl/).
  A blanket GPL or MIT claim for this fork would be inaccurate.

## 2. Exact-source availability and builds

For every distributed binary, retain the exact GitHub run, fork commit,
Mozilla revision/tag, mode, imported base, actual Gecko/native component
revision, APK checksum, and verified provenance manifest. For a stable-mode
build, retain the reviewed rebased delta and exact final tree as built; a
moving branch, the previous Nightly snapshot, or a stable version label is
not sufficient. Preserve the precise source of covered code, modifications,
generated-source inputs, dependency/third-party source obligations, and
build scripts/instructions. See [MAINTENANCE](../MAINTENANCE.md).

Provide recipients an accessible notice telling them how to obtain the exact
corresponding MPL-covered source under MPL, within a reasonable time and at
no more than distribution cost, in accordance with MPL sections 3.1–3.4.
For public APKs, prefer a public immutable source tag and an archived complete
source snapshot (including or providing accessible exact upstream source,
all fork changes, and the build recipe), with links in the release notes and
in-app About/OSS information. An inaccessible private repository is not an
adequate source path for public recipients. Keep rolling updates to the
provenance and source availability, including the corresponding-source
obligations of any non-MPL components actually shipped. Do not distribute
credentials, signing keys, user data or proprietary material to make build
instructions usable.

The MPL obligations apply to external distribution, not just a public
store release or a paid product; see [Mozilla's MPL FAQ, Q5–Q10](https://www.mozilla.org/en-US/MPL/2.0/FAQ/).
A private development build for internal use is distinct from sending a
debug APK to outside testers. Before any external copy is delivered,
ensure the recipient can obtain exact covered source and applicable
notices/rights. A public GitHub repository is one possible source-access
method, not the only one. The current review authorizes no external APK
sharing or new publication; maintain the private debug pilot.

Before any source-only public repository launch, review the full repository
history and all tracked files for rights, notices, secrets, unpublished
private content, and unlicensed assets. Source availability itself does not
require distributing an APK or publishing the existing private repository.

## 3. Actual shipped notices (open blocker)

Source-level notices alone do not establish a compliant binary. The current
Fenix `app/src/main/res/raw/third_party_licenses` is explicitly a debug
placeholder; `third_party_license_metadata` labels it Debug License Info.
The OSS license Gradle plugin is gated by Mozilla's official-build config.
Do not enable official branding/configuration as a shortcut to generate
notices. Produce and verify the actual dependency report for the selected
independent release variant:

- Capture resolved runtime dependency graph (including versions), source and
  licenses for bundled AAR/JAR libraries, UI assets/icons/fonts, embedded
  JS/extensions, and native shared libraries from the exact APK.
- Reconcile the APK contents against the dependency graph and Mozilla's exact
  [additional license catalogue](https://github.com/mozilla-firefox/firefox/blob/1d566c853d13bc359b833886e31de753c657e107/toolkit/content/license.html)
  or that build's stable revision. Account for transitive/native components,
  fonts and test assets in any source archive, not just Gradle direct
  dependencies. The existing Fenix `writeRuntimeDependencies<Variant>`
  task emits resolved external module information in
  `sbom/<variant>-runtime-dependencies.json` in the app's configured build directory.
  It deliberately omits project-built artifact records and reports local
  absolute paths. Use it as input, not a complete license inventory;
  normalize private machine paths and reconcile project-built/native
  code, fonts, extensions, embedded assets and actual APK bytes separately.
  Resolve unknown copyright/license provenance.
- Include actual relevant full license texts and required notices both in
  the distribution package and its user-accessible OSS license screen or
  other appropriate location. Verify the APK really contains them, not a
  placeholder, and that source links and licenses work for recipients.
- Reconcile inherited third-party terms (Apache-2.0, MIT, BSD, SIL OFL and
  others where shown by the actual inventory); do not add unrelated notices
  solely because a reference app mentions those libraries. Complete source
  and binary inventory remains outstanding.

## 4. Identity, services and privacy (separate rights; open blockers)

The [Mozilla distribution policy](https://www.mozilla.org/en-US/foundation/trademarks/distribution-policy/)
and [trademark guidelines](https://www.mozilla.org/en-US/foundation/trademarks/policy/)
separate source-license rights from permission to distribute modified
software under Mozilla marks. Original source notices and factual product
references should be retained. A modified browser must not be passed off as
an official Mozilla/Firefox product, or as Ardia.

- Review launcher and splash artwork, wordmarks, names, localized strings,
  in-app About, onboarding, privacy text, store listing and screenshots.
  In the review baseline the default and regional English `about_content`
  strings said the app is produced by Mozilla despite its ARFOX name. At
  `edc7c978`, default and the two regional English values were corrected,
  but the mapped-source audit found 112 legacy localized definitions. The
  reviewed About follow-up changes the sole UI consumer in `AboutFragment`
  to the fork-owned default-only `arfox_about_content` resource: the app is
  an independent browser based on Firefox for Android, not an official
  Mozilla or Ardia product. This intentionally uses accurate English
  fallback across locales until fork-specific translations are reviewed.
  Resource compilation/linking with a legacy Hindi fixture passed; full
  Android About/locale smoke tests remain outstanding. The legacy localized
  `about_content` definitions remain in source; the consumer change does
  not strip them from packaging, and `raw/keep.xml` requests retention of
  string resources. Verify the exact candidate APK inventory, the
  About screen in English and all shipped locales, and reviewed translations;
  untranslated or still-misleading copy remains a public release hold.
  Remove or obtain permission for restricted marks in the actual distributed
  product; this disclaimer alone is not a trademark license. At `c2fd5ce1`
  the icon picker still references `ic_firefox` and inherited featured
  designs, and `QRCodeGenerator` uses `expressive_firefox`. Review the
  actual reachable aliases, artwork, previews and creator terms; correct
  or obtain permission for restricted marks, not just the launch icon.
- The current debug package is `org.mozilla.fenix.debug`. Confirm the
  independent production application ID, publisher identity, brand clearance
  (ARFOX name/marks, relevant jurisdictions), signing and update track with
  the owner before release. Do not silently rename the existing testing app
  or require uninstall as a cosmetic change. The inherited nightly, beta
  and release variants use `org.mozilla.fenix`, `org.mozilla.firefox_beta`
  and `org.mozilla.firefox` with Firefox labels, and beta/release declare
  Mozilla's shared UID. The benchmark variant also uses `org.mozilla.fenix`
  and debug signing. None is an independent production identity. Both
  pinned and manual upstream stable workflow modes still assemble debug;
  neither is a production signing/branding track. Verify the selected
  merged manifest, aliases, deep links, authorities, package, signer and
  updates before release.
- Mozilla Accounts and Sync code is open source; that does not itself
  authorize production service access or promise interoperability. Review
  [Mozilla Accounts terms](https://www.mozilla.org/en-US/about/legal/terms/services/)
  and the currently applicable third-party-client policy with Mozilla before
  making availability/support claims. A publicly visible
  [Mozilla discussion](https://bugzilla.mozilla.org/show_bug.cgi?id=2072443)
  describes third-party clients as unsupported; it does not approve ARFOX.
  Assess registered client/deep-link identity, authentication, sync, search
  services, Safe Browsing, push, crash reporting, telemetry, add-ons and
  other endpoints actually present in the chosen configuration. Keep service
  access, permissions, terms and licensing separate.
- Audit collected/transmitted data on an authorized test profile, document
  the actual destinations, purpose, consent, retention, disclosures/deletion
  and security, review data-service agreements, and supply an accurate
  independent privacy notice. The current About links to Mozilla's privacy,
  support, release notes and rights pages; the onboarding handler can use
  Mozilla's terms/privacy fallback and start telemetry. Label applicable
  upstream references accurately and provide reviewed independent project
  notices and consent based on actual chosen services/data flows. Do not
  reuse Mozilla's notice as a statement about ARFOX's own unverified data
  practices. Verify behavior before
  claiming no tracking or no data collection. Disabling or replacing live
  services, telemetry, or data flows requires a separate owner-approved
  change and its own testing.

## 5. Sign-off and release decision

Do not publish a source repository or public APK solely because the license
files were added or CI succeeded. Record the final public source (S) and
binary distribution (B) gates separately:

| Gate | Evidence required | Status after this review |
| --- | --- | --- |
| S: MPL root text, source notices, verified Apache credits | Full texts, narrow NOTICE, checks on final delta and upstream pins | Initial files provided; verify final candidate |
| S: Rights of all imported/new files and history; private-data/secret check | Source/asset provenance, applicable original licenses and modification notices, complete history review or independently reviewed clean publication source | Open |
| S: Independent project identity | Accurate description, no implied affiliation or unauthorised brand assets in distribution | Open |
| B: Exact source access, all applicable source obligations | Release-to-source mapping and recipients can obtain exact covered source | Open |
| B: Actual dependency and native/asset licenses | Complete inventory, applicable license/NOTICE texts and working license screen | Open |
| B: Independent brand, correct locales and package identity | Final user-facing assets/strings, trademark review, owner-approved production identity | Open |
| B: Production service access, Account/Sync, telemetry and privacy | Appropriate service rights/configuration, tested behavior, independent accurate disclosures | Open |
| B: Secure production signing and update path | Owner-controlled persistent release key, distinct production identity, verified cert and update tests | Open |
| B: Build and device/security acceptance | Exact reviewed build, provenance, regression and real-device evidence | Open |

When the source-only gates pass, the owner may separately authorize source
publication. When all relevant binary gates pass too, the owner may separately
authorize signed public APK distribution. A hosted debug artifact is neither
a verified production build nor a substitute for licensing compliance.
Maintain evidence for legal review by the owner or qualified counsel; this
document cannot guarantee freedom from claims.

Primary references: [MPL 2.0](https://www.mozilla.org/en-US/MPL/2.0/),
[MPL 2.0 FAQ](https://www.mozilla.org/en-US/MPL/2.0/FAQ/),
[Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0),
[Mozilla licensing](https://www.mozilla.org/en-US/foundation/licensing/),
[Mozilla trademark distribution policy](https://www.mozilla.org/en-US/foundation/trademarks/distribution-policy/),
[Mozilla Accounts terms](https://www.mozilla.org/en-US/about/legal/terms/services/).
