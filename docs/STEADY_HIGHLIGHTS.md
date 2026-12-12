# Steady highlights

## Status

Always used when highlights are visible, both in automatic and manual capture.
The previous hide/capture behavior has been removed. The separate Show/Hide
highlights action still controls whether any overlays are shown.
Verified on the AYN Thor in Nekopara; not a thermal or frame-rate guarantee.
Borders become fainter (64/255 cyan), square, two physical pixels wide,
with no fill or numeric labels. Touch target sizes and snapshot-bound selection
are retained. Calibration and reading order are unchanged.

## Implementation

- HighlightMask assigns disjoint integer raster rectangles to each overlay window.
  Overlapping borders are drawn once, not composited repeatedly; touch targets remain
  separate windows. Bit membership is bounded and constant-time for frame sampling.
- HighlightDrawable has no opaque labels, rounded edges or antialiasing. It draws the
  same integer rectangles used by the decoder.
- Capture requests retain an immutable mask. Rendering/geometry is checked after
  two Choreographer callbacks; views are NOT hidden on this path.
- Toggling highlights or stopping automatic invalidates in-flight requests.
  Rotation invalidates geometry and capture as before.
- Buffers are drained before surface attachment. Compensated frames older than
  attachment (or with unknown/zero timestamps) are rejected. This relies on a
  monotonic virtual-display timestamp domain; unsupported firmware may time out.
  Geometry/draw-readiness failures and capture timeouts stop automatic rather than
  keep retrying invalid compensation. Turn off highlights if necessary.
- Compensation happens before grayscale change sampling AND before OCR.
  Full decoded bitmaps are only allocated when recognition is needed.
  Correction traverses only owned border pixels, using a row buffer and LUTs.
- Diagnostic additions: steady_capture_requests,
  compensated_samples, compensated_frames, compensation_ms_total,
  stale_compensation_frames. These include no image/text data.

## Validation

68 JVM tests passed (7 new mask/inversion/reset tests), four dictionary tests passed.
Android13 emulator: two new instrumentation tests passed (overlapping/duplicate
raster pixel recovery; actual ML Kit Japanese OCR equality on a generated fixture).
Five existing Android reader/navigation tests also passed. One combined-suite run
timed out in selectedListItemBecomesVisible; the isolated rerun and subsequent full
seven-test run passed. This intermittent UI-test failure remains recorded, not silently
treated as proof of consistent scroll behavior.
Lint: 0 errors, 7 warnings. APK signature matches 0.1.8-alpha.
Build/test success is NOT validation of compositor frame association on Thor.

The earlier MediaProjection probe validates uniform translucent pixel recovery on
Android13. The new Android bitmap/ML Kit tests validate the production renderer and
correction math, NOT complete two-display automatic capture under moving content.

## Thor regression checklist

1. Install the test APK over the previous version; keep existing calibration.
2. Start capture with highlights visible, then capture a static page with R1.
3. Confirm boxes remain visible on repeated R1; tap a box and verify its text.
4. Enable automatic for 60 seconds on a static page, then change the source text.
   The reader must stay pinned until R1 or explicit selection.
5. Export diagnostics. Repeat the same source with highlights disabled.
6. Test L1, Stop/restart and each orientation. If capture times out, boxes are
   misaligned or recognition changes unexpectedly, hide the highlights and
   send the status plus diagnostics. Do not silently fall back to masked/black text.
7. Test a video separately; compare responsiveness and heat. No thermal guarantee.

Known unverified cases: compositor draw-to-frame synchronization, firmware timestamp
domains, HDR/wide-gamut blending, scaling, rapidly changing scenes, physical visibility
of faint borders and physical touch delivery. No arbitrary historical source image
is reused to manufacture pixels. Quantization still introduces small reconstruction error.
