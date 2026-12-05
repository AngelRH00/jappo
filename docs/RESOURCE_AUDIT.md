# Resource audit — 0.1.1-alpha

## Scope and limits

Static source audit, lifecycle refactoring, regression tests and Android lint. There is **no physical Thor connected over ADB**, so this is not proof of zero leaks, low power consumption or safe temperatures. No heap dump, Perfetto trace, device PSS trend or thermal measurement has been collected. Eden remains another major source of CPU/GPU heat.

The previous implementation already closed acquired Images and SQL cursors in normal flows. The audit identified unnecessary retention, avoidable allocation and lifecycle/error-path risks; it did not establish a measured, unbounded heap leak on a device.

## Changes

- Capture surface is detached between requests, including manual idle. The projection consent session stays alive, avoiding repeated permission dialogs. The actual energy benefit of detachment must be measured on the firmware.
- One outstanding frame request and one OCR operation. A 2.5-second frame-acquisition timeout releases the outstanding request, not an in-flight ML Kit bitmap.
- Automatic sampling at most once per 1.5 seconds under normal conditions; at least three stable samples are needed initially. Detection latency is a deliberate trade-off, not a measured performance figure.
- Automatic sampling pauses while consulting, while the reader is hidden, while the screen is off, during another request/OCR, or when Android reports severe thermal pressure. Moderate pressure reduces sampling to once per 5 seconds; critical pressure also blocks manual capture. Hardware thermal reporting availability is not guaranteed.
- Change detection reads a 32×16 RGB signature directly from the Image buffer. It does not allocate a full-size Bitmap for every stability check. Thresholds and false negatives still need real-scene testing.
- Image conversion and OCR preparation run outside the UI thread. All exception/cancellation paths have explicit image ownership and cleanup.
- Native OCR/translation completion is awaited before releasing the input bitmap/model, even when a coroutine was cancelled. This avoids recycling memory while native code still uses it. One request can remain alive until its native SDK task actually ends; no unsafe timeout forcibly recycles it.
- Reader closure runs on its worker after processing finishes. Late results after rotation/stop are discarded and recycled. Posted bitmap deliveries are not silently removed from the main queue.
- Window contexts use Application rather than Service context; stopped services clear their application-state callbacks. Compose scroll callback disposal checks ownership.
- OCR, tokenizer, dictionary and translation clients have serialized, lazy ownership and explicit idle release. Thirty seconds after the last reader becomes hidden, idle model/database resources are released. Capture stop releases OCR resources as well. Warm reuse while actively reading avoids repeated model loading.
- Only one translation language-pair client is retained. Translation cache is capped at 32 entries, with input/output length limits, and is cleared on release or target changes. No persistent phrase history was added.
- Imported images are sampled to roughly 4 million pixels (~16 MiB for the decoded RGBA bitmap, not total app memory); buffers/native decoder overhead are additional. This can reduce recognition quality for very large screenshots and needs comparison with originals.
- Kotlin source formatted consistently with ktfmt 0.54; redundant imports removed. Capture budgeting, frame conversion, OCR and generic resource ownership are separate components.

## Regression coverage

- 5 existing JVM tests for readings and stability.
- 7 tests for sampling budget, thermal/visibility gates, stride/padding, RGB changes, invalid frames and import sizing.
- 3 tests for lazy resource initialization, serialized release during cancelled-but-running native work, and 100 repeated ownership cycles.
- 4 SQLite tests for integrity and dictionary content.

These tests exercise host-side rules, not Android service/window/native-driver lifecycle. In particular, the 100 fake-resource cycles are not a hardware leak test.

## Diagnostic build

`assembleLeakCheck` includes stable LeakCanary 2.14. Package: `dev.jappo.leakcheck`; launcher label: **Jappo Leak Check**. It can coexist with the normal `dev.jappo` app. The normal debug APK does not include LeakCanary.

Use the diagnostic variant for destroyed-Activity/Service/View leak investigation, not battery or thermal measurements: heap dumping/analysis has its own CPU, memory and storage cost. LeakCanary is not sufficient to detect every native or graphics allocation leak. Heap dumps may contain recognized text; do not post raw dumps to a public/shared channel.

## Required Thor protocol

1. Record firmware, Eden version, game, brightness, ambient temperature and battery state. Download translation models before profiling.
2. With **Jappo Leak Check**, repeat start capture → capture → open/close a phrase → stop capture 20 times; also rotate/reopen the reader and cancel image imports. Allow idle cleanup to run. Investigate retained-object reports and their reference chains, rather than dismissing them.
3. With the **normal APK**, compare identical 15–30 minute sessions: Eden alone; Eden + manual capture; Eden + automatic capture; reading a frozen consultation; screen off. Keep conditions fixed.
4. Use Android Studio Memory Profiler or Perfetto to distinguish Java, native and graphics memory. Look for a plateau after repeated cycles and idle cleanup, not necessarily a return to zero or immediate PSS drops after GC.
5. With authorized USB debugging, read `adb shell dumpsys meminfo dev.jappo` before/during/after cycles. Read `adb shell dumpsys thermalservice` if this firmware exposes it. Battery temperature is not CPU/GPU temperature.
6. Verify that stop revokes active capture work, no decoder threads accumulate, thermal throttling pauses sampling, and the two-display/touch behavior still works after surface detach/reattach.

Do not mark thermal safety or leak freedom verified until these device observations exist. The implementation remains an alpha, not a guarantee against overheating.

