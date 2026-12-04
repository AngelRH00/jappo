# Automatic capture diagnosis (0.1.6-alpha)

## What changed

Compare a bounded grayscale sample of the selected area before allocating the full decoded bitmap.
Skip OCR for unchanged samples, with a 10-second refresh fallback for small changes missed by sampling.
Manual R1 always performs recognition. Identical live OCR results retain the existing snapshot.
Only one capture/OCR operation remains in flight. Captures still hide and restore overlays:
this version does not claim that compositor contamination or visible flicker is eliminated.

The diagnostic report contains counters, cumulative capture/OCR milliseconds, dimensions,
rotation and thermal status only. No images, source-app names, text, translations or tokens.
The FileProvider grants read access only to the diagnostics cache directory, not arbitrary app files.
Export is explicit via the Android share chooser. Reports are not automatically uploaded.
Counters are per running process; Reset counters starts a new measurement.

## Thor comparison protocol

1. Open a static page, enable automatic, disable highlights with L1.
2. About / Diagnostics → Reset counters. Leave the page still for 60 seconds.
3. Share diagnostic report, naming it static-no-highlights when saving.
4. Repeat with highlights enabled, saving static-highlights.
5. Repeat with a video or page changes, once without and once with highlights.
6. Note visible stutter/flicker and whether text changes are detected; report app version.

Expected: unchanged_frames_skipped grows on a still page, OCR does not run every request,
manual capture remains immediate subject to an in-flight OCR task.
A higher OCR rate with highlights on is evidence to investigate, not proof by itself of
overlay contamination. Changed sampling, animation, clock updates and noise can also trigger it.
Use an area excluding browser chrome and clocks for a fair comparison.

No private image logging is enabled. If frame-level compositor evidence is still needed,
a separate explicitly authorized private capture experiment is required.
Host tests cannot establish thermal safety or compositor behavior on physical Thor.
