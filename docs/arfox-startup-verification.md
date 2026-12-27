# ARFOX launch verification (local candidate)

## Changes and non-changes

- Compact, original, static A glyph in the system splash icon; the round black disk is removed. Both visual axes fit inside 34 viewport units, versus approximately 62 previously. Exact device pixels depend on the Android splash implementation.
- Uses existing theme-specific on-surface ink against the existing opaque day/night splash backgrounds. It does not modify the selected app theme.
- Removes 12,000 ms icon animation metadata: the drawable is static, and Android documents that this attribute does not control actual splash visibility. No startup time saving is asserted.
- Does **not** alter the application-services barrier, Gecko initialization, first-launch/onboarding splash conditions, crash recovery, privacy, telemetry, or security readiness. No new runtime work has been added.

## Repeatable device measurements (not yet run)

Use a dedicated Android ARM64 test handset or a disposable profile, not the owner's primary browser profile. The existing benchmark target package is `org.mozilla.fenix`; it could conflict with Nightly or another signed installation. Never remove that app or clear a personal profile to run a benchmark.

1. Build a baseline from ea24e09d and the candidate on its same pinned Mozilla source and identical toolchain/dependencies. Use the repository's existing nondebuggable benchmark app variant plus benchmark test module, not the debug artifact. Install on the dedicated handset only after confirming package ID and signature.
2. Keep the screen unlocked, OS/light-dark theme, charge state, thermal conditions, network setting, onboarding completion, initial tab count/profile, compilation mode and baseline profile fixed between runs. Let the handset cool between runs; alternate baseline/candidate to reduce drift. Verify the genuine Home screen before measuring normal (post-onboarding) startup.
3. From the configured Fenix Gradle checkout run the same task as the existing BaselineProfilesStartupBenchmark, but select `org.mozilla.fenix.benchmark.ArfoxStartupBenchmark`:

   ```bash
   ./gradlew :benchmark:connectedBenchmarkAndroidTest -P android.testInstrumentationRunnerArguments.class=org.mozilla.fenix.benchmark.ArfoxStartupBenchmark -P benchmarkTest
   ```

   If the checkout uses integrated Mozilla Gradle invocation, select the equivalent benchmark task in that configured checkout. Inspect the baseline-profile configuration; the new test intentionally fails if a required profile is absent rather than silently switching optimization modes.

4. Retain raw Macrobenchmark JSON and Perfetto traces for cold, warm, and hot launches (10 measured iterations each). Report median and nearest-rank p90 for time to initial display (TTID) and time to fully drawn (TTFD), if the framework reports them. Fenix already invokes `StartupTimeline`/`StartupReportFullyDrawn`: its cold Home marker depends on top sites being bound, and its cold external-link marker is tied to the first content view pre-draw. Neither is proof every tab is interactive or a document loaded. Missing TTFD stays missing; do not substitute TTID. Never compare the ARM software emulator's wall clock against a physical-device or Ardia release benchmark.
5. Separately perform physical usability checks (portrait/landscape; system day/night; gesture/three-button navigation; first install/onboarding and returning launch; standard/private mode; existing browsing session restore). Capture the splash and first ready Home frame. Confirm the tab and search actions actually respond. For first-page paint, use the existing `BaselineProfilesLaunchIntentBenchmark` plus its local MockWebServer page; inspect the trace and verify the page visibly rendered. This is separate from fully drawn app chrome.

Only after a trace shows a real cause should the startup critical path be changed. Use Perfetto process/activity slices to isolate the application onCreate and early native/engine stages; retain the security-sensitive order and benchmark the entire user-visible path. A change that merely hides the splash earlier, delays important setup, or shifts the same stall to search is not an improvement.

Links: [Android splash screen API](https://developer.android.com/develop/ui/views/launch/splash-screen), [launch metrics](https://developer.android.com/topic/performance/vitals/launch-time), [Macrobenchmark](https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview).
