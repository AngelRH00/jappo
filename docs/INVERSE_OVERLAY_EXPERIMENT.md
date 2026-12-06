# Visible overlay inverse-compositing experiment

## Verdict: PARTIAL (promising local feasibility, not production fix)

Question: can an intentionally translucent known overlay remain visible throughout
MediaProjection acquisition while its contribution is removed from OCR input?

Actual Android 13 MediaProjection test: nine overlay-visible acquisitions (three at
each opacity) plus three reference captures. Synthetic grayscale/color pattern and
black Japanese/Latin glyphs; compare 25,600 underlying pixels, 76,800 channels.
Raw evidence: experiments/android13-inverse-probe.json.

- Alpha 64/255: raw mean absolute error 31.354; corrected 0.220; max corrected error 1.
- Alpha 128/255: raw MAE 62.705; corrected 0.442; max 1.
- Alpha 192/255: raw MAE 94.043; corrected 0.900; max 2.
- All three repetitions agree. Inversion plus error accounting for this small ROI
  took about 1.07–2.01 ms in non-baseline samples on the emulator, not Thor.
- No hide/delay path is executed for inverse25/50/75; the marker stays visible.
- Reference captures temporarily hide the marker ONLY to measure error. Reconstruction
  uses the captured pixel, known overlay color and alpha, NOT the reference or a
  previous source image. It does not depend mathematically on an unchanged page.
- Obsolete cyan/white/black fields in this experimental JSON are zero placeholders,
  not measured classifications; use MAE and max error for this experiment.

Equation per channel:
    observed = alpha * overlay + (1 - alpha) * underlying
    underlying_estimate = round((observed - alpha * overlay) / (1 - alpha))
Clamp to 0..255. Alpha=1 is not invertible. This cannot recover text covered by
today's opaque borders/number glyphs. It requires changing overlay rendering.

Background: standard source-over compositing equation
https://www.w3.org/TR/compositing-1/#simplealphacompositing
Web search located this reference; direct document fetch was blocked by HTTP 403.
The experimental result, not a document promise, establishes this local feasibility.

## Reproduce

Same Android13 AVD as AUTOMATIC_CAPTURE_EXPERIMENT.md: 1080x1920, density320,
rotation0, SwiftShader, 2cores/2GiB. Explicit build:
    gradle -PcaptureProbe :app:assembleDebug
Launch isolated package:
    adb shell am start -n dev.jappo.captureprobe/dev.jappo.probe.ProbeActivity --ez inverse true
Accept Android capture consent; keep fixture visible. Read
files/inverse-probe.json with adb run-as dev.jappo.captureprobe.
This probe stays out of normal builds and does not replace the installed Jappo.
Use a laboratory emulator only; no fixture pixels or screenshots are exported.

## Production design implied (NOT implemented)

1. Render every visible part (borders AND labels) with bounded known alpha; no opaque
   numbers or decorations over source pixels. Consider dropping numbers or moving them.
2. Maintain an exact per-pixel raster/mask including antialias edges, and freeze its
   generation during acquisition. Capture coordinates must match the rendered mask.
3. Prefer a single composition layer/union mask to avoid unmodelled overlapping windows.
   Preserve touch targets separately; no global input interception.
4. Subtract overlay contribution BEFORE both frame-change sampling and OCR.
   Otherwise moving our rectangles can still trigger the change gate.
5. Process only affected pixels, with reusable buffers and bounded work, not a naive
   repeated full-screen pass per rectangle. Error/latency must be measured on Thor.
6. Verify fresh-frame association, Android compositor alpha/color space and rotation.
   Old queued frames paired with a new mask produce false correction.
7. Test actual OCR equality with/without compensation on manga, video, moving text,
   overlapping boxes, labels and HDR/wide-gamut content. The current experiment measures
   pixel fidelity only; it does not run OCR or establish perceptual highlight contrast.
8. Test on Thor before enabling by default. If assumptions fail, report unsupported
   compensation; do not silently claim clean pixels or ship corrupt recognition.

## Limits

The probe measures a uniform translucent fill's inset, not antialiased rounded
borders, labels, overlaps, dynamic movement, scaling, color-managed/HDR content, or
dual-display firmware. Eight-bit quantization prevents perfect reconstruction.
Higher alpha amplifies errors; cap opacity conservatively (25–50% candidate range).
Cannot claim zero visual flicker for production, eliminated stutter, OCR parity,
thermal safety, or universal compatibility from these twelve samples.

Recommendation: proceed with a bounded prototype of a deterministic overlay mask and
frame-matched inverse composition, not the existing opaque overlay and not FLAG_SECURE.
Production app remains unchanged; no release or remote publication performed.
