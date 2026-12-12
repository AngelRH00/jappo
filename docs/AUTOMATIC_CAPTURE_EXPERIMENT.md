# Actual MediaProjection overlay experiment

## Scope and reproducibility

This is a laboratory investigation, NOT an automatic-mode fix or release.
Normal builds do not compile the probe sources or merge its manifest.
Build explicitly with `-PcaptureProbe :app:assembleDebug`.
The isolated application ID is `dev.jappo.captureprobe`; it does not replace Jappo.
No hidden APIs, root on Android, or capture-consent bypass is used.
The emulator's overlay permission was granted via adb appops for this isolated package.

Environment: Android 13 x86_64 emulator, SwiftShader, 2 cores/2 GiB,
display override 1080 x 1920, density 320, rotation 0.
Launch `dev.jappo.captureprobe/dev.jappo.probe.ProbeActivity`, accept Android's
screen-capture consent, and leave the synthetic screen visible until the foreground
service stops. Retrieve `files/capture-probe.json` using adb run-as for that package.
Never run this harness over personal content: the measurement assumes a white fixture
beneath a 200 x 200 marker at (200,400). It is not a general diagnostic exporter.
Screen dimensions must be at least 400 x 600. Restore emulator display overrides afterward.

The foreground service creates a real MediaProjection VirtualDisplay/ImageReader.
It detaches the surface after each acquired frame, waits between cases, then reattaches.
Seven modes are repeated three times. No images, OCR text, or private input are saved.
A 160 x 160 inset of the marker is classified as white/cyan/black.
Raw results: experiments/android13-overlay-probe.json.

## Verdict: PARTIAL

Question: can a public Android 13 window flag keep highlights visible while
MediaProjection obtains the unobscured pixels underneath?
The tested FLAG_SECURE alternative is INVALIDATED on this emulator.
The current hide path is only locally validated; a no-flicker replacement is not.

## Results (21 completed acquisitions, three repeats each)

- Baseline without visible marker: 25,600/25,600 white pixels, each repeat.
- Visible solid cyan overlay: 25,600/25,600 cyan pixels, each repeat.
- FLAG_SECURE solid overlay: 25,600/25,600 black pixels, each repeat.
- FLAG_SECURE translucent fill + thin border: also 25,600 black pixels.
  Secure windows therefore do NOT expose the underlying source in this environment.
- Hidden after two Choreographer callbacks: all sampled pixels white, each repeat.
  Hide-to-result latency 68–74 ms; pre-attach wait 23–31 ms; acquisition 37–51 ms.
- Hidden with 250 ms delay: all sampled pixels white, each repeat.
  Hide-to-result latency 280–317 ms. Longer waiting increases blank time.
- Visible translucent border: inset pixels classify as white. This does NOT mean
  uncontaminated capture: the sample excludes the border and the classifier allows
  small tint differences. Do not treat this mode as an exclusion solution.

Window update/hide call durations are recorded separately in nanoseconds.
They measure synchronous API work ONLY, not compositor/render cost.
capture_ms includes waiting and inset classification; acquisition_ms includes the
small classification loop. None are Thor performance or battery measurements.
The harness keeps the marker hidden until the next test stage; its measured
hide-to-result is NOT an observed physical flicker duration.

## What this rules out, and what remains

FLAG_SECURE is not a usable transparent-exclusion alternative here, including when
the highlight window has a mostly transparent background. Extending the hide delay
is not a flicker fix. Capturing a visible marker demonstrably includes it.

The two-callback path yielded a clean synthetic image, but this is not proof that
every production Jappo frame on Thor is clean. The harness does not execute the
production OCR loop, its main-thread contention, dozens of overlay windows, or
dual-display firmware. No stutter/thermal fix is claimed.
The user's 50-frame report still cannot establish automatic cadence or maximum stalls.

Production capture, manga and controls are unchanged. No release or remote publication.
Next evidence needed for a production decision: stage timings and main-thread
delay maxima during the actual automatic loop on Thor, paired with the no-highlight
run. A no-flicker path retaining always-visible upper highlights is still unverified.
Do not silently remove highlights or accept blacked-out/masked text to claim success.