## Executed host validation — 2026-11-30

- Normal and diagnostic builds: BUILD SUCCESSFUL.
- 15 JVM tests + 4 dictionary tests passed (19 total).
- Android lint: 0 errors, 4 warnings in each variant.
- ktfmt check: 20 Kotlin source/build files checked, no formatting changes required.
- Both APKs passed signature verification and ZIP CRC validation. Exported hashes match build outputs.
- DEX inspection confirms LeakCanary classes are absent from the normal APK and present in the diagnostic APK.
- ADB device list was empty. No device leak result or temperature/battery number is claimed.
- Revalidate a production/release build before distribution; these are debug-signed alphas.

### Export SHA-256

- `jappo-0.1.1-alpha.apk`: `34875085f4d79e6e64409c4811e53fa005201a3c41bbc23148c6b5c9df006d40`
- `jappo-0.1.1-alpha-leakcheck.apk`: `daa235814ee070f55a4317f57badba62d58e278f8e00ced4fab6ee5340f60127`

## 0.1.2-alpha host validation

- Normal APK build successful; 20 JVM tests + 4 dictionary tests passed.
- Lint: 0 errors, 4 warnings.
- APK signature verified and certificate matches 0.1.1-alpha; installation can update in place.
- ZIP integrity verified.
- Persistent overlays retain only scan metadata, not image buffers. Hidden during frame acquisition; unchanged automatic samples restore the last scan.
- Physical overlay alignment, touch, immersive layout and thermal behavior remain unverified. No device profiler run was performed.

## 0.1.4-alpha resource and behavior changes

- Live OCR continues while consulting; the lower consultation changes only on explicit registration/selection. No background translation for new detections.
- Automatic OCR processes bounded samples (normally 1.5 seconds, moderate heat 5 seconds) without requiring static image content. Compared with prior signature-only checks, this can consume more CPU/battery; device profiling remains required.
- Overlay views are reused and only changed layouts are updated. Capture hides them for two UI frame callbacks plus acquisition time, then restores before OCR completion. Zero flicker is not asserted.
- Capture/window contexts are allocated once per owner, not per automatic sample. One outstanding frame and one OCR operation remain enforced.
- Source display listener and pre-acquisition geometry checks invalidate old results without changing the saved consultation. Frame callbacks/listeners are removed on stop.
- Test coverage includes independent live snapshots, empty-result hysteresis, movement, revision guards, non-repeating media actions, configurable mapping boundary and existing thermal/geometry rules.
- Normal APK only: 35 JVM tests and 4 dictionary tests passed; lint 0 errors/4 warnings. Certificate matches 0.1.3. Physical rotation, media routing, flicker, memory and thermal behavior remain unverified.


## 0.1.5-alpha — 2026-12-03

48 JVM tests and 4 dictionary tests pass. Debug build, test APK and lint complete;
lint reports 0 errors and 7 warnings (dependency versions, backup metadata and
intentional absolute overlay gravity). Two Android 13 emulator instrumentation tests pass:
real OCR with 9 reported variants plus selected-region bounds checks, and reader
kana/romaji visibility through accessibility with screenshots inspected.

No additional OCR model or always-on upscaling was added. The optional region crop
is released after native OCR completion. Selection pauses new frame requests and
its window is removed on completion, cancellation, geometry change or service stop.
Imported screenshots do not inherit upper-screen regions.

These checks do not prove absence of memory leaks or acceptable temperature on
physical Thor. Repeat the device resource protocol with the normal APK.


## 0.1.6-alpha

Automatic capture compares a bounded area sample before allocating a decoded Bitmap.
Unchanged frames skip OCR except for a ten-second fallback; captures still hide/restore overlays.
Native input ownership and one-in-flight processing are unchanged.
Identical OCR regions keep the existing live snapshot. Diagnostic counters contain no content.
53 JVM tests, four dictionary tests and four Android 13 instrumentation tests pass before packaging.
Android tests cover selection scrolling, provider path confinement, reading visibility and real OCR.
No new OCR engine is included. The manga character-recognition limitations remain.
Physical Thor stutter, compositor contamination, battery and temperature are not yet proven fixed.


## 0.1.7-alpha

56 JVM tests, four dictionary tests and five Android 13 instrumentation tests pass.
Lint reports zero errors and seven warnings. Instrumentation dispatches both a DPAD key
and a HAT motion through Window.Callback and verifies the selected phrase changes once.
Unit tests cover four directional rotations, inverse mapping and duplicate/held-event gating.
UI accessibility confirms separate left Settings and right Actions controls.
Physical Thor input routing/rotation is still unverified; hardware firmware may remap axes.
No capture lifecycle changes were made to claim flicker solved. See OVERLAY_CAPTURE_LIMITS.md.


## 0.1.8-alpha

61 JVM tests, four dictionary tests and six Android 13 instrumentation tests pass.
The previous absolute-rotation formula and its self-confirming tests were removed.
New tests enumerate observed orthogonal bases, wizard source filtering, rejected invalid input,
profile serialization and manga row ordering. Instrumentation sends six synthetic key/stick
movements through the real Window.Callback, then checks the saved mappings and preferences.
The visible calibration button and steps1→3 were also exercised through Android UI/input.
These remain emulator tests, not proof of Thor firmware behavior.
No OCR model changes, additional capture work or Android permissions were introduced.
Overlay flicker and manga character recognition limitations remain unchanged.
